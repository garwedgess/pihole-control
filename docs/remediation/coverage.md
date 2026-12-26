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

- the report holds fewer classes than `classes` in the file below. It is kept just under the real number (1,215 of 1,228), so that losing one package is noticed. Until Batch B it was 1,100, which was too low;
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

## After PA-1 Batch A

545 unit tests at `8f7e669`.

| Scope | Line | Branch | Change (points) |
|---|---|---|---|
| Raw | 38.7% (4,862 of 12,576) | 33.3% (952 of 2,861) | +10.3 / +8.8 |
| **Eligible** | **59.7%** (3,618 of 6,058) | **50.8%** (783 of 1,540) | +4.4 / +4.5 |
| Domain | 82.8% (506 of 611) | 68.9% (91 of 132) | 0.0 / +4.3 |
| ViewModels | 69.4% (1,040 of 1,498) | 57.1% (354 of 620) | +3.2 / +3.0 |
| Networking and sessions | 80.3% (380 of 473) | 78.8% (93 of 118) | +14.7 / +12.1 |
| Repositories and data | 75.2% (944 of 1,255) | 65.1% (157 of 241) | +1.3 / +1.3 |
| Everything else | 33.7% (748 of 2,221) | 20.5% (88 of 429) | +5.5 / +6.6 |

Raw coverage rises more because the new Compose tests also run drawing code, which the eligible figure leaves out. The exclusions did not change. The minimums were raised to these figures less 0.2.

## After PA-1 Batch B

585 unit tests at `ad12c81`.

| Scope | Line | Branch | Change (points) |
|---|---|---|---|
| Raw | 40.2% (5,105 of 12,687) | 36.9% (1,108 of 3,001) | +1.6 / +3.6 |
| **Eligible** | **61.4%** (3,726 of 6,071) | **54.5%** (891 of 1,636) | +1.6 / +3.6 |
| Domain | 87.3% (543 of 622) | 78.4% (127 of 162) | +4.5 / +9.5 |
| ViewModels | 69.6% (1,053 of 1,512) | 57.1% (362 of 634) | +0.2 / 0.0 |
| Networking and sessions | 87.4% (367 of 420) | 82.9% (121 of 146) | +7.0 / +4.1 |
| Repositories and data | 78.0% (991 of 1,270) | 70.7% (183 of 259) | +2.8 / +5.5 |
| Everything else | 34.4% (772 of 2,247) | 22.5% (98 of 435) | +0.7 / +2.0 |

