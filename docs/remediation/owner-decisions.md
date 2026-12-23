# Owner decisions

Decisions about findings and the order of work, newest first. The audit itself does not change.

## 23 December 2026, before Batch E

| Subject | Decision |
|---|---|
| Release verdict | Stays **HOLD** |
| PHC-029 | Severity reassessed from P2 to **P1**: ordinary taps could change the wrong Pi-hole or remove a rule's groups. The audit keeps P2. Provisionally accepted, subject to an independent review of Batch D. |
| PHC-004 | Accepted with documented limitations. That Pi-hole creates a deleted rule again (PHC-079) stays tracked. |
| PHC-014 | Provisionally accepted, subject to the review. Special attention to a Pi-hole that saves part of a change and answers with an error. |
| PHC-015 | Stays partially resolved until its data freshness and offline presentation are done. The whole original finding must be checked before it is closed. |
| PHC-064, PHC-069, PHC-070 to PHC-076 | Recommendations of the Batch C review accepted, with their documented limitations |
| PHC-083 | Stays open. Nobody may claim that any path rewriting by a proxy can be detected, unless it was shown. |
| Age of data | Data is out of date after three refresh intervals, at least 30 seconds |
| Changing blocking in an unknown state | Allowed, only through explicit and unambiguous actions |
| Data screens | Say when their data is missing, out of date or saved, and when it was last updated |
| Recovery | Temporary failures recover on their own. A refused password never causes repeated sign-ins. |
| Failed request | Never means that blocking is disabled |
| Shared development lock | Approved in principle. Only a plan is written now. Other repositories are not changed. |
| Restarts of another project's containers on 23 December | The owner confirmed that another agent caused them. No investigation is needed here. |
| Order of work | Review of Batch D, then Batch E (PHC-007, PHC-008, the rest of PHC-015). Batch F is only prepared. |

## 23 December 2026, before Batch D

| Subject | Decision |
|---|---|
| Release verdict | Stays **HOLD** |
| PHC-002 | Accepted with documented limitations |
| PHC-009 | Accepted with documented limitations, including the corrections made in Batch C. One more correction is ordered: "All connections" must do nothing when the list of Pi-holes cannot be read. It is recorded apart from the earlier evidence. |
| PHC-004 | Provisionally accepted, subject to an independent review of Batch C. Severity stays P1. That a rule with a space "never matches anything" is not accepted as a reason to rate the risk lower. |
| Changing a deleted rule creates it again | To be tracked as a limitation of its own. Not all of rule management may be called correct. |
| PHC-023, PHC-030 | Stay partially resolved. Removing the unused group code is approved in principle, but not part of Batch D. |
| Order of work | Batch D (PHC-029, the related part of PHC-015, PHC-014), then E (PHC-007, PHC-008), then F, then the later phases. PHC-014 moved into Batch D. |
| Ownership | Data and operations may carry the identity of the connection they came from. No new modules, layers or global managers. |
