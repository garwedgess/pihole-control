# Acceptance review of PA-0 and PA-1 Batch A

Reviewed: `c7f319b`, against the audit's acceptance criteria. Date: 23 December 2026.

The review was done with a fresh context, separate from the work on Batch A. It read the diffs, wrote its own probes and drove the release APK against two disposable Pi-holes. The [Batch A report](batch-a-report.md) is unchanged; corrections to it are listed here.

**Result: nothing is reopened.** The owner still has to accept each finding.

| Finding | Severity | Verdict | Basis |
|---|---|---|---|
| PHC-001 | P0 | Accepted with documented limitations | One deletion per confirmation, on the Pi-hole shown |
| PHC-003 | P0 | Accepted with documented limitations | 0 secrets in the log, also during renewal, Basic Auth and malformed answers |
| PHC-005 | P1 | Accepted | 99:59 arrives as 359,937 s; confirming twice sends one change |
| PHC-011 | P1 | Accepted | The bar is always visible, which is the owner's decision |
| PHC-012 | P1 | Accepted | See below |
| PHC-038 | P2 | Accepted | 42,300,658 to 16,686,833 bytes |
| PHC-018, PHC-045 (PA-0) | P1, P2 | Accepted with documented limitations | Local commands and actionlint pass; the hosted workflow has never run |

## Questions the brief asked

**PHC-003: renewal and Basic Auth.** Both were only unit tested in Batch A. They have now run on the release APK behind a proxy that demands Basic Auth, with marked passwords, user names and host names. No marker was logged ([Batch B report](batch-b-report.md#log-inspection)).

**PHC-003: messages of uncaught exceptions.** The app cannot filter them: Android prints them. The review found one that ordinary data can cause: two identical Local DNS records crashed the screen, and Android logged the address and the name. It is fixed as PHC-061. The general limit stays. Logs written by older versions are not removed.

**PHC-012: did 1 to 60 seconds remove values that used to work?** No. The old dialog also stopped at 60. Only a stored 0 or less, which never worked, is read as 5.

**PHC-012: load at one second.** Measured on the release APK: 116 requests in 30 seconds, answered in 3 ms (median) and 6 ms (slowest). One sample of the Pi-hole's container during this polling showed 0.7% CPU. One second is acceptable on a local network.

**Tests.** No assertion was weakened to make Batch A pass. The four replaced cases expected the defects.

## Defects the review found

| # | Defect | Severity | Existed before Batch A | Result |
|---|---|---|---|---|
| 1 | Two identical Local DNS records crash the screen, and Android logs the record | P2 | Yes | Fixed, PHC-061 |
| 2 | Editing a rule after switching Pi-hole changed the wrong one; with a type change it was created on one and deleted from the other | P2 | Yes, part of PHC-029 | Fixed for editing. Adding still uses the selected Pi-hole |
| 3 | An unusable session id from the server crashed the old authenticator | P3 | Yes | Gone with PHC-002, and tested |
| 4 | Classes could vanish from the coverage report without failing the build: the minimum was 1,100 of 1,206 | P3 | No | Fixed, PHC-065 |
| 5 | A bulk deletion can be started again while the first is running. Double taps alone cannot do it | P3 | Yes | Open, PHC-062 |
| 6 | Retrying a bulk deletion that partly failed always reports failure | P3 | Yes | Open, PHC-063 |
| 7 | Any 200 answer to a deletion counts as "removed" | P3 | Yes | Open, PHC-064 |
| 8 | The coverage exclusions still hide a little logic | P3 | No | Documented, PHC-066 |

Defects 1, 3 and 4 were corrected because the original criteria of PHC-003 and PHC-018 need them. Defect 2 breaks the ownership rule of PHC-002. The others are outside this phase.

## Corrections to earlier documents

- The Batch A report says "deletion goes to the right Pi-hole once". That holds for a single rule. A bulk deletion can run twice (PHC-062).
- `log-privacy.md` said that hosts are never logged. That is true of what the app writes, not of a crash.
- `coverage-exclusions.md` said that only drawing functions are left out. The exceptions are now listed there.

## Not checked

Upgrading an installed version with a saved interval of 0, HTTPS and trust-all connections, physical phones, Android versions other than 15, TalkBack, the hosted workflow.
