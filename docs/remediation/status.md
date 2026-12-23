# Remediation status

The audit in [docs/audit](../audit/13-findings-register.md) does not change. This file records what happened to its findings since.

| | |
|---|---|
| Audited revision | `b801acf3d399fcbca0d361cd8f165f559b95af21` |
| Audit committed in | `e042473c7ad52bcdc339047884d131ff2ae723aa` |
| Work branch | `feature/audit-remediation` |
| Release verdict | **HOLD** |

Statuses: **Open** → **In progress** → **Implemented** (code and tests are in) → **Verified** (also seen in the running app or build) → **Accepted** (by the owner). **Deferred** means postponed on purpose.

## Findings

| ID | Severity | Finding | Status | Commit | Review |
|---|---|---|---|---|---|
| [PHC-001](../audit/13-findings-register.md#phc-001) | P0 | "Confirm" on the rule details dialog deletes the rule immediately | Verified | `386ad2a` | Awaiting review |
| [PHC-002](../audit/13-findings-register.md#phc-002) | P0 | Expired sessions are renewed against the active instance, not the instance that returned 401 | Open | – | – |
| [PHC-003](../audit/13-findings-register.md#phc-003) | P0 | Release builds write the Pi-hole password and session ids to the system log | Verified | `2ee1e44` | Awaiting review |
| [PHC-004](../audit/13-findings-register.md#phc-004) | P1 | Regex rules containing "+" are edited or deleted under the wrong name | Open | – | – |
| [PHC-005](../audit/13-findings-register.md#phc-005) | P1 | The Disable dialog can disable blocking indefinitely or for the wrong time | Verified | `654bb44` | Awaiting review |
| [PHC-006](../audit/13-findings-register.md#phc-006) | P1 | One unusual DNS query makes the whole query log unusable | Open | – | – |
| [PHC-007](../audit/13-findings-register.md#phc-007) | P1 | Automatic refresh stops for good after a single failure | Open | – | – |
| [PHC-008](../audit/13-findings-register.md#phc-008) | P1 | An unreachable Pi-hole is shown as "blocking disabled" | Open | – | – |
| [PHC-009](../audit/13-findings-register.md#phc-009) | P1 | "All connections" enable/disable stops at the first failure and reports nothing | Open | – | – |
| [PHC-010](../audit/13-findings-register.md#phc-010) | P1 | Time labels on the "Queries over the last 24 hours" chart are wrong | Open | – | – |
| [PHC-011](../audit/13-findings-register.md#phc-011) | P1 | Bottom navigation hides on screens that do not scroll, and can disappear completely | Verified | `2ceea32` | Awaiting review |
| [PHC-012](../audit/13-findings-register.md#phc-012) | P1 | The refresh interval dialog crashes on empty input and accepts 0 | Verified | `58058ec` | Awaiting review |
| [PHC-013](../audit/13-findings-register.md#phc-013) | P1 | The connection form crashes on an empty port and rejects valid hosts | Open | – | – |
| [PHC-014](../audit/13-findings-register.md#phc-014) | P1 | A rule can be saved with no group, so it applies to nobody | Open | – | – |
| [PHC-015](../audit/13-findings-register.md#phc-015) | P1 | Offline, a newly selected instance shows the previous instance's data | Open | – | – |
| [PHC-016](../audit/13-findings-register.md#phc-016) | P1 | Pi-hole and proxy passwords are stored in clear text | Open | – | – |
| [PHC-017](../audit/13-findings-register.md#phc-017) | P1 | "Trust all certificates" removes all protection from HTTPS | Open | – | – |
| [PHC-018](../audit/13-findings-register.md#phc-018) | P1 | The coverage report measures 135 lines, so coverage is unknown to CI | Verified | `6be73e9` | Awaiting review |
| [PHC-019](../audit/13-findings-register.md#phc-019) | P2 | Back does not go back: Settings and tabs intercept it, and tabs stack up | Open | – | – |
| [PHC-020](../audit/13-findings-register.md#phc-020) | P2 | Rotation discards unsaved connection edits; process death loses all form and filter state | Open | – | – |
| [PHC-021](../audit/13-findings-register.md#phc-021) | P2 | The Basic Auth realm field edits the username | Open | – | – |
| [PHC-022](../audit/13-findings-register.md#phc-022) | P2 | Error handling exposes raw exceptions and replaces good data | Open | – | – |
| [PHC-023](../audit/13-findings-register.md#phc-023) | P2 | Editing a connection is unchecked, clears the session and can be overwritten | Open | – | – |
| [PHC-024](../audit/13-findings-register.md#phc-024) | P2 | Logs re-query on every keystroke and on unrelated sheet changes | Open | – | – |
| [PHC-025](../audit/13-findings-register.md#phc-025) | P2 | Logs load only the newest rows and filter status after the limit | Open | – | – |
| [PHC-026](../audit/13-findings-register.md#phc-026) | P2 | Filter, search and date controls depend on the log having loaded | Open | – | – |
| [PHC-027](../audit/13-findings-register.md#phc-027) | P2 | Top-list percentages are shares of the list, not of all queries | Open | – | – |
| [PHC-028](../audit/13-findings-register.md#phc-028) | P2 | Edits and bulk deletes can half-finish | Open | – | – |
| [PHC-029](../audit/13-findings-register.md#phc-029) | P2 | Changes are not tied to the instance they were chosen on | Open | – | – |
| [PHC-030](../audit/13-findings-register.md#phc-030) | P2 | Group requests cannot renew an expired session | Open | – | – |
| [PHC-031](../audit/13-findings-register.md#phc-031) | P2 | Charts are hard to tell apart and silent to TalkBack | Open | – | – |
| [PHC-032](../audit/13-findings-register.md#phc-032) | P2 | Key controls have no name for screen readers | Open | – | – |
| [PHC-033](../audit/13-findings-register.md#phc-033) | P2 | Text on the summary cards and coloured labels is too faint | Open | – | – |
| [PHC-034](../audit/13-findings-register.md#phc-034) | P2 | Large text and landscape make parts of the app unusable | Open | – | – |
| [PHC-035](../audit/13-findings-register.md#phc-035) | P2 | No layout for tablets or foldables | Open | – | – |
| [PHC-036](../audit/13-findings-register.md#phc-036) | P2 | Dark mode is misdetected with dynamic colours | Open | – | – |
| [PHC-037](../audit/13-findings-register.md#phc-037) | P2 | The log date filter can be a day off | Open | – | – |
| [PHC-038](../audit/13-findings-register.md#phc-038) | P2 | Unused camera and barcode libraries make up about half the app | Verified | `8f7e669` | Awaiting review |
| [PHC-039](../audit/13-findings-register.md#phc-039) | P2 | Release build is not shrunk or optimised | Open | – | – |
| [PHC-040](../audit/13-findings-register.md#phc-040) | P2 | Sessions are never closed; two-factor login is not supported | Open | – | – |
| [PHC-041](../audit/13-findings-register.md#phc-041) | P2 | Local DNS, Diagnosis and the permission screen have no tests | Open | – | – |
| [PHC-042](../audit/13-findings-register.md#phc-042) | P2 | No end-to-end, contract or screen tests | Open | – | – |
| [PHC-043](../audit/13-findings-register.md#phc-043) | P2 | The domain layer depends on the presentation and data layers | Open | – | – |
| [PHC-044](../audit/13-findings-register.md#phc-044) | P2 | Repeated code for trust selection, dialogs, selection and log enums | Open | – | – |
| [PHC-045](../audit/13-findings-register.md#phc-045) | P2 | CI does not run on pull requests or check formatting | Implemented | `93171b2`, `973acf5` | Awaiting review |
| [PHC-046](../audit/13-findings-register.md#phc-046) | P2 | Connection status wording and delayed deletion mislead | Open | – | – |
| [PHC-047](../audit/13-findings-register.md#phc-047) | P2 | The password field allows keyboard suggestions | Open | – | – |
| [PHC-048](../audit/13-findings-register.md#phc-048) | P2 | Clear-text HTTP is allowed for every host without a warning | Open | – | – |
| [PHC-049](../audit/13-findings-register.md#phc-049) | P2 | A LAN with no internet may be treated as offline | Open | – | – |
| [PHC-050](../audit/13-findings-register.md#phc-050) | P3 | Hard-coded English text, no translations | Open | – | – |
| [PHC-051](../audit/13-findings-register.md#phc-051) | P3 | Side effects can be lost | Open | – | – |
| [PHC-052](../audit/13-findings-register.md#phc-052) | P3 | Mixed terms and message styles | Open | – | – |
| [PHC-053](../audit/13-findings-register.md#phc-053) | P3 | Unused theme sets, strings and code | Open | – | – |
| [PHC-054](../audit/13-findings-register.md#phc-054) | P3 | Splash activity works around the platform splash | Open | – | – |
| [PHC-055](../audit/13-findings-register.md#phc-055) | P3 | Outdated dependencies | Open | – | – |
| [PHC-056](../audit/13-findings-register.md#phc-056) | P3 | Project housekeeping before publishing | Open | – | – |

## PHC-001

| | |
|---|---|
| Change | Rule details offers Close, Edit and Delete rule. Deleting asks first and names the rule. The rule carries its connection id, so it is deleted on the Pi-hole it was shown for. |
| Regression tests | `FilterRuleDeletionTest` (12) and changed use case, mapper and ViewModel tests. |
| Evidence | [failing before the fix](evidence/failing-before-the-fix.txt). Release APK: closing, asking and cancelling delete nothing, a double tap deletes one rule, the other Pi-hole is unchanged ([emulator journey](evidence/emulator-journey-release.txt)). |
| Limitations | Rules containing `+` can still address another rule (PHC-004). Adding and editing still use the active connection (PHC-029). |

## PHC-003

| | |
|---|---|
| Change | HTTP traffic logging is replaced by method, known path words, status and time. Exception messages are never logged. See [log-privacy.md](log-privacy.md). |
| Regression tests | `LogPrivacyTest` (8), `PrivateLogTreeTest` (4). |
| Evidence | [failing before the fix](evidence/failing-before-the-fix.txt). Release and debug APKs: no password, session id or domain in the log during good and bad logins, all main screens and an outage ([result](evidence/log-check.txt)). |
| Limitations | Android prints exception messages itself when an app crashes. Old logs are not removed. Session renewal and Basic Auth were checked in unit tests only. |

## PHC-005

| | |
|---|---|
| Change | One value holds the chosen time. Confirm works only when it is valid, and the dialog says what will happen. Indefinite must be chosen. |
| Regression tests | `DisableDurationChoiceTest` (5), `DisableBlockingTest` (12), and use case and request tests. |
| Evidence | [failing before the fix](evidence/failing-before-the-fix.txt). Release APK against the server timer ([emulator journey](evidence/emulator-journey-release.txt)). |
| Limitations | A failed request is still only logged, not shown (PHC-009). |

## PHC-011

| | |
|---|---|
| Change | The bottom bar is always visible on main screens. The scroll mechanism is removed. |
| Regression tests | `AppScaffoldTest` (8). |
| Evidence | 7 of the 8 tests fail with the old mechanism ([failing before the fix](evidence/failing-before-the-fix.txt)). Release APK: visible on every main screen, after swipes, in landscape and after sub-screens ([emulator journey](evidence/emulator-journey-release.txt)). |
| Limitations | Settings, Connections, Local DNS and Diagnosis hide the bar on purpose and have a back arrow. Back behaviour is PHC-019. |

## PHC-012

| | |
|---|---|
| Change | The interval accepts whole seconds from 1 to 60. Other input cannot be confirmed or saved, and an invalid saved value is read as 5 seconds. |
| Regression tests | `RefreshIntervalTest` (3), `RefreshIntervalDialogTest` (6), repository tests (2 new, 2 corrected). |
| Evidence | [failing before the fix](evidence/failing-before-the-fix.txt). Release APK: empty, 0 and 61 refused, cancel keeps 5, 60 saved, no crash ([emulator journey](evidence/emulator-journey-release.txt)). |
| Limitations | The connection form has the same unsafe parsing for the port (PHC-013). |

## PHC-018

| | |
|---|---|
| Change | The report takes classes from AGP instead of a fixed folder, exclusions are reviewed one by one, and minimums are enforced. See [coverage.md](coverage.md). |
| Regression tests | `coverageVerification` fails when classes disappear or a layer drops. Tried with values that cannot be met. |
| Evidence | Raw 12,767 lines and eligible 6,087 lines instead of 135. Eight files compared with the source. |
| Limitations | The hosted workflow has not run. |

## PHC-038

| | |
|---|---|
| Change | ML Kit, CameraX, the camera permission and the leftover scanner strings are removed. |
| Regression tests | None: nothing used them. The full suite passes. |
| Evidence | Release APK 42.25 MB to 16.69 MB. The merged release manifest has no camera, ML Kit, Firebase or Google Play services entries. See the [Batch A report](batch-a-report.md#apk-and-dependencies). |
| Limitations | The APK is still not shrunk (PHC-039). |

## PHC-045

| | |
|---|---|
| Change | The workflow runs on pull requests, checks formatting and verifies coverage. The signing key and APK uploads are limited to pushes and manual runs. |
| Regression tests | None: workflow configuration. actionlint passes. |
| Evidence | The same Gradle commands pass locally. |
| Limitations | The hosted workflow has not run, because nothing was pushed. Instrumented tests are still not part of CI (PHC-042). |

## Found during remediation

Not in the audit. Not fixed unless a commit is named.

| ID | Severity (proposed) | Finding | Status |
|---|---|---|---|
| PHC-057 | P3 | `ktor-client-android` is packaged but never used | Open |
| PHC-058 | P3 | The manifest overrides a library, `co.yml.charts.components`, that is no longer a dependency | Open |
| PHC-059 | P3 | Four HTTP clients open the same cache folder. OkHttp expects one owner. No response was found in it, so the cache seems to do nothing | Open |
| PHC-060 | P3 | One existing `LogsViewModelTest` case timed out once while the build machine was overloaded. It passed in every later run | Open |
