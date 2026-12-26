# PA-1 Batch D report

**Verdict: HOLD.** Every change now goes to the Pi-hole it was chosen on. A rule can no longer lose its groups unnoticed, and
"all connections" changes nothing when the app does not know which Pi-holes that means. Seven P1 findings are open and one is partly resolved.
All [acceptance criteria](#acceptance-criteria) of the batch are met, within the limits listed there.

Code state: `9e0354d` on `feature/audit-remediation`. Batch C ended at `a8e8381`. Not pushed.
Findings one by one: [status.md](status.md), for tools [register.json](register.json).

**Decisions for the owner**

1. PHC-029: raise its severity to **P1**? It was reproduced with ordinary taps ([why](#severity)).
2. Accept PHC-004 ([review](batch-c-acceptance.md)), PHC-014 and PHC-029.
3. Batch E: three questions at the end of its [proposal](batch-e-proposal.md#decisions-for-the-owner).
4. A development budget shared by all projects on the machine: [two questions](../development/shared-host-proposal.md#decision-needed).

## Owner decisions

Recorded in [owner-decisions.md](owner-decisions.md) before any code was changed.

| | |
|---|---|
| Accepted | PHC-001, 003, 005, 011, 012, 018, 038, 045 |
| Accepted with limitations | PHC-002, PHC-009 |
| Provisionally accepted | PHC-004, until this review |
| Awaiting review | Everything corrected in Batches C and D |
| Severity | PHC-004 stays P1. PHC-029 stays P2 in the audit; P1 is proposed |
| All connections | Must do nothing when the list cannot be read. Done |
| Order | D, E, F, then the later phases |

## Batch C acceptance

Full text: [batch-c-acceptance.md](batch-c-acceptance.md).

| | |
|---|---|
| Accepted | PHC-064, 069, 071, 072, 073, 074 |
| Accepted with documented limitations | PHC-004, 070, 075, 076, and again 002 and 009 |
| Reopened as a whole, blocked | None |
| Defects found | Eight (two P2, six P3). All corrected except what a path-changing proxy can do to a deletion (PHC-083) |
| Wrong claims in the Batch C report | Nine, corrected in place. The most important: a rule with a space **can** block domains, and there **was** an ordinary way to change the wrong Pi-hole |
| Fail-first evidence of Batch C | Weaker than reported: about 28 of 37 failures show the defect |

## PHC-029

### Root cause

Lists did not say which Pi-hole they came from. Each change asked which one was selected *at that moment*. Selecting another one
takes effect at once, but its data arrives later. Until then, up to about ten seconds with a server that does not
answer, the screen showed the old Pi-hole's data and every tap went to the new one.

### Reproduced on two real Pi-holes

"Living-room" and "Office", release APK of Batch C ([full output](evidence/batch-d-journeys.txt)):

| Journey | Before | Now |
|---|---|---|
| A. Select Office while it is slow, tap a rule of Living-room, choose a group | The form offered **Office's** groups. "Guests" was chosen, the rule got "**Kids**", and the app said "Filter rule updated" | The rules disappear at once. Nothing can be tapped, nothing is sent |
| A2. The same with a group number Living-room does not have | The rule **lost all its groups and stopped blocking**. The message was a database error | The same as A |
| L. The same in the query log, "Add to block list" | A rule for a domain Living-room had logged was created **on Office** | The same as A |
| G. "All connections", their list is damaged | Only Living-room was changed | Nothing is sent, and the user is asked |

| Before | Before | Now |
|---|---|---|
| ![Groups of the other Pi-hole](evidence/wrong-groups-before.png) | ![The rule lost its groups](evidence/rule-without-group-before.png) | ![Loading after the switch](evidence/switch-after.png) |

### Severity

The audit rated it P2, "potential risk", from reading the code. **P1 is proposed.** It needs no special set-up beyond two Pi-holes, one of them slow.
It silently changes or disables a rule on one Pi-hole or creates one on another, and one of the results was reported as a success.
The register keeps P2 and holds the proposal in a field of its own.

### All operations that change a Pi-hole

Every request that is not a GET was looked up in the code.

| Screen | Operation | Data comes from | Target before | Weakness | Target now | Tests | Seen on real Pi-holes |
|---|---|---|---|---|---|---|---|
| Filters | Add a rule | Form | Selected when confirmed | Groups and rule in two look-ups | Selected when the form **opened**, named in it | M, G | B |
| Filters | Edit, enable, disable | Rule list | Its own (Batch C) | Offered the groups of the selected one | The rule's own, for groups too | M, G, O | A, C, F |
| Filters | Replace (new text or type) | Rule list | Its own | As above | The rule's own, both requests | M, O | R |
| Filters | Assign groups | Group list | Selected when loaded | Numbers of another Pi-hole | The rule's or form's own | M, G | A, A2, C, F |
| Filters | Delete one | Rule list | Its own (Batch A) | None | The same | M, F1 | H1 |
| Filters | Delete several | Rule list | Its own | The selection survived a switch; could be started twice | The same; the selection ends with the switch and with the deletion | M | M |
| Logs | Add a rule from a query | Query log | Selected when tapped | Wrong Pi-hole | The Pi-hole that logged it | M, L1 | L |
| Local DNS | Add | Form | Selected when confirmed | Wrong Pi-hole possible | Selected when the form opened | M, F2 | D |
| Local DNS | Edit | Record list | Selected when confirmed | Same record on both, so a mistake would go unnoticed | The record's own, both requests | M, F2 | D |
| Local DNS | Delete one, several | Record list | Selected when confirmed | As above | The record's own | M, F2 | D, M |
| Local DNS | CNAME | – | Not implemented | – | – | – | – |
| Diagnosis | Dismiss one, several | Message list | Selected when confirmed | Numbers mean another message elsewhere | The message's own | M, F2 | E, E2, M |
| App bar | Enable, disable, timed, indefinite | Dialog | Fixed when it opened (Batch B) | None | The same | B1 | H2 |
| App bar | All connections | Connection list | Fell back to the selected one | Fewer Pi-holes than asked for | None, if the list cannot be read | B1, T | G, H2 |
| Connections | Sign in for a connection | The connection | Its own | None | The same | Batch B | H1 |
| – | Change or delete a group | – | – | Not reachable from any screen (PHC-030) | Unchanged | – | – |

M `ManagementOwnershipTest`, G `RuleGroupsTest`, O `FilterRuleOutcomeTest`, F1 `FilterRuleDeletionTest`, F2 `ManagementFailureTest`, L1 `LogsViewModelTest`, B1 `BlockingChangeTest`,
T `FetchBlockingTargetsUseCaseTest`. Letters in the last column are journeys on two real Pi-holes, all of them
repeated on the final code ([output](evidence/batch-d-journeys-final.txt)).

### Corrected contract

- Rules, records, messages and logged queries carry the **connection** they were read from.
- Use cases that change something **require** a connection. None of them looks up the selected one any more, so the compiler finds a caller that forgets it.
- A dialog keeps its connection from opening to the end, and names it: "On Living-room".
- The request itself goes through that connection's session, as since Batch B. If it was removed or now has another address, nothing is sent.
- As a second protection, old data leaves the screen on a switch ([PHC-015](#phc-015)). The ownership does not depend on it.

| Alternative | Why not |
|---|---|
| Only the connection's id in each item | The change would look it up again, and could find another address behind the same id |
| Block switching while a dialog is open | Protects one path. Selection can also change by removing or editing a connection |
| A "current session" object for the whole app | The same mistake in a new place |
| Only clear the old data | Correct today, and wrong again with the next screen that forgets it |

**What remains:** no known way to reach another Pi-hole. Pi-hole renumbers diagnosis messages, so an old list can name a wrong one *on the same* Pi-hole (PHC-084, open). Items keep the connection as it was when they were read, so after its address is edited, an open dialog
must be opened again. That is on purpose.

## PHC-015

| | |
|---|---|
| Before | Dashboard, statistics, rules and log kept the previous Pi-hole's data until the new one answered |
| Now | They show Loading in the same moment. The selection of rules, records and messages ends. The client filters of the log are reset |
| Same Pi-hole | A refresh keeps the data on the screen |
| Edited address | Counts as another Pi-hole, also offline |
| Late answers | The request of the old Pi-hole is cancelled. If its answer still comes, it is dropped |
| Evidence | `PeriodicRefreshUseCaseTest`, `ManagementOwnershipTest` (3), `LogsViewModelTest`, journeys A, A2 and L, and S: Home and all four Statistics tabs |
| **Remains** | Saved data that is shown offline does not say how old it is. In the [Batch E proposal](batch-e-proposal.md#data-on-other-screens). The finding stays *partially resolved* |

## PHC-014

### What Pi-hole does with groups

Measured on FTL 6.9 without the app ([output](evidence/batch-d-pihole-semantics.txt)):

| Request | Result |
|---|---|
| New rule without the `groups` field | Default group |
| Change without the `groups` field | The groups stay |
| `"groups": []` | Accepted. The rule applies to nobody |
| An unknown group | **400, and the rule is saved**, with the groups listed before the unknown one |
| Deleting a group | Removes it from all rules without a word. A rule can end up without any |
| The Default group | Cannot be deleted, but can be switched off |

So a rule and its groups are not saved in one step, and the app cannot change that.

### In the app now

| Situation | Behaviour |
|---|---|
| Groups are loading | The form says so and cannot be confirmed |
| Groups cannot be loaded, new rule | Not possible until Retry succeeds |
| Groups cannot be loaded, existing rule | Everything else can be changed. The request leaves groups out, so they stay |
| New rule | Default is chosen, visibly, unless it is switched off |
| No group chosen | Cannot be confirmed, with the reason |
| Rule that already has no group | Shown as "applies to no client" in list and details, and can be given one |
| Only the comment changes | Groups are left out of the request, so another person's change to them survives |
| A switched-off group | Marked, and can be chosen. If all chosen groups are off, the form says that the rule has no effect |
| A group was deleted in the meantime | "The rule was saved, but not with all chosen groups." The form reloads the groups and the rule and asks again |
| The same while replacing a rule | The original stays |
| The rule cannot be read afterwards | Reported as uncertain, not as success or refusal |
| From the query log | Default group. If it is off, nothing is added and the message says where to do it |

![After a group was removed](evidence/group-removed-after.png)

**Tests:** `RuleGroupsTest` (17), `FilterRuleFormDialogTest`, six cases in `FilterRuleOutcomeTest`. **Journeys:** B, C and F.

**Remains:** between the refusal and the user's new choice, the rule has no group on the Pi-hole. If the app is closed right then, it stays that
way, and the list shows it.

## All connections

| | |
|---|---|
| Before | If the list of Pi-holes could not be read, only the selected one was changed. Batch B had introduced that without saying so |
| Now | Nothing is sent. The dialog explains it and offers **Retry**, **Only Living-room** and **Cancel** |
| Only the selected one | Is a new choice with its own confirmation that names the target |
| Without any Pi-hole | Nothing can be confirmed |
| Restored guarantee | The test that Batch B had turned around demands an empty target list again. Eight more cases are in `BlockingChangeTest` |
| Evidence that nothing is sent | Journey G with a damaged entry in the app's database: no request at either Pi-hole after opening, after Retry and before the confirmation |

![Nothing was changed](evidence/all-connections-unavailable.png)

## Tests and coverage

Everything ran one after the other through `scripts/limited.py`, on `9e0354d`: JDK 21, Gradle 9.4.1, Android 15 (API 35)
emulator, two Pi-holes with Core 6.6, Web 6.6.1 and FTL 6.9.

| Check | Command | Result |
|---|---|---|
| Unit, Compose and networking tests | `:app:testDebugUnitTest --rerun` | **768: 768 pass, 0 fail, 0 skipped** (684 before). Really run, not taken from a cache |
| Coverage | `rawCoverageReport coverageVerification` | Pass, with the raised minimums |
| Static analysis, lint | `detekt lintDebug` | Pass |
| Formatting | `spotlessCheck` | Pass. Files unchanged since the run a minute earlier, so Gradle did not repeat it |
| Builds | `assembleDebug assembleDebugAndroidTest assembleRelease` | Pass. Built from the same production code shortly before; Gradle found nothing to repeat |
| Instrumented tests | `am instrument` on the emulator | 4 of 4 |
| Journeys on two real Pi-holes | Release APK, throwaway key | 15 of 15 ([output](evidence/batch-d-journeys-final.txt)) |
| Release log | 76,451 lines during these journeys | No password, address, session, rule, record, group or connection name. No crash |
| Hosted CI | – | **Not run**, nothing was pushed |

The code commits before the last one were checked one by one too: 685, 695, 700 and 759 tests, all passing.

| Tests | |
|---|---|
| Added | 102, among them `ManagementOwnershipTest` (22), `RuleGroupsTest` (17), `FilterRuleOutcomeTest` (12 more), `FilterRuleFormDialogTest` (10), `ManagementFailureTest` (9) |
| Replaced or renamed because the behaviour changed | 7 |
| Removed with their class | 11, see below |
| Flaky | One of the new tests looked at the screen state before it had arrived and failed once in a full run. It now waits for the state. All later full runs passed. PHC-060 did not appear |

**Found by the final checks:** lint reported an error in a new test, and one of the commits did not compile on its own. Both are corrected.

### Coverage

Percent, line / branch.

| Layer | Batch C | Now | Minimum | Long-term target |
|---|---|---|---|---|
| **Overall** | 63.7 / 58.3 | **73.9 / 70.7** | 73.6 / 70.5 | 85 / 80 |
| Domain | 89.3 / 80.8 | 96.9 / 83.3 | 96.6 / 83.1 | 95 |
| ViewModels | 72.0 / 60.2 | 95.2 / 81.3 | 94.9 / 81.1 | 90 |
| Networking and sessions | 90.0 / 88.3 | 92.3 / 88.9 | 92.0 / 88.7 | 90 |
| Repositories and data | 82.0 / 75.8 | 87.2 / 82.1 | 87.0 / 81.8 | 90 |
| Everything else | 35.7 / 23.5 | 42.1 / 32.4 | 41.9 / 32.2 | – |

No exclusion was added. Domain, ViewModels and networking have reached their line targets.
Most of the gain comes from tests that run the real app code against two test servers.

| Changed class | Lines | Branches |
|---|---|---|
| `FilterRulesRepositoryImpl` | 67 of 67 | 64 of 68 |
| `LocalDnsRepositoryImpl` | 43 of 44 | 10 of 12 |
| `DiagnosisRepositoryImpl` | 17 of 17 | 2 of 2 |
| `LocalDnsApiServiceImpl` | 9 of 9 (5 before) | – |
| `ConnectionSessions` | 54 of 55 | 42 of 46 |
| `StatusRepositoryImpl` | 28 of 28 | 25 of 26 |
| `AddRuleForQueryUseCase` | 16 of 16 | 8 of 12 |
| `FetchBlockingTargetsUseCase` | 9 of 9 | 2 of 2 |
| `PeriodicRefreshUseCase` | 58 of 62 | 41 of 48 |
| `FilterDialogType` | 17 of 17 | 22 of 22 |
| `FiltersViewModel` | 243 of 252 | 186 of 214 |
| `LocalDnsViewModel` | 189 of 203 | **98 of 136** |
| `DiagnosisViewModel` | 110 of 118 | 56 of 72 |
| `LogsViewModel` | 186 of 197 | 78 of 88 |
| `AppViewModel` | 135 of 136 | 74 of 88 |

### Fail-first evidence

[11 of 11](evidence/batch-d-failing-before-the-fix.txt) tests that were written before the corrections fail on `a8e8381`, each with the wrong request or message
in its output. They use real sessions and HTTP against two test servers. The other new tests were written with the code and have no failing run of their own.

### Tests removed

| Test | Why |
|---|---|
| `AddFilterRuleUseCaseTest`, `RemoveFilterRuleUseCaseTest`, `UpdateFilterRuleUseCaseTest`, `FetchAllGroupsUseCaseTest` | They checked with mocks that the selected connection was looked up. That look-up was the defect and is gone; what is left is one line. `ManagementOwnershipTest` checks the same operations down to the request |

Changed on purpose: tests that expected an empty group list to open the form (PHC-014), and the fallback of "all connections".

### Gaps

- The lists of Filters, Local DNS and Diagnosis are not drawn in JVM tests. Two text fields with labels inside a dialog never settle in
  Robolectric, so the content of the rule form is tested without its dialog, and the Local DNS form only through its events. Both were used on the emulator.
- Instrumented tests are still only four and do not touch this area (PHC-042).

## Infrastructure safety

Limits were not changed: 4 of 20 threads for everything together, 6 GiB for Gradle, 5 GiB for the emulator, no swap, one workload at a time.

| 19:48 to 22:42, 1,304 readings while work ran | |
|---|---|
| Lowest available memory | 7.1 GiB (work stops below 5) |
| Highest load | 15.1, while other projects were working too |
| Highest memory of this work | 6.0 GiB, which is the limit of the Gradle container. Nothing was ended for lack of memory |
| Swapping | At most 96 pages per second (stops at 2,000) |
| Free disk | At least 55 GiB |

**The watchdog stopped this work once**, at 19:53, because a container of another project had disappeared. All containers of that test stack went
at the same moment, and no resource limit was near. It looks like its owner removed them. That is an inference.

**Other services**

| Fact | Cause |
|---|---|
| Several services restarted around 19:34 | Not known. This work started its first container of the batch at 19:44, and its last readings before that are from 18:26, so nothing of it was running |
| Two containers of another project were created again at 21:25 and 22:18 | Not known. Created again, not restarted. No build or emulator of this project was running at 21:25; at 22:18 its lab was being started |
| At the end no container on the machine was unhealthy | – |

This work stopped, restarted or changed no container of another project, and read no logs or data of them.

**Shared machine:** builds and an emulator of other projects ran at the same time more than once, and waiting for them took about half an hour. The lock knows
only this project. The [proposal](../development/shared-host-proposal.md) recommends one lock for all projects, which needs no administrator rights, and
describes a hard limit by the system as an option. Neither was installed.

**Still not limited:** disk speed, work that is started without the script, and other projects.

## Audit progress

| 56 findings of the audit | Accepted | Verified, awaiting the owner | Partially resolved | Open |
|---|---|---|---|---|
| P0 (3) | 3 | – | – | – |
| P1 (15) | 5 | 2 (004, 014) | 1 (015) | 7 (006, 007, 008, 010, 013, 016, 017) |
| P2 (31) | 2 | 1 (029, P1 proposed) | 5 (022, 023, 028, 030, 041) | 23 |
| P3 (7) | – | – | – | 7 |

| 28 found during remediation | Corrected, awaiting the owner | Partially resolved | Open |
|---|---|---|---|
| P2 (9) | 9 (061, 067, 068, 069, 070, 075, 076, 077, 078) | – | – |
| P3 (19) | 11 | 1 (079) | 7 (057, 058, 059, 060, 066, 083, 084) |

**This batch added eight findings** (077 to 084), so the total rose from 76 to 84. Of these eight, 078, 079 and 083 describe behaviour of Pi-hole or a proxy that the app did not
handle, 084 is new and unexamined, and the others are defects of the app that the review found.
None is known to have been caused by Batch D. The two defects of its own tests are named above.

## Scorecard

Not a new audit. Only categories with new evidence change.

| Category | Weight | Audit | Batch A | Batch B | Batch C | Now | Why |
|---|---|---|---|---|---|---|---|
| Architecture | 6 | 6 | 6 | 6 | 6 | 6.5 | Every item knows its Pi-hole, and the compiler asks for it. The domain layer still depends outward |
| State management | 9 | 3.5 | 3.5 | 4 | 4 | 4.5 | Old data leaves with its Pi-hole. Polling and unknown states are as before |
| Networking and API integration | 8 | 4 | 4 | 5.5 | 6 | 6.5 | Partly saved changes are recognised. Closed lists of values remain |
| UI/UX | 7 | 5 | 5.5 | 5.75 | 5.75 | 6 | Dialogs name their Pi-hole and keep the input after a failure |
| Unit testing | 5 | 6 | 6.5 | 7 | 7 | 7.5 | ViewModels from 72 to 95 % of lines, through behaviour |
| Integration testing | 3 | 1.5 | 2 | 3 | 3.5 | 4 | Whole workflows against two servers. None against a real Pi-hole in CI |
| **Weighted total, all 22** | 100 | **4.3** | **4.7** | **5.0** | **5.1** | **5.3** (provisional) | |

Security (4.5) and reliability (4.5) do not change: passwords in clear text, "trust all certificates" and polling that stops are still there.
UI testing stays at 3.5. The review found that a little generous for Batch C; the new dialog tests now justify it.

## Next batch

**Batch E: polling that recovers and a truthful blocking state** (PHC-007, PHC-008, the rest of PHC-015).
The complete proposal, with lifecycle, back-off, freshness, states, ownership, tests, journeys and the plan for Batch F, is in
[batch-e-proposal.md](batch-e-proposal.md). Nothing of it was started.

## Limitations

**Not verified:** hosted CI, HTTPS, physical phones, other versions of Android and Pi-hole, TalkBack, updating an installed app.

**Cannot be guaranteed by the app**

- Pi-hole saves a rule before its groups, and changing a rule is not conditional. If someone deletes a rule in the moment between the app's two requests, it comes back. The app says so (PHC-079).
- A deletion through a proxy that rewrites paths (PHC-083).
- Replacing a rule or a Local DNS record takes two requests. If the second fails, both exist, and the message says so (PHC-028).

**Assumptions**

- The person who opens a dialog means the Pi-hole named in it, also if another one is selected later.
- The wording with which Pi-hole refuses an unknown group is that of FTL 6.9. If it changes, the refusal is shown as it is and the special help is missing.

**More than was asked for:** the corrections from the review of Batch C (PHC-077 to 082), bulk deletion (PHC-062, 063), and tests for Local DNS and Diagnosis (part of PHC-041). They are in the same code.

**Commits:** ownership, groups and the rule corrections are one commit (`7a02571`), because they change the same classes and each part alone would not have compiled.

**Risks until the next batch:** after a short outage the app still stops refreshing, and it still shows an unreachable Pi-hole as "blocking is off" (PHC-007, 008).

## Acceptance criteria

| Criterion | Met | By |
|---|---|---|
| Review of Batch C complete, reopened points corrected | Yes | [Review](batch-c-acceptance.md) |
| "All connections" fails closed, no substituted target | Yes | Journey G, `BlockingChangeTest` |
| Workflows carry their connection; a switch cannot redirect them | Yes | [Matrix](#all-operations-that-change-a-pi-hole), journeys A, B, L, `ManagementOwnershipTest` |
| Old data cannot start a change on another Pi-hole | Yes | Journeys A, A2, L, S |
| Groups and their numbers stay with their Pi-hole | Yes | Journeys A2 and C, `RuleGroupsTest` |
| No accidental empty group assignment | Yes, in the app | Pi-hole can still cause one; the app then says so and asks (journey F) |
| Partly saved changes handled, no false success | Yes | Journeys F and H2, `FilterRuleOutcomeTest`, `ManagementFailureTest` |
| Replacing keeps identity and groups | Yes | Journey R, `FilterRuleOutcomeTest` |
| Related part of PHC-015 | Yes | The rest is in Batch E |
| Earlier guarantees intact | Yes | Journeys H1 and H2, earlier tests unchanged except those listed |
| Coverage check effective, available checks pass | Yes | [Tests](#tests-and-coverage) |
| Limits enforced | Yes | [Infrastructure](#infrastructure-safety) |
| No further disruption caused | **No sign of any** | The restarts around 19:34 came before this work started. Two containers of another project were created again for an unknown reason |

## State of the repository

Branch `feature/audit-remediation`. Last code commit `9e0354d`, followed only by documentation. The working tree is clean after that commit. The audit is unchanged since `e042473`.
Nothing was pushed, merged, published or released. The verdict stays **HOLD** until the owner decides.
