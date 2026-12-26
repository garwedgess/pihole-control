# Feature completeness since the audit

The [matrix of the audit](../audit/06-feature-completeness.md) does not change. These rows are different now. Rows that are not listed are as the audit describes them.

| Feature | Audit | Now | Since | Still missing |
|---|---|---|---|---|
| Add, edit, remove, switch a Pi-hole | Partially implemented | Partially implemented | F1 (PHC-013, 023) | Two-factor sign-in (PHC-040), saving a Pi-hole that is switched off ([question](batch-f1-report.md#decisions-for-the-owner)), a draft that survives when Android ends the app (PHC-020), the realm field (PHC-021) |
| Enable and disable blocking, time left | Partially implemented, missing | Complete | A, E (PHC-005, 008) | – |
| All Pi-holes at once | Broken | Complete | B, C (PHC-002, 009) | – |
| Query log: view, search, filter | Broken by some queries | Partially implemented | F1 (PHC-006) | More than the newest entries (PHC-025), filters before the log has loaded (PHC-026) |
| Chart of the last 24 hours | Wrong times | Complete | F1 (PHC-010) | Colours and screen readers (PHC-031) |
| Rules: exact, regex, allow, deny | Partially implemented | Complete, with [limits](batch-c-acceptance.md) | C, D (PHC-001, 004) | – |
| Assign a rule to groups | Partially implemented | Complete | D (PHC-014) | – |
| **Manage groups** | **Missing**, with unused and faulty code | **Missing**, without that code | F1 (PHC-030) | **Everything:** create, rename, switch off, delete. Planned for PA-5 |

**PHC-030 is about the faulty code, not about the feature.** The app can read groups and assign rules to them. It could never change a group, because no
screen called that code, and the code would not have worked: it sent POST where Pi-hole expects PUT, and names were not encoded. Whoever builds group management starts from the
Pi-hole's own API description and a real Pi-hole, not from what was removed.
