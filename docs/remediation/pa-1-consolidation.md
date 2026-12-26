# PA-1 consolidation review

Replaced by the [acceptance and consolidation report](pa-1-acceptance.md); kept as it was.

25 December 2026, at `e2cca29`. A review by the author of the work, **not** an independent audit. PA-2 is not started.

## The findings that mattered most

| Findings | State |
|---|---|
| P0: PHC-001 to 003 | Accepted |
| P1: PHC-004 to 016, 018 | Accepted, several with documented limitations. PHC-015 and PHC-006 as recorded in [status](status.md) |
| P1: PHC-017 certificate trust | Implemented and tried on the emulator. **Not accepted**, not reviewed |
| PHC-029 (reassessed to P1) | Accepted |

104 findings in all: the 56 of the audit and 48 found during the work. [register.json](register.json) has each one.

| Severity | Accepted | Verified | Implemented | Partly | Open |
|---|---|---|---|---|---|
| P0 | 3 | | | | |
| P1 | 14 | | 1 | | |
| P2 | 10 | 5 | 3 | 7 | 17 |
| P3 | 11 | 4 | 9 | 1 | 19 |

**Partly resolved:** PHC-020, 022, 024, 028, 032, 041, 049, 079.

## Faults that the remediation itself caused

Recorded where they were found: in the batch reviews. In F2a and F2b they were PHC-097, 099, 100, 101, and three faults
of [F2b](batch-f2b-report.md#faults-found-in-this-batchs-own-work-and-corrected-before-this-report) that never left the
branch. Reviews, real servers and the emulator found what unit tests with stand-ins did not.

## Architecture: what is better

One owner of sessions and of HTTP clients per trust policy; requests tied to the connection they are for; typed reasons
for a failed refresh; passwords encrypted behind one class; one place that validates a connection.

## Debt that remains, checked in the code

| Item | Still needed? |
|---|---|
| Domain imports presentation and data types, 6 places (PHC-043) | Yes. Small, with an import test |
| Exception text shown on Local DNS, Diagnosis, Logs and Connections (PHC-022) | Yes |
| Form and filter state lost when Android ends the app (PHC-020) | Yes |
| Back and tabs (PHC-019) | Yes, with the UI work |
| Repeated dialogs, selection and log enums (PHC-044) | In part: the trust selections are gone. Only where a screen is changed anyway |
| Logs query on every keystroke (PHC-024) | Yes, together with paging |
| One client provider, snapshot of the connection (from the old PA-2) | **Done** |
| A wholesale move to new state holders or modules | **No.** The code that was rewritten is small and tested |

## Gaps

- **Tests:** no end-to-end test in the repository, journeys are run by hand (PHC-042). Instrumented tests do not run in
  CI. Screens are at 46% of lines.
- **Security:** PHC-017 acceptance; PHC-047 keyboard suggestions; PHC-040 sessions are not closed; PHC-098; PHC-102;
  release build not shrunk (PHC-039).
- **Physical device needed for:** hardware key store, installing an authority, device transfer, TalkBack, battery,
  behaviour on a real network.
- **Android 7 (API 24):** never run. Obtain an image and run it, or raise the minimum version.
- **Hosted CI:** never run for this work, because nothing was pushed.
- **Features:** no adlists, gravity, groups, clients or paging of queries ([matrix](feature-completeness.md)).

## Proposed roadmap

| Phase | Content | Needs |
|---|---|---|
| PA-1 closing | Independent review of PHC-017, Android 7 decision, hosted CI run | Owner for CI and the phone |
| PA-2, reduced | PHC-043, typed errors (022, 096), saved state (020), PHC-098, 102, 047 | PA-1 closing |
| PA-3 | A scripted journey suite against disposable Pi-holes, contract tests, instrumented tests in CI (041, 042) | PA-1 closing. **Before PA-5**, may run beside PA-2 |
| PA-5 | In this order: query paging (025, 026, 024); adlists and gravity; search which list blocks a domain; groups; clients; then sessions (040) and system information | PA-3 |
| PA-4 | Navigation, accessibility, adaptive layouts (019, 031 to 036) | PA-2; new screens of PA-5 follow its rules from the start |
| PA-6 | Shrinking, dependencies, performance on a phone | PA-3, PA-4 |
| PA-7 | Optional Android extras | PA-5 |
| PA-8 | Independent final audit, licence, privacy policy, signing key, store material | PA-1 to PA-6 |

The one change of order: PA-5 before PA-4. The missing management features are the larger product gap.

**Recommended next step:** close PA-1.
