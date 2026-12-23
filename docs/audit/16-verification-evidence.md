# 16. Verification evidence

## Revision

- Branch `feature/android-17-local-network-access`
- Commit `b801acf3d399fcbca0d361cd8f165f559b95af21`, clean working tree
- Date: 23 December 2026
- 417 main Kotlin files, 22,896 lines; 105 unit test files; 2 instrumented test files

## Environment

| Item | Detail |
|---|---|
| Build | Container, JDK 21, Gradle 9.4.1, AGP 9.2.1, on a scratch copy of the source |
| Device | Android 15 emulator, 1080×2340 at 420 dpi, software graphics |
| Servers | Two disposable Pi-hole containers: Core 6.6, Web 6.6.1, FTL 6.9, on a private network, with throwaway passwords |
| Data | Seeded rules, records and queries only |

No live Pi-hole was contacted. The containers and network were removed afterwards.

## Commands

| Command | Result |
|---|---|
| `./gradlew jacocoTestDebugUnitTestReport` | 483 tests, 0 failures |
| `./gradlew --continue detekt lintDebug` | Pass |
| `./gradlew :app:assembleDebug` and `:app:assembleRelease` | Pass |
| `./gradlew spotlessCheck` | Fail, 13 violations |
| `./gradlew :app:dependencies`, then OSV query | 286 packages, 1 advisory |
| `jacococli report` with correct classes | 31.6% line, 25.2% branch before exclusions |
| Temporary probe tests on a second copy | Renewal, polling, encoding, host check, mapper, cache |

## Journeys and results

| Journey | Result | Finding |
|---|---|---|
| Rule details, Confirm | Rule deleted on the server | PHC-001 |
| Disable on both, one session expired | Nothing disabled; 1 to 15 sessions on the other server | PHC-002 |
| Release APK, add connection, read log | Password and 22 session id lines | PHC-003 |
| Delete `^ad[0-9]+\.x` | Different rule removed, success shown | PHC-004 |
| Disable with no choice; 3 h then 30 s | No timer; 10,796 s | PHC-005 |
| One CAA lookup | Logs unusable | PHC-006 |
| Pause server, then resume | 0 requests afterwards; shield wrong | PHC-007, 008 |
| Swipe on short screens | Bar hidden, then lost on Tools | PHC-011 |
| Interval empty and 0 | Crash; 75.7 requests/s | PHC-012 |
| Empty port, unusual hosts | Crash; flagged invalid | PHC-013 |
| Rule without groups | Saved with `groups: []` | PHC-014 |
| Rotate edit form | Edit lost | PHC-020 |
| Realm field | Username replaced | PHC-021 |
| Landscape and 200% text | Settings unreachable; words broken | PHC-034 |

## Screenshots

In [`evidence/`](evidence/). They show only disposable servers and seeded data.

![Disable: 30 seconds selected, 3 hours applied](evidence/disable-30s-applies-3h.png)
![Logs after one CAA query](evidence/logs-broken-by-caa-query.png)
![Red shield while the server was enabled](evidence/shield-wrong-after-outage.png)
![Impossible time labels](evidence/dashboard-axis-labels.png)
![Host message](evidence/host-validation.png)

## Inspected only

Findings with status *Confirmed*, *Potential risk*, *Architectural concern*, *Technical debt* or *Unverified hypothesis* in the register were read in code and not run, unless their evidence says otherwise.

## Not verified

- Real phone, foldable, split screen, keyboard and mouse
- TalkBack and Switch Access
- Android 17 in this audit; it was tested in earlier work on the branch
- HTTPS, self-signed certificates, reverse proxy, basic auth, IPv6
- Older Pi-hole v6 releases, TOTP, app passwords
- Dynamic colour, light theme on every screen
- Process death
- Diagnosis with messages, large logs and rule sets
- Frame times on real graphics
- Licences, and Kover with AGP 9

## Limits and assumptions

- Emulator timing is indicative only.
- The probe test for PHC-015 shows the fault in the use case, not on screen.
- Pi-hole was taken to behave as version 6.9 does.
- Scores are judgements based on the evidence. The weights are in document 01.

## Changes made to the repository

Only `docs/audit/` was added, uncommitted. No source, build or CI file was changed.
