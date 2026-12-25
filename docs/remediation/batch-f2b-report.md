# Batch F2b: certificate trust

PHC-017. **Not accepted** when this was written; see the [acceptance report](pa-1-acceptance.md) for what came after.
The release verdict is **HOLD**.

How far each statement goes is said with these words: **Implemented** (code is in), **Executed** (seen in a test or on
the emulator), **Inspected** (read in the code only), **Not verified**. **Nothing of F2b has been independently
reviewed.**

## Design

| Connection | Accepts |
|---|---|
| `Standard` | What Android accepts for the app, including its own transparency rules |
| `UserAuthorities` | The same, and only when that refuses, authorities installed on the phone. The name must still match |
| `Approved` | Exactly one certificate, by the SHA-256 of all of it, for one connection, host and port, while it is valid. The name in it is not compared |

There is no choice that accepts every certificate, and the trust-all code is deleted. An approved certificate has a
client, connection pool and TLS sessions of its own. Before each request the certificate of the open connection is looked
at again, so an expired one is not used on a pooled or resumed connection. Editing or removing a connection closes its
client. Redirects are followed only to add or drop a trailing slash, or from HTTP to HTTPS on the same host.

Looking at a certificate, and the check of an old connection, end after the handshake: no request line, header or
password is sent.

## Migration (Implemented, Executed)

Over HTTP the old setting is dropped. Over HTTPS the connection is marked, and at its first use the normal check is made
without sending anything. If it passes, the connection is normal from then on. If not, nothing is sent until the user
decides. A server that does not answer leaves the check for later. No release of F2a is needed in between.

## Differences from the specification

- A redirect to another path of the same server is now refused. The specification allowed it; another path can be another
  service behind the same proxy, which would get the session and the proxy password.
- Taking trust back is saved without testing the server. A test of the whole connection would fail, so the approval
  could never have been removed.
- No check of key strength beyond what Android does.
- No single notice after the update. Each affected connection says what happened.

## Faults found in this batch's own work, and corrected before this report

| Fault | Found by |
|---|---|
| Closing the client of one approved certificate stopped the requests of all connections | A real-TLS test |
| A certificate that was just trusted was not shown on the form | The emulator |
| Removing an approval could not be saved (`e2cca29`) | Preparing an emulator journey |

## Tests (Executed)

On `e2cca29`: **1,036 unit tests**, none failed or skipped (966 after F2a); static analysis and formatting; coverage
minimums ([figures](coverage.md#after-pa-1-batch-f2b)); debug and release builds; **11 instrumented tests** on API 35.

Unit tests use real TLS handshakes with a server that keeps every byte of application data: trusted, self-signed, wrong
name, expired, not yet valid, installed authority with and without the choice and after removal, approval, replacement
also by a certificate Android accepts, another connection, revocation, expiry on a pooled and a resumed connection,
redirect to another server, inspection, and the check of an old connection. In all refusals the server received nothing.

## On the emulator

Release build on API 35, two disposable Pi-holes on a network without internet, a recording TLS relay, and disposable
authorities. "Confirmed by Android" was played by an authority added to the emulator's system store. That shows the path
through the system store and **not** compatibility with public authorities.

| Journey | Result |
|---|---|
| Upgrade from the published app, three connections with Trust All | Executed, passed |
| Passwords converted, none found in clear text in the app's files or log | Executed, passed |
| Old connection with a confirmed certificate changes over by itself | Executed, passed |
| Old connection with a self-signed certificate: 0 bytes, no retries on its own in 80 s | Executed, passed |
| "Not now" sends nothing; approval sends only after saving | Executed, passed |
| Installed authority: needs the choice and the installation; refused after removal, 0 bytes | Executed, passed |
| Another connection without the choice: its password is not sent | Executed, passed |
| The Pi-hole's own certificate approved; fingerprint equals the file on the Pi-hole | Executed, passed |
| Replacement shown beside the one approved before, approved, works | Executed, passed |
| Sending stops after the Pi-hole made a new certificate: 0 bytes, no new session | Executed, passed |
| Forget certificate: saved, then 0 bytes | Executed, passed |
| Expired and not yet valid: refused, cannot be approved, 0 bytes | Executed, passed |
| Changed after it was looked at; approval of another connection: 0 bytes | Executed, passed |
| Reverse proxy with its own sign-in; wrong password over HTTPS told apart | Executed, passed |
| Redirect: not followed, 0 bytes at the target. The message misleads (PHC-104) | Executed, passed |
| HTTP warnings; polling and blocking with two Pi-holes | Executed, passed |
| Rule changes with the new build | Not run; unit tests only |

[Evidence](evidence/batch-f2b-journeys.txt).

**Tested APK:** built from `e2cca29`, signed with a throwaway key, SHA-256
`0d4a109553a1709f1213be84c440b78073824fe6bcd988072b1d9650da3cbf48`.

## Not verified

- **Android 7 (API 24).** Only an API 35 image was available.
- Physical phones, hardware key store, installing an authority through the settings of a phone.
- Public certificate authorities and certificate transparency.
- Hosted CI: nothing was pushed.
- TalkBack.

## Remaining limitations

- With its default settings a Pi-hole makes a new certificate about every 45 days, and each needs a new approval.
- A refused old connection is looked at once for each part of a screen that asks (four handshakes per load). Nothing of
  the connection is sent.
- Approving is only as good as the comparison the user makes with the Pi-hole.

## Infrastructure, lock and history

- One watchdog stop before this batch's work was acknowledged by the owner; its record is kept. No further stop.
- The shared lock gives up at once by default, as decided. Its guard tests passed. The order of adoption elsewhere has
  **not** been confirmed by measurement.
- The unpublished commits were searched for other project names, private paths and co-author lines: none found.

## Score and blockers

Provisional, not a new audit: security 6 to 7, weighted total about 6.0 to 6.1 (audit 4.3).

Before a release: acceptance of PHC-017 after an independent review; a physical phone; Android
7 or a higher minimum version; a run of the hosted CI; the [release notes](release-notes-draft.md). Open findings by
severity are in [register.json](register.json).

See [PA-1 consolidation](pa-1-consolidation.md). PA-2 is not started.
