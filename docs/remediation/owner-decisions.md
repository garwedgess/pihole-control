# Owner decisions

Decisions about findings and the order of work, newest first. The audit itself does not change.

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
