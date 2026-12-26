# Batch B: independent acceptance review

A reviewer with no part in the work examined `c7f319b..1b1e6cd` and tried to break it, with probe tests against the app's
own HTTP client. The result was checked and corrected before Batch C.

| Finding | Reviewer | After the corrections |
|---|---|---|
| PHC-002, sessions of several Pi-holes | Accepted with documented limitations | **Accepted with documented limitations** |
| PHC-009, changing blocking on several Pi-holes | **Reopened**: an unconfirmed change was made again without looking | **Accepted with documented limitations**, once the owner agrees with the correction |
| PHC-003, passwords in the log | No regression | Unchanged |
| Coverage gate | No exclusion added, no minimum lowered | Unchanged, minimums raised again |

PHC-023 and PHC-030 stay partially resolved.

## Defects found

Every one was reproduced with a failing test before it was corrected.

| ID | Severity | Defect | Correction | Commit |
|---|---|---|---|---|
| PHC-069 | P2 | **A regression of Batch B.** OkHttp no longer repeats changes, so a change on a connection the server had closed while it was idle failed as "may have been made", although it never arrived | A change always gets a new connection | `cab8683` |
| PHC-070 | P2 | Retry after an unconfirmed or cancelled change sent it again. A running timer started again, and blocking that someone had turned back on went off again | Retry reads the state first, with the time left, and sends only if the change is not in effect. If the state cannot be read it stays unconfirmed and nothing is sent | `b1520d4` |
| PHC-071 | P3 | After a refused password, Retry on Local DNS and Diagnosis never signed in again | They do, once for each time the user asks | `cab8683` |
| PHC-072 | P3 | OkHttp repeated a change when a proxy answered 503 with `Retry-After: 0` | It cannot any more | `cab8683` |
| PHC-073 | P3 | Adding a connection stored an answer without a usable session. Older than Batch B | The check for renewals now applies to every sign-in | `cab8683` |
| PHC-074 | P3 | A refusal that arrived after its connection was removed stayed in memory, with the password, until the app ended | It is not kept | `cab8683` |

PHC-069 is an everyday case, not a rare one: Pi-hole closes an idle connection after five seconds
([measured](evidence/batch-c-pihole-semantics.txt)), and disabling a rule failed because of it on the Batch B release APK
([journeys](evidence/batch-c-journeys.txt)). PHC-070 was also seen corrected in the app: the timer went on during Retry.

One more belongs to PHC-015 and stays open there: after editing a host while offline, the data of the old server is
still shown, because it is matched by connection and not by address.

## PHC-002: what held

Each point was attacked by reading the code, by an existing test whose assertions were read, or by a probe.

- Requests, renewals and retries stay with their Pi-hole while another one is selected, and with several at once.
- Changing the password, host, port, proxy login or certificate setting during a renewal, or removing the connection:
  nothing goes to the new address and the late session is not stored.
- 401 after a renewal: two requests, one sign-in, then an error. Twenty requests with one expired session: one sign-in.
- Refused, malformed, incomplete and missing answers, 429, time-outs, redirects to another server: no loop, no session or
  password for another server.
- Cancelling one or all callers: the others still get the session.
- A dead first address of a host name: sign-in and change still work.

**Repeating a request** after 401 is safe: FTL 6.9 refuses the session before it does anything, and the app
repeats only on FTL's own error key, once, on the same connection. After a time-out or a lost connection nothing is
repeated by itself.

**Simplicity:** one executor and one session class with two small maps. The memory of refused passwords is the only part
beyond the minimum, and it is what stops polling from sending a wrong password for ever.

## Limitations that remain

- The behaviour of 401 was measured on FTL 6.9 only.
- A sign-in has no overall time limit, only one for each read.
- An unconfirmed change that is in effect counts as made, also if someone else made the same one.
- If all Pi-holes should change but the list cannot be read, only the selected one does. The dialog names it before the
  user confirms. **This was reversed in Batch B and not reported**: before, nothing was sent (tests 8 and 12 below).

## The 29 removed tests

29 is right: 545 before, 69 added, 585 after. No behaviour that is still required lost its only protection. The three gaps
marked with * were closed in this batch.

Short names: SRT `SessionRenewalTest`, CBU `ChangeBlockingUseCaseTest`, BCT `BlockingChangeTest`, DBT
`DisableBlockingTest`, FBT `FetchBlockingTargetsUseCaseTest`.

