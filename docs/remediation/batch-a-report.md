# PA-0 and PA-1 Batch A report

**Verdict: HOLD.** PHC-002 (P0) and eleven P1 findings are open.

Code state: `8f7e669` on `feature/audit-remediation`, from `b801acf`. Not pushed. Findings one by one: [status.md](status.md).

## Results

| Finding | Before | Now | Commit |
|---|---|---|---|
| PHC-018, 045 | Coverage read 135 generated lines; no checks on pull requests | True coverage with minimums; pull requests checked | `6be73e9`, `93171b2` |
| PHC-001 | Confirm in rule details deleted the rule | Delete is a separate, confirmed action | `386ad2a` |
| PHC-003 | Passwords, sessions and domains in the log | None found in release or debug | `2ee1e44` |
| PHC-005 | Wrong or endless disable time | Only the time shown is sent | `654bb44` |
| PHC-011 | Bottom bar could disappear for good | Always there on main screens | `2ceea32` |
| PHC-012 | Empty input crashed; 0 accepted | 1 to 60 seconds only | `58058ec` |
| PHC-038 | Unused camera libraries | Removed | `8f7e669` |

## Causes and decisions

- **PHC-001.** One dialog component used the same buttons for viewing and deleting. Rules now carry the id of their Pi-hole, because the use case looked up whichever was active. Local DNS and Diagnosis dialogs were reviewed and already ask first.
- **PHC-003.** Two loggers printed all traffic, and the log tree was planted in every build. Filtering secrets out was rejected: a new field would leak by default. The app now logs only named, harmless facts.
- **PHC-005.** The preset and the custom time were stored apart, and the custom one won even when empty. One value replaces both. Confirm sends that value, and the text above it is made from the same value.
- **PHC-011.** The bar moved with scroll distance. Hiding it gave the page more room, so a page that was slightly too long no longer scrolled and could not bring it back. Always showing it removes the fault, and the scroll code with it. The cost is one bar height of content.
- **PHC-012.** Text was parsed without a check. One `RefreshInterval` type now holds the limits for the dialog and for storage.

## Tests

| | |
|---|---|
| Unit tests before | 483 |
| New | 62 |
| Unit tests now | **545: 545 pass, 0 fail, 0 skipped** |
| Instrumented tests | 4 of 4 pass on Android 15 |
| Removed without replacement | 0 |

**Replaced, same case with a new expectation (4):** two in `DisableAdBlockingConditionalUseCaseTest` and one in `RemoveFilterRuleUseCaseTest` expected the active connection where the shown one is right; one in `SettingsViewModelTest` used an event that no longer exists. **Corrected (2):** `SettingsRepositoryImplTest` saved 30 and 60 milliseconds as if they were seconds.

**Shown to fail first:** seven probes on the untouched audited code, all seven fail ([output](evidence/failing-before-the-fix.txt), [source](evidence/OriginalDefectProbe.kt.txt)). The new classes do not exist there, so the probes test the same behaviour through the old ones. For PHC-011 the old mechanism was put into the new screen frame: 7 of 8 tests fail. The eighth checks recreation, which was never broken.

**Flaky:** one existing `LogsViewModelTest` case timed out once under heavy load on the build machine (PHC-060).

**Now protected:** nothing is deleted by viewing, closing or cancelling; deletion goes to the right Pi-hole once; the disable time sent is the one shown; intervals stay in range; no secret reaches the log; navigation stays reachable.

**Not protected:** sessions with two Pi-holes, recovery after an outage, chart times, the connection form, Local DNS and Diagnosis screens. Coverage figures: [coverage.md](coverage.md).

## Commands

| Command | Result |
|---|---|
| `./gradlew --continue rawCoverageReport coverageVerification spotlessCheck detekt lintDebug` | Pass; lint 0 errors, 93 warnings |
| `./gradlew assembleRelease assembleDebug assembleDebugAndroidTest` | Pass |
| `am instrument` with the debug APK | 4 of 4 pass |
| Emulator journey, release APK, two disposable Pi-holes | All checks pass ([output](evidence/emulator-journey-release.txt)) |
| Log search, release and debug APK | 0 markers ([output](evidence/log-check.txt)) |

The release APK was signed with a throwaway key. Two script faults interrupted the journey and were corrected: it opened the allow list instead of the deny list, and it typed before the field was ready. The output joins the completed sections. No live Pi-hole was used.

| Before | After |
|---|---|
| ![Bar missing on Clients](evidence/nav-before.png) | ![Bar present](evidence/nav-after.png) |

Also: [rule details](evidence/rule-details.png), [delete confirmation](evidence/rule-delete-confirmation.png), [no time chosen](evidence/disable-no-choice.png), [invalid time](evidence/disable-invalid-time.png), [invalid interval](evidence/interval-invalid.png).

## APK and dependencies

Same build, same four ABIs. "Before" is the commit before the removal, so the figures show only its effect.

| | Before | After | Change |
|---|---|---|---|
| Release APK | 42,254,948 bytes | 16,686,833 bytes | −25,568,115 (**−60.5%**) |
| Debug APK | 59,915,644 bytes | 32,328,108 bytes | −27,587,536 (−46.0%) |
| Native libraries and assets, packed | 21.6 MB | 0.3 MB | −21.3 MB |

- The audited release APK was 42,300,658 bytes; removing the logging libraries saved the first 46 KB.
- Resolved modules: 286 at the audit, 235 now. 48 left with the camera libraries and 3 with logging. None were added.
- Three modules resolve to other versions because the camera libraries no longer raise them: `androidx.tracing` 1.3.0 to 1.2.0, `androidx.fragment` 1.5.4 to 1.5.1, and `listenablefuture` from its empty placeholder to 1.0.
- `CAMERA` and the camera features are gone from the merged release manifest, with all ML Kit, Firebase, Google Play services and data transport components.

## Provisional scorecard

Not a new audit. Only categories with new evidence change, and small steps are deliberate. The rest keep the audit's score.

| Category | Weight | Audit | Now | Why |
|---|---|---|---|---|
| Security | 10 | 3 | 4 | Log exposure closed. Clear-text storage and trust-all TLS remain. |
| Privacy | 4 | 4 | 5.5 | No DNS history in the log; Google components gone. |
| Reliability | 9 | 3.5 | 4 | One of two crashes fixed. Outage recovery is not. |
| UI/UX | 7 | 5 | 5.5 | Three dangerous or blocking faults fixed. |
| Performance | 4 | 5.5 | 6 | APK 60% smaller. |
| Unit testing | 5 | 6 | 6.5 | Behaviour tests; true coverage. |
| Integration testing | 3 | 1.5 | 2 | First tests through the production HTTP clients. |
| UI testing | 2 | 1 | 3 | 38 Compose tests run in the normal suite. |
| Build and CI | 3 | 6 | 6.5 | Repaired, but the hosted workflow has not run. |
| **Weighted total, all 22** | 100 | **4.3** | **4.7** | |

## Not verified

- The hosted CI workflow: nothing was pushed.
- A physical phone, Android versions other than 15, HTTPS and trust-all connections, a real Basic Auth proxy.
- TalkBack.
- Upgrading an installed older version with an out-of-range interval; a unit test covers reading it.

## Next

1. Independent review of `386ad2a`, `654bb44` and `2ee1e44`, which change what is sent to a Pi-hole or logged.
2. Decide on the [PHC-002 proposal](phc-002-proposal.md).
3. Recommended next: PA-1 Batch B (PHC-002, 023, 030, 009). Then 007 and 008.
