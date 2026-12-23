# PA-1 Batch B report

**Verdict: HOLD.** Every P0 finding is now corrected and seen working, but nine P1 findings are open and one is partly resolved.

Code state: `ad12c81` on `feature/audit-remediation`, 9 commits after `c7f319b`, where Batch A ended. Not pushed. Acceptance of the earlier work: [acceptance-review.md](acceptance-review.md). Findings one by one: [status.md](status.md), for tools [register.json](register.json).

## Results

Measured on the release APK with two Pi-holes, a and b ([full output](evidence/emulator-journeys-batch-b.txt)):

| Journey | Audited app | Now |
|---|---|---|
| Session of a expired, b selected, "disable on all" | 21 sign-ins on b, 20 of b's session ids sent to a, **nothing disabled, nothing shown** | 1 sign-in on a, none crossed, **both disabled** |
| Both expired, "disable on all" | 24 sign-ins on a, 20 ids of a sent to b, only a disabled | 1 sign-in each, both disabled |
| Password of a changed, 60 s of polling, four screens | 10 sign-ins with the wrong password | 1 sign-in; b keeps working |
| a does not answer, "disable on all" | b gets no request, nothing shown | b disabled; a listed with its result; retry goes to a only |
| a makes the change but its answer is lost | The change is sent 3 times | Sent once, shown as "may have been made" |
| Eight quick switches during slow sign-ins | 1 and 2 sign-ins | 1 and 1, final state correct |

| | | |
|---|---|---|
| ![One Pi-hole not confirmed](evidence/partial-result.png) | ![Password refused](evidence/password-refused.png) | The shield in the second picture is red although the state is unknown. That is PHC-008, still open. |

## Findings

| | PHC-002 | PHC-009 | PHC-023 | PHC-030 |
|---|---|---|---|---|
| Severity | P0 | P1 | P2 | P2 |
| Root cause | Renewal asked which Pi-hole is selected | A loop that stopped at the first failure, and empty error handlers | Renewal and editing both wrote the whole row | Groups used the client without renewal |
| Status | **Verified** | **Verified** | **Partially resolved** | **Partially resolved** |
| Done | Requests, sessions and renewals belong to one connection | Every target tried, shown and retried on its own | Renewal writes only the session, and only if the access details are unchanged. An edit clears the session only if they change | Same request path as everything else |
| Still open | – | – | An edit is not tested before it is saved | Unused group update and delete still have the wrong method and no encoding |
| Fails without the fix | Probes P1, P2, P3, P5, P6 | Probe P4 | Not shown: inspection only, as in the audit | Not shown: the old client could not renew by design |
| Tests | `SessionRenewalTest` (28), `AuthRepositoryImplTest`, `ConnectionDaoTest` | `ChangeBlockingUseCaseTest` (8), `BlockingChangeTest` (10), `FetchBlockingTargetsUseCaseTest` (3) | `SessionRenewalTest`, `ConnectionDaoTest` | `SessionRenewalTest` |
| Seen in the app | Journeys A, C, D, F | Journeys A, C2, E, E2 | Journey D, correcting the password | Groups load after an expiry, but another request had renewed the session first |
| Commits | `72f01a0`, `5e50b14` | `ad12c81` | `72f01a0` | `72f01a0` |

The [probes](evidence/BatchBDefectProbe.kt.txt) ran on the code before the change: [6 of 6 fail](evidence/batch-b-failing-before-the-fix.txt).

Also touched, because the same code is involved: PHC-015 (offline, cached data is only shown for its own Pi-hole), PHC-022 (the dashboard no longer shows exception names) and PHC-029 (a rule is edited where it was read). All three stay open for the rest.

## Architecture

**Before.** The part that renewed sessions could not know which Pi-hole a request was for, so it guessed.

```mermaid
flowchart LR
  R[Request to a] --> A((a)) -- 401 --> O[OkHttp authenticator]
  O -- "which is selected?" --> S[(b)]
  O -- sign in --> B((b)) -- "session of b" --> O
  O -- "up to 20 times" --> A
```

**Now.** The connection travels with the request.

```mermaid
flowchart LR
  R["execute(connection a, path)"] --> E[PiHoleRequestExecutor]
  E -- 1. current session of a --> C[ConnectionSessions]
  E -- 2. request --> A((a))
  A -- "3. 401 unauthorized" --> E
  E -- 4. renew a, unless already done --> C
  C -- one sign-in --> A
  C -- "store, if a is unchanged" --> D[(Database)]
  E -- 5. once more --> A
```

