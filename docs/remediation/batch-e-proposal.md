# Proposal for PA-1 Batch E: polling that recovers and a truthful blocking state

**Status: proposal. Nothing here is implemented.** Covers PHC-007 and PHC-008 (both P1), and what is left of PHC-015.
Read from the code of `bf904e5` unless a source is given.

## What is wrong now

| Fact | Consequence |
|---|---|
| After one failed poll `PeriodicRefreshUseCase` sets its mode to `Manual`, which schedules nothing. A later success sets it back to `Automatic`, but does not schedule either | Refreshing stops for good, and one manual refresh does not bring it back (PHC-007) |
| Going back to `Automatic()` forgets the interval a screen had asked for (60 s for rules, 1 s for live logs) | The wrong pace after an outage |
| `AppViewModel` reduces the status to `status == ENABLED` | Loading, unknown, failed and unreachable all look like "blocking is off", and a tap offers to enable it (PHC-008) |
| `StateFlow` keeps its last value while nobody collects it | Back from the background, an old state looks current until the first answer |
| The time left of a temporary pause is received and dropped | No countdown |
| Data shown offline has no age | The rest of PHC-015 |
| Each round starts everything again, including the registration for network changes and reading the list of connections | Unnecessary work every few seconds, and the reason why a mode variable has to survive between rounds |

## One loop per screen?

**Yes, keep it.** At any time at most two things are polled: the status in the app bar and the data of the visible screen. No two
visible screens ask for the same data, and Statistics loads only the tab that is shown. A loop already stops five seconds after its screen is gone. A
shared cache or a global polling manager would solve a problem the app does not have.

Two exceptions to check while implementing: Allow and Deny list are both alive for a moment during a swipe, and the status is read again right after a change of blocking.

## The loop

`PeriodicRefreshUseCase` loses its mode variable and becomes: *read, show, wait, again*.

| Subject | Rule |
|---|---|
| Lifecycle | Runs while the screen is collected and stops 5 s later, as today. Starts with a read |
| Parameters | The interval is an argument (`60 s`, `1 s`, or the setting), not a state. `null` means: once, for a paused live log |
| Overlap | Impossible: one coroutine reads and waits. A manual refresh ends the wait. During a read it is remembered once and does not start a second one |
| Another Pi-hole, another address, another interval | The loop is cancelled with its request and starts again. The first two show Loading, as since Batch D |
| Cancellation | Leaving cancels reads. Changes are not part of the loop and are not cancelled by it |

### After a failure

| Subject | Rule |
|---|---|
| Wait | interval, ×2 for each failure in a row, at most 60 s, ± 20 % at random. Never shorter than the interval |
| Success | Back to the interval at once |
| Which failures | No connection, time-out, 5xx, unreadable answer, "too many sessions" |
| Password refused | The loop waits, without a time limit, for the user: Retry, pull to refresh, or an edited connection. `ConnectionSessions` already refuses to send the same password again and stays the only place that knows |
| Session ended | Renewed once inside the request, as today. Not a failure |

With an interval of 5 s, a screen reads after about 5, 10, 20, 40 and then every 60 s. An outage of any length ends within 60 s plus one time-out (10 s), usually sooner because of the next rule.

### When the network returns

- "Available" ends the wait **once** and resets the back-off. Signals within one second count as one, so a phone that hops between networks causes one read per loop.
- "Unavailable" is a hint, not a fact: a Wi-Fi without internet and a VPN are both reported wrongly in some cases (PHC-049, not verified). The loop goes on at the 60 s pace instead of stopping.
  The banner stays.
- At most two loops run, so the return of the network causes at most two reads plus one sign-in per Pi-hole.

## The state of blocking

Two facts are kept, and everything on screen is derived from them:

```kotlin
sealed interface Blocking { data object On; data class Off(val endsAt: Mark?); data object Undetermined }   // what the Pi-hole said
data class Observed<T>(val value: T, val at: Mark, val connectionId: UUID)                                   // and when
```

plus the outcome of the last attempt: none yet, running, succeeded, failed, sign-in needed. `Mark` is the monotonic clock,
so a changed system time cannot make old data look fresh. A pure function in the domain layer turns this and "now" into one of eight states:

| State | When | Shield | Tap |
|---|---|---|---|
| Loading | No answer yet for this Pi-hole | Neutral, moving | Nothing |
| Enabled | Confirmed on, fresh | Green | Disable |
| Disabled | Confirmed off, fresh | **Red**, with the time left | Enable |
| Refreshing | A read is running and the last one is fresh | As before, no flicker | As before |
| Temporarily unavailable | Last attempt failed, last answer still fresh | Neutral outline, "Not reachable. On 12 s ago" | Try again, or choose |
| Stale | Last answer older than the limit | Neutral, "Last seen on at 21:04" | Try again, or choose |
| Unknown | The Pi-hole itself says "failed" or "unknown" | Neutral, "The Pi-hole does not know" | Try again, or choose |
| Sign-in needed | The password was refused | Neutral with a key | Edit the connection |

**Red has one condition:** the last successful answer said "off", the last attempt did not fail, and the answer is fresh.
"Choose" means a dialog with Enable and Disable, because a toggle needs a known state.
States are also given in words, for colour-blind users and TalkBack (part of PHC-032).

