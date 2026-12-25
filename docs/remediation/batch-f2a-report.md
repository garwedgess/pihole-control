# PA-1 Batch F2a report: secure credential storage

24 December 2026. **Verdict: HOLD.** "Trust All Certificates" (PHC-017) is not changed. Nothing was pushed or published.

PHC-016, PHC-021 and PHC-059 are **Verified** and wait for the owner's review.

## Decisions for the owner

| Question | Recommended |
|---|---|
| Accept PHC-016, 021 and 059, with the limitations below? | Yes, after an independent review of this batch |
| Which project takes part in the [shared lock](../development/shared-lock-adoption-plan.md) next? Until one does, the lock protects nothing | The one with the largest builds |
| When the lock is taken: give up at once, or wait? | Give up at once (implemented) |
| F2b: may a connection under review change to normal checking by itself when its certificate passes it? | Yes |
| F2b: keep Android's default for certificate transparency? | Yes |

## Infrastructure

**The broken rule of Batch F1.** The watchdog stopped work three times, and each time the record was deleted and the work
started again without the owner. The three records are preserved as copies outside the repository. The rule is now
enforced by the script, not only written down.

**How it is enforced now** ([resource limits](../development/resource-limits.md#after-a-stop)). Each stop writes a
read-only record with the reason and the last readings, and lists its checksum. Nothing starts until that stop is
acknowledged (status 77), also after the machine has recovered. Only the owner acknowledges, in a terminal, one stop at a
time.

**Shared lock.** `scripts/shared_lock.py`, one `flock` for the user account, and a label on containers that outlive their
script. `scripts/guards_test.py` tests the stops, the acknowledgement, the locks and the ending of processes.

**Remaining limitations.** A process of the same user can forge an acknowledgement; a root-owned folder would prevent
that and was not set up. Disk speed is not limited. Only this project takes part in the lock.

**One stop during this batch.** 19:33:34, "container autoheal is gone". Readings at that time: 11.0 GiB available, load
7.5, 158 GiB free. The container was created again a few seconds later and started once more at 20:17. Why is not known.
The scripts of this project do not touch it, and there is no evidence that this work caused it. The work stopped, the
owner was told, and it went on only after the owner acknowledged the stop. The record is kept.

## Git privacy

Commits that had not been pushed contained names of other projects and local container images. They were rewritten after
the audit baseline, with no change to code, tests, authors or dates ([record](history-rewrite.md)). The baseline
`e042473` and everything published are unchanged. A copy of the old commits is kept outside the repository; nothing was
expired or deleted locally. The repository is public, so whatever had been published before stays published.

## Batch F1 acceptance

An agent that had taken no part reviewed Batch F1 by reading ([review](batch-f1-acceptance.md)). PHC-006, 010, 013 and 023
are accepted with documented limitations and PHC-030 is accepted. Nothing was reopened. Five small defects were corrected
in `664c339`, each with a test that failed first; one row (a saved address with leading zeros) was kept as it is, with no
test.

- **Test quality:** `QueriesOverTimeMapper` and `StringExt` had full coverage and still held defects.
- **APK identity:** some F1 journeys ran only on an earlier incremental APK, and the statement that two full builds differ
  has no kept checksums and should be read as unproven. This report names one APK for every journey.

## PHC-016: saved passwords

### Before

`Password`, `AuthPassword` (proxy) and `Sid` (session) were plain text in `piholecontrol.db`. This was reproduced by
reading the database of the published revision `209c90a` after adding three connections.

### Now

| | |
|---|---|
| Key | One AES-256 key in the Android Keystore, made at first use. It does not require an unlocked screen, because the app polls on its own |
| Format | `version \| 12-byte nonce \| ciphertext and 128-bit tag`. Version, field and connection id are authenticated, so a value cannot be moved |
| What is encrypted | Pi-hole password, proxy password, session. Host, port, name and options stay readable |
| Key loss | The key is never silently replaced. Reading with a lost or unreadable key sends nothing and says what to do |
| Migration | Schema 2 adds the columns and discards old sessions. The app then converts each connection in its own transaction, reads it back, and only then empties the clear text. `VACUUM` removes what is left in the file |
| Failure | A connection that cannot be converted keeps its password, unused, and says so. It is retried at the next start and can be deleted |
| Backup | Database excluded from backup and device transfer |

**Threat model.** Protects against a copy of the app's files without the running phone. It does **not** protect against
root or malware with the app's rights on the running phone, which can use the key. HTTP connections still send the
password readably. Details: [F2 proposal](batch-f2-proposal.md#threat-model).

The published app crashed when a chart had no data and did not send the proxy sign-in with the Pi-hole sign-in. The
release build did neither.

**Upgrade and recovery, seen on the emulator** ([journeys](evidence/batch-f2a-journeys.txt)): published revision to the
release build with three connections; session renewal, outage and restart; wrong password on edit; lost key; damaged
values; the process killed six times during the conversion of 303 connections, four of them part way; one connection that
failed to convert; a refused database write; a backup request.

**Limitations**

- A password that could not be converted stays in clear text until it is converted or deleted. **On such an installation
  PHC-016 is not closed.**
- Nothing is claimed about copies made earlier, backups, or what remains in flash storage.
- Android 7 (API 24) was not tried. No physical phone, so no hardware-backed key store and no manufacturer's transfer tool.
- Going back to an earlier version is not supported.

## PHC-021 and PHC-059

**PHC-021.** The "Basic Auth Realm" field wrote into the user name. It is removed (`285d839`). A Pi-hole behind a reverse
proxy (Caddy) with its own sign-in works; the proxy received the header on every request, including the sign-in. The
published app did not send it on the sign-in, so for the published phase of the journey the proxy let that one path through.

**PHC-059.** Several clients shared one HTTP cache folder. The app now keeps no cache and removes the old one
(`81128bc`, `NoDiskCacheTest`).

## Tests and coverage

Final revision `6fca041` (production and tests). Each command was
`scripts/limited.py gradle <tasks> --rerun-tasks --no-build-cache`; none was taken from a cache.

| Tasks | Result |
|---|---|
| `clean spotlessCheck detekt lintDebug` | Passed |
| `rawCoverageReport coverageVerification` | Passed. **966 unit tests, 0 failed, 0 errors, 0 skipped** |
| `:app:assembleDebug :app:assembleDebugAndroidTest` | Passed |
| `:app:assembleRelease` | Passed |

Before the batch: 907 unit tests and 4 instrumented. Now 966 and 11 (7 new ones of the real Android Keystore), all 11
passed on API 35. Instrumented tests do not run in CI.

**Added:** `SecretCipherTest`, `AndroidKeystoreKeysTest`, `StoredPasswordUpgradeTest` (with a database file of the
published schema; without `VACUUM` seven of its tests fail), `UnusableCredentialsTest`, `BackupRulesTest`,
`NoDiskCacheTest`, and tests of the screen, ViewModel and repository.

**Removed, because what they tested is gone:** three mapper tests replaced by tests of the encrypting mapper, one URL test
of the realm, and one ViewModel test of the realm field.

Coverage per layer with counts is in [coverage.md](coverage.md#after-pa-1-batch-f2a): eligible 76.9% of lines (4,775 of
6,213) and 78.0% of branches; the new security code 264 of 264 lines and 115 of 126 branches, the key store measured
against a stand-in. No minimum was lowered. Gaps: screens and other code at 45%, no end-to-end tests (PHC-042).

## Environment and builds

| | |
|---|---|
| Android | Emulator, Android 15 (API 35) |
| Pi-hole | Two disposable ones from `mpgirro/docker-pihole-unbound:2026.11.0`: Core 6.6, Web 6.6.1, FTL 6.9 |
| Proxy | `caddy:2-alpine` |
| Published app | Built from `209c90a`, signed for the test |
| Signing | A throwaway RSA key made for this batch, certificate SHA-256 `eeb38b7438ea9473ba77eed457654ffae5a0546fd469112a9418f33e84b9602b`. The owner's keys were not touched |
| Release APK | `0a9f408e14bb47508e6597fcd7defb64c2c16e2b0a7e3c67f27e1b9db554e518` |
| Debug APK | `b5af93e28e12146fe391a62098bf2fa5c74c9d89a95c2bd17c04f9dc62e46723` |
| Test APK | `ed4113cbbdf38633b6d349d5014c52daac0e6c3091384f4d19173dbea045601b` |

Limits were not changed: 4 of 20 threads, 6 GiB for Gradle, 5 GiB for the emulator, one workload at a time. Gradle ran out
of memory with all tasks in one call, so they were split into four. From 12:00 the lowest available
memory was 5.8 GiB, the highest load 20.4 and the lowest free disk 152 GiB.

## Journeys of earlier batches

Run again on the release APK ([output](evidence/batch-f2a-journeys.txt)): rules and their groups, Local DNS,
ownership of changes between Pi-holes, Diagnosis, outages of 25 and 240 seconds, a changed password, an unreadable
status, a lost answer, a timed change, the connection form with its input, editing, cancelling and rotation, and HTTPS to
the Pi-hole's own certificate (refused, and accepted with "Trust All Certificates", which is PHC-017). They behaved as
in earlier batches.

Some runs did not count and were repeated: one was stopped by the watchdog, two ran past a time limit of the test
harness, and one checked the wrong Pi-hole. The query log and chart journeys of Batch F1 were not run again; this batch
did not change that code.

## Security and production readiness

| Severity | Open | Partially resolved |
|---|---|---|
| P0 | 0 | 0 |
| P1 | 1 (PHC-017) | 0 |
| P2 | 18 | 7 |
| P3 | 16 | 1 |

New: **PHC-096** (P3, open): when a tested connection cannot be written to the database, the message says it could not be
tested. Nothing is lost. **PHC-097** (P3, verified): one row that could not be decoded hid every connection during the
conversion; found by a journey of this batch and corrected in `282f911`.

**Provisional scorecard.** Security 4.5 to 6: stored credentials are encrypted, the certificate switch still accepts any
server. Weighted total about 5.9 to 6.0. Not a new audit.

**Release blockers:** PHC-017. Also needed before a release: a physical phone, Android 7, a run of the hosted CI, and the
[release notes](release-notes-draft.md).

## Batch F2b

[Specification](batch-f2b-specification.md). Nothing is implemented. Its first step is a device test that needs an API 24
image or device.

## Limitations

**Implemented and verified by execution:** PHC-016, 021 and 059 as described, by unit tests, instrumented tests and
journeys on the release build.

**Verified by reading code only:** log statements on paths that no journey reached; the Batch F1 review.

**Not verified:** hosted CI, physical phones, Android other than 15, Pi-hole other than the one above, TalkBack, battery use.

**Could not be verified:** hardware-backed key storage, a manufacturer's device transfer, erasure from flash storage.

**Assumptions:** the throwaway signature stands for the owner's in the upgrade; a database with rows inserted by SQL
stands for a large or damaged installation.

**Beyond the request:** PHC-097.

**Outstanding risks:** PHC-017; copies of old clear text that no update can reach; logs written by earlier versions.

## Acceptance criteria

| Criterion | Met | Note |
|---|---|---|
| Watchdog stops block until the owner acknowledges, and the shared lock works | Yes | `guards_test.py`; one real stop |
| Unpublished history sanitised; Batch F1 reviewed | Yes | |
| No new clear text; passwords, proxy passwords and sessions encrypted | Yes | |
| Android Keystore verified | In part | Emulator, API 35 only; no hardware key store |
| Real migration and in-place upgrade | Yes | From the published revision, with a throwaway signature |
| Clear text removed after a successful conversion | Yes | From the app's files; nothing claimed about flash storage |
| Incomplete conversion is shown, loses no connection, and has no clear-text fallback | Yes | |
| Lost key leads to entering the password again | Yes | |
| Backup and device transfer excluded | In part | A backup is refused; a device transfer could not be tried |
| PHC-021 corrected, HTTP cache removed | Yes | Removing an old cache: test only |
| Earlier authentication and management behaviour intact | Yes | The journeys above |
| Tests, coverage check and journeys on the named APK | Yes | |
| Documents and F2b specification | Yes | |

PHC-016 is **not closed** on an installation where a conversion failed and the old password was not yet deleted.

## State of the repository

| | |
|---|---|
| Branch | `feature/audit-remediation`, not pushed |
| Last production and test code | `6fca041` |
| After that | Documents only; the commit with this report is the last one |
| `docs/audit` | Unchanged since `e042473` |
