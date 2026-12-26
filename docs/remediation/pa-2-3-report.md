# PA-2/3 report

26 December 2026. Branch `feature/audit-remediation`. **Release verdict: HOLD.** Nothing was pushed, merged,
published or released. No feature was added.

How far a statement goes: **Executed** (seen in a test or on an emulator), **Reviewed** (by an independent reviewer who
did not write it, by reading), **Inspected** (read by the author only), **Not verified**.

## Result

The work of the four batches is done. Coverage targets are met, and in the repeated journeys on Android 15 and 7.0 the
release build behaved as PA-1's did, apart from new labels, wording and order. Eleven findings are open and five partly
resolved, none of them P0 or P1. The verdict stays **HOLD**: no physical phone has been used, this phase has not run in
hosted CI, and the corrections made after the independent review were not reviewed again.

## Revisions

| | |
|---|---|
| Start | `e2ce373` |
| Production and test code | `a44dad8` (later commits are documents only) |
| Release APK | `pa23-release-a44dad8.apk`, SHA-256 `489016dc3657c75adbafa9536aa11600c64b280d6d9a9d75e7305478ddd1b8f0` |
| Build | `release`, not shrunk, signed with a throwaway key made for testing. Not the owner's key |
| Pi-hole | Core 6.6, Web 6.6.1, FTL 6.9, disposable |
| Android | 15 (API 35) and 7.0 (API 24), emulators |

## Architecture

| Before | Now |
|---|---|
| Domain files imported `data` and `presentation`; `data` imported `presentation` | Dependencies point inwards; `LayerBoundaryTest` checks the imports (PHC-043) |
| Repeated dropdown, selection and dialog code | Shared where it was the same thing (PHC-044) |
| Unused types, resources, colour sets, an engine and a manifest override | Removed (PHC-053, 057, 058) |
| Top-list shares and date handling worked out in several places | One place each |

One module, as before. Splitting it, or removing interfaces with one implementation, was considered and not done: no
finding asked for it, and it would be change without a user. `LayerBoundaryTest` reads `import` lines only, so a fully
qualified name would get past it.

## State, lifecycle and errors

- Each tab keeps its own history; back leaves through Home, and only Home asks twice (PHC-019).
- What a screen shows belongs to one Pi-hole and is forgotten when another is selected (PHC-095). A client filter of the
  log stays with its Pi-hole also while the log is off screen.
- One-time effects are delivered once and only to a visible screen (PHC-051, 088).
- After Android ends the process: the connection form comes back **without passwords** and says so, and the log
  filters come back for the same Pi-hole. Rule and record dialogs do not come back, on purpose (PHC-020).
- A pending deletion lives in the view model, so Undo is offered again after the screen is remade.
- Failures are worded by the app (`toFailureText`). An unexplained answer to a change says that the outcome is not
  known. A failed save is no longer called a failed test (PHC-022, 096).
- Partial work is named: what a bulk deletion left (PHC-028), a damaged stored connection (PHC-112).

## Tests

| | PA-1 | PA-2/3 |
|---|---|---|
| Unit, screen and journey tests | 1,048 | **1,128**, none failed or skipped, from a clean build |
| Eligible line coverage | 78.1% after AT-1 | **91.7%** (6,131 of 6,687) |
| Eligible branch coverage | 79.6% after AT-1 | **84.7%** (2,321 of 2,741) |

| Layer | Lines | Branches |
|---|---|---|
| Domain | 98.8% | 92.9% |
| View models | 96.8% | 85.4% |
| Networking and sessions | 97.0% | 93.1% |
| Repositories and data | 91.0% | 91.9% |
| Everything else | 84.7% | 70.7% |
| Screen files (measured apart, not in the totals) | 81.8% (3,901 of 4,771) | not recorded |

Targets (85% lines, 80% branches) are met. No exclusion was added, some code was taken out of exclusions, and no
minimum was lowered; several were raised ([coverage](coverage.md)).

**Read the figures with care.** Most of the rise comes from journeys that start the real app and run much code while
checking little of it. Without them, after AT-3, coverage was about 80% and 80.5%, and screen files 58%.

- **Added:** app journeys against a fake Pi-hole, a journey against a real one, tests for every corrected finding.
- **Removed with the code they tested:** four mapper tests of the two removed data classes.
- **Replaced:** one use case test (the clearing moved to the view model, tested there) and one view model test (an
  effect became state).
- **Weakened:** an instrumented test no longer looks for the icon on the empty screen, which now has no description;
  one of its three tests, which checked only that icon, is gone.
- **Flaky:** one view model test timed out on a loaded machine (PHC-060, longer guard). The real Pi-hole journey failed
  intermittently while it was written; both causes were in the test. It passed every run since.
