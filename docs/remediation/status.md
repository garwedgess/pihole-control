# Remediation status

The audit in [docs/audit](../audit/13-findings-register.md) does not change. This file records what happened to its findings since.

| | |
|---|---|
| Audited revision | `b801acf3d399fcbca0d361cd8f165f559b95af21` |
| Audit committed in | `e042473c7ad52bcdc339047884d131ff2ae723aa` |
| Work branch | `feature/audit-remediation` |
| Release verdict | **HOLD** |

For tools: [register.json](register.json). [Owner decisions](owner-decisions.md). Reviews: [Batch A](acceptance-review.md), [Batch B](batch-b-acceptance.md), [Batch C](batch-c-acceptance.md), [Batch D](batch-d-acceptance.md), [Batch E](batch-e-acceptance.md). [Batch F1](batch-f1-acceptance.md), [Batch F2a](batch-f2a-acceptance.md). Latest report: [PA-1 acceptance and consolidation](pa-1-acceptance.md). PA-2/3 is accepted by the owner, with documented limitations: [report](pa-2-3-report.md), [final acceptance](pa-2-3-acceptance.md). Current work: PA-5. Its first batch, groups and lists, waits for review: [report](pa-5-batch-1-report.md), [roadmap](pa-5-roadmap.md), [Pi-hole compatibility](pi-hole-compatibility.md).

Statuses: **Open** → **Partially resolved** (part of the finding remains) → **Implemented** (code and tests are in) → **Verified** (also seen in the running app or build) → **Accepted** (by the owner). **Deferred** means postponed on purpose.

## Findings