**Freshness limit:** three intervals, but at least 30 s. One lost answer changes nothing, two or three do. A single clock tick per second runs only while a
countdown or an age is visible.

**Back from the background:** the age is computed when it is shown, so a kept value from ten minutes ago appears as Stale from its first frame.

**Countdown:** `endsAt` is the moment of the answer plus the time left. While fresh it is shown as "Off, 4:35 left". At zero the app does **not** claim that
blocking is on: it reads at once and shows Refreshing. If the Pi-hole cannot be reached, the text is "Off, should be on again since 21:05", on a neutral shield.

**Switching:** `connectionId` is part of the value. A state of another Pi-hole is Loading, never its colour or its age.

## Data on other screens

After a failed refresh the data stays, with one line above it: "Not up to date. Last updated 21:04." and Retry. Only a screen
that never had data shows the full error. The same line covers saved data shown offline, which closes PHC-015. Making messages
better in general is PHC-022 and not part of this.

## Who owns what

| | |
|---|---|
| The loop | `PeriodicRefreshUseCase`, one per use case, as now |
| Last answer and its time | The flow of that loop. `Observed` is not stored elsewhere |
| Blocking state | `AppViewModel`, derived by the pure function |
| Refused passwords | `ConnectionSessions`, unchanged |
| Network signal | `NetworkConnectivityObserver`, collected once per loop instead of once per round |

No new module, no manager, no new dependency.

## Steps

| | Step | Size | Depends on |
|---|---|---|---|
| 1 | Failing tests for the loop with virtual time, and for red on an unknown state | S | – |
| 2 | The loop: interval as an argument, back-off, wake-up, no mode variable. Removes `RefreshMode` | M | 1 |
| 3 | Network return and suspended sign-in | S | 2 |
| 4 | `Observed`, the state function, the shield with words, the dialog for an unknown state | M | 2 |
| 5 | Countdown | S | 4 |
| 6 | "Not up to date" on the data screens | S–M | 2 |
| 7 | Two-Pi-hole journeys, coverage, report | M | all |

Steps 2–3 (PHC-007) and 4–5 (PHC-008) are separate commits. If the batch has to be cut, step 6 goes first.

## Tests

With virtual time and a fake clock, no real waiting:

- one failure, then recovery without the user; an hour of failures, then recovery within one wait;
- the waits of ten failures in a row, their limit, and the reset after a success; the randomness comes from an injected source;
- the interval of each screen survives an outage; changing the setting takes effect at once;
- refresh during a read: two reads in total and never two at a time; refresh during the wait: one read, and the interval starts again;
- the network goes and returns five times within a second: one read;
- a refused password: no further request in an hour; one after Retry; again one after an edit;
- leaving the screen: no request later than 5 s after it; coming back: one read, and an old value is Stale at once;
- switching during a read, during a wait and during a failure: nothing of the old Pi-hole, not even its age;
- the state function as a table: every combination, and as a rule of its own that red never appears without a fresh "off";
- countdown: accurate over a minute, at zero no claim, unreachable at zero;
- each state in Compose: icon, words, content description, and what a tap does.

Two existing tests expect today's behaviour and change with it ("transitions to automatic mode" in `PeriodicRefreshUseCaseTest`, and the shield tests).

**Journeys on two real Pi-holes:**

| | Journey | Expected |
|---|---|---|
| 1 | A stops for 20 s on each main screen | Neutral, then green, without a tap |
| 2 | A stops for 10 minutes | At most about 13 reads per loop, counted at the proxy. Recovery within 70 s |
| 3 | A is off with a timer and becomes unreachable, then the timer runs out | Red, neutral, never red while unreachable, then green |
| 4 | A is unreachable, switch to B and back | B green at once; A Loading, then unreachable. No age of the other |
| 5 | The password of A is changed on the server | One refused sign-in, then silence. An edit brings it back |
| 6 | Flight mode off and on, ten times | One read per loop each time |
| 7 | Ten minutes in the background, blocking turned off on the server | Stale, then red |
| 8 | B hangs without answering | No second request before the first ends |

## Risks

| Risk | Answer |
|---|---|
| Every screen uses the loop | The Batch D tests for switching stay as they are and must pass unchanged |
| More requests than now, because the app stops after a failure today | The 60 s limit and the counts in journeys 2 and 6 |
| Android delivers network signals differently per version | The loop recovers without them; they only make it faster |

## Decisions for the owner

1. After how long is an answer no longer current? Proposed: three intervals, at least 30 seconds.
2. May the user change blocking while its state is unknown? Proposed: yes, through a dialog with both choices.
3. Is the "Not up to date" line on the data screens part of E? Proposed: yes, it closes PHC-015.

## After Batch E

| Batch | Content | Note |
|---|---|---|
| F1 | PHC-013 with PHC-023, PHC-021 | One form. A crash at first use, so first. PHC-021 (the realm field edits the username) is in the same form |
| F2 | PHC-006, PHC-010 | Independent of each other and of the rest |
| F3 | PHC-016, PHC-017 | **016** is passwords, proxy passwords and session ids stored in clear text: encryption with a key in the Android Keystore, and a migration that must not lose connections. **017** is "trust all certificates": approve one certificate and pin it. Both need a decision on their design first |
| Small | PHC-030: remove the unused group code. PHC-079, 083 stay as limitations | |
| Then | PA-2 to PA-8 as planned | |
