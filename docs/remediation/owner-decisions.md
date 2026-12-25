# Owner decisions

Decisions about findings and the order of work, newest first. The audit itself does not change.

## 25 December 2026, PA-2/3 authorised

| Subject | Decision |
|---|---|
| PA-1 | **Accepted** with its documented limitations |
| PHC-017 | **Accepted** with its documented limitations |
| PA-2/3 | Authorised as one phase in four batches (architecture; lifecycle and state; tests and coverage; integration and feature readiness), without approval between them while their criteria are met and no significant new risk appears. Progress report after each. Independent acceptance review at the end, then stop |
| PA-5 | Roadmap only. No features |
| Physical device | Stays a release requirement, arranged by the owner. Does not block PA-2/3 |
| Release verdict | Stays **HOLD**. Nothing is pushed, merged, published or released |

## 25 December 2026, before the F2b acceptance review

| Subject | Decision |
|---|---|
| Release verdict | Stays **HOLD** |
| Batch F2b report | Provisionally accepted. An independent review of it and of the reopened PHC-097 is authorised, with narrow corrections |
| PHC-016, 021, 059 | **Accepted**, with their limitations. PHC-016 is not resolved on an installation where old clear-text passwords remain because converting them failed |
| PHC-097 | Needs another independent review, with the three related corrections |
| PHC-096 | Stays open as P3 if the review confirms that nothing is lost, no failed save is reported as done, no configuration is overwritten and only the wording is at fault |
| PHC-017 | Awaits independent acceptance |
| PHC-104 | Stays open unless a narrow correction is sensible |
| Android minimum | Stays 24. An Android 7 environment is to be looked for |
| Hosted CI | A later push is approved in principle, after the security acceptance, the check of the history and of the CI configuration. Not during this task |
| Physical device | A plan for the owner. No personal signing keys, app data or live passwords |
| PA-2 | Not to be started. A revised roadmap is to be prepared |

## 24 December 2026, before Batch F2b

| Subject | Decision |
|---|---|
| Release verdict | Stays **HOLD**. Nothing is pushed, merged, published or released |
| PHC-006, 010, 013, 023, 030 | **Accepted**, with their documented limitations |
| PHC-016, 021, 059, 097 | Provisionally accepted; final only after an independent review of Batch F2a |
| PHC-096 | Stays open until it has been looked into |
| Shared development lock | Gives up at once by default: it says why and ends cleanly. No queue, retry or bypass. Adoption elsewhere is a separate task. The next project to adopt it is the one with the largest builds, to be confirmed by measurement |
| Trust All on a connection from before | Changes to normal checking without asking when everything about the normal check passes |
| Approved certificate | Never changes to another policy without asking. A new certificate needs a new approval |
| Expired or not yet valid | Cannot be approved |
| Authorities installed on the phone | Chosen per connection |
| Certificate transparency | The default of the platform stays. No global exemption |
| HTTP | Stays, with warnings. HTTPS is never changed to HTTP |

## 24 December 2026, before Batch F2a

| Subject | Decision |
|---|---|
| Release verdict | Stays **HOLD** |
| PHC-007, PHC-008, PHC-015 | Accepted with documented limitations |
| PHC-090 to PHC-094 | The corrections are accepted |
| PHC-088, PHC-095 | Stay open |
| "Trust All Certificates" | To be removed, in Batch F2b |
| A Pi-hole that makes itself a new certificate | Approving it again is accepted |
| Authorities the user installed | Used only where a connection asks for them |
| Clear text | Never stored anew |
| Going back to an earlier version | Not supported |
| F2a and F2b | Separate batches with separate gates. Neither is published |
| HTTP | Stays, with warnings that do not go away |

## 24 December 2026, before Batch F1

| Subject | Decision |
|---|---|
| Release verdict | Stays **HOLD** |
| PHC-014 | **Accepted** after its independent review, with the documented limitations |
| PHC-029 | **Accepted** after its independent review. It keeps the reassessed severity P1; the audit keeps P2 |
| PHC-007, PHC-008, PHC-015 | Provisionally accepted, subject to an independent review of Batch E. PHC-015 is closed only if every applicable requirement of the original finding is met |
| PHC-085, PHC-086, PHC-087 | Accepted, subject to their documented evidence |
| PHC-088 | Stays open. It has to be checked whether it affects Batch F1 |
| Batch F | Two batches. **F1:** PHC-013, the rest of PHC-023, PHC-006, PHC-010, PHC-030. **F2:** PHC-016 and PHC-017, directly after F1, subject to review and authorisation |
| Editing a connection | A change of the address or the sign-in is tried before it is saved. There is no "save anyway" unless the owner approves one. A new name alone needs no network |
| Unused group code | Removed, once it is verified that nothing uses it |
| Shared development lock | Approved in principle. The public description names no other project. Adoption in other projects needs its own authorisation |

### Still open

| Question | From | What waits for it |
|---|---|---|
| Do connections with "Trust all certificates" stop after the update until their certificate is approved? | Batch F proposal | Batch F2 only |
| The realm field: repair or remove? | Batch F proposal | PHC-021 only |
| May Pi-hole Control take the shared lock as a separate small change? | Lock plan | That change only |
| Which project adopts the lock next, and who changes it? | Lock plan | Adoption elsewhere |
| Give up at once when the lock is taken, or wait up to half an hour? | Lock plan | The default value only |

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
