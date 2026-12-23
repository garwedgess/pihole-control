# Test coverage

## Commands

```bash
./gradlew coverageVerification   # unit tests, eligible report, minimums. CI runs this.
./gradlew coverageReport         # eligible production code, HTML and XML
./gradlew rawCoverageReport      # every compiled class, including generated code
```

Reports are in `app/build/reports/jacoco/`: `coverageReport/html/index.html`, `coverageReport/coverageReport.xml`, the same under `rawCoverageReport/`, and a table by layer in `coverage-summary.md`. CI adds that table to the job summary.

**Raw** is everything that was compiled. **Eligible** leaves out generated code and Compose functions that only draw. [coverage-exclusions.md](coverage-exclusions.md) lists each rule. Judge the project on the eligible figure and look at the raw one when an exclusion changes.

## What was wrong (PHC-018)

1. **Wrong class folders.** The report task read `tmp/kotlin-classes` and `intermediates/javac`. AGP 9 has built-in Kotlin support and compiles Kotlin to `intermediates/built_in_kotlinc`. The task found only the 135 lines of generated Java, and reported 48.9% of those without an error.
2. **Undeclared inputs.** Execution data was collected by searching the whole build folder. Gradle rejected the task when it ran in one build with Spotless, because the search included that task's output.

JaCoCo itself was fine, so it stays. The report now takes classes from AGP's public `ScopedArtifact.CLASSES`, which does not depend on folder names, and execution data from the test task. Kover was not needed: the fault was in the wiring, and a second tool would have added a migration without better figures.

## Preventing a repeat

`coverageVerification` fails when:

- the report holds fewer than 1,100 classes, which is what losing the application classes looks like;
- the total or any layer falls below `config/coverage/minimums.properties`.

Both checks were tried with values that cannot be met (5,000 classes, 95% domain lines). The build failed and named each value.

## Baselines

Audited revision `b801acf`, 483 unit tests, measured on 23 December 2026 after the repair and before any behaviour changed.

| Scope | Line | Branch |
|---|---|---|
| Report before the repair | 48.9% of 135 generated lines | not meaningful |
| Raw | 28.3% (3,619 of 12,767) | 24.5% (685 of 2,799) |
| **Eligible** | **55.4%** (3,370 of 6,087) | **46.4%** (677 of 1,460) |

| Layer (eligible) | Line | Branch |
|---|---|---|
| Domain | 82.8% (505 of 610) | 64.7% (75 of 116) |
| ViewModels | 66.2% (998 of 1,507) | 54.1% (320 of 592) |
| Networking and sessions | 65.6% (307 of 468) | 66.7% (76 of 114) |
| Repositories and data | 73.9% (925 of 1,252) | 63.8% (150 of 235) |
| Everything else | 28.2% (635 of 2,250) | 13.9% (56 of 403) |

The audit quoted 69.9% with the original exclusions. Those exclusions hid 1,388 lines of hand-written code, of which 119 were covered. The lower eligible figure comes from counting that code, not from losing tests. The audit's raw figure (31.6%) used a class set without some generated code.

## Cross-check against the source

Eight files were read line by line next to the XML report. Line numbers matched the source in all of them.

| File | Reported lines | What the source and tests show |
|---|---|---|
| `RemoveFilterRuleUseCase` | 10/10 | Success and failure are both tested |
| `SessionIdAuthenticator` | 23/27 | The wait for another renewal never runs in a test |
| `PeriodicRefreshUseCase` | 47/51 | `setRefreshMode` and recovery after a failure never run |
| `SettingsRepositoryImpl` | 41/41 | All reads and writes are tested |
| `StringExt` | 6/6 | Both functions are tested |
| `QueriesOverTimeMapper` | 6/6 | Tested, although the expected value is wrong |
| `UiText` | 5/21 | Tests create values and never resolve them |
| `AllCertsTrustManager` | 0/4 | No test |

`QueriesOverTimeMapper` and `StringExt` have full coverage and still contain PHC-010 and PHC-013. Coverage shows what ran, not what was checked.

## Tests that expect the wrong behaviour

They stay until their finding is fixed, then change in the same commit.

| Test | Wrong expectation | Finding |
|---|---|---|
| `QueriesOverTimeMapperTest` | Timestamps in milliseconds where the chart reads seconds | PHC-010 |
| `FiltersViewModelTest`, groups cannot be loaded | The form opens with an empty group list | PHC-014 |
| `PeriodicRefreshUseCaseTest` | Refresh stops after a failure, with no check that it resumes | PHC-007 |
| `SessionIdAuthenticatorTest` | Renewal always uses the active connection; "in progress" is tested one call at a time | PHC-002 |
| `StringExtTest` | Does not cover single-label names, IPv6 or addresses the pattern rejects | PHC-013 |

## Long-term targets

85% line and 80% branch overall; domain 95%; ViewModels 90%; repositories and data 90%; networking and authentication 90%. The minimums are the current figures less 0.2 points. Raise them when coverage improves.

## Limits

- Coverage comes from JVM tests. Instrumented tests do not run in CI and do not count.
- Inline Kotlin functions are reported at the call site.
- The workflow changes were checked with actionlint and by running the same Gradle commands locally. The hosted workflow has not run, because nothing was pushed.
