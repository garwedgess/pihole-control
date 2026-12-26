# Proposal for PHC-002: sessions belong to one Pi-hole

**Status: implemented in Batch B** with small differences, described in the [Batch B report](batch-b-report.md#architecture). The text below is the proposal as it was. Statements about today's code come from reading it at `8f7e669` and from the audit's tests. Points marked *to check* are not proven yet.

## Problem

When any Pi-hole answers 401, `SessionIdAuthenticator` logs in to the **active** Pi-hole, puts that session on the original request and sends it to the Pi-hole that refused. The audit measured one 401 causing 21 logins, a full session table on the active Pi-hole (`429 api_seats_exceeded`), and a valid session id disclosed to the other host.

Other faults in the same 30 lines:

| Fault | Effect |
|---|---|
| "In progress" is a check followed by a set | Two callers can both log in |
| One flag for all Pi-holes, and a 300 ms wait | A slow login on one makes requests to another fail |
| A waiting caller logs in again instead of using the new session | Extra sessions |
| No limit on attempts | OkHttp repeats until its own cap |
| `update()` writes the whole connection | An edit made during a login is overwritten (PHC-023) |
| `runBlocking` on an OkHttp thread | Cannot be cancelled, holds the thread |

## Recommendation

Do renewal in the data layer, where the connection is already known, and remove the OkHttp authenticator.

All 26 API calls already pass a `ConnectionEntity` and go through `requestResult`. That becomes the only place that adds a session, sees a 401 and repeats a request.

```kotlin
// data/network/PiHoleClient.kt
suspend inline fun <reified T> request(connection: ConnectionEntity, path: String, configure: …): Result<T> {
    val sid = sessions.current(connection.id)
    val response = send(connection, sid, path, configure)
    if (response.status != Unauthorized) return response.toResult()
    val renewed = sessions.renew(connection.id, rejectedSid = sid).getOrElse { return failure(it) }
    return send(connection, renewed, path, configure).toResult()   // once, never a loop
}

// data/network/PiHoleSessions.kt
suspend fun renew(id: UUID, rejectedSid: String): Result<String> = lockFor(id).withLock {
    val stored = connections.fetchById(id)
    if (stored.sid != rejectedSid) success(stored.sid)      // another caller already renewed it
    else logInAndStore(stored)
}
```

`PiHoleSessions` holds one `Mutex` per connection id and nothing else. The database stays the only place a session is stored. It knows nothing about the active Pi-hole, so it is not a global session manager. `PiHoleClient` also takes over the choice between normal and trust-all clients, now repeated in every service (part of PHC-044).

### Alternative: keep the OkHttp authenticator

Tag each request with its connection id, use a mutex per id, stop when `priorResponse` is set. Fewer files change. But the id has to travel through Ktor to OkHttp (*to check*: Ktor may need a private header for this, which must never leave the phone), `runBlocking` stays, and cancellation still does not work. Choose this only if the smallest diff matters most.

## Behaviour

| Topic | Rule |
|---|---|
| Ownership | A session is read, renewed and stored by connection id. `fetchActive()` is not used in networking. |
| Expired session | One login, then the request is repeated once. A second 401 is an error. |
| Concurrent 401s, same Pi-hole | The first logs in. The others wait and use its session, because the stored one no longer matches the one refused. |
| Different Pi-holes | Separate locks. A slow Pi-hole delays only its own requests. |
| Storing | A new query, `UPDATE Connection SET Sid = … WHERE Id = … AND Host = … AND Port = … AND Password = …`. If the user edited the connection meanwhile, no row matches and the new session is dropped. |
| Invalidation | Changing protocol, host, port, path or password clears the session. Renaming does not. |
| Cancellation | A waiting caller can be cancelled freely. A login in progress finishes and is stored, within its timeout, so no session is orphaned on the server. |
| Switching Pi-hole | A running request finishes against the Pi-hole it started on. Its session is stored there. |
| Stale responses | Discarded by the screen through the existing `flatMapLatest`. Cached data shown for the wrong Pi-hole is PHC-015, not solved here. |
| Wrong password | Reported as such. Not tried again automatically until the connection is edited or the user refreshes, or polling would repeat it every few seconds. |
| Session table full (429) | Reported as "no free session". No retry. |
| 401 from a proxy | *To check.* It must not cause a Pi-hole login. Pi-hole's JSON error body tells them apart. |
| Redirects | *To check.* A redirect to another host must not carry the `sid` header. |

### Requests that change something

Repeating after a **401** is safe: Pi-hole refuses before it acts (*to check for each endpoint the app uses*). Nothing that changes data is repeated after a timeout or lost connection, because the change may have been made. OkHttp retries some connection failures by itself (*to check for POST, and switch off for changes if needed*).

### Several Pi-holes at once

With "Multi-status Change", each Pi-hole uses its own session and lock. A failure on one does not touch another's session. Carrying on after a failure and showing each result is PHC-009.

### A trap to avoid

Storing a session changes the connection row, and `observeActiveUser` emits on every row change. Each renewal therefore restarts all polling and can cancel the request that caused it. The flow must ignore changes that only touch the session. For the same reason requests must read the session when they are sent, not from the copy that polling captured.

## Effect on other findings

| Finding | Does PHC-002 contribute? | Still needed |
|---|---|---|
| PHC-007 polling stops | Partly. A failed renewal is one of the failures that stop polling. | Yes, any failure stops it. **Do it after 002**: today the stop also limits repeated logins. |
| PHC-008 wrong shield | Partly. A failed renewal is one route to "unknown", shown as disabled. | Yes, the display is wrong for every unknown state. |
| PHC-009 all connections | Yes. The idle Pi-hole usually has an expired session, so this is its most common failure. | Yes, stopping at the first failure and silence are separate. |
| PHC-023 edits overwritten | Yes, same write | The session part is solved here; form checks are not. |
| PHC-030 groups cannot renew | Yes | Solved by using the same client. |
| PHC-040 sessions never closed | Lowers the number | Yes, logging out is separate. |

## Tests

JVM, two `MockWebServer`s as Pi-holes A and B, a real in-memory database, virtual time where time matters:

1. A active, B answers 401: B gets one login, A none, and neither ever receives the other's session.
2. Ten concurrent 401s on one Pi-hole: one login, ten successes.
3. Both expire together: one login each. A held login on A does not delay B.
4. Session refused again after renewal: one login, two requests, an error.
5. Wrong password and 429: one login, distinct errors, no repeat on the next poll.
6. Active Pi-hole switched during a login: the session is stored on the original one.
7. Host or password edited during a login: the edit survives, the new session is dropped.
8. Connection deleted during a login: an error, no crash, no new row.
9. First caller cancelled during a login: the others still succeed with one login.
10. Changes: repeated once after 401, never after a timeout.
11. Proxy 401 and a redirect to another host: no Pi-hole login, no session sent.
12. A renewal does not restart polling.
13. The groups endpoint renews.

Tests 1, 2, 4 and 6 must be shown to fail on today's code first. `SessionIdAuthenticatorTest` expects renewal through the active connection. Its cases move to the new tests, listed one by one in the commit.

On the emulator with two disposable Pi-holes: end each session on the server, use every screen, disable on both, switch during a slow login. **Accept when** each Pi-hole never holds more than one session per app installation and no session reaches the other.

## Order of work

1. Two-server test setup, with the failing tests.
2. Session-only database update, and polling that ignores session changes.
3. `PiHoleSessions` and `PiHoleClient`, moved one service at a time.
4. Remove the authenticator and the login-only client for groups.
5. Emulator run.

No database migration is needed. Main risk: every API call goes through the new code, so each service keeps its existing tests during the move.

## Decisions for the owner

1. Renewal in the data layer (recommended) or a corrected authenticator.
2. Include PHC-023 (session part) and PHC-030, which the same change solves. Recommended.
3. After a wrong password, wait for the user instead of trying again. Recommended.
