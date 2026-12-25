# 12. Build, CI and dependencies

| Command | Result |
|---|---|
| `./gradlew jacocoTestDebugUnitTestReport` | Pass, report incomplete (PHC-018) |
| `./gradlew detekt lintDebug` | Pass |
| `./gradlew :app:assembleDebug` | Pass, 60.0 MB, 2 min 25 s |
| `./gradlew :app:assembleRelease` | Pass with a throwaway key, 42.3 MB |
| `./gradlew spotlessCheck` | **Fail**, 13 long lines in tests |

Built in a container with JDK 21. The latest hosted run for this revision also passed.

## CI

Good: debug and release builds, tests, detekt and lint run on each push; read-only token; signing key comes from secrets and is deleted after use; the release signature is checked.

| Gap | Finding |
|---|---|
| No pull request runs | PHC-045 |
| No formatting check | PHC-045 |
| Coverage upload has no token and wrong data | PHC-018, 045 |
| No UI or contract tests | PHC-042 |
| No dependency or secret scan | PHC-045 |
| No size or permission check | PHC-038 |

Actions are pinned by major version. Pinning the ones used near the signing key to a commit is a sensible extra step.

## Dependencies

| Check | Result |
|---|---|
| Known vulnerabilities | 286 resolved release packages checked against OSV. One: Guava 33.3.1-android, GHSA-xxph-c9ww-hj94, fixed in 33.7.2. It arrives through CameraX, so PHC-038 should remove it |
| Unused | CameraX, ML Kit barcode |
| Redundant | `ktor-client-android` beside OkHttp; the Ktor auth and serialization entries overlap with others and should be reviewed |
| Replaceable | ThreeTenABP, by core library desugaring. No urgency |
| Outdated | AGP 9.5.3 and Gradle 9.9.4 are available. See PHC-055 |
| Licences | **Not scanned.** Needed before public release |

## Suppressions

222 detekt baseline entries, about 70 stale. `tools:overrideLibrary="co.yml.charts.components"` in the manifest is left from a removed library.

## Release set-up

- Version code is fixed at 1, so no update can be installed over a published build (PHC-056).
- Shrinking is off (PHC-039).
- No `.sqm` migration baseline. PHC-016 will need the first one.
- Keep an offline backup of the signing key. Losing it blocks updates outside Play App Signing.