| Part | Does |
|---|---|
| `PiHoleRequestExecutor` | The only place that adds a session, sees a refusal and repeats a request |
| `ConnectionSessions` | Reads, renews and stores the session of the connection it is given. Knows nothing about the selected one |
| `RequestSafetyInterceptor` | No hidden repeats of changes, no redirects to another server |
| `ChangeBlockingUseCase` | Applies one change to a fixed list of Pi-holes and reports each result |

Removed: the OkHttp authenticator, `runBlocking`, the shared "in progress" flag, two of four HTTP clients, the repeated choice of client in every service, and six use cases.

### Ownership

- The session is stored in the database only, on the row of its connection.
- A connection's **access details** are its protocol, host, port, path, password and proxy login. A session is stored or used only while they match those of the request. Otherwise the request ends with "This connection was changed or removed", and nothing goes to the new address.
- Selecting another Pi-hole does not affect running requests. Their answers go to whoever asked, and screens drop answers they no longer wait for.

### Concurrent renewals

Requests refused with the same session share one sign-in. The key is the access details plus the refused session, so a request that comes late finds the new session and does not sign in again. The lock guards two small maps and is never held during network traffic, so Pi-holes do not wait for each other. Entries go when the sign-in ends; a refusal is forgotten when the connection is edited or removed.

| Situation | Behaviour |
|---|---|
| The first request is cancelled | The sign-in goes on. The others get its session |
| A waiting request is cancelled | Only that one ends |
| All are cancelled | The sign-in finishes and is stored, so no session is left unused on the Pi-hole |
| The connection is removed meanwhile | The result is dropped, the row does not come back |
| Password or address changes meanwhile | The result is dropped. The new details get their own sign-in |
| Another session is stored before the sign-in starts | That one is used |

When a result is dropped, one session stays on the Pi-hole until it expires (PHC-040).

### Errors and repeats

| What happened | Shown as | Tried again by itself |
|---|---|---|
| Pi-hole refuses the session | – | Once, after one sign-in |
| Wrong password, or two-factor code required | "refused the password", or advice to use an app password | No. After an edit, Retry, a manual refresh or a new blocking change: once |
| Too many sign-ins or sessions (429), server error | Pi-hole's own message | By the next request |
| Cannot connect | "The Pi-hole cannot be reached." | By the next request |
| Connection lost after a change was sent | "may have been made" | **Never** |
| Unreadable answer | "sent an answer the app cannot read" | By the next request |
| 401 from something in front of the Pi-hole | "The server answered with HTTP 401." | No sign-in is sent |

A change is repeated only after Pi-hole refused its session. Pi-hole checks that before anything else (measured on FTL 6.9), so nothing was done the first time.

### Several Pi-holes at once

The targets are fixed when the dialog opens, and it names them. At most four requests run together. Success everywhere closes the dialog with one message. Otherwise each Pi-hole is listed as changed, failed, password refused, removed, not confirmed or cancelled. "Retry these" goes only to those that did not succeed. Nothing is rolled back: turning blocking on again somewhere could fail as well, and would hide what happened. Results are announced to screen readers.

### Alternatives

| Alternative | Why not |
|---|---|
| Repair the OkHttp authenticator | The connection id would have to travel through Ktor in a header, `runBlocking` stays, and cancelling does not work |
| One HTTP client per Pi-hole | More connections and memory, and a life cycle to manage |
| A lock per connection | Works, but needs its own clean-up, and waiting requests must compare sessions anyway |
| Ktor's bearer plugin | Holds one token per client, not per connection |

This is the smallest design in which a wrong target cannot be expressed: no networking code can ask what is selected.

## Tests

| | Before | Now |
|---|---|---|
| Unit tests | 545 | **585: 585 pass, 0 fail, 0 skipped** |
| Instrumented tests | 4 of 4 | 4 of 4, Android 15 |

69 added, 29 removed. Why each was removed:

