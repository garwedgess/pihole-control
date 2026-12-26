# Batch F2: saved passwords and certificates (proposal, nothing implemented)

Two findings: **PHC-016**, the passwords are stored in clear text, and **PHC-017**, "Trust All Certificates" removes the protection of HTTPS.
This replaces the sections F4 and F5 of the [Batch F proposal](batch-f-proposal.md). Both change what is stored on every user's phone, so they need a review of
their own. No code of this batch exists. Implementation starts only after the owner has decided the [open questions](#decisions-for-the-owner).

## What is there now

| | |
|---|---|
| Secrets | `Password`, `AuthPassword` (proxy) and `Sid` (session) are plain text columns of the table `Connection` in `piholecontrol.db` (SQLDelight, schema version 1, no migration has ever been written) |
| Preferences | Hold settings, no secrets |
| Who can read them | Not other apps. Anyone with root, a forensic copy of the storage, or a copy of the app's data |
| Backup | `allowBackup="false"`, but both rule files are the empty samples. Android 12 and later on phones of some manufacturers ignores `allowBackup` for a transfer from phone to phone, and an empty `device-transfer` section means "everything" ([Android](https://developer.android.com/identity/data/autobackup)). So the database can reach another phone |
| Uninstalling | Removes the database and the app's keys in the Android Keystore |
| Certificates | Two HTTP clients. One checks as Android does. The other accepts every certificate with every name. The switch belongs to a connection, but it is a switch between "check" and "no check at all" |
| Certificates added by the user in Android's settings | Not accepted by either choice, because an app has to opt in to them |
| HTTP | Allowed, and what most people use at home. Nothing says that it can be read by others in the network |

### How a Pi-hole makes its certificate

Read in the source of FTL 6.6 (`src/webserver/x509.c`, `webserver.c`, `src/config/config.c`), because it decides which design can work:

- The certificate is made by a CA that the Pi-hole creates for this one certificate. The key of that CA is not stored.
- It is valid for **47 days** (`webserver.tls.validity`), and the Pi-hole replaces it two days before the end.
- **A replacement has a new CA, a new key and a new certificate.** Nothing in it proves that it comes from the same Pi-hole.
- It names `pi.hole` and `webserver.domain`. It never names an IP address, so a connection by address always fails the check of the name.
- With `webserver.tls.validity = 0` a newly made certificate is valid for about 30 years and is not replaced.

So with the default settings *any* design that remembers a certificate, its key or its CA has to ask again about every 45 days. That is the main weakness of
approving certificates, and it is not one the app can remove.

## Threat model

| Attacker | Passwords, now | after | HTTPS with the switch on, now | after |
|---|---|---|---|---|
| Another app on the phone | Protected by Android | Same | – | – |
| A copy of the app's files (backup, transfer, forensic image without the running phone) | Reads everything | Gets values without the key | – | – |
| Root or malware with the app's rights on the running phone | Reads everything | **Can still have them decrypted.** The key cannot be copied, but it can be used | – | – |
| Someone who listens in the network | – | – | Protected | Protected |
| Someone who can redirect traffic in the network | – | – | **Reads the password** | Fails, unless the user approves the attacker's certificate |
| Any of these, with an HTTP connection | – | – | Reads everything | **Reads everything.** F2 does not change that, it says so |

Not covered: a phone without screen lock in the wrong hands with the app open, a Pi-hole that has itself been taken over, screenshots, the keyboard.

## PHC-016: storage

### Design

- One AES-256 key in the **Android Keystore**, for AES-GCM (`AES/GCM/NoPadding`), made at the first use. Available on every supported version (minSdk 24).
- Each secret is encrypted on its own with a fresh nonce made by the Keystore, stored as `version | nonce | ciphertext`. The id of the connection and the name of the
  column are authenticated with it, so a value that is moved to another row or column does not decrypt.
- The key does **not** require the user to unlock. The app polls without the user, and keys that require it are lost for good when the screen lock is
  removed ([Android](https://developer.android.com/reference/android/security/keystore/KeyPermanentlyInvalidatedException)).
- Host, port, name and options stay readable. They are private, but the app must be able to show a connection whose secrets are lost.
- One class encrypts and decrypts, behind an interface in the domain layer. Only the connection DAO uses it. No new dependency.
- The session id is treated like the password: while it is valid it is worth as much.

### Alternatives

| | Why not |
|---|---|
| Jetpack `security-crypto` | All of it is deprecated since 1.1.0 (July 2025), no further release is planned, and Google points to the Keystore itself ([release notes](https://developer.android.com/jetpack/androidx/releases/security)) |
| Tink with `datastore-tink` | Maintained, released with DataStore 1.3.0 (October 2026). But it encrypts a DataStore file, and the app has a database. The secrets would live in a second store that has to be kept in step with the first. Tink's own key set would be one more thing that can be lost |
| SQLCipher | Encrypts everything, needs a large native library, and its key still has to be kept in the Keystore |
| Not storing the password, only the session | A session ends after 30 minutes without use by default, so people would type the password constantly |
| A key that needs fingerprint or PIN | Stronger against a stolen running phone, but it prevents automatic recovery and loses the key when the screen lock changes. Could be an option later |

### Migration

Schema 1 → 2 adds nullable columns for the encrypted values. It contains no encryption, because the Keystore can fail and a failing schema change would keep the app from
starting. The values are moved by a step that runs before the first connection is read:

1. For each connection with a value in an old column and none in the new: encrypt, write, **read back, decrypt and compare**, and empty the old column. All in one
   transaction for each connection.
2. When no old value is left: checkpoint the write-ahead log, `VACUUM`, checkpoint again. `secure_delete` is on from the start.
3. The old columns are removed one version later, not in this one.

| Situation | Result |
|---|---|
| Several connections | Each is moved on its own. One that fails does not hold up the others |
| Interrupted at any point | A transaction is complete or did not happen. The next start continues with what is left. Step 2 is repeated until it has been recorded as done |
| Runs again | Finds nothing to do. A new value is never overwritten by an old one |
| The key cannot be made, or encryption fails | The connection stays with "Sign-in needed: this phone could not store the password safely". The old value is neither used nor deleted, and the next start tries again. The user can delete it there. **Nothing is ever newly written in clear text** |
| A new password when the Keystore fails | Not saved, and the form says so. It can be used until the app is closed |
| The key is gone, or a value does not decrypt | The connection stays with name, address and options. It shows "Sign-in needed", and asks for the password. The unreadable value is replaced when a new one has been stored |
| Restored on another phone | The database is excluded from cloud backup and from transfer. If it gets there anyway, the key does not: same as the row above |
| A failure that passes (Keystore busy) | Told apart from a lost key. The value is kept and tried again. Only "does not decrypt" and "the key does not exist" ask for the password |
| Back to an older version of the app | Not possible. The old version cannot open the database. The release notes must say so before the update |

**What this does not promise.** The old text disappears from the live database, its free pages and its log as far as SQLite's functions do that, and a test searches the files.
Flash storage keeps old blocks, and copies made earlier (backups, transfers, images) are out of reach. The app must not say that old passwords were
"securely erased". Someone who is worried about that should change the password on the Pi-hole after the update. The release notes should say this too.
SQLite documents `VACUUM` as removing deleted content ([VACUUM](https://sqlite.org/lang_vacuum.html)), but its forum has a report of leftovers with a write-ahead log
([thread](https://sqlite.org/forum/forumpost/3b069c23f7)). That is why the test looks at the files on each supported Android version, instead of trusting the call.

## PHC-017: certificates

### Design

**Android decides first, as it does for every app.** Only when that check fails can the user approve one certificate for one connection.

| Server | Behaviour |
|---|---|
| Public certificate, also at a reverse proxy | Accepted, name and dates checked, nothing asked |
| Private CA | Accepted when the user has installed the CA in Android's settings, name and dates checked. The app opts in to those. **Recommended for everyone who has a CA**, because it survives renewals |
| Self-made (also the Pi-hole's own) | Refused, and the app offers to look at the certificate. After approval exactly that certificate is accepted, for that connection |
| Wrong name, right CA | Refused. Can be approved the same way, and the question says which names the certificate has |
| Expired, not approved | Refused. The question says that it has expired |
| Expired after approval | Refused, with a new question. An approval is not a permission for ever |

**How approval works**

- *What is stored:* the SHA-256 of the whole certificate, and the address and port it was approved for.
- *Scope:* the connection **and** its address and port. A changed address or port needs a new approval. Another connection to the same Pi-hole needs its own.
- *The name:* for an approved certificate the name is not compared. This is the "justified alternative" to checking it: the name shows *which* certificate belongs to a server,
  and here the user has named the exact certificate. Any other certificate is refused even with the right name. Without an approval the name is always checked.
- *Order:* the fingerprint is read in a handshake that the app then ends. **No request, password or session is sent before the approval.**
- *Redirects:* to another host or port, or from HTTPS to HTTP, are not followed. There is no automatic change to HTTP anywhere.
- *Implementation:* a client for each approved connection, with a trust manager that knows one fingerprint. OkHttp's `CertificatePinner` is not enough: it adds a check to Android's,
  and cannot accept what Android refuses. No open TLS connection may be used by two connections, so each client has its own pool.
- `AllCertsTrustManager`, `AllowAllHostnameVerifier` and the client that uses them are deleted. The lint suppression goes with them.

**What the first approval is worth.** It protects every later connection: nobody can put another certificate in between unnoticed. It does **not** protect the first one:
someone who is in between at that moment is approved. Only comparing the fingerprint over another way closes that gap.

- *Shown:* SHA-256 in groups, names, issuer, first and last day, and why Android refused it.
- *Comparing:* on the Pi-hole itself, `openssl x509 -in /etc/pihole/tls.pem -noout -fingerprint -sha256`. The dialog shows the command. A look at the web interface over the same network does not help,
  because it can be redirected in the same way.
- *Buttons:* "Not now" is the prominent one. "Trust this certificate" does not claim that anything was verified.

**When the certificate changes** the connection stops: no polling, no retry, no password. It says "The certificate of this Pi-hole has changed" and shows the old and new fingerprint, and
the dates. If the old one was about to expire, it says that a Pi-hole renews its own certificate about every 45 days, that this *may* be the reason, and that the app cannot know. A
connection in this state is a failed instance in All Connections, as today.

**Taking it back:** "Forget certificate" in the connection. Deleting the connection does it too. The app then closes the open connections of that client.

**Renewals.** With default settings the question comes back about every 45 days, and people who are asked often stop reading. Three ways out, in this order, named in the
dialog and the help: a public certificate or a private CA; a longer validity on the Pi-hole (`webserver.tls.validity`); comparing each time. The app must not
offer "always accept renewals", because an attacker's certificate looks exactly like one.

### Alternatives

| | Why not |
|---|---|
| Remember the public key instead of the certificate | Usually survives a renewal. Not here: a Pi-hole makes a new key each time. It would also accept a new certificate with other names unasked |
| Remember the Pi-hole's CA | The CA is new each time as well |
| Import a CA file in the app | Works for private CAs without a system-wide setting. More screens, more code. Later, if someone asks for it |
| Only what Android accepts | The safest and simplest. Locks out everybody who uses the Pi-hole's own certificate, and they would go to HTTP |
| Keep the switch with a stronger warning | The hole stays |

### Connections that have the switch on today

1. The update turns the switch into "needs approval". It does **not** connect and store whatever certificate it finds. Nothing was ever checked, so nothing is known.
2. These connections send nothing until the user has decided. They stay in the list, with all their data.
3. The first start says it once: what the switch did, that it is gone, and which connections need a look.
4. If Android accepts the certificate without help, nothing is asked. That can be found out without sending a password.
5. A connection with the switch on and **HTTP** loses the switch without a question, because it had no effect.

This interrupts these users once, on purpose. The app has no widgets, notifications or background work, so nothing else stops unseen.

### HTTP

HTTP keeps working. Blocking it would lock out most homes and gain little, as long as the Pi-hole's own certificate needs an approval every few weeks. But the app stops being silent:

- One line in the form when HTTP is chosen: "Not encrypted. Others in this network can read the password and the DNS queries."
- A small open lock with a text for screen readers in the list of connections. No dialog that has to be dismissed every time.
- A stronger text for an address that is not private (not RFC 1918, link-local, ULA, a single label or a local domain). There the traffic crosses the internet.
- Never a change from HTTPS to HTTP by the app, and no suggestion to do that when HTTPS fails.

This is the text part of PHC-048. Trying HTTPS first when a connection is added stays out.

## Compatibility and risks

| Risk | Answer |
|---|---|
| A connection is lost in the migration | Rows are never deleted. Compare before the old value is cleared. Tests stop it after every statement |
| A phone with a faulty Keystore | The rows "key cannot be made" and "does not decrypt" above. The error is recorded without the value |
| Users of the switch think the app is broken | The message at the first start, and a state with a button instead of an error |
| People approve without reading | Cannot be prevented. Fewer questions help most, hence CAs first |
| Opting in to user CAs lets a CA that somebody else installed (employer, "security" app) read HTTPS | True, and it is true for Chrome on that phone too. Decision 3 |
| Leftovers of old passwords | See "What this does not promise" |
| Responses cached on disk | Several HTTP clients share one cache folder (PHC-059). No response was found in it so far, but it was not checked for every kind of request. Switch the cache off in F2, or prove that it stays empty |
| No way back to the old version | Release notes. Two releases (first storage, then certificates) make it easier to find a cause |

## Order of work

F2a storage, then F2b certificates, each with its own acceptance. F2b needs the schema of F2a. Before F2b, "Trust All Certificates" stays as it is, and the reports must keep saying so.

## Test plan

Everything through `scripts/limited.py`, one workload at a time, with disposable Pi-holes, certificates and signing keys only.

| Area | Cases | Where |
|---|---|---|
| Storage rules | Format, unknown version, value moved to another row or column, changed byte, fresh nonce each time | Unit tests with a real AES key without the Keystore |
| Migration | 0, 1, 20 connections; empty, long and non-Latin passwords; stop after each statement; second run; encryption fails for one of several | Unit tests on a real SQLite file |
| Keystore | Key made, key deleted between two starts, key creation fails, process killed during the migration | Instrumented, Android 7 (API 24) and the current version |
| Update | Install the last release build, add several connections, install the new one over it with the same disposable key, all connections work, no old value in the database, the log or the journal | Emulator and two Pi-holes, release build |
| Backup | Cloud backup and transfer with `bmgr` and the local transport: the database is not in it. A database copied without its key: "Sign-in needed" | Emulator |
| Certificates, real TLS | nginx in front of a Pi-hole, certificates from a disposable CA. "Public" is played by a CA in the system store of the emulator. Trusted, private CA installed and not installed, self-made, expired, not yet valid, wrong name, incomplete chain, base path | Emulator, isolated network |
| The Pi-hole's own certificate | Approve; delete `/etc/pihole/tls*` and restart, which is the documented way to get a new one; refuse; approve again; forget | Emulator and Pi-hole |
| Nothing leaks before approval | The server records every byte after the handshake: no request before the approval, none after a change, none after "forget" | A recording TLS server |
| Isolation | Two connections with different certificates, each offered the other's; same host with two ports; changed address and port | Unit tests with TLS, and emulator |
| Old switch | Update with the switch on, with HTTPS and HTTP, with a public and a self-made certificate: no request before the decision | Emulator |
| Wrong password | Over approved HTTPS: "password refused", not "certificate" | Emulator |
| Logs | Release build: no password, session, host or fingerprint in any of the journeys | Emulator |

A mock that says "certificate invalid" does not count for any row that says TLS.

**Needs a real phone:** the Keystore in hardware, a manufacturer's transfer from phone to phone, installing a CA in the settings of a current version, changing the screen lock, and an update over the
owner's installed app. Until then these are "not verified". Updating the owner's own app needs their signing key and is theirs to do.

## Accepted when

1. No password, proxy password or session is in the database, its log or its journal, after a fresh installation and after an update.
2. In no tested failure is a connection lost, and in none is a secret written in clear text.
3. After a lost key every connection can be used again by typing its password, without entering anything else.
4. No code accepts a certificate that neither Android nor the user has accepted. The trust-all classes are gone.
5. Approval for one connection has no effect on another, and does not survive a change of address or port.
6. A recording server sees no HTTP request before approval or after a change.
7. A connection that used the switch sends nothing until its user has decided.
8. No text in the app or its documentation promises erasure, or calls HTTP safe.
9. All of it shown with the release build. What needs a phone is listed as open.

## Decisions for the owner

| | Question | Recommended | Why | If not |
|---|---|---|---|---|
| 1 | Connections with "Trust All Certificates" stop after the update until their certificate is approved | Yes | Everything else either keeps the hole or guesses | PHC-017 stays open for those users |
| 2 | Accept that the Pi-hole's own certificate needs a new approval about every 45 days with default settings | Yes, with the advice above | The app cannot tell a renewal from an attack | Only certificates that Android accepts, and more people on HTTP |
| 3 | Accept CAs that the user has installed in Android | Yes | The only convenient way to safe HTTPS at home that survives renewals | Private CAs need an approval too, or an import in the app |
| 4 | When the Keystore fails, the connection asks for the password at each start instead of storing it in clear text | Yes | The brief excludes a fallback to clear text | – |
| 5 | No return to an older version after the update | Yes, stated in the release notes | Supporting it means keeping the clear text | PHC-016 stays open |
| 6 | Two releases, F2a then F2b | Yes | A failure is easier to find | One larger release |
| 7 | HTTP: a permanent small note, no blocking | Yes | See above | Silent as today, or blocked |

Decisions 1 to 5 must be made before F2 starts. 6 and 7 can wait until F2b.
