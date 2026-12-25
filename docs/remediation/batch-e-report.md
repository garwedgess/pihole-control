# PA-1 Batch E report

**Verdict: HOLD.** The app now recovers by itself from every outage that was tried, and it says blocking is on or off only when the Pi-hole confirmed that recently.
Data that could not be read again stays on the screen and says how old it is. Five P1 findings remain open: PHC-006, 010, 013, 016 and 017.
All [acceptance criteria](#acceptance-criteria) of the batch are met, within the [limits](#limitations) listed.

Code state: `4a3648d` on `feature/audit-remediation`. Batch D ended at `9e0354d`. Not pushed.
Findings one by one: [status.md](status.md), for tools [register.json](register.json).

**Decisions for the owner**

1. Accept PHC-007, 008 and 015, and the findings of Batch D after its [review](batch-d-acceptance.md).
2. Batch F: [four questions](batch-f-proposal.md#decisions-for-the-owner). The most important: PHC-016 and 017 as a batch of their own.
3. Shared development lock: [three questions](../development/shared-lock-adoption-plan.md#decisions-for-the-owner).

## Batch D acceptance

Full text: [batch-d-acceptance.md](batch-d-acceptance.md).

| | |
|---|---|
| Accepted | PHC-029, 077, 080, 082, and the part of PHC-015 about other Pi-holes |
| Accepted with documented limitations | PHC-014, 078, 079 (partly resolved), 081, and "all connections" (PHC-009) |
| Reopened, blocked | None |
| Defects found | Four. Corrected: a rule whose groups were deleted meanwhile lost its group unnoticed (PHC-085, P2), a partly saved rule was called refused (PHC-086), the selection survived renaming a connection (PHC-087). Open: PHC-088 |
| Evidence that they were defects | Six tests that fail on the old code ([output](evidence/batch-d-acceptance-failing-before.txt)) |
| Severity of PHC-029 | P1 confirmed |
| Coverage figures of Batch D | Recounted from the raw data, correct. No class is missing from the denominator |
| Tests of Batch D | Most act through the real app code against test servers. Weaknesses are listed in the review |

## Polling

The inventory of everything that refreshes, before and now: [polling-inventory.md](polling-inventory.md).

**Before:** a variable said whether to refresh automatically. One failure set it to "manual", and nothing ever scheduled a refresh again.

**Now:** one loop per kind of data: *read, tell, wait*. Everything else only ends the wait early.

| Subject | Rule |
|---|---|
| Owner | One `PeriodicRefreshUseCase` per kind of data, owned by the ViewModel of its screen. Nothing global |
| Lifecycle | Runs while the screen is visible, ends 5 s later. A screen that returns reads at once and shows what it had with its real age |
| Cancelling | Leaving, switching and another interval cancel the loop with its request. That is not a failure and is not shown |
| Never twice | One coroutine reads and waits, so two reads of one kind cannot overlap |
| After a failure | The interval, then twice as long each time, up to 60 s. Shortened by up to 20 % at random, never below the interval |
| After a success | The normal interval again |
| Things that do not pass by themselves (certificate, wrong path, unreadable answer) | Every 60 s |
| "Too many requests" | As long as the server asks, up to 10 minutes. Only the user can ask earlier |
| Password refused | No request until the user taps Retry or edits the connection. The network has no say in it |
| Network returns | One read for each loop, after a second of quiet. Losing the network changes nothing, because Android is sometimes wrong about a home network |
| Retry | Ends the wait of everything that failed, on this screen and in the app bar. What is read normally is not asked again. During a read it is remembered once |
| A change was made | Reads the status or the list once |

| Alternative | Why not |
|---|---|
| A polling manager or a cache for the whole app | At any time the status and one screen are read, and no two ask for the same data |
| Restarting the old modes after a delay | Keeps the variable that caused the defect |
| WorkManager | For work in the background. There is none |
| A retry plug-in of the HTTP library | Does not know screens, connections or refused passwords, and would also repeat changes |

## PHC-007

| | |
|---|---|
| Root cause | A failure changed the *mode*, and only the automatic mode had a schedule. The mode belonged to the screen, so the failure of one Pi-hole also ended the refreshing of the next one |
| Tests that fail on the old code | Four of the six in [batch-e-failing-before.txt](evidence/batch-e-failing-before.txt) |
| Tests now | `PeriodicRefreshUseCaseTest` (35), `RefreshTimingTest` (8), `RefreshFailureTest` (3) with virtual time; `StatusPollingTest` (8) with real HTTP and sessions |

### The same outage, old and new app

Release builds, two real Pi-holes, a proxy that counts every request ([old](evidence/batch-e-journeys-before.txt), [new](evidence/batch-e-journeys.txt)).

| | Old | New |
|---|---|---|
| Living-room is away for 25 s and returns | **No request in 90 s.** The error stays | First request after 10 s, everything current, nobody touched the phone |
| Retry afterwards | One read of the dashboard, then silence again. The shield stays wrong until the app is restarted | Not needed |
| Living-room is down, the user selects Office | **Office is not refreshed either** | Office: normal pace. Nothing is sent to Living-room |
| Away for 4 minutes | – | Attempts after 5, 14, 34, 67, 122, 172 and 220 s. Read again 26 s after the return |
| Wrong password | One sign-in, then silence, for every Pi-hole | One sign-in, then silence for this one. Also after the network went and came back |

### Requests

| | Old | New |
|---|---|---|
| Home, healthy, 60 s | 48 (4 kinds, each 12 times) | 48, the same |
| Outage | 1 attempt per kind, then none | 8 to 10 attempts per kind in 4 minutes |
| Return | 0 | 1 per kind, then the normal pace |
| "Retry" tapped 12 times in 2 s | 36 | 4 (one per kind, now with the status) |
| Sign-ins after the password changed | 1 | 1, and 1 for each Retry |

**Found by the journeys and corrected in this batch:** the first version of Retry refreshed only its own screen. After a long outage the dashboard was
current while the shield still said "unavailable" for up to a minute. `df5d49b` corrects it. The same step was run on both builds: before, three
requests and a grey shield; now, four requests and a green one within 3 s.

**Limitation:** if the Wi-Fi at home returns while mobile data was available all the time, Android reports no return of the network. The app then notices with the next attempt, at most 60 s later.

## PHC-008

| | Before | Now |
|---|---|---|
| Model | A Boolean: `status == ENABLED` | The last answer with its age and timer, and the last failure. One pure function makes the state from them |
| Pi-hole not reachable | **Red**, "blocking is off" | Grey, "Pi-hole unavailable · was on" |
| No network, after a while | Green, whatever happened since | Grey, with the reason |
| Tap | Offers "enable", although it was on | Names both changes |

### States

| State | When | Shield | Words | Tap |
|---|---|---|---|---|
| On | Confirmed, recent | Green, tick | Address of the Pi-hole | Disable |
| Off | Confirmed, recent | Red, cross | "Blocking disabled", with the time left | Enable |
| Checking | No answer yet | Outline, turning | "Checking status…" | Both changes by name |
| Unavailable | The last attempt failed | Grey, exclamation mark | "Pi-hole unavailable · was on" | Both changes by name |
| Unreadable | An answer, but not one of a Pi-hole | same | "Status could not be read" | Both changes by name |
| Sign-in needed | The password was refused | Grey, person | "Sign-in needed" | Edit connection, Retry |
| Out of date | No failure, but the answer is older than the limit | Grey, exclamation mark | "Status not up to date · was off" | Both changes by name |
| Timer ended | The time is over, not confirmed yet | same | "Timer ended, checking…" | Both changes by name |
| Not reported | The Pi-hole says it does not know | same | "Status unknown" | Both changes by name |

### Transitions

| From | Event | To |
|---|---|---|
| Any | Another Pi-hole is selected, or its address changes | Checking |
| Any | Answer "on" or "off" | On or Off |
| Any | Answer "unknown" or "failed" | Not reported |
| Any | No connection, time-out, server error | Unavailable. What was known is kept as "was on" or "was off" |
| Any | Unreadable answer, certificate problem, wrong path | Unreadable |
| Any | Password refused | Sign-in needed |
| On, Off | The limit passes without an answer | Out of date |
| On, Off with a timer | The time is over | Timer ended, and the Pi-hole is asked one second later |
| On, Off | A new read is running | Stays, without a flicker |
| On, Off | The app changed blocking | Stays until the Pi-hole is read again, 0.3 s later. A confirmed change is not taken for a status |
| Unavailable | A new attempt is running | Stays |

**Limit:** `max(30 s, 3 × interval)`, as decided. The age comes from a clock that nobody can set and that runs while the phone sleeps.

**Countdown.** It starts from the time the Pi-hole reported and is read again with every answer. At zero the app claims nothing. In journey G the
timer ended during an outage: the shield went grey, the text said "blocking disabled, until a time that has passed", and 22 s after the return the Pi-hole was read and it was green.

**Changing blocking without a known state.** The dialog says that the state could not be confirmed, and offers "Enable blocking" and "Disable blocking".
Each leads to the usual confirmation, with the target by name and the choice of time. Nothing is sent before that, and nothing is sent twice. In journey F: the status answered 503 and changes worked. Opening the dialog sent nothing, "Disable" for 5 minutes sent exactly one request to Living-room, and Office stayed on. When the answer to a change was lost, the app said "Change not confirmed" and did not send it again.

**For screen readers** the shield has a full sentence, such as "Pi-hole unavailable. Last known status: blocking enabled." A timer is read as a time of day, because a countdown would never be right.
Every state has its own words, and no state differs by colour alone. (Part of PHC-032.)

**Tests:** `BlockingIndicatorTest` (9, among them every combination of failure and last answer), `BlockingShieldTest` (10, drawn), `UnconfirmedBlockingTest` (12), `StatusPollingTest`. Two of the probes fail on the old code.

| Before | Now | Choosing |
|---|---|---|
| ![Red although blocking is on](evidence/shield-unreachable-before.png) | ![Unavailable](evidence/shield-unreachable-after.png) | ![Both changes by name](evidence/blocking-unconfirmed.png) |

## PHC-015

| Screen | Age shown | After a failure | Shown after switching | Refreshes itself |
|---|---|---|---|---|
| Home | Of its oldest part | Parts that were read stay, missing ones are named | Loading | Yes |
| Statistics, four tabs | Yes | Stays, with the note | Loading | Yes |
| Query log | Yes | same | Loading | Yes |
| Allow and Deny list | Yes | same | Loading | Every 60 s |
| Local DNS, Diagnosis | "Last updated …" after 30 s, not a warning | same, as a warning | Loading | No. "Refresh" on the note |
| Shield | In its words | "was on" or "was off" | Checking | Yes |
| Groups in the rule form | No. Read each time the form opens | Retry in the form | The form keeps its Pi-hole | No |
| Server information | There is no such screen | | | |

- The note: "**Not up to date** · Last updated 3 minutes ago (12:54 AM)" with Retry. A healthy screen shows nothing.
- It appears when the data gets too old, also without a failed request, and counts on by itself.
- An empty list and "could not be loaded" are different texts. Missing numbers are not shown as 0.
- Nothing is saved on the phone. After the app was closed by Android or the user it starts with Loading, so there are no old times to misread, no wrong clock and nothing to migrate. While the app lives, going back to another Pi-hole also starts with Loading.

**Is the finding resolved?** Yes, as written: *"cached data is keyed by connection and marked stale"*, and *"no emission ever pairs one connection with another's data"*. The first part is new, the second was done in Batch D and is still tested.

## Tests and coverage

Everything ran one after the other through `scripts/limited.py`: JDK 21, Gradle 9.4.1, Android 15 (API 35) emulator, two Pi-holes from the image
`mpgirro/docker-pihole-unbound:2026.11.0` (Core 6.6, Web 6.6.1, FTL 6.9).

| Check | Command | Result |
|---|---|---|
| Unit, Compose and networking tests | `:app:testDebugUnitTest` | **872: 872 pass, 0 fail, 0 skipped** |
| Coverage | `rawCoverageReport coverageVerification` | Pass, with the raised minimums |
| Formatting, static analysis, lint | `spotlessCheck detekt lintDebug` | Pass |
| Builds | `assembleDebug assembleDebugAndroidTest assembleRelease` | Pass |
| Instrumented tests | `am instrument` on the emulator, debug build | 4 of 4 |
| Journeys A to I on two real Pi-holes | Release build, throwaway key | All as expected ([old](evidence/batch-e-journeys-before.txt), [new](evidence/batch-e-journeys.txt)) |
| Journey J: the fifteen of Batch D again | same | All as before, in the same file. First run by mistake on the build before `df5d49b`, then repeated on the final one, whose checksum was compared with the installed app |
| Release log | 109,739 lines of the whole system during outages, a changed password and the journeys of Batch D | No password, address, rule, record, group, connection name or session. No crash |
| Hosted CI | – | **Not run**, nothing was pushed |

**Really run, on `4a3648d`:** everything was compiled again (`compileDebugUnitTestSources`, `assembleDebug assembleDebugAndroidTest` and `assembleRelease`, each with `--rerun-tasks`:
all tasks executed), then the tests, detekt, the lint analysis, the formatting check for Kotlin and the coverage reports with `--rerun`. Gradle did not repeat the formatting check of
Gradle and XML files and the lint report, because their input had not changed. The first two attempts to do all of it in one build ended when Gradle reached the
6 GiB of its container. The limit was not raised; the work was split.

The larger commits were also tested one by one: `ce3d641` (its own tests), `5a1c40e` (824) and `e0b76f6` (865), all passing.

**On the way:** the first full run had 12 failures and the next one 4. All were mistakes in the new tests (start order of the test dispatchers, a mock, a password with a space).
Later the coverage check stopped the build because one networking branch too few was tested. The minimum was not lowered: four tests for redirects were added.
Detekt objected to a constructor with too many parameters, so time and chance became one class (`RefreshClock`).

### Tests

| | Test methods | Tests run |
|---|---|---|
| Batch D | 711 | 768 |
| After its review | 720 | 777 |
| **Now** | 815 | 872 |

| Class | Before → now | Why tests went |
|---|---|---|
| `PeriodicRefreshUseCaseTest` | 17 → 35 | 11 described the modes, which are gone. Two of them demanded the defect ("fetch failure transitions to manual mode"). The 6 about switching and refused passwords from Batches B and D are there again, in the new form |
| `FetchDashboardInfoUseCaseTest`, `DashboardViewModelTest` | 9 → 7 | The three parts load on their own now. The message for each failed part was replaced by the note |
| `FetchLogsUseCaseTest`, `LogsViewModelTest` | 40 → 42 | The live mode is an interval now |
| Four statistics use cases, rules, status, app info | 17 → 18 | Compared with a mock of the loop. They run the real loop now |
| New classes | 76 | Among them `RequestSafetyInterceptorTest` (4), for redirects |

No test was switched off, no assertion weakened, no retry added.

| Kind | Classes |
|---|---|
| Virtual time, real loop | `PeriodicRefreshUseCaseTest`, `RefreshTimingTest`, use case tests |
| Real HTTP, sessions and database, virtual waiting | `StatusPollingTest` |
| Drawn and tapped (Compose on Robolectric) | `BlockingShieldTest`, `DataFreshnessNoteTest`, dialogs in `UnconfirmedBlockingTest` |
| Events sent to a ViewModel, no drawing | Most of `UnconfirmedBlockingTest`, `RefreshOnRequestTest`, `DashboardViewModelTest`, `LogsViewModelTest` |

### Coverage

| Eligible code | Lines | Batch D | Branches | Batch D |
|---|---|---|---|---|
| **Overall** | **74.8%** (4,649 of 6,216) | 73.9% (4,502 of 6,096) | **73.7%** (1,551 of 2,104) | 70.7% (1,392 of 1,968) |
| Domain | 98.0% (737 of 752) | 96.9% | 86.7% (235 of 271) | 83.3% |
| ViewModels | 95.6% (1,408 of 1,473) | 95.2% | 82.6% (636 of 770) | 81.3% |
| Networking and sessions | 92.4% (404 of 437) | 92.3% | 91.1% (184 of 202) | 88.9% |
| Repositories and data | 87.5% (1,123 of 1,283) | 87.2% | 84.1% (297 of 353) | 82.1% |
| Everything else | 43.0% (977 of 2,271) | 42.1% | 39.2% (199 of 508) | 32.4% |
| Raw, with generated code | 52.2% (6,851 of 13,136) | 50.5% | 54.7% (2,024 of 3,703) | 50.3% |

No exclusion was added and every minimum was raised ([coverage.md](coverage.md)).

| New logic for refreshing, age and status | Lines | Branches |
|---|---|---|
| `PeriodicRefreshUseCase` | 88 of 88 | 57 of 60 |
| `RefreshTiming`, `RefreshClock`, `UserRetries` | 25 of 25 | 7 of 7 |
| `RefreshFailure` | 39 of 39 | 55 of 66 |
| `Refreshed`, `RefreshStatus` | 24 of 24 | 16 of 16 |
| `BlockingIndicator` | 33 of 33 | 37 of 37 |
| `DashboardInfoExt` | 22 of 23 | 19 of 22 |
| **Together** | **231 of 232 (99.6%)** | 191 of 208 (91.8%) |

**Gaps:** drawing code outside the shield, the note and the dialogs; the permission screen; the log filter sheet; nothing in CI runs against a real Pi-hole.

## Performance

Release builds, the same emulator and Pi-holes. "Old" is Batch D.

| | Old | New |
|---|---|---|
| Requests, Home for 60 s | 48 | 48 |
| Other screens, 20 s | Status 4; Statistics or log 4 | The same. Filters: only the status, rules once a minute |
| Two requests for the same data | None | None |
| Turned 6 times in 20 s | 4 of each kind | 4 of each kind. No extra loop |
| Switched 6 times | 43 to A, 27 to B, afterwards only the selected one | 40 and 24, afterwards only the selected one |
| In the background | Last request after 2.5 s | After 1.9 s, then none in 40 s |
| Brought back | Reads at once | Reads at once |
| Outage of 4 minutes | – | 35 attempts in total, for four kinds of data. At normal pace it would be 192 |
| Untouched recovery | Never | 10, 9 and 8 s after short outages, 26 s after 4 minutes. At most 60 s |
| Processor, Home for 60 s | 1.7 s | 2.0 s (2.3 s in an earlier run) |
| Frames drawn, Home for 60 s | 12 | 22 (24 in the earlier run) |
| Memory after 40 rounds of all screens and 20 switches | 73 → 100 MB | 69 → 90 MB. One activity left, normal pace afterwards |

- **A little more drawing.** The parts of Home now arrive one by one and each brings a new age, so the screen is drawn about twice per round instead of once. That is about one frame in three seconds. It was accepted for the independence of the parts.
- The note counts minutes with one timer, which only runs while the note is visible.
- At the start of an outage the HTTP library tries each connection it had kept open, so up to three attempts arrive at once. After that it is one per wait.
- **Limits of these figures:** single runs on an emulator. Processor, frames and memory show the order of size, not small differences. Battery was not measured.

## Infrastructure safety

Limits were not changed: 4 of 20 threads for everything together, 6 GiB for Gradle, 5 GiB for the emulator, no swap, one workload at a time. No agent ran beside a build.

| 23:28 to 03:55, 2,966 readings while work ran | |
|---|---|
| Lowest available memory | 10.7 GiB (work stops below 5) |
| Highest load | 26.3 at 03:31 (stops at 60), otherwise 16.6 at the start of a build |
| Highest memory of this work | 6.0 GiB, the limit of the Gradle container. Two builds ended there (see [Tests](#tests-and-coverage)); the machine was not affected |
| Swapping | At most 181 pages per second (stops at 2,000) |
| Free disk | At least 54 GiB |

**The watchdog stopped this work once**, at 00:15:03, because a container of another project had disappeared. No limit was near: 12.3 GiB were available and the load was 5.7.
A read-only look showed that several containers of that project were newly created between 00:15:00 and 00:15:08, one after the other, while its database went on running. That looks
like a new start by its owner, not like a crash. Who did it is not known. The run was repeated after that and passed.

**The high load at 03:28 to 03:31:** the other processors were 90 % idle, 12.7 GiB of memory were free and nothing was swapped, so programs were waiting, for a disk or the network, and not computing.
Only the emulator and two test Pi-holes of this work were running. Whether they or something else caused it is not known. It went away by itself while they kept running.

**Disruption caused by this work:** no sign of any. It stopped, restarted or changed no container of another project, and read no logs or data of them.

**Shared lock:** [plan](../development/shared-lock-adoption-plan.md), project by project. Nothing was installed and no other repository was changed.

**Still not limited:** disk speed, work that is started without the script, and other projects.

## New findings

| ID | Severity | Finding | Status |
|---|---|---|---|
| PHC-085 | P2 | A rule whose groups were deleted meanwhile was saved without any | Corrected (`53e5486`), from the review of Batch D |
| PHC-086 | P3 | A partly saved rule was called refused | Corrected (`53e5486`), same |
| PHC-087 | P3 | Renaming a connection left the selection behind | Corrected (`53e5486`), same |
| PHC-088 | P3 | The result of a change is lost when the user opens another tab first | Open, same |
| PHC-089 | P3 | A message that was swiped away hides every later one | Corrected (`5a1c40e`), in the code that was changed anyway |

All five are older than Batch E. The one mistake of Batch E itself that the journeys found, Retry without the shield, never left this batch and has no number.

## Audit progress

| 56 findings of the audit | Accepted | Verified, awaiting the owner | Partially resolved | Open |
|---|---|---|---|---|
| P0 (3) | 3 | – | – | – |
| P1 (15) | 6 | 4 (007, 008, 014, 015) | – | 5 (006, 010, 013, 016, 017) |
| P2 (31) | 2 | 1 (029, P1 by decision of the owner) | 8 (022, 023, 024, 028, 030, 032, 041, 049) | 20 |
| P3 (7) | – | – | – | 7 |

| 33 found during remediation | Accepted | Corrected, awaiting the owner | Partially resolved | Open |
|---|---|---|---|---|
| P2 (10) | 4 (069, 070, 075, 076) | 6 (061, 067, 068, 077, 078, 085) | – | – |
| P3 (23) | 5 (064, 071, 072, 073, 074) | 9 (062, 063, 065, 080, 081, 082, 086, 087, 089) | 1 (079) | 8 (057, 058, 059, 060, 066, 083, 084, 088) |

**The total rose from 84 to 89.** Three more findings of the audit moved to "partially resolved" as a side effect: PHC-024 (log), PHC-032 (shield), PHC-049 (home network without internet).
No regression from an earlier batch was found by the repeated journeys. PHC-085 to 087 are gaps that the review found in Batch D.

## Scorecard

Not a new audit. Only categories with new evidence change.

| Category | Weight | Audit | A | B | C | D | Now | Why |
|---|---|---|---|---|---|---|---|---|
| State management | 9 | 3.5 | 3.5 | 4 | 4 | 4.5 | 5.5 | Unknown is a state of its own, and old data has an age. State is still lost on rotation (PHC-020) |
| Reliability | 9 | 3.5 | 4 | 4.5 | 4.5 | 4.5 | 6 | Recovers from every outage tried. An unusual query still breaks the log, an empty port still crashes |
| Networking and API integration | 8 | 4 | 4 | 5.5 | 6 | 6.5 | 7 | Reasons, waiting times and server requests are respected |
| UI/UX | 7 | 5 | 5.5 | 5.75 | 5.75 | 6 | 6.5 | The app says what it knows and since when |
| Accessibility | 5 | 3 | 3 | 3 | 3 | 3 | 3.5 | The shield has words. Nothing else changed |
| Unit testing | 5 | 6 | 6.5 | 7 | 7 | 7.5 | 8 | 99.6 % of the new logic, by behaviour in virtual time |
| Integration testing | 3 | 1.5 | 2 | 3 | 3.5 | 4 | 4.5 | Outages over real HTTP. No real Pi-hole in CI |
| UI testing | 2 | 1 | 3 | 3 | 3.5 | 3.5 | 4 | Shield, note and dialogs are drawn and tapped |
| DRY | 2 | 5 | 5 | 5 | 5 | 5 | 5.5 | One loop and one way to show age for all screens |
| **Weighted total, all 22** | 100 | **4.3** | **4.7** | **5.0** | **5.1** | **5.3** | **5.6** (provisional) | |

Security (4.5) and performance (6) do not change.

## Batch F

[batch-f-proposal.md](batch-f-proposal.md): first the connection form (PHC-013, 023, 021), the query log (006), the chart (010) and the unused group code (030), then passwords (016) and certificates (017) as a review of their own.

## Limitations

**Implemented and verified:** PHC-007, 008 and 015, by tests and on two real Pi-holes with the release build, old and new app compared.

**Not verified:** hosted CI, HTTPS, physical phones, other versions of Android and Pi-hole, TalkBack (its texts are tested), updating an installed app, battery use.

**Could not be verified here**

- A real Wi-Fi without internet. The emulator's network was marked by Android as "not validated", which is the case that matters for the app, and the Pi-hole behind it worked.
- The emulator does not rejoin its Wi-Fi after airplane mode. The script reconnects it, so the first seconds after "network back" say little about a phone.
- The timing of doze and of manufacturers that stop apps early.

**Known limits**

- Nothing is saved on the phone. After a restart without the Pi-hole there is nothing to show, and going back to another Pi-hole starts with Loading.
- Wi-Fi that returns while mobile data was there all the time is noticed with the next attempt, at most 60 s later.
- Local DNS and Diagnosis do not refresh themselves. They say how old they are.
- The note about old data scrolls away with the dashboard. The app bar keeps saying it.
- A 401 or 403 from a proxy counts as a refused sign-in. "Retry-After" with a date instead of seconds is ignored.

**Assumptions:** one minute between attempts is quick enough for people and slow enough for a Pi-hole. A screen that is current needs no time on it.

**More than was asked for:** opening the log's filter sheet no longer asks the Pi-hole, the leftover listener of Logs is gone, the message box shows later messages again (PHC-089), and
redirects have tests. The first three are in code that this batch had to change.

**Commits:** polling and age are one commit (`5a1c40e`), because the loop and what it reports are one type. The status of blocking is separate.

**Risks until the next batch:** an unusual query makes the log unusable (006), an empty port crashes the form (013), passwords are stored in clear text (016), and "trust all certificates" protects nothing (017).

## Acceptance criteria

| Criterion | Met | By |
|---|---|---|
| Independent review of Batch D | Yes | [Review](batch-d-acceptance.md) |
| Reopened issues corrected | Yes | None reopened; PHC-085 to 087 corrected in `53e5486` |
| Temporary failures recover on their own | Yes | Journeys A to D, G, H |
| Retry is not needed for ordinary outages | Yes | Same journeys, phone untouched |
| Backoff bounded and tested | Yes | `RefreshTimingTest`, `PeriodicRefreshUseCaseTest`; journey C |
| Loops cannot multiply | Yes | Journey I (rotation, switching, 12 taps); at most one read at a time is tested |
| Background activity controlled | Yes | Journey I: none after 1.9 s |
| No repeated sign-ins with a refused password | Yes | Journey E: 1; two virtual days in `StatusPollingTest`: 1 |
| Ownership correct, late answers cannot overwrite | Yes | Journeys D and S, `StatusPollingTest`, `ManagementOwnershipTest` |
| A failed request never means "disabled" | Yes | Every combination in `BlockingIndicatorTest`; journeys A, C, F |
| Unavailable and out of date are told apart | Yes | [States](#states). "Out of date" without a failure was seen in tests, not in a journey |
| Times of the last update are accurate | Yes | Journey C: the minutes match the outage |
| Age follows the approved limit | Yes | `RefreshTimingTest`, `DataFreshnessTest` |
| Old data is not presented as current | Yes | Journey C, [screenshot](evidence/shield-unreachable-after.png) |
| Changing an unknown state needs explicit actions | Yes | Journey F, `UnconfirmedBlockingTest` |
| The end of a countdown invents nothing | Yes | Journey G |
| Earlier guarantees intact | Yes | Fifteen journeys of Batch D repeated |
| Unit, Compose and integration tests pass | Yes | [Tests](#tests-and-coverage) |
| Mandatory journeys pass | Yes, with the [limits](#limitations) of the emulator for H | [Output](evidence/batch-e-journeys.txt) |
| Coverage check effective | Yes | It stopped a build of this batch |
| Mandatory available checks pass | Yes | Hosted CI is not available without a push |
| Limits enforced | Yes | [Infrastructure](#infrastructure-safety) |
| No further disruption caused | **No sign of any** | One recreation of another project's containers at 00:15, cause not known |
| Documentation complete | Yes | This report, status, register, inventory, coverage |

## State of the repository

Branch `feature/audit-remediation`. Last code commit `4a3648d`, followed only by documentation. The working tree is clean after that commit. The audit is unchanged since `e042473`.
Nothing was pushed, merged, published or released. The verdict stays **HOLD** until the owner decides.