| Removed | Reason |
|---|---|
| `SessionIdAuthenticatorTest` (5) | Expected renewal on the selected Pi-hole, which is the defect. Replaced by `SessionRenewalTest` |
| Use cases for enabling and disabling (13) | The classes are gone. Success, failure, target and duration are checked in `ChangeBlockingUseCaseTest` |
| `FetchShouldChange…Test` (2) | Class gone. Covered by `FetchBlockingTargetsUseCaseTest` |
| Session validation (4) | Tested code that nothing used |
| `AppViewModelTest` (4) | Checked that a mock was called. `BlockingChangeTest` and `DisableBlockingTest` run the real use cases |
| `DisableBlockingTest`, "read again after success and not after failure" (1) | Replaced by "after both": a failed answer does not prove that nothing changed |

Every commit was built and tested on its own.

### Coverage

| Layer | Batch A, line / branch | Now | Minimum now |
|---|---|---|---|
| Overall | 59.7 / 50.8 | **61.4 / 54.5** | 61.2 / 54.2 |
| Domain | 82.8 / 68.9 | 87.3 / 78.4 | 87.1 / 78.2 |
| ViewModels | 69.4 / 57.1 | 69.6 / 57.1 | 69.4 / 56.9 |
| Networking | 80.3 / 78.8 | 87.4 / 82.9 | 87.2 / 82.4 |
| Data | 75.2 / 65.1 | 78.0 / 70.7 | 77.8 / 70.5 |
| Everything else | 33.7 / 20.5 | 34.4 / 22.5 | 34.2 / 22.3 |

No exclusion was added and no minimum lowered. The rule for new session code is 90% of lines:

| Class | Lines | Class | Lines |
|---|---|---|---|
| `ConnectionSessions` | 57 of 58 | `ConnectionRepositoryImpl` | 59 of 59 |
| `PiHoleRequestExecutor` | 30 of 30 | `AuthRepositoryImpl` | 8 of 8 |
| `RequestSafetyInterceptor` | 10 of 10 | `AuthApiServiceImpl` | 11 of 11 |
| `HttpClientExt` | 25 of 27 | `ChangeBlockingUseCase` | 28 of 28 |
| `ConnectionDao` | 59 of 61 | `PeriodicRefreshUseCase` | 53 of 57 |

`NetworkModule` is at 29 of 48: the parts for trust-all certificates have no test. `PiHoleControlApp` has none (PHC-042).

### Commands

| Command | Result |
|---|---|
| `./gradlew --continue coverageVerification coverageReport spotlessCheck detekt` | Pass |
| `./gradlew lintDebug` | 0 errors, 93 warnings, as before |
| `./gradlew assembleRelease assembleDebug assembleDebugAndroidTest` | Pass |
| `am instrument`, debug APK | 4 of 4 |
| Twelve journeys, release APK, **one uninterrupted run** | All as expected |

Release APK 16,710,585 bytes (Batch A: 16,686,833), signed with a throwaway key.

**Flaky test (PHC-060).** The `LogsViewModelTest` class ran ten times in a row without a failure. The value it waits for is set before the test starts to listen, so only a stalled machine can make it time out. It is a test limit, not a fault in the app. It stays open because its time limit has not changed.

**Script faults during the work, not app faults.** The test proxy kept dropping connections after it was told to stop, which spoiled some runs. The emulator once ran out of memory. A script typed the proxy login into the wrong fields. All affected runs were repeated, and none of them is used as evidence. The figures for the audited app are joined from three runs.

**A defect the journeys found in this batch.** The dashboard showed the class name of the new exceptions in front of their text. Unit tests had not noticed. It is fixed, with a test that failed first.

## Security and reliability

### Log inspection

Release APK, all twelve journeys: success, expiry, shared renewal, wrong password, several Pi-holes, outage, lost answers, malformed answers, Basic Auth, duplicate records.

| | Lines from the app | Lines with a marker |
|---|---|---|
| Audited app, journeys A and C | 34,162 | 27 and 65 with the two passwords, 1,979 with session headers |
| Now | 1,929 | **0** |

Markers were both Pi-hole passwords, the replacement password, the proxy login, session fields, names, addresses, domains and response text. The crash buffer was empty. Older logs are not removed by an update.

### Cost

| | Before | Now |
|---|---|---|
| 20 requests at once with one expired session (JVM) | 14 sign-ins, 6 requests fail | 1 sign-in, all succeed |
| App opened with an expired session, sign-in takes 1.5 s | 1 sign-in, data after 1.8 s | 1 sign-in, data after 1.7 s |
| HTTP clients | 4 | 2, sharing connections |
| Extra work per request | – | One database read by key |

## Audit status

