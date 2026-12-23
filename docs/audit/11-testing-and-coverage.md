# 11. Testing and coverage

## Result of the current suite

483 unit tests, 0 failures, 0 skipped, about 20 seconds of test time. 105 test files, 14,373 lines. **All three P0 findings and every crash in this audit passed this suite.**

## Coverage

The project's own report is wrong (PHC-018). It covers 135 lines of generated Java. I rebuilt the report from the same execution data with the right class folder.

| Scope | Line | Branch |
|---|---|---|
| Project report as CI sees it | 48.9% of 135 lines | Not meaningful |
| **All source** | **31.6%** (3,541 of 11,207) | **25.2%** |
| **With the project's exclusions** | **69.9%** (3,421 of 4,897) | **54.8%** (670 of 1,222) |
| ViewModels | 66.2% | 54.1% |
| Data layer | 75.7% | 64.8% |
| Domain | 82.8% | 64.7% |

The exclusions remove most Compose UI, so the second figure is right for logic only. Show both.

| Class | Line | Branch |
|---|---|---|
| `LocalDnsViewModel`, `DiagnosisViewModel`, `LocalDnsRepositoryImpl`, permission gate | 0% | 0% |
| `FilterRulesRepositoryImpl` | 48% | 44% |
| `FiltersViewModel` | 60% | 60% |
| `SessionIdAuthenticator` | 86% | 71% |
| `LogsViewModel` | 90% | 87% |
| `PeriodicRefreshUseCase` | 92% | 81% |
| `AppViewModel` | 100% | 97% |

`AppViewModel` has full line coverage and still contains PHC-008 and PHC-009. Coverage shows what ran, not what was checked.

## Tests that lock in a fault

| Test | What it asserts | Finding |
|---|---|---|
| `QueriesOverTimeMapperTest` | Milliseconds where seconds are read | PHC-010 |
| `FiltersViewModelTest`, groups fetch fails | An empty group list is used | PHC-014 |
| `PeriodicRefreshUseCaseTest` | Refresh stops after failure; never checks resume; reads a private field | PHC-007 |
| `SessionIdAuthenticatorTest`, "retry when in progress" | Calls are sequential, active connection only | PHC-002 |
| `StringExtTest` | No address above .1, no single-label name or IPv6 | PHC-013 |

These must be corrected with the fix, not deleted.

## Other weaknesses

- 26 files use relaxed mocks, which hide unexpected calls.
- Many use-case tests only check that a call is forwarded.
- No test sends real HTTP, so encoding, renewal and parsing are never tested together.
- Two instrumented tests exist and CI runs neither (PHC-042).

## Tool recommendation

1. **Now (PA-0):** repair the JaCoCo task by taking classes from AGP's `ScopedArtifact.CLASSES`. Add a check that fails when a known Kotlin class is missing.
2. **Then:** try Kover on a branch. It fits Kotlin better and has built-in rules. Its support for AGP 9 was **not verified**. Move only if its figures match within 1%.

### Commands

```bash
# Today: runs tests, but the report is incomplete
./gradlew jacocoTestDebugUnitTestReport

# Correct figures today, without changing the build
java -jar jacococli.jar report \
  app/build/outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec \
  --classfiles app/build/intermediates/classes/debug/transformDebugClassesWithAsm/dirs \
  --sourcefiles app/src/main/java --html build/coverage --csv build/coverage.csv

# Possible commands after a Kover migration
./gradlew koverHtmlReportDebug koverXmlReportDebug koverVerifyDebug
```

The second command measures all source. Filter the CSV by the exclusions in `JacocoExt.kt` for the 69.9% figure.

## Targets

| Scope | Now | After PA-1 | After PA-3 | Final |
|---|---|---|---|---|
| Overall line (with exclusions) | 69.9% | 75% | 85% | ≥85% |
| Overall branch | 54.8% | 62% | 80% | ≥80% |
| Domain | 82.8% | 88% | 95% | ≥95% |
| ViewModels | 66.2% | 75% | 90% | ≥90% |
| Data and network | 75.7% | 82% | 90% | ≥90% |

Set the CI floor to the current figure first, then raise it with each phase. Do not chase the number with forwarding tests.

## Critical journeys

None is automated today. "Seen" means run by hand in this audit.

| # | Journey | By hand | Level to automate |
|---|---|---|---|
| 1 | First-run setup | Seen | UI |
| 2 | Wrong password, then right one | Seen | UI and mock server |
| 3 | Dashboard loads | Seen | UI |
| 4 | Disable for a time, then enable | Seen, fault | UI and contract |
| 5 | Add, edit, delete a rule | Add and delete seen, fault. Edit checked at API level only | UI and contract |
| 6 | Rule with special characters | Seen, fault | Contract |
| 7 | Rule with groups | Seen, fault | UI and contract |
| 8 | Logs: search and filter | Seen, fault | UI |
| 9 | Logs with unknown values | Seen, fault | Mock server |
| 10 | Add, edit, delete a local DNS record | List and delete selection seen; add and edit not run | UI and contract |
| 11 | Diagnosis messages | Not tested with messages | Mock server |
| 12 | Switch instance | Seen | UI |
| 13 | Two instances, one session expired | Seen, fault | Mock server |
| 14 | Outage and recovery | Seen, fault | Mock server |
| 15 | Rotation and process death in forms | Rotation seen, fault | UI |
| 16 | Bottom bar on short and long screens | Seen, fault | UI |

## Suggested test layers

- **JVM, every push:** unit tests, MockWebServer, Compose tests on Robolectric, screenshots at normal and 200% text.
- **Container, nightly:** contract tests against a disposable Pi-hole of the current and the oldest supported v6 release.
- **Emulator, nightly and before release:** API 24, 35 and 37, on the shrunk release build.