| # | Removed test | Behaviour | Why removed | Still required | Protected by | Compared |
|---|---|---|---|---|---|---|
| | **SessionIdAuthenticatorTest** | | The class was the defect | | | |
| 1 | authenticate should return null when no active connection due to failure | No sign-in without a connection | | Yes, for the connection of the request | SRT `a connection removed during a renewal is not signed in and does not come back`, *`nothing is sent for a connection that was removed before the request` | Stronger |
| 2 | authenticate should return request with new session id when successful | New session is used and stored | | Yes | SRT `an expired session is renewed on the Pi-hole of the request, not on the selected one` | Stronger |
| 3 | authenticate should return null when token refresh fails | Failed sign-in stores nothing | | Yes | SRT `a wrong password is sent once, however often the app polls`, `a sign-in that fails for another reason is tried again by the next request` | Stronger |
| 4 | authenticate should return null when fetchActive fails | As 1 | | As 1 | As 1 | As 1 |
| 5 | authenticate should retry when token refresh is in progress and return result after waiting | Two calls after each other, two sign-ins | | Only that they share one | SRT `twenty requests with one expired session sign in once` | Stronger |
| | **DisableAdBlockingConditionalUseCaseTest** | | Replaced by `ChangeBlockingUseCase` | | | |
| 6 | disables ad blocking for all connections when changeForAll is true | All are disabled | | Yes | DBT `every Pi-hole is changed when the setting asks for it` | Stronger |
| 7 | disables ad blocking on the given connection when changeForAll is false | Only that one | | Yes | DBT `every preset is applied exactly` and `the Pi-hole shown when the dialog opened is changed after another one becomes active` | Stronger |
| 8 | returns failure when fetching all connections fails | Nothing is sent | | Owner's choice | FBT `the selected Pi-hole when the others cannot be read` | **Reversed**, see above |
| 9 | returns failure when the connection cannot be read | Nothing is sent | | Yes | CBU `every kind of failure is reported as what it is`, *SRT as 1 | Equivalent |
| | **EnableAdBlockingConditionalUseCaseTest** | | As above | | | |
| 10 | enables ad blocking for active connection when changeForAll is false | Only that one | | Yes | FBT `only the selected Pi-hole by default`, CBU `all are changed and reported as applied` | Equivalent, in two tests |
| 11 | enables ad blocking for all connections when changeForAll is true | All are enabled | | Yes | BCT `success everywhere closes the dialog and is said once, with the names` | Stronger |
| 12 | returns failure when fetching all connections fails | As 8 | | As 8 | As 8 | **Reversed** |
| 13 | returns failure when fetching active connection fails | Nothing is sent | | No, the target comes from the screen | – | Not needed |
| | **DisableAdBlockingUseCaseTest** | | As above | | | |
| 14 | disables ad blocking and returns success | Connection and time are passed on | | Yes | DBT `every preset is applied exactly` | Stronger |
| 15 | returns failure when repository fails to disable ad blocking | Failure is passed on | | Yes | CBU `an answer that shows another state is not success`, `every kind of failure is reported as what it is` | Stronger |
| 16 | refuses durations the Pi-hole would read as endless | No zero or negative time | | Yes | CBU `durations the Pi-hole would read as endless cannot be asked for` | Equivalent |
| | **EnableAdBlockingUseCaseTest** | | As above | | | |
| 17 | enables ad blocking and returns success | The request is made | | Yes | CBU `all are changed and reported as applied` | Stronger |
| 18 | returns failure when repository fails to enable ad blocking | Failure is passed on | | Yes | CBU `one failure, wherever it is, does not stop or hide the others` | Stronger |
| | **FetchShouldChange…OnAllConnectionsUseCaseTest** | | One-line class removed | | | |
| 19 | returns true when settingsRepository returns true | The setting is read | | Yes | FBT `all Pi-holes when the setting asks for it, except those being deleted` | Stronger |
| 20 | returns false when settingsRepository returns false | The setting is read | | Yes | FBT `only the selected Pi-hole by default` | Stronger |
| | **ValidateSessionIdUseCaseTest**, **AuthApiServiceImplTest** | | Nothing used the code | | | |
| 21 | invoke should return repository validation result | Passes a value on | | No | – | Not needed |
| 22 | invoke should return false when validation fails | Passes a value on | | No | – | Not needed |
| 23 | validateSessionId - returns success | The normal client is used | | Only that | `generateSessionId - returns success` | Equivalent |
| 24 | validateSessionId - returns failure | Errors and the other client | | Only that | `generateSessionId - returns failure` | Equivalent |
| | **AppViewModelTest** | | The use cases are gone | | | |
| 25 | WHEN SetDisabledStatus event is received THEN disableAdBlockingConditionalUseCase should be called | Tap leads to a request | | Yes | DBT `every preset is applied exactly` | Stronger |
| 26 | WHEN SetEnabledStatus event is received THEN enableAdBlockingConditionalUseCase should be called | The same, then a refresh | | Yes | BCT as 11, *`the status is read again after enabling` | Stronger |
| 27 | GIVEN usecase returns failure WHEN SetDisabledStatus … THEN error should be logged | Only that a mock was called | | That failures are shown | BCT `each Pi-hole is listed with its own result` | Stronger |
| 28 | GIVEN usecase returns failure WHEN SetEnabledStatus … THEN error should be logged | As 27 | | As 27 | As 27 | Stronger |
| | **DisableBlockingTest** | | The rule changed | | | |
| 29 | the status is read again after success and not after failure | Refresh after success only | | Refresh after both | DBT `the status is read again after success and after failure, because either may be wrong by then` | Reversed on purpose |