| Severity | Findings | Verified or implemented | Partially resolved | Open |
|---|---|---|---|---|
| P0 | 3 | 3 | 0 | 0 |
| P1 | 15 | 5 | 1 | 9 |
| P2 | 31 | 2 | 4 | 25 |
| P3 | 7 | 0 | 0 | 7 |
| **All** | **56** | **10** | **5** | **41** |

"Verified" here means seen working. No finding is "Accepted" until the owner says so.

**New findings:** PHC-061 to PHC-068. Fixed: 061 (duplicate record crash), 065 (coverage could lose classes), 067 (changes sent up to three times), 068 (redirects received the session). Open, all P3: 062, 063, 064 (bulk deletion and its messages), 066 (coverage exclusions).

## Provisional scorecard

Not a new audit. Only categories with new evidence change.

| Category | Weight | Audit | Batch A | Now | Why |
|---|---|---|---|---|---|
| SOLID | 2 | 5.5 | 5.5 | 6 | The part that chose the wrong Pi-hole is gone; each class has one job. |
| KISS | 2 | 5.5 | 5.5 | 6 | No authenticator, no blocking wait, half the HTTP clients. |
| State management | 9 | 3.5 | 3.5 | 4 | Requests, sessions and offline data have an owner. Polling and unknown states do not. |
| Networking and API integration | 8 | 4 | 4 | 5.5 | Renewal, repeats and redirects are right. Encoding and closed lists are not. |
| Security | 10 | 3 | 4 | 4.5 | Sessions stay with their Pi-hole. Clear-text storage and trust-all TLS remain. |
| Reliability | 9 | 3.5 | 4 | 4.5 | Works with several Pi-holes. No recovery after an outage. |
| UI/UX | 7 | 5 | 5.5 | 5.75 | Results of changes are shown. |
| Unit testing | 5 | 6 | 6.5 | 7 | Concurrency, cancellation and ownership are tested. |
| Integration testing | 3 | 1.5 | 2 | 3 | Two servers, production clients, real database. None against a real Pi-hole in CI. |
| **Weighted total, all 22** | 100 | **4.3** | **4.7** | **5.0** | |

## Next batch

**Proposal, not started:** PHC-004 first and alone, then 007 with 008, then 014, 013, 006 and 010.

| Order | Finding | Size | Depends on | Reason |
|---|---|---|---|---|
| 1 | PHC-004 rules with `+` | S | – | The app says a rule was disabled or deleted when it was not, and can create a wrong one. Two files. Local DNS records and group names need the same encoding |
| 2 | PHC-007 polling stops | M | 002, done | Safe now: a wrong password no longer costs a sign-in per poll. Needs a loop with growing pauses |
| 3 | PHC-008 wrong shield | S | 007 | Until 007 is done the unknown state would never clear |
| 4 | PHC-014 rule without group | S | 030, done | The most common way into it, an expired session, is closed. Saving without a group is still possible |
| 5 | PHC-013 connection form | S | – | Crash on an empty port, valid hosts refused. Take the rest of PHC-023 along: test an edit before saving |
| 6 | PHC-006 unusual queries | M | – | Four lists of known values, each kept twice |
| 7 | PHC-010 chart times | S | – | Milliseconds read as seconds |

**Severity of PHC-004: keep P1.** It damages data quietly, but only for rules that contain `+`, on the user's own Pi-hole, and it can be repaired in the web interface. It should go first because it is small and independent, not because it became worse. It can start right after this gate.

**Shared causes.** 007 and 008: "no answer" has no state of its own. 006 and 010: server values are converted without a type that says what they are. 013 and 014: Save is allowed while the form is invalid. 004 and the open part of 030: paths are put together in each service.

## Limitations

- **Not resolved:** polling still stops after one failure (PHC-007), and an unknown state is still shown as disabled (PHC-008). After an outage the user must press Retry; journey G shows it.
- Adding a rule still goes to the selected Pi-hole (PHC-029).
- After switching, some screens keep the old data until the first answer (PHC-015).
- Offline without cached data, the message contains the host name of the connection (PHC-022).
- Sessions are not closed when a connection is edited or removed (PHC-040).
- A refused password is remembered until the app is restarted. After that the app tries once more.
- Two-factor sign-in is recognised, not supported. The recognition uses the text "2FA" in Pi-hole's message.
- Not checked: HTTPS and trust-all connections, physical phones, other Android versions, TalkBack, upgrades of an installed version, other Pi-hole versions, the hosted workflow.
