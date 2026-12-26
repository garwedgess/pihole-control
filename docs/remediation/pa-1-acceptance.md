# PA-1 acceptance and consolidation

25 December 2026. Code under review: `23ddf77`. The release verdict is **HOLD** and is separate from what is said here
about PA-1. Nothing was pushed, merged, published or released. PA-2 is not started.

How far a statement goes is said with these words: **Implemented** (code is in), **Reviewed** (by an independent
reviewer who did not write it, by reading), **Executed** (seen in a test or on an emulator), **Inspected** (read by the
author only), **Not verified**, **Blocked**.

## Recommendation

**PA-1: accepted with documented limitations**, among them that HTTPS to a Pi-hole's own certificate does not work on
Android 7.0 (PHC-114). PHC-017: **accepted with documented limitations**. Both are
recommendations to the owner.

No P0 and no P1 finding is open. What is missing before a release is a physical phone, the hosted CI, and the owner's
acceptance of the items in [Waiting for the owner](#waiting-for-the-owner).

## PHC-017 review

The first review **reopened** it. The corrections were reviewed twice more. The reviewer could not build or run
anything; execution is the author's.

| Found | Severity | Now |
|---|---|---|
| A redirect to another server was followed with two `Location` headers, or with `ws`/`wss` (PHC-105) | P2 | Corrected, tests failed first |
| Removing an installed authority did not stop open or resumed connections (PHC-106) | P2 | Corrected, tests failed first |
| The verdict shown could be about another certificate than the one shown (PHC-107) | P3 | Corrected |
| An old copy of a connection could create an approved client after "Forget" (PHC-108) | P3 | Corrected |
| Session left open when edited during sign-in; misleading message around a key store outage | P3 | Narrowed; the rest is a limitation of PHC-099 and 100 |
| Second pass: the correction itself could silently stop polling (PHC-109) | P3 | Corrected |
| HTTPS without a certificate to look at was let through; no way for this is known | – | Now refused |

| Criterion | Result |
|---|---|
| "Trust All" removed, normal validation, installed authorities apart | Reviewed, Executed |
| Approval narrow; expired and not yet valid refused; replacement stops traffic | Reviewed, Executed |
| Nothing sent before approval; looking at a certificate sends nothing | Reviewed, Executed |
| Redirects cannot take credentials elsewhere | Reviewed, Executed |
| Pooled and resumed connections cannot outlive trust | Reviewed, Executed in JVM tests with real TLS |
| Migration of old settings; encrypted storage intact | Reviewed, Executed |
| Real TLS in the environments tried | Executed: JVM, Android 15 and Android 7 emulators (PHC-114 on 7.0) |
| Management journeys | Executed, see [Runtime checks](#runtime-checks) |
| Limitations written down | Below |

**Limitations.** A request already past the check can finish after trust is taken away. On an open standard connection
only the server certificate's dates are checked again, not those of intermediates. An approval is only as good as the
comparison the user makes, and a Pi-hole makes a new certificate about every 45 days. Public certificate authorities,
certificate transparency, physical phones, hardware key stores and TalkBack are **not verified**.

## PHC-097 and credential storage

| Question | Result |
|---|---|
| One unreadable row does not hide the others, or stop their conversion | Reviewed, Executed with a real database |
| Missing keys and damaged ciphertext | Reviewed, Executed |
| Old clear text is not used; new secrets are never stored in clear text | Reviewed, Executed |
| A failed save keeps the working configuration; a lost password can be entered again | Reviewed, Executed |
| Running the conversion again cannot overwrite newer values | Reviewed, Executed |

**PHC-097: accepted with a documented limitation** (PHC-112). PHC-099 and 100 accepted with the limitations above, 101
accepted. **PHC-096** stays open as P3: nothing is lost, no failed save is called done, nothing is overwritten; only the
wording is wrong. PHC-098 and 102 stay open as P3.

PHC-016, 021 and 059 are accepted by the owner. PHC-016 is **not** resolved on an installation where old clear text
remains because converting it failed.

## Corrections after the F2b report

| What | Commit |
|---|---|
| PHC-105 to 108, PHC-104 (a refused redirect says so), limits of 099 and 100 | `7b2910c` |
| PHC-109 | `9c1dd71` |
| **PHC-110**, found while preparing the journeys, not by either review: with a damaged row, "All connections" changed the other Pi-holes and reported success. This broke the owner's order that it does nothing then, and it came from the PHC-097 correction | `23ddf77` |
| Test fixture: a full run failed twice because the test main thread was removed under running view models. No assertion changed | `5405bac`, `8dd8442` |
| The lab can start an Android 7 phone | `9a343bd` |

## Automated checks

Executed on `23ddf77`, clean build without caches: formatting, detekt, lint; **1,048 unit tests**, none failed or
skipped; coverage minimums; debug and release builds. No minimum, exclusion or rule was changed.

The TLS tests use real handshakes against a server that keeps every byte of application data, so "nothing was sent" is
observed, not inferred. Gaps the reviewer noted: the held-client test does not assert that the installed-authority
server received nothing.

## Runtime checks

Executed with the release APK built from `23ddf77`, signed with a throwaway key, SHA-256
`87b8048a78b75ce285f048cf7c4a2c1eea319aae0bcafff7650eac5c24656d8c`, on disposable Pi-holes, relays and authorities.
[Evidence](evidence/pa-1-final-journeys.txt). "Confirmed by Android" was an authority added to the emulator's system
store, which is **not** a public authority.

| §13 journey | Android 15 | Android 7.0 |
|---|---|---|
| Upgrade from the published app; credentials converted, none left in clear text or log | Passed | Passed |
| Certificate checks, approval, replacement, installed authority, expiry, redirect | Passed | Passed, except as below |
| Connection creation and editing | Passed | Passed |
| Rule creation, replacement, group assignment, explicit deletion, regex with special characters | Passed | Passed |
| Local DNS add, change, delete | Passed | Passed |
| Session renewal; answer of a change lost (sent once) | Passed | Passed |
| Two Pi-holes: the other one never changed | Passed | Passed |
| All connections: both; one unreachable; one unreadable row changes nothing | Passed | Not run |
| Polling recovery and accurate blocking state | Passed | Passed |
| Query of unknown type | Passed | Passed |

Management was done both over a certificate Android confirms and over an approved one. **On Android 7.0** a connection to
a Pi-hole's own certificate fails (PHC-114), so the journeys that connect straight to a Pi-hole's HTTPS could not be run
there; approval was shown with a P-256 certificate. A lost answer's message on screen was not captured: what was checked
is that one request went out and the list shows what the Pi-hole holds.

## Android versions

| | Android 7.0 (API 24, minimum) | Android 15 (API 35, primary) | Android 16, 17 |
|---|---|---|---|
| Instrumented tests (key store, empty states) | 11 of 11 | 11 of 11 | Not run |
| Upgrade from the published app, database migration | Executed | Executed | Not run |
| Key store encryption | Executed, emulator | Executed, emulator | Not verified |
| Standard and approved TLS | Executed, **not with P-384** (PHC-114) | Executed | Not verified |
| Installed authorities | Executed | Executed | Not verified |
| Certificate transparency | Not verified | Not verified | Not verified, on by default in 17 |
| Backup and device transfer excluded | Inspected | Inspected | Inspected |
| Core management | Executed | Executed | Not verified |

No Android 16 or 17 image was tried, although the app targets API 37. That is a gap for the physical-device checks.

**PHC-114, found now.** Android 7.0 apps can use only the P-256 curve, a fault of the platform that was fixed in a 7.1
release according to [public reports](https://community.letsencrypt.org/t/warning-android-7-0-clients-not-browsers-can-only-use-curve-prime256v1/23212).
A Pi-hole makes itself a P-384 certificate. Shown on the emulator with two certificates that differed only in the curve:
P-256 can be reviewed and approved, P-384 gives "No secure connection could be made" and 0 bytes are sent. The published
app used the same platform TLS. Nothing is weakened; HTTPS to such a Pi-hole is simply not available on 7.0. The minimum
was not changed. Choices for the owner: document it (proposed); raise the minimum to 25; or add the Conscrypt library,
which grows the APK and was not evaluated.

## CI and history

Prepared, not done: [proposal](ci-publication.md). A push of the work branch would build and upload a **signed** APK
from a public repository, so another branch name and a draft pull request are proposed. The history that would be
published was searched; see the proposal for what was and was not looked at.

## Physical phone

[Checklist](physical-device-checklist.md). It needs no key, data or password to leave the owner.

## Infrastructure

Every build and emulator ran through `scripts/limited.py` with its limits, one substantial workload at a time. The one
watchdog stop before F2b's work was acknowledged by the owner and its record is kept. **No stop** occurred since, by
`limited.py stops`. No other project was changed.

## Register

[register.json](register.json): 114 findings.

| Severity | Accepted | Verified | Implemented | Partly | Open |
|---|---|---|---|---|---|
| P0 | 3 | | | | |
| P1 | 14 | 1 | | | |
| P2 | 10 | 6 | 5 | 7 | 17 |
| P3 | 11 | 5 | 12 | 1 | 22 |

"Verified" was also seen in the running app or build; "Implemented" is code and tests.

### Waiting for the owner

- PHC-017, 097, 099, 100, 101: the review's verdicts.
- Implemented or Verified since earlier batches and never accepted: PHC-048, 061, 062, 063, 065, 067, 068, 077, 078, 080,
  081, 082, 085, 086, 087, 089, 103, and 104 to 110.

## Architecture

Better than at the audit: one owner of sessions and of HTTP clients per trust policy; requests tied to the connection
they are for; typed reasons for a failed refresh; passwords behind one class; one place that validates a connection.

| Debt, checked in the code | Do it? |
|---|---|
| Domain imports presentation or data types in 6 places; presentation imports data in 1 (PHC-043) | Yes, small, with an import test |
| Exception text shown on Local DNS, Diagnosis, Logs and Connections (PHC-022) | Yes |
| Typed changes lost when Android ends the app (PHC-020) | Yes |
| Two ways to read the list of connections, one lenient and one strict | Keep. Each has one reason, and both say it |
| Large view models (Filters 475 lines, Local DNS 367, Logs 318) | Split only when changed for a feature |
| Repeated dialogs, selection and log enums (PHC-044) | Only where a screen is changed anyway |
| New modules or a wholesale move to other state holders | No |

No `TODO` or `FIXME` in production code; 5 suppressions.

## Testing

| Scope (eligible) | Lines | Branches | Target | |
|---|---|---|---|---|
| Overall | 78.0% | 79.3% | 85% / 80% | Below |
| Domain | 98.8% | 92.7% | 95% | Met |
| View models | 96.7% | 84.3% | 90% | Lines met |
| Networking and sessions | 96.4% | 92.0% | 90% | Met |
| Repositories and data | 90.4% | 88.4% | 90% | Lines met |
| Everything else, mostly screens | 45.7% | 47.7% | – | The gap to the overall target |

Missing: end-to-end and contract tests in the repository (PHC-042). The emulator journeys exist only as scripts outside
it and would be lost with the machine. Instrumented tests do not run in CI.

## UI and features

Open: Back and tabs (PHC-019), TalkBack and charts (031, 032), faint text (033), large text, landscape and tablets (034,
035), dark mode with dynamic colours (036), wording and translation (046, 050, 052). The bottom navigation stays always
visible. No UI work was done.

Since the audit, blocking control, "All connections", rules and group assignment are complete
([matrix](feature-completeness.md)). Missing, all offered by the v6 API according to the audit's comparison with FTL 6.9:
block lists and gravity, search of which list blocks a domain, groups, clients, query paging, CNAME records, system
information, sessions and two-factor sign-in, teleporter. Android extras: tile, widget, shortcuts, biometric lock.

## Roadmap

Each phase needs approval. Every phase ends with the full checks and the journeys that exist by then.

**PA-2 and PA-3 should be one phase.** The old PA-2 was mostly structure; most of it has since been done or is not worth
doing. What is left is small, and what protects it is the journey suite that PA-3 would add.

| Phase | Findings | Scope and order | Depends on | For the user | Done when | Left out |
|---|---|---|---|---|---|---|
| **PA-2** safety net and small corrections | 041, 042, then 022, 020, 043, 047, 049, 096, 098, 102, 111, 112, 113, 114, 060, 066 | First the journey scripts into the repository with the lab, contract tests, instrumented tests in CI. Then the corrections | Owner accepts PA-1; CI run | Fewer regressions; readable errors; forms survive | Journeys run by one command; no exception text on screen; a form survives the app being ended | State rewrite; new modules |
| **PA-3** | – | Merged into PA-2 | | | | |
| **PA-5** features | 024, 025, 026, 027, 037, then lists and gravity, 028, 079, 083, 084, then search, groups, clients, 040 and system information | One feature at a time, API checked against a real Pi-hole first | PA-2 | The largest gap to the web interface | Each feature has a journey and states for loading, failure and old data | DHCP, network settings, update of Pi-hole |
| **PA-4** UI and accessibility | 019, 031 to 036, 046, 050 to 052, 054, 088, 095 | Back first, then TalkBack and contrast, then sizes | PA-2; new screens of PA-5 follow its rules from the start | Usable by more people and on more screens | Main journeys pass TalkBack and contrast checks on a phone | Redesign; hiding the bottom navigation |
| **PA-6** size and dependencies | 039, 044, 053, 055, 057, 058 | Remove first, then shrink, then update | PA-2, PA-4 | Smaller, faster app | Shrunk release build passes every journey | Optimising without a measurement |
| **PA-7** Android extras | – | Tile first; widget, shortcuts, lock only if asked for | PA-5 | Quicker everyday use | Per feature | Not needed for a release |
| **PA-8** final readiness | 056 | Independent audit, licence, privacy policy, signing key, store material | PA-2 to PA-6 | A release | Verdict other than HOLD | |

PA-5 comes before PA-4 because the missing management features are the larger gap. PA-7 can be dropped without harm.

## Scorecard

Provisional and by the author, **not** a re-audit. Earlier figures stay as they were: audit 4.3; after F2b, security 6 to
7 and weighted about 6.0 to 6.1.

Now: **security about 7** (certificate trust reviewed, and the defects it found corrected), **weighted about 6.1**. What
holds it down is unchanged: no end-to-end tests in the repository, accessibility, missing management features, no run on
a physical phone or in hosted CI.

## Blocked and remaining risks

- **Not verified:** physical phones, hardware key store, public certificate authorities, certificate transparency,
  TalkBack, hosted CI, device transfer, battery, a real network.
- **Risk:** both reviews and the author missed PHC-110 at first, because a correction changed what a list means for
  others that read it. A journey suite that includes damaged data would have shown it.
- **Risk:** the cost of reading installed authorities for every request of such a connection is not measured.