- **Gaps:** no screen reader run, no physical phone, nothing above Android 15, instrumented and real Pi-hole tests not
  in CI, Robolectric cannot type into dialog fields.

## Security

**Executed** on the release APK with throwaway connections and test passwords: the upgrade from the published app,
approval, replacement and withdrawal of certificates, installed certificate authorities, proxy sign-in, redirects, and
changes reaching only the Pi-hole they were meant for. The scan after the management journeys found no test password in
the app's files or the system log, on Android 15 and 7.0, and no crash.

No weakening of credential encryption, certificate trust, instance ownership or "All connections" was seen by the
reviewer in the changed code; that was not a full security pass. New: nothing is stored that was not before, except
filter and form fields without passwords in saved state.

**Still open:** physical phone and hardware key store; Android 16 and 17; HTTPS to a Pi-hole's own certificate on
Android 7.0 (PHC-114).

## Runtime checks

All **Executed** on emulators against two disposable Pi-holes. The journey scripts are not in the repository.

| Check | Android 15 | Android 7.0 |
|---|---|---|
| Clean verification: Spotless, detekt, lint, unit tests, coverage, debug and signed release build | Passed (not tied to an Android version) | |
| Instrumented tests, debug build (12) | Passed | Passed |
| Journey against a real Pi-hole, debug build | Passed | Passed |
| Upgrade from the published app, certificates, authorities (`j1` to `j6`) | As in PA-1 | As in PA-1 |
| New certificate, refusals, proxy, polling, blocking, fresh install (`j0`, `j7` to `j13`) | As in PA-1 | Not run, as in PA-1 |
| Rules, renewal, lost answers, recovery, unknown types, password scan (`m1`) | As in PA-1 | As in PA-1 |
| Local DNS on both Pi-holes (`m1`) | As in PA-1 | One Pi-hole, as in PA-1 |
| All connections, partial failure, incomplete list (`m2`, `m2b`) | As in PA-1 | Not run, as in PA-1 |

"As in PA-1" includes two scripts that stop early the same way they did then: `j4` (covered by `j4b`), and on Android
7.0 `j6`, where the app cannot connect to a Pi-hole's own certificate (PHC-114, open). The journeys ran in several
sittings because of the watchdog stops below, all with the same APK.

## Independent review

A fresh reviewer read `e2ce373..a3163fe` without building or running anything. No P0 or P1.

| Found | Severity | Now |
|---|---|---|
| A client filter of one Pi-hole was saved for, and asked of, another (PHC-115) | P2 | Corrected, test failed first |
| A deletion could still be left half done after the screen was remade | P3 | Corrected, test failed first |
| Some changes with an unknown outcome were worded as failures | P3 | Corrected, test failed first |
| English words left in the code | P3 | Moved to resources (Inspected) |
| A failed removal of damaged connections was silent (PHC-116) | P3 | Corrected, test failed first |
| The first connection could be asked for twice (PHC-117) | P3 | Corrected, test failed first |
| Documents behind the code | P3 | Updated |

The corrections were **not** reviewed again.

## Infrastructure

Every build and emulator ran through `scripts/limited.py`, one at a time, with its limits unchanged. The watchdog's
current mechanism holds five stop records, four of them from this phase (older stops are in the PA-1 reports). Each of
the four was reported, waited for the owner and is kept:

| Stop | Reading | What is known |
|---|---|---|
| 25 December 18:16 | A temporary container of another project had gone | By its name, a test database that was meant to end. 10.8 GiB free, load 7.8, no swapping |
| 26 December 02:50 | A temporary container of another project had gone | By its name, a test database that was meant to end. 9.5 GiB or more stayed free, no swapping |
| 26 December 08:22 | 5.0 GiB of memory available, load 23.9 | This project held 4.3 GiB, unchanged. Other builds appeared to be running; not proven from the record |
| 26 December 11:31 | A service container of another project had exited | 15.4 GiB free, load 4.9, not killed for memory. It exited with code 0 and was not restarted by its restart policy. This project's scripts act only on its own containers; who or what stopped it is not established |

From this phase's start: lowest memory available 5.0 GiB (the limit), highest load 23.9, at most 108 pages swapped a
second, at least 96 GiB of disk free, and at most 6.0 GiB held by this project.

After the first three stops no service was seen unhealthy. After the fourth, the service was still down, and another
container of that project reported unhealthy, when this report was written; this work did not restart or change them.

The first kind will recur while temporary containers are treated as services
([proposal](watchdog-disposable-containers-proposal.md), not implemented). Other projects' builds do not use the shared
lock, so they can run beside this one.

