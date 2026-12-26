# CI after PA-2/3

Read from `.github/workflows/ci.yml`. The last hosted run was the one approved in PA-1. **Nothing from PA-2/3 has run in
hosted CI**: nothing was pushed.

## What it protects against

| Subject | State |
|---|---|
| Triggers | Pull requests, pushes to `develop`, `master` and `feature/**`, by hand |
| Unit, screen and journey tests | `rawCoverageReport`, which runs the unit tests; the journeys are unit tests |
| Coverage | Report, summary on the run, and `coverageVerification` against `config/coverage/minimums.properties` |
| Formatting, detekt, lint | One job, all three run even if one fails |
| Builds | Debug and release |
| Instrumented test sources | **Added in PA-2/3:** compiled, not run |
| Database migrations | `StoredPasswordUpgradeTest` upgrades an old database. No schema snapshots are committed, so SQLDelight's own migration check has nothing to compare with |
| Reports | Uploaded as artifacts, also after a failure |
| Secrets | The signing key reaches only the signing step, never a pull request |

## Not covered

| Gap | Recommendation |
|---|---|
| Instrumented tests do not run | A hosted emulator job (`reactivecircus/android-emulator-runner`, API 24 and 35) would add the Keystore, first-run and drawing tests. **Its time and reliability on hosted runners were not measured.** Try it by hand (`workflow_dispatch`) before making it a gate |
| No real Pi-hole | The journey needs an emulator and a Pi-hole container in one job. Worth it from the first PA-5 feature that writes; same conditions as above |
| Dependencies are not verified | No `gradle/verification-metadata.xml`. Adding one costs upkeep at every update. Owner's choice |
| Actions pinned to a major version | Pinning to commits, with automated updates, protects the signing job |
| Signed APKs from `feature/**` pushes | As the owner asked. Anyone can download them from a public repository while the verdict is HOLD ([proposal](ci-publication.md)) |
