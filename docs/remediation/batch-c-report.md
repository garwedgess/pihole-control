# PA-1 Batch C report

> Reviewed on 23 December 2026: [acceptance review](batch-c-acceptance.md). Statements that turned out wrong are marked in place.

**Verdict: HOLD.** Rules with special characters are now changed and deleted exactly, and the defects the independent
review found in Batch B are corrected. Eight P1 findings are open and one is partly resolved.

Code state: `57d420e` on `feature/audit-remediation`, on top of `1b1e6cd`, where Batch B ended. Not pushed. Findings one by
one: [status.md](status.md), for tools [register.json](register.json).

**Decisions for the owner**

1. Accept PHC-002 and PHC-009, with the corrections made here.
2. Accept PHC-004 and keep it at P1 ([why](#severity)).
3. If the list of Pi-holes cannot be read, "all connections" changes only the selected one. Keep that, or send nothing?
   Batch B reversed it without saying so.
4. The order of the next batches: this report recommends E before D ([why](#next-batches)).

## Infrastructure safety

The [incident report](infrastructure-incident.md) separates what is known from what is likely. Three things said with
Batch B were wrong or missing:

- There was a **second wave of restarts** (19 containers, 13:29 to 13:40). It was not reported. At least 25 containers of
  other services restarted in total.
- "The builds used up the memory" was not supported. What was measured is a load of 354.
- "Later load did not come from these builds" had no basis.

**Now:** every build, emulator and test Pi-hole runs through `scripts/limited.py`: one at a time, on four of twenty
threads, 6 GiB for Gradle and 5 GiB for the emulator, no swap, watched every five seconds. See
[resource limits](../development/resource-limits.md); the rules are permanent in [AGENTS.md](../../AGENTS.md).

| Check | Result |
|---|---|
| Limits in the running container | 6 GiB, swap 0, 4 threads of time, threads 16–19, 3000 processes |
| Watchdog drill with an artificial threshold | Own container stopped, reason written, next start refused, other containers unchanged |
| Tests of its decisions | 11 of 11 |
| Lowest available memory during this batch | 9.3 GiB. Work stops below 5 |
| Highest load | 17, while other projects were working too. Before that at most 10.2 |
| Stops during real work | None |

**Further disruption: none seen.** No container of another service restarted or became unhealthy while this work ran.
At 18:22 containers of another project were created again, together with a migration job, which looks like a deployment. That is an inference.
There is no evidence that it is related. They were not touched.

## Batch B acceptance

A reviewer with no part in the work tried to break it. All details and the 29 removed tests one by one:
[batch-b-acceptance.md](batch-b-acceptance.md).

| Finding | Result |
|---|---|
| PHC-002 | **Accepted with documented limitations** |
| PHC-009 | **Reopened** by the reviewer, corrected, now **accepted with documented limitations** |
| PHC-023, PHC-030 | Still partially resolved |
| 29 removed tests | No behaviour that is still required lost its only protection. Three gaps closed. Two tests had protected a rule that Batch B reversed (decision 3) |

Six defects were found and corrected before PHC-004:

- **PHC-069 (P2) was caused by Batch B.** Pi-hole closes an idle connection after five seconds. The next change was then
  sent into a closed connection and failed. On the Batch B release APK, disabling a rule failed this way.
- **PHC-070 (P2):** Retry after an unconfirmed change repeated it and restarted the timer.
- PHC-071 to 074 (P3): sign-in after a refusal, a repeat asked for by a proxy, unusable sessions, a leftover password.

## PHC-004

### Root cause

The app wrote a rule into the request path with an encoding meant for whole paths, which keeps `+` and `/`. Pi-hole
decodes `+` in a path as a space. So a request about `^ad[0-9]+\.x$` was about `^ad[0-9] \.x$`.
Pi-hole then did what was asked: PUT creates a rule that does not exist, and DELETE removes one that does. The app took
any success as its own.

The rule was right everywhere before that point: list, details, edit form, confirmation and use case. Only the request
was wrong. Reading, adding and the body of a change were never affected.

### Before and after, on a real Pi-hole

Both Pi-holes hold `^ad[0-9]+\.x$` and the similar `^ad[0-9] \.x$` ([full output](evidence/batch-c-journeys.txt)).

| Step on A | Before | Now |
|---|---|---|
| Delete `^ad[0-9]+\.x$` | **The similar rule is deleted**, "Filter rule removed" | The chosen rule is deleted |
| Disable, enable, comment | Disabling failed (PHC-069). Without that, the similar rule changes or a new one appears | The chosen rule changes |
| Change the text | "Filter rule updated", nothing changes (PHC-075) | The rule is replaced |
| Change it to an invalid regex | – | "Regex validation failed: Missing ']'", both rules unchanged |
| Delete a rule that is already gone | – | "The Pi-hole does not have this item any more." |
| `^(ads?\|t+)[0-9]{1,3}/a?b#x&y=z%2B .*$`: disable, delete | – | Only that rule |
| Create `^new+(a\|b)?%2B$` in the form | – | Stored exactly |
| Delete on B after its session ended | – | Refused once, one sign-in, one deletion on B |

The other Pi-hole was unchanged after every step. "–" means not tried on the old version.

| Before: `+` was chosen | After: `+` was chosen | A refusal says why |
|---|---|---|
| ![The similar rule was deleted](evidence/rule-plus-before.png) | ![The chosen rule was deleted](evidence/rule-plus-after.png) | ![Reason](evidence/rule-refused-reason.png) |

### What Pi-hole does

Measured on FTL 6.9 without the app ([full output](evidence/batch-c-pihole-semantics.txt)):

| Request | Answer | Used in the app |
|---|---|---|
| Any character as `%XX` | Read back exactly, also `/`, `%2B` as text, `..` inside a rule and Unicode | One encoding for all |
| PUT for a missing rule | 200, creates it | A limitation, see below |
| PUT with another text or type in the body | 200, ignored | Replace the rule instead |
| DELETE | 204; 404 if there is none | Only 204 is success |
| POST, already present or invalid | 400 with a hint | The hint is shown |
| POST or PUT with an unknown group | 400, **but the rule is saved without groups** | Recorded for PHC-014 and PHC-029 |
| DELETE without a rule in the path | 404, nothing is deleted | The app never sends it |

### Correction

- **Encoding:** one function, `toPathSegment()`, for filter rules and Local DNS records. Everything outside letters,
  digits and `-._~` is encoded, so nothing depends on what a server does with a special character.
- **Identity:** a rule is its connection, type and exact text, from the list to the request. Nothing is trimmed, decoded
  or looked up again.
- **Results:** a change counts only when the Pi-hole confirms it. Refusals inside a successful answer (PHC-076), a rule
  that is gone and a web page from something in between are failures with a reason (PHC-064).
- **New text or type:** add the new rule, then delete the original. If adding fails, the original stays. If deleting fails, the message
  says that both exist. *(Too strong when the deletion has no confirmation; corrected in Batch D.)*
- **Double tap:** the dialog closes first, so one change is sent.
- `.` and `..` as a whole rule are refused before sending, because the HTTP library drops such segments.
  *(Not true for replacing one until Batch D.)*

| Alternative | Why not |
|---|---|
| Replace only `+` | `/` and others would still depend on the server |
| `POST /domains:batchDelete`, which has the rule in the body | Deletes only; changes still need the path |
| Address rules by number | Pi-hole has no such request |
| Read the rule before each change | Another request, and someone can still change it in between |

### Tests

| Test | Checks |
|---|---|
| `FilterRuleIdentityTest` (20 rules, 3 tests each) | The request, what the server makes of it, and that no other rule changes |
| `FilterRuleOutcomeTest` (13) | Refusals, missing rules, replacing, renewal, lost answers |
| `FilterRuleManagementTest` (15) | Dialogs, ViewModel and HTTP (not the list, and not the edit form) with two Pi-holes holding the same rules |

**Without the correction 37 fail** ([output](evidence/batch-c-failing-before-the-fix.txt), of an earlier version of the tests with 88 cases; about 28 of them show the defect). In that run some screen
tests failed because of the test itself, and the file says which lines prove the defect. The edit form never settles in the test
environment, so those tests send its events directly. The form itself was used in the emulator, where it does not redraw all the time.

Commits: `8e76a07` (correction), `57d420e` (tests). Two tests of a removed mapper were deleted; `FilterRuleOutcomeTest`
covers what it did.

### Severity

**P1 is right.** An existing rule nobody chose could be deleted, and that was reproduced. But it has to contain a space
exactly where the chosen rule has `+`. ~~Domain names contain no spaces, so such a rule blocks nothing.~~ *(Wrong: `^(ads?|track )` contains one and blocks `ads`.)* In practice only this
defect creates one. The usual harm is a change that seems to work and does not.

### What remains

- A rule deleted elsewhere in the meantime comes back when it is edited, because PUT creates it.
- Deleting several rules still says only that some failed (PHC-062, PHC-063).
- Group names are still not encoded, in code that nothing uses (PHC-030).
- Measured on FTL 6.9 only.

**Status: Verified.** Awaiting the owner.

## Test results

Everything ran one after the other through `scripts/limited.py`, on the code of `57d420e`. JDK 21, Gradle 9.4.1, Android 15 (API 35)
emulator, Pi-hole Core 6.6, Web 6.6.1, FTL 6.9.

| Check | Command | Result |
|---|---|---|
| Unit, Compose and networking tests | `testDebugUnitTest` | **684: 684 pass, 0 fail, 0 skipped** (585 before) |
| Coverage | `rawCoverageReport coverageVerification` | Pass |
| Formatting, static analysis, lint | `spotlessCheck detekt lintDebug` | Pass |
| Debug, test and release builds | `assembleDebug assembleDebugAndroidTest assembleRelease` | Pass |
| Instrumented tests | `am instrument` on the emulator | 4 of 4 |
| Journeys on Pi-hole | Release APK, throwaway key | Pass |
| Log privacy | 20,576 lines after the second journey | No password, address, rule or connection name. No crash |
| Hosted CI | – | **Not run**, nothing was pushed |

The last run on the committed code passed too. Gradle did not repeat the unit tests in it, because nothing they depend on had
changed since the full run.

### Coverage

| Layer | Batch B, line / branch | Now | Minimum |
|---|---|---|---|
| **Overall** | 61.4 / 54.5 | **63.7 / 58.3** | 63.5 / 58.1 |
| Domain | 87.3 / 78.4 | 89.3 / 80.8 | 89.1 / 80.6 |
| ViewModels | 69.6 / 57.1 | 72.0 / 60.2 | 71.8 / 60.0 |
| Networking and sessions | 87.4 / 82.9 | 90.0 / 88.3 | 89.6 / 88.1 |
| Repositories and data | 78.0 / 70.7 | 82.0 / 75.8 | 81.8 / 75.6 |
| Everything else | 34.4 / 22.5 | 35.7 / 23.5 | 35.5 / 23.3 |

No exclusion was added and every minimum was raised.

| Changed class | Lines | Branches |
|---|---|---|
| `FilterRulesApiServiceImpl`, `PathSegment` | 24 of 24 | 10 of 10 |
| `FilterRulesRepositoryImpl` | 66 of 66 | 22 of 24 |
| `LocalDnsApiServiceImpl` | **5 of 9** | – |
| `HttpClientExt` | 36 of 38 | 24 of 24 |
| `FiltersViewModel` | 211 of 229 | 114 of 134 |
| `ChangeBlockingUseCase` | 40 of 40 | 26 of 26 |
| `StatusRepositoryImpl` | 26 of 26 | 21 of 22 |
| `ConnectionSessions` | 54 of 55 | 35 of 40 |
| `RequestSafetyInterceptor` | 12 of 12 | 19 of 24 |
| `AppViewModel` | 114 of 114 | 49 of 58 |

The Local DNS requests were checked against the real server in the same encoding, not from the app (PHC-041).

## Audit progress

| 56 audit findings | Accepted | Verified, awaiting the owner | Partially resolved | Open |
|---|---|---|---|---|
| P0 (3) | 2 | 1 (002) | – | – |
| P1 (15) | 4 | 2 (004, 009) | 1 (015) | 8 (006, 007, 008, 010, 013, 014, 016, 017) |
| P2 (31) | 2 | – | 4 (022, 023, 029, 030) | 25 |
| P3 (7) | – | – | – | 7 |

The owner accepted PHC-001, 003, 005, 011, 012, 018, 038 and 045 with this batch. 045 is **not verified on hosted CI**.
Of the 20 findings added during remediation, 13 are corrected and 7 (all P3) are open.

## Updated scorecard

Not a new audit. Only categories with new evidence change.

| Category | Weight | Audit | Batch A | Batch B | Now | Why |
|---|---|---|---|---|---|---|
| Networking and API integration | 8 | 4 | 4 | 5.5 | 6 | Every rule reaches the server exactly, and results are read. Closed lists of values are not solved |
| Integration testing | 3 | 1.5 | 2 | 3 | 3.5 | Tests follow what was measured on a real Pi-hole. None runs against one in CI |
| UI testing | 2 | 1 | 3 | 3 | 3.5 | Rule management from the dialogs to the request |
| **Weighted total, all 22** | 100 | **4.3** | **4.7** | **5.0** | **5.1** | |

Reliability stays at 4.5. The score of Batch B was a little too kind: it did not know about PHC-069.

## Next batches

Proposals only. Nothing below was started.

**Recommended order: E, D, F.** Polling that stops after a short Wi-Fi drop affects everyone who uses the app, and the wrong shield follows
from it. ~~No ordinary way to change the wrong Pi-hole is known (batch D).~~ *(Wrong, see [Batch D](batch-d-report.md#phc-029).)* E also shortens the time in which
old data of another Pi-hole stays on the screen, which is the one path in D that looks reachable.

### Batch D: changes belong to one Pi-hole (PHC-029)

**Root cause:** use cases ask which Pi-hole is selected *when they run*, not which one the screen showed.

| Workflow | Weak | What could go wrong |
|---|---|---|
| Add a rule | Yes | The groups are loaded and the rule is added in two separate look-ups |
| Edit a rule | Partly | The change goes to the right Pi-hole, but the groups offered are those of the selected one. Group numbers mean something else there, and an unknown one leaves the rule without groups |
| Local DNS: add, edit, delete | Yes | Identical records are common, so a mistake would go unnoticed |
| Diagnosis: dismiss messages | Yes | Messages are numbered from 1 on each Pi-hole, so another message would go |
| Delete a rule, change blocking | No | They carry their connection |

**Severity:** keep P2 for now. The switcher is hidden on Local DNS and Diagnosis and behind dialogs. The path to test
first: switch while the new Pi-hole is slow, tap a rule of the old one that is still shown, edit it and choose another group. This was
read from the code and not tried. If it works, PHC-029 is P1.

**Correction:** the list result carries its connection id, and every change takes it. No new layer. Size M. Include the rest of PHC-015 that
causes it: clear the old list when another Pi-hole is selected.

### Batch E: recover by itself and never guess the state (PHC-007, PHC-008)

**Root cause:** after one failure polling switches to a manual mode and schedules nothing. The app bar turns
five possible states into yes or no.

| State | Shield | Changes to |
|---|---|---|
| Loading, nothing known yet | Neutral | Any answer |
| Enabled | Green | Refreshing at the next poll |
| Disabled, with the time left | Red | The same |
| Refreshing | Last known look, no flicker | Known, or unavailable |
| Temporarily unavailable | Last known look, greyed, "not reachable" | Known at the first success |
| Stale, no answer for several intervals | Neutral, with the time of the last answer | Known at the first success |
| Unknown: an answer without a clear state | Neutral | Known |
| Sign-in needed | Neutral with a key | Known after an edit or Retry |

One sealed type for the known value and one for freshness are enough. Red appears only when the Pi-hole said "disabled".

**Recovery without storms:** one loop per screen: read, show, wait. After failures wait longer, from the chosen interval up
to 60 seconds, with some randomness; back to the interval at the first success. Read at once when the network returns or the user
pulls. A refused password stops the loop until the user acts, which already exists. Size M. The tests use virtual time.

### Batch F: PHC-014, 013, 006, 010

| Order | Finding | Size | Reason |
|---|---|---|---|
| 1 | PHC-014 rule without a group | S | A rule that looks active and applies to nobody. Also handle Pi-hole's partial save with an unknown group, measured here |
| 2 | PHC-013 connection form | S | A crash at first use. Take the open part of PHC-023 along: test an edit before saving |
| 3 | PHC-006 unusual queries | M | Four lists of known values, each kept twice |
| 4 | PHC-010 chart times | S | Independent. Could go first if a small batch is wanted |

PHC-014 fits into batch D as well, because both change how groups are loaded.

**PHC-023** needs the test before saving. **PHC-030: remove** the unused code for changing and deleting groups. It has the wrong
method and no encoding, nothing calls it, and only its own tests keep it alive. Write it again when a screen needs it.

## Limitations

- See [what remains](#what-remains) for PHC-004 and the [limitations of Batch B](batch-b-acceptance.md#limitations-that-remain).
- PHC-070, 069, 075 and 004 were seen in the running app. PHC-064, 071 to 074 and 076 are proved by tests only.
- The log check covers the last start of the app in full and earlier ones as far as Android had kept them.
- Not checked: HTTPS, physical phones, other Android and Pi-hole versions, TalkBack, upgrades of an installed app, hosted CI.
- The limits apply to work started through the script. The lab is watched only while a test runs, and disk speed is not limited.
- **More than PHC-004 was changed:** the six defects of Batch B, and PHC-064, 075 and 076, which are the "accurate results"
  part of the same requests. The Local DNS requests got the same encoding, because the audit lists them under PHC-004.

## State of the repository

Branch `feature/audit-remediation`, last code commit `57d420e`, followed only by documentation. The audit is unchanged since `e042473`.
Nothing was pushed, merged, published or released. The release verdict stays **HOLD** until the owner decides.