## Findings

[register.json](register.json), [status](status.md): 119 findings.

| Severity | Accepted | Verified | Implemented | Partly | Open |
|---|---|---|---|---|---|
| P0 | 3 | | | | |
| P1 | 15 | | | | |
| P2 | 10 | 9 | 18 | 4 | 5 |
| P3 | 11 | 7 | 30 | 1 | 6 |

| Left | Findings | Where |
|---|---|---|
| P2 open | 025 query paging, 040 sign-out and two-factor | PA-5 |
| P2 open | 033 faint text, 035 tablets | PA-4 |
| P2 open | 039 unshrunk release | PA-6 |
| P2 partly | 028 two-request replace, 031 and 032 screen reader and colours, 049 offline banner | Limit, PA-4, physical phone |
| P3 open or partly | 052, 055, 056, 079, 083, 098, 114 | PA-4, PA-6, PA-7, limits, owner |

PHC-055: the one advisory was in Guava, which is not in the release build's dependencies; the old versions remain.

**Seen and not numbered:** the connection list is ordered by random id, so its order differs between installations. It
is older than this phase.

New in this phase: PHC-115 to 119, all corrected.

## Scorecard

The author's assessment on the audit's categories and weights. It is not an independent audit.

| Category | Audit | Now | Why not higher |
|---|---|---|---|
| Architecture | 6 | 7.5 | One module; boundaries checked by imports only |
| Code quality | 6 | 7.5 | Suppressions and some long files remain |
| DRY | 5 | 7 | Screen states and dialogs are still alike in places |
| SOLID | 5.5 | 7 | Some interfaces add nothing |
| KISS | 5.5 | 7 | Pass-through use cases remain |
| Maintainability | 6 | 7.5 | |
| State management | 3.5 | 7.5 | Corrections from the review not reviewed again |
| Networking and API | 4 | 7.5 | No paging; no version check |
| Security | 3 | 7.5 | No phone, no outside review of the whole |
| Privacy | 4 | 7.5 | |
| Reliability | 3.5 | 7 | No long-running use on a phone |
| Performance | 5.5 | 5.5 | Unchanged: not shrunk, not measured |
| UI/UX | 5 | 6 | No redesign yet |
| Design consistency | 6 | 6 | Standards written, old screens not brought to them |
| Accessibility | 3 | 4.5 | Names added; no screen reader run, contrast unchanged |
| Adaptive layouts | 3 | 3.5 | Scrolling only |
| Unit testing | 6 | 8 | Some tests check mocks more than behaviour |
| Integration testing | 1.5 | 6.5 | Real Pi-hole journey covers two features, by hand |
| UI testing | 1 | 6 | Journeys assert little; device tests not in CI |
| Build and CI | 6 | 6.5 | PA-2/3 has not run in hosted CI |
| Feature completeness | 4 | 4 | Unchanged: PA-5 |
| Production readiness | 3 | 5 | HOLD: no phone, no hosted run |
| **Weighted total** | **4.3** | **6.7** | |

## Design standards and PA-5

[Design and interaction standards](../development/design-standards.md), [testing guide](../development/testing.md),
[PA-5 roadmap](pa-5-roadmap.md), [CI review](ci-review.md). Nothing of PA-5 is implemented.

## Repository state

Branch `feature/audit-remediation`, local. Production and test code is `a44dad8`; the commits after it are documents.
The phase began at `e2ce373`, the last revision that was pushed to a remote branch and run in hosted CI. The working
tree is clean once this report is committed. Outstanding: hosted CI for everything in this phase, including the new
step that compiles the instrumented tests.

## Limits of this report

- **Implemented:** the findings marked so in the register.
- **Independently reviewed:** `e2ce373..a3163fe`, by reading. Not the corrections after it.
- **Verified by execution:** the clean verification and the emulator checks above.
- **By inspection only:** the move of the last English words into resources; guidance documents.
- **Not verified:** physical phone, hardware key store, screen reader, Android 16 and 17, tablets, long-running use,
  hosted CI.
- **Blocked:** nothing.
- **Assumptions:** the disposable Pi-hole version stands for those people run; emulator key stores behave as a phone's.
- **Risks:** a fault in the unreviewed corrections; journeys that run code without checking it make coverage look
  stronger than it is.

## Waiting for the owner

1. Accept PA-2/3, with the limits above.
2. Hosted CI: nothing from this phase has run there ([proposal](ci-publication.md)).
3. A physical phone ([checklist](physical-device-checklist.md)).
4. The watchdog proposal.
5. PA-5: authorisation, and the oldest Pi-hole version to support.