The exclusions did not change. Figures by class are in the [Batch B report](batch-b-report.md#coverage).

## After PA-1 Batch C

684 unit tests at `57d420e`.

| Scope | Line | Branch | Change (points) |
|---|---|---|---|
| **Eligible** | **63.7%** (3,884 of 6,094) | **58.3%** (994 of 1,704) | +2.3 / +3.8 |
| Domain | 89.3% (575 of 644) | 80.8% (139 of 172) | +2.0 / +2.4 |
| ViewModels | 72.0% (1,083 of 1,505) | 60.2% (383 of 636) | +2.4 / +3.1 |
| Networking and sessions | 90.0% (389 of 432) | 88.3% (159 of 180) | +2.6 / +5.4 |
| Repositories and data | 82.0% (1,033 of 1,260) | 75.8% (210 of 277) | +4.0 / +5.1 |
| Everything else | 35.7% (804 of 2,253) | 23.5% (103 of 439) | +1.3 / +1.0 |

The exclusions did not change. Every minimum was raised.

## After PA-1 Batch D

768 unit tests at `9e0354d`.

| Scope | Line | Branch | Change (points) |
|---|---|---|---|
| Raw | 50.5% (6,438 of 12,760) | 50.3% (1,710 of 3,399) | |
| **Eligible** | **73.9%** (4,502 of 6,096) | **70.7%** (1,392 of 1,968) | +10.2 / +12.4 |
| Domain | 96.9% (620 of 640) | 83.3% (160 of 192) | +7.6 / +2.5 |
| ViewModels | 95.2% (1,434 of 1,507) | 81.3% (641 of 788) | +23.2 / +21.1 |
| Networking and sessions | 92.3% (395 of 428) | 88.9% (169 of 190) | +2.3 / +0.6 |
| Repositories and data | 87.2% (1,104 of 1,266) | 82.1% (270 of 329) | +5.2 / +6.3 |
| Everything else | 42.1% (949 of 2,255) | 32.4% (152 of 469) | +6.4 / +8.9 |

The exclusions did not change. Every minimum was raised, and the smallest number of classes from 1,215 to 1,230 (1,243 now).
Most of the gain comes from tests that run the real ViewModels, repositories, session code, database and HTTP client against two test
servers. Domain, ViewModels and networking have reached their long-term targets for lines. Domain branches, data and "everything else" have not.
Figures by class are in the [Batch D report](batch-d-report.md#coverage).

## After PA-1 Batch E

872 unit tests at `a6755e5`.

| Scope | Line | Branch | Change (points) |
|---|---|---|---|
| Raw | 52.2% (6,851 of 13,136) | 54.7% (2,024 of 3,703) | see below |
| **Eligible** | **74.8%** (4,649 of 6,216) | **73.7%** (1,551 of 2,104) | +0.9 / +3.0 |
| Domain | 98.0% (737 of 752) | 86.7% (235 of 271) | +1.1 / +3.4 |
| ViewModels | 95.6% (1,408 of 1,473) | 82.6% (636 of 770) | +0.4 / +1.3 |
| Networking and sessions | 92.4% (404 of 437) | 91.1% (184 of 202) | +0.1 / +2.2 |
| Repositories and data | 87.5% (1,123 of 1,283) | 84.1% (297 of 353) | +0.3 / +2.0 |
| Everything else | 43.0% (977 of 2,271) | 39.2% (199 of 508) | +0.9 / +6.8 |

The exclusions did not change. Every minimum was raised, and the smallest number of classes from 1,230 to 1,280 (1,294 now). The denominators grew
because of new code; ViewModels became smaller. Figures by class are in the [Batch E report](batch-e-report.md#coverage).

## After PA-1 Batch F1

907 unit tests at `84bd27f`.

| Scope | Line | Branch | Change (points) |
|---|---|---|---|
| Raw | 55.6% (7,193 of 12,946) | 59.1% (2,248 of 3,805) | +3.4 / +4.4 |
| **Eligible** | **75.8%** (4,555 of 6,006) | **77.3%** (1,698 of 2,197) | +1.1 / +3.6 |
| Domain | 98.9% (813 of 822) | 91.8% (335 of 365) | +0.9 / +5.1 |
| ViewModels | 96.6% (1,315 of 1,361) | 84.2% (640 of 760) | +1.0 / +1.6 |
| Networking and sessions | 92.5% (406 of 439) | 91.3% (188 of 206) | 0.0 / +0.2 |
| Repositories and data | 88.8% (1,006 of 1,133) | 87.3% (282 of 323) | +1.3 / +3.2 |
| Everything else | 45.1% (1,015 of 2,251) | 46.6% (253 of 543) | +2.1 / +7.4 |

The exclusions did not change, and no percentage in the minimums was lowered. The smallest number of classes went **down** from 1,280 to 1,265, because code was removed: the build has 1,270 classes that count, and
exactly these are in the report. The removed classes were covered to 90 %, so removing them lowered the figures. How much comes from tests is in the [Batch F1 report](batch-f1-report.md#coverage).

## After PA-1 Batch F2a

966 unit tests at `6fca041`, run fresh (`clean`, `--rerun-tasks`, `--no-build-cache`).

| Scope | Line | Branch | Change (points) |
|---|---|---|---|
| Raw | 57.0% (7,557 of 13,255) | 60.5% (2,382 of 3,936) | +1.4 / +1.4 |
| **Eligible** | **76.9%** (4,775 of 6,213) | **78.0%** (1,808 of 2,318) | +1.1 / +0.7 |
| Domain | 98.7% (828 of 839) | 92.0% (345 of 375) | -0.2 / +0.2 |
| ViewModels | 96.6% (1,325 of 1,371) | 84.2% (645 of 766) | 0.0 / 0.0 |
| Networking and sessions | 97.3% (426 of 438) | 91.6% (185 of 202) | +4.8 / +0.3 |
| Repositories and data | 90.1% (1,177 of 1,306) | 88.1% (378 of 429) | +1.3 / +0.8 |
| Everything else | 45.1% (1,019 of 2,259) | 46.7% (255 of 546) | 0.0 / +0.1 |

**New security code** (`SecretCipher`, `AndroidKeystoreKeys`, `ConnectionSecurity`, `ConnectionDao`, `ConnectionMapper`):
264 of 264 lines and 115 of 126 branches. `AndroidKeystoreKeys` is measured against a
stand-in for the key store.

**Not in these figures:** 7 instrumented tests of the real Android Keystore, and 4 others, on an API 35 emulator. All 11
pass. They do not run in CI.

The minimums for data were raised to 89.8% line and 87.8% branch. No minimum was lowered and no exclusion added.

## Cross-check against the source

Eight files were read line by line next to the XML report. Line numbers matched the source in all of them.

| File | Reported lines | What the source and tests show |
|---|---|---|
| `RemoveFilterRuleUseCase` (one line since Batch D) | 10/10 | Success and failure are both tested |
| `SessionIdAuthenticator` (removed in Batch B) | 23/27 | The wait for another renewal never runs in a test |
| `PeriodicRefreshUseCase` (rewritten in Batch E) | 47/51 | `setRefreshMode` and recovery after a failure never run |
| `SettingsRepositoryImpl` | 41/41 | All reads and writes are tested |
| `StringExt` (removed in Batch F1) | 6/6 | Both functions are tested |
| `QueriesOverTimeMapper` (corrected in Batch F1) | 6/6 | Tested, although the expected value was wrong |
| `UiText` | 5/21 | Tests create values and never resolve them |
| `AllCertsTrustManager` (removed in Batch F2b) | 0/4 | No test |

`QueriesOverTimeMapper` and `StringExt` had full coverage and still contained PHC-010 and PHC-013. Coverage shows what ran, not what was checked.

## After PA-1 Batch F2b

1,036 unit tests at `e2cca29`, none skipped; 1,338 classes in the report.

| Scope | Lines | Line coverage | Branches | Branch coverage | Long-term target |
|---|---|---|---|---|---|
| Overall | 5,098 of 6,546 | 77.9% | 2,013 of 2,542 | 79.2% | 85 / 80 |
| Domain | 900 of 911 | 98.8% | 418 of 451 | 92.7% | 95 |
| ViewModels | 1,358 of 1,405 | 96.7% | 673 of 798 | 84.3% | 90 |
| Networking and sessions | 586 of 607 | 96.5% | 236 of 258 | 91.5% | 90 |
| Repositories and data | 1,213 of 1,342 | 90.4% | 417 of 471 | 88.5% | 90 |
| Everything else | 1,041 of 2,281 | 45.6% | 269 of 564 | 47.7% | – |

F2a ended with 966 tests, 76.9% of lines and 78.0% of branches. No exclusion was added and no minimum lowered; the
minimums and the expected number of classes were raised. Below target: overall lines, ViewModel branches, data branches,
and everything that draws.

## Tests that expect the wrong behaviour

None are known. `QueriesOverTimeMapperTest` expected milliseconds (PHC-010) and `StringExtTest` checked a pattern that refused valid hosts (PHC-013). The first was corrected and the second replaced by `ConnectionInputTest` in Batch F1.

## Long-term targets

85% line and 80% branch overall; domain 95%; ViewModels 90%; repositories and data 90%; networking and authentication 90%. The minimums are the current figures less 0.2 to 0.5 points. Raise them when coverage improves.

## Limits

- Coverage comes from JVM tests. Instrumented tests do not run in CI and do not count.
- Inline Kotlin functions are reported at the call site.
- The workflow changes were checked with actionlint and by running the same Gradle commands locally. The hosted workflow has not run, because nothing was pushed.

## After the PA-1 acceptance corrections

1,048 unit tests at `23ddf77`. No exclusion or minimum changed.

| Scope | Line | Branch |
|---|---|---|
| **Eligible** | **78.0%** (5,142 of 6,593) | **79.3%** (2,044 of 2,576) |
| Domain | 98.8% (905 of 916) | 92.7% (420 of 453) |
| ViewModels | 96.7% (1,358 of 1,405) | 84.3% (673 of 798) |
| Networking and sessions | 96.4% (616 of 639) | 92.0% (263 of 286) |
| Repositories and data | 90.4% (1,219 of 1,348) | 88.4% (418 of 473) |
| Everything else | 45.7% (1,044 of 2,285) | 47.7% (270 of 566) |

## After PA-2/3 AT-1

1,054 unit tests, run afresh. No exclusion or minimum changed, and `build-logic` is as it was at `23ddf77`.

| Scope | Line | Branch | Lines since `23ddf77` | Branches since `23ddf77` |
|---|---|---|---|---|
| **Eligible** | **78.1%** (5,066 of 6,487) | **79.6%** (2,028 of 2,547) | −106 | −29 |
| Domain | 98.8% (914 of 925) | 92.7% (416 of 449) | +9 | −4 |
| ViewModels | 96.7% (1,334 of 1,379) | 84.4% (655 of 776) | −26 | −22 |
| Networking and sessions | 96.8% (597 of 617) | 92.6% (261 of 282) | −22 | −4 |
| Repositories and data | 91.1% (1,195 of 1,312) | 89.0% (419 of 471) | −36 | −2 |
| Everything else | 45.5% (1,026 of 2,254) | 48.7% (277 of 569) | −31 | +3 |

Fewer lines are covered in absolute terms because there are fewer lines: unused code was removed, duplicated code was
merged, and two calculations the app did for itself now come from the Pi-hole. Every percentage is level or higher.

### Class inventory

The eligible report has 1,348 classes, against 1,345 before. The minimum stays at 1,325.

- 13 gone: four coroutine classes of `StatisticsApiServiceImpl` that were renamed, `TopClientData`, `TopQueryData`,
  `PiHoleApiResultKt`, two sort comparators of the old share calculation, `ColorExtKt`, and the old locations of
  `PiHoleAppInfo` (two classes) and `LogEntryStatus`.
- 16 new: the four renamed coroutine classes, `QueryShareKt`, two sort comparators in the mappers, the new locations of
  `PiHoleAppInfo` and `LogEntryStatus`, `LogEntryStatusLabelKt` (two classes), and four classes `SplashActivity` gained.

Every application class with code that the debug build compiled (1,814) is in the raw report. The comparison has to be
made against the current compiler output: a build directory that has been used before also holds classes of deleted
code.

## After PA-2/3 AT-3

1,120 unit tests, all passing. No exclusion was added. One was
narrowed (see `coverage-exclusions.md`), and the minimums were raised to just below what is measured here.

| Scope | Line | Branch |
|---|---|---|
| **Eligible** | **91.9%** (6,123 of 6,664) | **84.7%** (2,312 of 2,729) |
| Domain | 98.8% (932 of 943) | 92.7% (418 of 451) |
| ViewModels | 96.8% (1,373 of 1,418) | 85.3% (696 of 816) |
| Networking and sessions | 97.3% (602 of 619) | 92.9% (262 of 282) |
| Repositories and data | 91.0% (1,210 of 1,330) | 91.9% (433 of 471) |
| Everything else | 85.2% (2,006 of 2,354) | 70.9% (503 of 709) |

The long-term targets (85% line, 80% branch) are met.

**What the jump is made of.** Most of it comes from twelve journeys that start the real app in Robolectric against a
Pi-hole on a local socket (`app/src/test/.../journeys`). They run a lot of code and assert on a few outcomes, so the
figure says that code was executed, not that each line is checked. Without them, eligible coverage was about 80% line.

**Screens.** Drawing functions are not part of the figures above. In the raw report, the lines of the screen and
component files that the tests run went from 58% without the journeys to 81% with them (3,844 of 4,771). The lowest
are statistics (62%), logs (71%) and local DNS (72%). There is no measurement of this from before PA-2/3.

## After the PA-2/3 review

1,128 unit tests, none failed or skipped, from a clean build of `a44dad8`. Exclusions and minimums did not change after
AT-3.

| Scope | Line | Branch |
|---|---|---|
| **Eligible** | **91.7%** (6,131 of 6,687) | **84.7%** (2,321 of 2,741) |
| Domain | 98.8% (928 of 939) | 92.9% (408 of 439) |
| ViewModels | 96.8% (1,374 of 1,419) | 85.4% (705 of 826) |
| Networking and sessions | 97.0% (613 of 632) | 93.1% (268 of 288) |
| Repositories and data | 91.0% (1,210 of 1,330) | 91.9% (433 of 471) |
| Everything else | 84.7% (2,006 of 2,367) | 70.7% (507 of 717) |

Screen and component files, measured apart: 81.8% of lines (3,901 of 4,771).

## Reproducing the screen figure

```
scripts/limited.py gradle clean rawCoverageReport coverageVerification --no-build-cache
scripts/screen_coverage.py
```

The selection was not written down with the figures above, and was reconstructed on 26 December 2026: the classes of the
raw report that the eligible report leaves out, in a `view`, `components`, `compose` or `tabs` folder under
`presentation`, without preview and `ComposableSingletons` classes. All unit tests contribute, the journeys included. The
exclusions are those of `CoverageScope.kt`. On the report of the last PA-2/3 run (`ee274e7`) it gives 81.9% (3,907 of
4,773), the figure recorded for that revision. The count of lines differs by two from the one recorded for `a44dad8`.
The figure is measured apart and has no minimum.

