# 14. Implementation roadmap

**Nothing here has started. Each phase needs approval.** Every fix ships with its regression test. Effort is for one developer and is a rough guide.

```mermaid
flowchart LR
  P0[PA-0 Baseline] --> P1[PA-1 Correctness and security] --> P2[PA-2 State and structure]
  P2 --> P3[PA-3 Tests] --> P5[PA-5 Core features] --> P7[PA-7 Advanced]
  P2 --> P4[PA-4 UI and access] --> P6[PA-6 Performance]
  P3 --> P6 --> P8[PA-8 Final readiness]
  P5 --> P8
```

PA-7 does not block release.

Standard verification for every phase, called **V** below:

```bash
./gradlew spotlessCheck detekt lintDebug jacocoTestDebugUnitTestReport :app:assembleDebug :app:assembleRelease
```

## PA-0 Baseline (1 to 2 days)

- **Objective:** trustworthy measurements before any change.
- **Findings:** PHC-018, 045.
- **Scope:** repair the coverage report, set the floor at today's figure, format tests, run CI on pull requests.
- **Not included:** app code.
- **Deliverables:** correct CI report, updated workflow.
- **Tests:** the report must contain a named Kotlin class.
- **Acceptance:** CI shows 69.9% line and 54.8% branch, within 1 point.
- **Risk:** forks must not reach signing secrets.
- **Verify:** V. **Gate:** review figures.

## PA-1 Critical correctness and security (2 to 3 weeks)

- **Objective:** no credential exposure, no wrong or silent change to a Pi-hole.
- **Depends on:** PA-0.
- **Batches, each its own review:**

| Batch | Findings | Content |
|---|---|---|
| A. Stop the harm | 001, 003, 005, 012 | Delete button, logging, disable dialog, interval |
| B. Sessions | 002, 023, 030, 009 | Per-connection renewal, SID-only update, per-instance results |
| C. Truthful data | 004, 006, 007, 008, 010, 014, 015, 027, 028, 037 | Encoding, unknown values, polling, shield, times, groups, partial failure |
| D. Secrets and TLS | 016, 017, 048, 047 | Keystore, certificate approval, HTTP warning |
| E. Form and clean-up | 013, 021, 038, 046 | Validation, realm, unused libraries, connection wording |

- **Not included:** new screens, structural clean-up.
- **Deliverables:** fixes, tests, first database migration, release note on passwords in logs.
- **Tests:** mock server with two hosts, virtual-time polling, migration from the current schema, TLS cases.
- **Acceptance:** acceptance criteria of all listed findings; no P0 or P1 open except PHC-011.
- **Risks:** migration could lose connections, so test it on a copy; new TLS rules could lock out trust-all users, so guide them.
- **Verify:** V, plus the two-container journey from document 16. **Gate:** after each batch.

## PA-2 Architecture and state (1 to 2 weeks)

- **Objective:** state that knows its instance, age and error.
- **Findings:** PHC-019, 020, 022, 024, 026, 029, 043, 044, 051, 053, 054.
- **Depends on:** PA-1 B and C.
- **Not included:** modules, frameworks, bulk removal of use cases.
- **Deliverables:** typed errors, snapshot state, one client provider, saved form state, standard navigation options.
- **Tests:** state tests from document 04, one import rule test.
- **Acceptance:** no `fetchActive()` in change use cases; no exception text on screen; form edits survive recreation.
- **Risk:** wide edits. Move one feature at a time, starting with Logs.
- **Verify:** V. **Gate:** review after the first migrated screen.

## PA-3 Testing and coverage (1 to 2 weeks)

- **Objective:** journeys in document 11 run automatically.
- **Findings:** PHC-041, 042.
- **Depends on:** PA-2.
- **Not included:** tests that only forward calls.
- **Deliverables:** UI tests on the JVM, nightly contract job, coverage floor.
- **Acceptance:** targets in document 11; three clean nightly runs.
- **Risk:** flaky emulator tests. Keep most on the JVM.
- **Verify:** V, plus the contract job. **Gate:** review of coverage and flakiness.

## PA-4 UI, design system and accessibility (1 to 2 weeks)

- **Objective:** predictable navigation, and WCAG AA for the main journeys.
- **Findings:** PHC-011, 031, 032, 033, 034, 035, 036, 050, 052.
- **Depends on:** PA-2. **PHC-011 stands alone and can move to PA-1 A.** I recommend that.
- **Not included:** a visual redesign.
- **Deliverables:** bottom bar fix, chart palette, labels, scrolling dialogs, navigation rail.
- **Tests:** behaviour table in document 05, contrast tests, screenshots at 200% and landscape.
- **Acceptance:** all rows of the table pass; one full TalkBack pass on a phone.
- **Verify:** V. **Gate:** visual review.

## PA-5 Core features (3 to 4 weeks)

- **Objective:** cover the most common web UI tasks.
- **Findings:** PHC-025, 040.
- **Scope, in order:** log paging; lists and gravity; search a domain in lists; groups; clients; system information; restart DNS; CNAME.
- **Depends on:** PA-3.
- **Not included:** DHCP and network settings.
- **Tests:** contract tests per feature on disposable instances.
- **Acceptance:** each feature has all four states, confirmations and tests.
- **Risk:** long gravity runs. Stream progress and allow leaving the screen.
- **Verify:** V, plus the contract job. **Gate:** per feature.

## PA-6 Performance and reliability (1 week)

- **Objective:** small, fast release build that copes with odd networks.
- **Findings:** PHC-039, 049, 055.
- **Depends on:** PA-3 and PA-4.
- **Deliverables:** shrinking, benchmark, dependency updates, LAN-only and VPN tests.
- **Acceptance:** targets in document 09 met on a real phone, or explained.
- **Risk:** shrinking can break serialization. Test the release APK.
- **Verify:** V, plus the smoke test on the release APK. **Gate:** measurements.

## PA-7 Advanced product (optional)

- **Objective:** value beyond the web UI.
- **Scope:** Quick Settings tile, widget, shortcuts, biometric lock, combined overview, long-term statistics, leases, Teleporter export.
- **Depends on:** PA-5. The tile needs only PA-1 and PA-2.
- **Not included:** push notifications, unless users ask.
- **Tests and acceptance:** set per feature.
- **Risk:** scope growth. Approve one item at a time. **Verify:** V. **Gate:** per item.

## PA-8 Final readiness (3 to 5 days)

- **Objective:** safe public release.
- **Findings:** PHC-056.
- **Scope:** README, licence, privacy policy, licence scan, version codes, changelog, store text, monochrome icon, backup of the signing key.
- **Depends on:** PA-1 to PA-6.
- **Tests:** upgrade from the current build with data kept.
- **Acceptance:** checklist in document 15 complete.
- **Risk:** store review of permissions. **Verify:** V, plus the full journey list. **Gate:** release decision.

## Quick wins

Each is under a day: PHC-001, 003, 005, 008, 010, 012, 014, 021, 047, and the simple form of 011.
