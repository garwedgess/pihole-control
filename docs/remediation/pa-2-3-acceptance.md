# PA-2/3 final acceptance

26 December 2026. The owner accepted PA-2/3 provisionally, on condition that the corrections made after the
independent review were reviewed too. **Release verdict: HOLD.**

## Independent review of the corrections

A reviewer who wrote none of the code, reading only.

| Round | Range | Found | Now |
|---|---|---|---|
| 1 | `a3163fe..a44dad8` | No P0 to P2. Six P3, one of them a fault of the corrections: a rule called `auth` was taken for a sign-in | All corrected. Tests failed first, except two that guard behaviour which was already right |
| 2 | those corrections, the stronger journey tests, the watchdog change | No P0 to P2. P3: one test could pass on the wrong outcome, and two gaps in what counts as disposable | Corrected. Not reviewed again |

Left as they are: an unexpected 202 to a change still reads as a failure, and the messages for an unknown outcome
still begin "Failed to". Two parallel registrations on one watchdog lease can lose one, which leaves that container
watched as a service.

## Journey tests

They now check the effect, not the message: what changed on the fake Pi-hole and nothing else, the second Pi-hole
untouched, the body sent to pause blocking, the saved row after Undo and after a final deletion, and that the stored
password is not readable.

## Verification

Clean verification of `ee274e7`: Spotless, detekt, lint; **1,137 tests**, none failed or skipped; **92.3%** line and
**85.0%** branch coverage; screen files 81.9%; debug and release builds, the latter signed with a throwaway key.
Later commits change tests and scripts; the journeys and the script tests were run again on them. The emulator
journeys of [the report](pa-2-3-report.md) were run on `a44dad8` and not repeated after the six corrections.

## Watchdog stops of this phase

| Stop | Acknowledged | Watched work in between |
|---|---|---|
| 25 December 18:16 | 21:24 | None. One start was tried 10 seconds after the stop, and the launcher refused it |
| 26 December 02:50 | 07:37 | None |
| 26 December 08:22 | 08:30 | None |
| 26 December 11:31 | 11:45 | None |

Each record matches its acknowledgement, and the watchdog's log holds no reading between stop and acknowledgement. The
agent never ran the acknowledge command. A record shows the account, which the agent shares, so that it was the owner
rests on the owner's own messages. The outage seen at the fourth stop was over before the next work started.

## Watchdog change

[Disposable containers](../development/resource-limits.md#disposable-containers): only a registered, labelled
container that is not built to stay may disappear without stopping work. No limit and no other check changed. No other
project takes leases yet, so their temporary containers still stop work as before.