| ID | Severity | Finding | Status | Commit | Review |
|---|---|---|---|---|---|
| [PHC-001](../audit/13-findings-register.md#phc-001) | P0 | "Confirm" on the rule details dialog deletes the rule immediately | Accepted | `386ad2a` | Accepted by the owner with documented limitations |
| [PHC-002](../audit/13-findings-register.md#phc-002) | P0 | Expired sessions are renewed against the active instance, not the instance that returned 401 | Accepted | `72f01a0`, `5e50b14`, `cab8683` | Accepted by the owner with documented limitations |
| [PHC-003](../audit/13-findings-register.md#phc-003) | P0 | Release builds write the Pi-hole password and session ids to the system log | Accepted | `2ee1e44` | Accepted by the owner with documented limitations |
| [PHC-004](../audit/13-findings-register.md#phc-004) | P1 | Regex rules containing "+" are edited or deleted under the wrong name | Accepted | `8e76a07`, `57d420e`, `7a02571` | Accepted by the owner with documented limitations |
| [PHC-005](../audit/13-findings-register.md#phc-005) | P1 | The Disable dialog can disable blocking indefinitely or for the wrong time | Accepted | `654bb44` | Accepted by the owner |
| [PHC-006](../audit/13-findings-register.md#phc-006) | P1 | One unusual DNS query makes the whole query log unusable | Accepted | `856645b` | Accepted by the owner with documented limitations |
| [PHC-007](../audit/13-findings-register.md#phc-007) | P1 | Automatic refresh stops for good after a single failure | Accepted | `ce3d641`, `5a1c40e`, `df5d49b` | Accepted by the owner with documented limitations |
| [PHC-008](../audit/13-findings-register.md#phc-008) | P1 | An unreachable Pi-hole is shown as "blocking disabled" | Accepted | `ce3d641`, `e0b76f6` | Accepted by the owner with documented limitations |
| [PHC-009](../audit/13-findings-register.md#phc-009) | P1 | "All connections" enable/disable stops at the first failure and reports nothing | Accepted | `ad12c81`, `b1520d4`, `7c13db6` | Accepted by the owner with documented limitations; the correction ordered with it is `7c13db6` |
| [PHC-010](../audit/13-findings-register.md#phc-010) | P1 | Time labels on the "Queries over the last 24 hours" chart are wrong | Accepted | `1b94789` | Accepted by the owner with documented limitations |
| [PHC-011](../audit/13-findings-register.md#phc-011) | P1 | Bottom navigation hides on screens that do not scroll, and can disappear completely | Accepted | `2ceea32` | Accepted by the owner |
| [PHC-012](../audit/13-findings-register.md#phc-012) | P1 | The refresh interval dialog crashes on empty input and accepts 0 | Accepted | `58058ec` | Accepted by the owner |
| [PHC-013](../audit/13-findings-register.md#phc-013) | P1 | The connection form crashes on an empty port and rejects valid hosts | Accepted | `712992e` | Accepted by the owner with documented limitations |
| [PHC-014](../audit/13-findings-register.md#phc-014) | P1 | A rule can be saved with no group, so it applies to nobody | Accepted | `7a02571`, `53e5486` | Accepted by the owner with documented limitations |
| [PHC-015](../audit/13-findings-register.md#phc-015) | P1 | Offline, a newly selected instance shows the previous instance's data | Accepted | `5e50b14`, `05b3595`, `5a1c40e` | Accepted by the owner with documented limitations |
| [PHC-016](../audit/13-findings-register.md#phc-016) | P1 | Pi-hole and proxy passwords are stored in clear text | Accepted | `ccfdb68`, `af23806`, `10b0c34`, `282f911` | Accepted by the owner with documented limitations |
| [PHC-017](../audit/13-findings-register.md#phc-017) | P1 | "Trust all certificates" removes all protection from HTTPS | Accepted | `7e55729`, `50586da`, `0149076`, `e2cca29`, `7b2910c`, `9c1dd71` | Accepted by the owner with documented limitations |
| [PHC-018](../audit/13-findings-register.md#phc-018) | P1 | The coverage report measures 135 lines, so coverage is unknown to CI | Accepted | `6be73e9`, `76e2fa2` | Accepted by the owner with documented limitations |
| [PHC-019](../audit/13-findings-register.md#phc-019) | P2 | Back does not go back: Settings and tabs intercept it, and tabs stack up | Verified | `5840e8c`, `dd3428e` | PA-2/3, awaiting review |
| [PHC-020](../audit/13-findings-register.md#phc-020) | P2 | Rotation discards unsaved connection edits; process death loses all form and filter state | Verified | `768df09` | PA-2/3, awaiting review |
| [PHC-021](../audit/13-findings-register.md#phc-021) | P2 | The Basic Auth realm field edits the username | Accepted | `285d839` | Accepted by the owner |
| [PHC-022](../audit/13-findings-register.md#phc-022) | P2 | Error handling exposes raw exceptions and replaces good data | Implemented | `0dcd3d4`, `a44dad8` | PA-2/3, awaiting review |
| [PHC-023](../audit/13-findings-register.md#phc-023) | P2 | Editing a connection is unchecked, clears the session and can be overwritten | Accepted | `72f01a0`, `7bca2e4` | Accepted by the owner with documented limitations |
| [PHC-024](../audit/13-findings-register.md#phc-024) | P2 | Logs re-query on every keystroke and on unrelated sheet changes | Implemented | `ebfb5fa` | PA-2/3, awaiting review |
| [PHC-025](../audit/13-findings-register.md#phc-025) | P2 | Logs load only the newest rows and filter status after the limit | Open | – | – |
| [PHC-026](../audit/13-findings-register.md#phc-026) | P2 | Filter, search and date controls depend on the log having loaded | Verified | `ebfb5fa` | PA-2/3, awaiting review |
| [PHC-027](../audit/13-findings-register.md#phc-027) | P2 | Top-list percentages are shares of the list, not of all queries | Implemented | `454f6d1` | PA-2/3, awaiting review |
| [PHC-028](../audit/13-findings-register.md#phc-028) | P2 | Edits and bulk deletes can half-finish | Partially resolved | `8e76a07`, `7a02571`, `94193c7` | PA-2/3, awaiting review |
| [PHC-029](../audit/13-findings-register.md#phc-029) | P2 | Changes are not tied to the instance they were chosen on | Accepted | `386ad2a`, `c37e707`, `05b3595`, `7a02571` | Accepted by the owner; reassessed to **P1** |
| [PHC-030](../audit/13-findings-register.md#phc-030) | P2 | Group requests cannot renew an expired session | Accepted | `72f01a0`, `1ffe835` | Accepted by the owner |
| [PHC-031](../audit/13-findings-register.md#phc-031) | P2 | Charts are hard to tell apart and silent to TalkBack | Partially resolved | `f0eb8bd` | PA-2/3, awaiting review |
| [PHC-032](../audit/13-findings-register.md#phc-032) | P2 | Key controls have no name for screen readers | Partially resolved | `e0b76f6`, `f0eb8bd` | PA-2/3, awaiting review |
| [PHC-033](../audit/13-findings-register.md#phc-033) | P2 | Text on the summary cards and coloured labels is too faint | Open | – | – |
| [PHC-034](../audit/13-findings-register.md#phc-034) | P2 | Large text and landscape make parts of the app unusable | Implemented | `f0eb8bd` | PA-2/3, awaiting review |
| [PHC-035](../audit/13-findings-register.md#phc-035) | P2 | No layout for tablets or foldables | Open | – | – |
| [PHC-036](../audit/13-findings-register.md#phc-036) | P2 | Dark mode is misdetected with dynamic colours | Implemented | `454f6d1` | PA-2/3, awaiting review |
| [PHC-037](../audit/13-findings-register.md#phc-037) | P2 | The log date filter can be a day off | Implemented | `454f6d1` | PA-2/3, awaiting review |
| [PHC-038](../audit/13-findings-register.md#phc-038) | P2 | Unused camera and barcode libraries make up about half the app | Accepted | `8f7e669` | Accepted by the owner |
| [PHC-039](../audit/13-findings-register.md#phc-039) | P2 | Release build is not shrunk or optimised | Open | – | – |
| [PHC-040](../audit/13-findings-register.md#phc-040) | P2 | Sessions are never closed; two-factor login is not supported | Open | – | – |
| [PHC-041](../audit/13-findings-register.md#phc-041) | P2 | Local DNS, Diagnosis and the permission screen have no tests | Implemented | `7a02571`, `9e86a14`, `220e70e` | PA-2/3, awaiting review |
| [PHC-042](../audit/13-findings-register.md#phc-042) | P2 | No end-to-end, contract or screen tests | Implemented | `cfa897d`, `9e49fbc`, `8b45477` | PA-2/3, awaiting review |
| [PHC-043](../audit/13-findings-register.md#phc-043) | P2 | The domain layer depends on the presentation and data layers | Implemented | `2503142` | PA-2/3, awaiting review |
| [PHC-044](../audit/13-findings-register.md#phc-044) | P2 | Repeated code for trust selection, dialogs, selection and log enums | Implemented | `4100679` | PA-2/3, awaiting review |
| [PHC-045](../audit/13-findings-register.md#phc-045) | P2 | CI does not run on pull requests or check formatting | Accepted | `93171b2`, `973acf5` | Accepted by the owner with documented limitations |
| [PHC-046](../audit/13-findings-register.md#phc-046) | P2 | Connection status wording and delayed deletion mislead | Implemented | `b0f2fb3`, `a44dad8` | PA-2/3, awaiting review |
| [PHC-047](../audit/13-findings-register.md#phc-047) | P2 | The password field allows keyboard suggestions | Implemented | `454f6d1` | PA-2/3, awaiting review |
| [PHC-048](../audit/13-findings-register.md#phc-048) | P2 | Clear-text HTTP is allowed for every host without a warning | Verified | `7e55729` | Awaiting review |
| [PHC-049](../audit/13-findings-register.md#phc-049) | P2 | A LAN with no internet may be treated as offline | Partially resolved | `5a1c40e` | Awaiting review |
| [PHC-050](../audit/13-findings-register.md#phc-050) | P3 | Hard-coded English text, no translations | Implemented | `3648173`, `a44dad8` | PA-2/3, awaiting review |
| [PHC-051](../audit/13-findings-register.md#phc-051) | P3 | Side effects can be lost | Implemented | `eed9b9e` | PA-2/3, awaiting review |
| [PHC-052](../audit/13-findings-register.md#phc-052) | P3 | Mixed terms and message styles | Open | – | – |
| [PHC-053](../audit/13-findings-register.md#phc-053) | P3 | Unused theme sets, strings and code | Implemented | `4100679` | PA-2/3, awaiting review |
| [PHC-054](../audit/13-findings-register.md#phc-054) | P3 | Splash activity works around the platform splash | Implemented | `454f6d1`, `10015a4` | PA-2/3, awaiting review |
| [PHC-055](../audit/13-findings-register.md#phc-055) | P3 | Outdated dependencies | Open | – | – |
| [PHC-056](../audit/13-findings-register.md#phc-056) | P3 | Project housekeeping before publishing | Open | – | – |

## PHC-001

| | |
|---|---|
| Change | Rule details offers Close, Edit and Delete rule. Deleting asks first and names the rule. The rule carries its connection id, so it is deleted on the Pi-hole it was shown for. |
| Regression tests | `FilterRuleDeletionTest` (12) and changed use case, mapper and ViewModel tests. |
| Evidence | [failing before the fix](evidence/failing-before-the-fix.txt). Release APK: closing, asking and cancelling delete nothing, a double tap deletes one rule, the other Pi-hole is unchanged ([emulator journey](evidence/emulator-journey-release.txt)). |
| Limitations | None known. Adding (PHC-029) and repeated bulk deletion (PHC-062) were corrected in Batch D. |

## PHC-003

| | |
|---|---|
| Change | HTTP traffic logging is replaced by method, known path words, status and time. Exception messages are never logged. See [log-privacy.md](log-privacy.md). |
| Regression tests | `LogPrivacyTest` (8), `PrivateLogTreeTest` (4). |
| Evidence | [failing before the fix](evidence/failing-before-the-fix.txt). Release and debug APKs: no password, session id or domain in the log during good and bad logins, all main screens and an outage ([result](evidence/log-check.txt)). |
| Limitations | Android prints exception messages itself when an app crashes. Old logs are not removed. Session renewal and Basic Auth were checked on the release APK in Batch B. |

## PHC-005

| | |
|---|---|
| Change | One value holds the chosen time. Confirm works only when it is valid, and the dialog says what will happen. Indefinite must be chosen. |
| Regression tests | `DisableDurationChoiceTest` (5), `DisableBlockingTest` (12), and use case and request tests. |
| Evidence | [failing before the fix](evidence/failing-before-the-fix.txt). Release APK against the server timer ([emulator journey](evidence/emulator-journey-release.txt)). |
| Limitations | None known. A failed request is shown since `ad12c81`. |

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
| Limitations | None known. The connection form had the same unsafe parsing for the port; that is PHC-013, corrected in Batch F1. |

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
| Limitations | **Not verified on hosted CI**, because nothing was pushed. Instrumented tests are still not part of CI (PHC-042). |

## PHC-002

| | |
|---|---|
| Change | Every request belongs to one connection and renews its session there, once. See the [Batch B report](batch-b-report.md#architecture). |
| Regression tests | `SessionRenewalTest`, `ChangeDeliveryTest`, `AuthRepositoryImplTest` (3), `ConnectionDaoTest`, `PeriodicRefreshUseCaseTest`. |
| Evidence | [failing before the fix](evidence/batch-b-failing-before-the-fix.txt), [journeys on both versions](evidence/emulator-journeys-batch-b.txt). |
| Limitations | Sessions are not closed on edit or removal (PHC-040). Two-factor sign-in is not supported. |

## PHC-009

| | |
|---|---|
| Change | Each Pi-hole is changed on its own. The dialog names the targets and each result, and retries only those that did not succeed. Since `b1520d4` a retry after an unconfirmed change reads the state first. |
| Regression tests | `ChangeBlockingUseCaseTest` (8), `BlockingChangeTest` (10), `FetchBlockingTargetsUseCaseTest` (3). |
| Evidence | Probe P4; journeys C2, E and E2; [screenshot](evidence/partial-result.png). |
| Limitations | TalkBack was not tried; a test checks that results are announced. Since `7c13db6` nothing is changed when the list of Pi-holes cannot be read. |

## PHC-004

| | |
|---|---|
| Change | A rule travels as one fully encoded path segment. A change counts only when the Pi-hole confirms it. A new text or type replaces the rule. |
| Regression tests | `FilterRuleIdentityTest` (60), `FilterRuleOutcomeTest` (13), `FilterRuleManagementTest` (15). |
| Evidence | [failing before the fix](evidence/batch-c-failing-before-the-fix.txt), [server behaviour](evidence/batch-c-pihole-semantics.txt), [journeys](evidence/batch-c-journeys.txt). |
| Limitations | `.` and `..` cannot be changed in the app. PHC-079 and PHC-083. See the [review](batch-c-acceptance.md). |

## PHC-029

| | |
|---|---|
| Change | Rules, Local DNS records, diagnosis messages and logged queries carry the connection they were read from. Every change takes it. Dialogs keep it and name it. |
| Regression tests | `ManagementOwnershipTest` (22), `PeriodicRefreshUseCaseTest`, `LogsViewModelTest`. |
| Evidence | [failing before the fix](evidence/batch-d-failing-before-the-fix.txt), [journeys on both versions](evidence/batch-d-journeys.txt), [on the final code](evidence/batch-d-journeys-final.txt). |
| Severity | The audit said P2, and that stays in the register. After reproduction the owner reassessed it to **P1**: a rule lost its groups, and a rule was created on another Pi-hole, with ordinary taps. |
| Limitations | None known. See the [Batch D report](batch-d-report.md#phc-029). |

## PHC-014

| | |
|---|---|
| Change | The form offers the groups of the rule's own Pi-hole, waits for them and needs at least one for a new choice. If they cannot be loaded, a rule keeps the ones it has. A rule saved without its groups is reported. |
| Regression tests | `RuleGroupsTest` (17), `FilterRuleFormDialogTest`, `FilterRuleOutcomeTest`. |
| Evidence | [Server behaviour](evidence/batch-d-pihole-semantics.txt), [journeys C and F](evidence/batch-d-journeys.txt), [screenshot](evidence/group-removed-after.png). |
| Limitations | Pi-hole itself saves the rule before it checks the groups. |

## PHC-007

| | |
|---|---|
| Change | A failure never ends the refreshing. It makes the wait longer, up to a minute, and a refused password waits for the user. Retry ends every wait. See the [Batch E report](batch-e-report.md#polling) and the [inventory](polling-inventory.md). |
| Regression tests | `PeriodicRefreshUseCaseTest`, `RefreshTimingTest`, `RefreshFailureTest`, `StatusPollingTest`. |
| Evidence | [Failing on the old code](evidence/batch-e-failing-before.txt), journeys on the [old](evidence/batch-e-journeys-before.txt) and [new](evidence/batch-e-journeys.txt) app. |
| Limitations | If only the Wi-Fi returns while mobile data was there all the time, the app notices with its next attempt, at most 60 s later. |

## PHC-008

| | |
|---|---|
| Change | The shield is green or red only for a recent answer of the Pi-hole. Everything else is grey with its reason, and changing blocking then names both changes. |
| Regression tests | `BlockingIndicatorTest`, `BlockingShieldTest`, `UnconfirmedBlockingTest`, `StatusPollingTest`. |
| Evidence | The same files, and screenshots [before](evidence/shield-unreachable-before.png) and [after](evidence/shield-unreachable-after.png). |
| Limitations | TalkBack was not tried; the texts it reads are tested. |

## PHC-015

| | |
|---|---|
| Change | Batch D: data belongs to its Pi-hole. Batch E: data that is old or could not be read again stays, and says when it was last updated. |
| Regression tests | `DataFreshnessTest`, `RefreshStatusTest`, `DataFreshnessNoteTest`, `RefreshOnRequestTest`, `ManagementOwnershipTest`. |
| Evidence | Journeys C and D. |
| Limitations | Nothing is saved on the phone, so after a restart without the Pi-hole there is nothing to show. |

## PHC-006

| | |
|---|---|
| Change | The text of the Pi-hole is kept for types, statuses, replies and DNSSEC. Unknown values are shown as such, and an unreadable entry is left out and counted. |
| Regression tests | `QueryLogCompatibilityTest`, `LogEntryLabelsTest`, `QueryTypeMapperTest`, `LogsViewModelTest`. |
| Evidence | [Failing before](evidence/batch-f1-failing-before.txt). Release APK: 22 kinds of query from a real Pi-hole; the old app fails with one of them ([journey D](evidence/batch-f1-journeys.txt)). |
| Limitations | A status that no Pi-hole sends yet was made by a proxy, not by a Pi-hole. A new status that means "blocked" is shown as unknown until the app knows it. |

## PHC-010

| | |
|---|---|
| Change | Times stay in seconds from the answer to the label. One function writes them for both charts, axis and tooltip, in the time zone and format of the phone. |
| Regression tests | `ClockFormatTest`, `ChartTimelineTest`, and three tests that had expected the wrong value. |
| Evidence | [Failing before](evidence/batch-f1-failing-before.txt), [journey E](evidence/batch-f1-journeys.txt), screenshots [before](evidence/chart-utc-before.png) and [after](evidence/chart-utc-after.png). |
| Limitations | The changes of the clock in spring and autumn were checked in tests only. |

## PHC-013

| | |
|---|---|
| Change | The form holds what was typed. One validation makes a connection or a list of problems of it, and only a valid one can be saved. |
| Regression tests | `ConnectionInputTest`, `ModifyConnectionScreenTest`, `ModifyConnectionViewModelTest`. |
| Evidence | [Failing before](evidence/batch-f1-failing-before.txt), [journeys A and B](evidence/batch-f1-journeys.txt). |
| Limitations | IPv6 was tried on the loopback address of the emulator only. Addresses with a zone (`%wlan0`) are refused. |

## PHC-023

| | |
|---|---|
| Change | A new or changed connection signs in and reads the status before it is saved. If that fails, nothing is changed. Batch B: renewal writes only the session. |
| Regression tests | `SaveConnectionTest` (14), `ConnectionDaoTest`. |
| Evidence | [Failing before](evidence/batch-f1-failing-before.txt), [journey C](evidence/batch-f1-journeys.txt). |
| Limitations | A Pi-hole that is switched off cannot be saved ([question for the owner](batch-f1-report.md#saving-a-pi-hole-that-is-switched-off)). |

## PHC-030

| | |
|---|---|
| Change | Group requests renew their session (Batch B). Updating and deleting groups, which nothing used and which could not have worked, is removed. |
| Regression tests | `RuleGroupsTest`, `ManagementOwnershipTest`, `FilterRuleOutcomeTest` cover what is left. |
| Evidence | [Journeys F and G](evidence/batch-f1-journeys.txt). |
| Limitations | Groups cannot be managed in the app ([feature completeness](feature-completeness.md)). |

## PHC-016

| | |
|---|---|
| Change | Passwords of the Pi-hole and of a proxy, and sessions, are encrypted with a key in the Android Keystore. Earlier clear text is converted at the first start and removed from the database file. See the [Batch F2a report](batch-f2a-report.md#phc-016-saved-passwords). |
| Regression tests | `SecretCipherTest`, `AndroidKeystoreKeysTest`, `StoredPasswordUpgradeTest`, `UnusableCredentialsTest`, `BackupRulesTest`, and `AndroidKeystoreSecretsTest` on the emulator. |
| Evidence | [Upgrade and failure journeys](evidence/batch-f2a-journeys.txt) from the published revision to the release build. |
| Limitations | A password that could not be converted stays in clear text, unused, until it is converted or deleted. Nothing is claimed about copies made earlier. Android 7 and physical phones were not tried. |

## PHC-021

| | |
|---|---|
| Change | The realm field is removed. It had only ever overwritten the user name. |
| Regression tests | `ModifyConnectionScreenTest`. |
| Evidence | A reverse proxy with its own sign-in in front of a Pi-hole ([journeys](evidence/batch-f2a-journeys.txt)). |
| Limitations | One proxy (Caddy) over HTTP. |

## PHC-059

| | |
|---|---|
| Change | The app keeps no HTTP cache, and removes the one of earlier versions. |
| Regression tests | `NoDiskCacheTest`. |
| Evidence | No HTTP cache files in the app's cache directories after a fresh install and the connection journeys. |
| Limitations | Removal of an earlier cache is covered by the test only, not seen on a device. Removing files does not show that no copy remains in storage. |

## Partially resolved

| ID | Done | Remaining |
|---|---|---|
| PHC-022 | Network errors have plain texts. Refreshing keeps good data and says why it failed in plain words. The connection form does too | Implemented (`0dcd3d4`, `a44dad8`) |
| PHC-024 | Opening the filter sheet or its sections asks nothing; leaving Logs leaves nothing behind | Implemented (`ebfb5fa`) |
| PHC-028 | The original is deleted only after the new rule is confirmed; each step is reported | Partially resolved (`8e76a07`, `7a02571`, `94193c7`) |
| PHC-032 | The shield says its state in words | Partially resolved (`e0b76f6`, `f0eb8bd`) |
| PHC-041 | Local DNS and Diagnosis: changes, failures and dialogs | Implemented (`7a02571`, `9e86a14`, `220e70e`) |
| PHC-049 | Refreshing does not depend on what Android says about the network | The banner still says there is no network |
| PHC-020 | Rotation keeps what was typed in the connection form | Verified (`768df09`) |

## Found during remediation

Not in the audit. Not fixed unless a commit is named. Severities are proposals.

| ID | Severity | Finding | Status |
|---|---|---|---|
| PHC-057 | P3 | `ktor-client-android` is packaged but never used | Implemented (`454f6d1`) |
| PHC-058 | P3 | The manifest overrides a library, `co.yml.charts.components`, that is no longer a dependency | Implemented (`454f6d1`) |
| PHC-059 | P3 | Several HTTP clients open the same cache folder. OkHttp expects one owner. No response was found in it | Verified in `81128bc`, awaiting review |
| PHC-060 | P3 | One `LogsViewModelTest` case can time out on an overloaded machine. Ten runs in a row passed; the app is not at fault | Implemented (`220e70e`) |
| PHC-061 | P2 | Two identical Local DNS records crash the screen, and Android logs the record | Verified (`2e0b09e`) |
| PHC-062 | P3 | A bulk deletion can be started again while the first is running | Implemented (`7a02571`) |
| PHC-063 | P3 | Retrying a bulk deletion that partly failed always reports failure | Implemented (`7a02571`) |
| PHC-064 | P3 | Any 200 answer to a deletion counts as removed | Accepted (`8e76a07`) |
| PHC-065 | P3 | Classes could vanish from the coverage report without failing the build | Implemented (`76e2fa2`) |
| PHC-066 | P3 | The coverage exclusions still hide a little logic | Implemented (`220e70e`) |
| PHC-067 | P2 | A change can be sent up to three times when its answer is lost | Verified (`72f01a0`) |
| PHC-068 | P2 | A redirect hands the session and request to another server | Implemented (`72f01a0`) |
| PHC-069 | P2 | A change on a connection that the Pi-hole had closed while idle fails, although it never arrived | Accepted (`cab8683`) |
| PHC-070 | P2 | Retrying an unconfirmed change of blocking makes it again and restarts the timer | Accepted (`b1520d4`, `6e11654`) |
| PHC-071 | P3 | Local DNS and Diagnosis never sign in again after a refused password | Accepted (`cab8683`) |
| PHC-072 | P3 | A change is repeated when a proxy answers 503 with Retry-After | Accepted (`cab8683`) |
| PHC-073 | P3 | Adding a connection accepts a sign-in without a usable session | Accepted (`cab8683`) |
| PHC-074 | P3 | A refused password stays in memory after its connection was removed | Accepted (`cab8683`) |
| PHC-075 | P2 | Changing the text of a rule reports success and changes nothing | Accepted (`8e76a07`, `7a02571`) |
| PHC-076 | P2 | A change refused inside a successful answer counts as made; a replacement could then delete the original | Accepted (`8e76a07`, `7a02571`) |
| PHC-077 | P2 | A confirmation that names another rule counts as success | Implemented (`7a02571`) |
| PHC-078 | P2 | A rule saved without its groups is reported as refused | Verified (`7a02571`) |
| PHC-079 | P3 | Changing a rule that was deleted elsewhere creates it again | Partially resolved (`7a02571`) |
| PHC-080 | P3 | Replacing the rule "." or ".." adds the new rule and cannot remove the old one | Implemented (`7a02571`) |
| PHC-081 | P3 | A replacement can stop half way, and claims more than is known about the old rule | Implemented (`7a02571`) |
| PHC-082 | P3 | A removed connection still takes requests until Undo is gone, and a refused sign-in can stick to an edited one | Implemented (`6e11654`) |
| PHC-083 | P3 | A proxy that rewrites paths can turn a deletion into the deletion of another rule, unnoticed | Open |
| PHC-084 | P3 | Pi-hole renumbers diagnosis messages, so the number in an old list can be out of date when a message is dismissed | Implemented (`94193c7`) |
| PHC-085 | P2 | A rule whose groups were deleted after it was shown is saved without any group, and reported as saved | Implemented (`53e5486`) |
| PHC-086 | P3 | A rule that was saved in part is recognised only by one wording, and called "not added" when the form was closed | Implemented (`53e5486`) |
| PHC-087 | P3 | Renaming a connection leaves the selection behind, and the next bulk action counts rules twice | Implemented (`53e5486`) |
| PHC-088 | P3 | The result of a change is lost when the user opens another tab before it arrives | Implemented (`eed9b9e`) |
| PHC-089 | P3 | A message that was swiped away hides every later one | Implemented (`5a1c40e`) |
| PHC-090 | P3 | A refusal by a proxy that would end by itself stops polling until the user acts | Accepted by the owner |
| PHC-091 | P3 | After an outage the shield can stay grey up to 20 s longer than Home | Accepted by the owner |
| PHC-092 | P3 | Local DNS and Diagnosis can show Loading for ever when a refresh fails during the first load | Accepted by the owner |
| PHC-093 | P3 | Retry on Local DNS and Diagnosis does not wake the shield, and opening them repeats a refused sign-in | Accepted by the owner |
| PHC-094 | P3 | Home is drawn more often than needed | Accepted by the owner |
| PHC-095 | P3 | Going back to Home can show the previous Pi-hole's numbers for some milliseconds | Implemented (`c980104`) |
| PHC-096 | P3 | When a tested connection cannot be written to the database, the message says it could not be tested | Implemented (`0dcd3d4`) |
| PHC-097 | P3 | One row that cannot be decoded hid every connection while passwords were being converted | Verified (`282f911`, `e043978`). Reviewed again: accepted with a documented limitation (PHC-112) |
| PHC-098 | P3 | A key of the key store that exists but cannot be used is never replaced, so no password can be saved again | Open |
| PHC-099 | P3 | A session that could not be stored stayed open on the Pi-hole | Verified (`c883847`) |
| PHC-100 | P3 | While the key store did not answer, the app said that the connection had been changed | Verified (`e043978`) |
| PHC-101 | P3 | A save that had happened was reported as failed when the cleanup check after it failed | Verified (`e043978`) |
| PHC-102 | P3 | Deleting an old clear-text password leaves an empty password, without a confirmation or a note | Implemented (`b0f2fb3`) |
| PHC-103 | P2 | A redirect from HTTPS to HTTP on the same port, or to another path of the same server, was followed with the session | Verified (`50586da`, `7b2910c`) |
| PHC-104 | P3 | A redirect that the app refuses is reported as "nothing answers at this address" | Verified (`7b2910c`) |
| PHC-105 | P2 | A redirect to another server was followed when it carried two Location headers or used ws or wss | Implemented (`7b2910c`) |
| PHC-106 | P2 | Removing an installed authority did not stop open and resumed connections that relied on it | Implemented (`7b2910c`) |
| PHC-107 | P3 | Looking at a certificate could give its verdict about another certificate than the one shown | Implemented (`7b2910c`) |
| PHC-108 | P3 | A request with an old copy of a connection could create an approved client after the approval was forgotten | Implemented (`7b2910c`) |
| PHC-109 | P3 | A request holding a replaced client was cancelled, which silently stops polling | Implemented (`9c1dd71`) |
| PHC-110 | P2 | With a damaged row, "All connections" changed the other Pi-holes and reported success | Verified (`23ddf77`) |
| PHC-111 | P3 | After a failed deletion of an old clear-text password, "Retry" saves the form instead | Implemented (`b0f2fb3`) |
| PHC-112 | P3 | A damaged row cannot be seen or removed; deleting the selected connection may select it | Verified (`b6537f3`, `a44dad8`) |
| PHC-113 | P3 | The certificate dialog does not say that the name is ignored, and its openssl advice is wrong behind a reverse proxy | Implemented (`454f6d1`) |
| PHC-114 | P3 | On Android 7.0 the app cannot connect over HTTPS to a Pi-hole's own certificate | Open. Platform limitation |
| PHC-115 | P2 | A client filter chosen on one Pi-hole was saved for, and asked of, another one | Implemented (`a44dad8`) |
| PHC-116 | P3 | A failed removal of damaged connections was not reported | Implemented (`a44dad8`) |
| PHC-117 | P3 | The first connection could be asked for again after the screen was made again | Implemented (`a44dad8`) |
| PHC-118 | P3 | Back on the first-connection screen led nowhere | Verified (`dd3428e`) |
| PHC-119 | P3 | Pictures on empty and failed screens were read aloud as untranslated words | Implemented (`bc51a6d`) |
