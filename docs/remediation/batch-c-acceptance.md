# Acceptance review of PA-1 Batch C

Reviewed: `a8e8381` (code of `57d420e`), against the Batch B result `1b1e6cd`. A reviewer with no part in the work read the
code, the tests and the claims, and tried to break them. Every defect below was then reproduced with a test that fails on `a8e8381`, or is marked as read from the code.
Corrections are in `6e11654` and `bf904e5`.

## Result

| Finding | Verdict | Why |
|---|---|---|
| PHC-004 | **Accepted with documented limitations** | Every rule text reaches the Pi-hole exactly. R1 and R3 were gaps at the edge, now closed |
| PHC-064, 069, 071, 072, 073, 074 | **Accepted** | |
| PHC-070 | **Accepted with documented limitations** | One path still repeated the change (R5), now closed |
| PHC-075 | **Accepted with documented limitations** | Replacing is two requests, and it claimed too much when the second one failed (R2, R4) |
| PHC-076 | **Accepted with documented limitations** | One wrong confirmation was still believed (R1) |
| PHC-002, PHC-009 | Checked again: **accepted with documented limitations** | Nothing in Batch C weakened them. The "all connections" correction the owner ordered is in [Batch D](batch-d-report.md#all-connections) |

Nothing is reopened as a whole and nothing is blocked. These are recommendations; only the owner accepts a finding.

## Defects found

| | Severity | Defect | Now | Proof |
|---|---|---|---|---|
| R1 | P2 | A confirmation that named **another** rule counted as success | The confirmed text must be the one that was sent (PHC-077) | Probe |
| R2 | P2 | Pi-hole refuses an unknown group **and saves the rule without it**. The app showed only the refusal, as if nothing had happened | The app reads the rule and says it was saved without all groups (PHC-078) | Probe, journeys A2 and F |
| R3 | P3 | Replacing `.` or `..` added the new rule and could never remove the old one | Refused before anything is sent (PHC-080) | Probe |
| R4 | P3 | When the deletion had no confirmation, the message said the old rule was still there | It says that this is not known (PHC-081) | Probe |
| R5 | P3 | If the Pi-hole answered "unknown" about its state, a retry sent the change again | It is left as unconfirmed and nothing is sent | Test |
| R6 | P3 | Leaving the screen between the two requests of a replacement left both rules | A replacement that has started is finished (PHC-081) | Test |
| R7 | P3 | Editing a rule that was deleted elsewhere creates it again, and this was called undetectable. It can be detected: the rule has a new number | The app reads the rule first, sends nothing if it is gone, and says so if it came back in the last moment (PHC-079) | Test |
| R8 | P3 | A refused sign-in could be remembered for a connection edited in the same moment; a removed connection still took requests until Undo was gone; an empty rule could be sent; long rules were cut in the form | Corrected (first two: PHC-082) | Read from the code, tests |

**Not correctable in the app (PHC-083, P3):** a proxy that rewrites paths before they reach the Pi-hole can turn one rule into another.
For changes the confirmed text now shows it. A deletion is answered with 204 and no text, so there it stays invisible.

## Claims of the Batch C report that were wrong or too strong

The report has been corrected where it says so. Numbers and scores of that time stay.

| Claim | Correction |
|---|---|
| "Such a rule blocks nothing", because domains contain no spaces | **Wrong.** `^(ads?\|track )[0-9]` contains a space and still blocks `ads1`. Losing it loses real blocking. P1 stands without any reduction |
| "Without the correction 37 of 83 fail" | The output belongs to an earlier version of the tests and lists 88. Nine of the 37 are time-outs of the test environment, about ten differ only in how a path is spelled. About **28** show the defect or its missing protection |
| `FilterRuleManagementTest` uses "real screens" | It uses the real ViewModel, dialogs and HTTP. The list is not drawn, and the edit form is driven by its events. That is **not** end-to-end UI coverage. The real screens were used in the emulator journeys only |
| `.` and `..` are refused before sending | Not true for replacing one (R3) |
| "The message says that both exist" | Only known if the Pi-hole refused the deletion (R4) |
| PHC-070 is corrected | It was, except for R5 |
| PHC-028 is open | Batch C had already made the order of a replacement safe. It is partially resolved |
| "No ordinary way to change the wrong Pi-hole is known" | **Wrong.** Two were found: the rule list and the query log during a slow switch. See [PHC-029](batch-d-report.md#phc-029) |
| Containers of another project were recreated by a deployment | An inference from what was seen, not a fact |

## Test quality

- The identity tests are the strongest part. The test server decodes a path the way the measured Pi-hole does, so they fail for the right reason.
- Two "cancel sends nothing" tests looked at the requests at once, without waiting for one that could still come. The double-tap test waited only for the first result.
  In Batch D they wait, and the emulator journey repeats all three on a real Pi-hole.
- The tests of PHC-071 check the order of calls to a mock, not a sign-in over HTTP.
- What was known from Batch C only through tests, and why it is worth no more than that, is listed in its [limitations](batch-c-report.md#limitations).

## Local DNS

Batch C had checked the encoding of Local DNS requests against the server, but not from the app. Journey D in Batch D did that: adding,
changing and deleting through the screens, on two real Pi-holes with the same record ([output](evidence/batch-d-journeys.txt)). The limitation is lifted for
A records. CNAME records are not implemented.
