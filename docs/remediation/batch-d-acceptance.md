# Acceptance review of PA-1 Batch D

Reviewed: `4d3dd8a` (code of `9e0354d`), against the Batch C result `a8e8381`. A reviewer with no part in the work read the code, the tests and
the claims, and tried to break them. The review was read-only: nothing was built or run by the reviewer. Every corrected defect below was then
reproduced with a test that fails on `4d3dd8a` ([output](evidence/batch-d-acceptance-failing-before.txt)), or is marked as read from the code. Corrections are in `53e5486`.

## Result

| Finding | Verdict | Why |
|---|---|---|
| PHC-029 | **Accepted** | Every change goes to the Pi-hole its content was shown for, also after switching away and back, and after an edit of the connection |
| PHC-014 | **Accepted with documented limitations** | One way to save a rule without a group was left (D1), now closed. Between reading and writing a group can still be removed elsewhere |
| PHC-015, data of another Pi-hole | **Accepted** | No list, statistic or log of A is shown under B. Age and offline presentation were not part of Batch D |
| "All connections" (PHC-009) | **Accepted with documented limitations** | Without a complete list of connections nothing is sent |
| PHC-077, 080, 082 | **Accepted** | |
| PHC-078, 081 | **Accepted with documented limitations** | What Pi-hole saved in part is recognised, now also when it words the refusal differently (D2) |
| PHC-079 | **Accepted with documented limitations**, stays partially resolved | The moment between reading and writing remains |
| PHC-083, 084 | Remain open | Not caused by Batch D |

Nothing is reopened as a whole and nothing is blocked. These are recommendations; only the owner accepts a finding.

**Severity of PHC-029.** The reviewer agrees with P1. Two ordinary ways led to a change on the wrong Pi-hole, without any warning. It is not P0:
the user had to switch while a request was slow, and the change could be undone by hand.

## Defects found

| | Severity | From Batch D? | Defect | Now | Proof |
|---|---|---|---|---|---|
| D1 | P2 | No, but claimed closed by it | A rule whose groups were deleted after it was shown was saved, or created again, without any group, and the app reported success (PHC-085) | The app compares with what was shown, sends nothing, and asks for a choice | Test |
| D2 | P3 | Yes | "Saved without its groups" was recognised only by one wording of the error (PHC-086) | After any database error the rule is read back | Test |
| D3 | P3 | Yes | With the form closed, a rule that had been saved in part was reported as not added (PHC-086) | The message says what was saved | Test |
| D4 | P3 | No | The details showed an empty line for groups that no longer exist (PHC-085) | It says that the rule applies to no client | Test |
| D5 | P3 | No | The result of a change is lost when the user taps another tab before it arrives (PHC-088) | **Open.** The change itself is made; only the message is missing | Read from the code |
| D6 | P3 | Yes | Renaming a connection left the selection behind, so the next bulk action counted rules twice (PHC-087) | Any edit of the connection ends the selection | Test |

None of them sends a change to the wrong Pi-hole. D5 belongs to PHC-051 and is proposed for the batch that takes that finding.
It does not affect Batch E.

What Batch E had to know: one failure on A also stopped the polling of B, because the mode "manual" survived a switch. That is part of PHC-007.

## Claims of the Batch D report that were wrong or too strong

The report of that time stays as it is.

| Claim | Correction |
|---|---|
| "A rule can no longer lose its groups unnoticed", "No accidental empty group assignment: Yes" | Not true before D1 was corrected |
| "No group chosen: cannot be confirmed" | True for a list of groups that has loaded. When the groups could not be loaded and the rule had none, the form did not say so |
| PHC-014: "the refusal is shown as it is" | It leaves out that the rule may have been saved. D2 and D3 are the cases where the app did not say so |
| "11 of 11 fail without the correction" | Accurate, but only six of them concern ownership |
| Journey E dismisses a diagnosis message | The output shows message 12 where the app deleted number 10. That looks like PHC-084, and should have been said there |

## Coverage

The rise is genuine. No exclusion, threshold or build logic was changed to get it, and the number of eligible lines rose by 2.

| Lines covered / eligible | Batch C | Batch D |
|---|---|---|
| Overall | 3,884 / 6,094 | 4,502 / 6,096 |
| Domain | 575 / 644 | 620 / 640 |
| ViewModels | 1,083 / 1,505 | 1,434 / 1,507 |
| Networking | 389 / 432 | 395 / 428 |
| Data | 1,033 / 1,260 | 1,104 / 1,266 |
| Other | 804 / 2,253 | 949 / 2,255 |

## Test quality

- The ownership and group tests are strong: they use real ViewModels and real HTTP against two servers, and they fail on the old code for the right reason.
- The lists themselves are not drawn in these tests. They are driven by events, so they are not UI coverage.
- The ownership tests did not wait until the ViewModel had seen the switch. They could pass by luck. They wait now.
- "A form opened after the switch belongs to the new Pi-hole" would also pass with the original defect. It protects behaviour, but proves no correction.
- Missing were: switching A, B, A with a form open; a renamed connection; the other texts of the form. They are added.
