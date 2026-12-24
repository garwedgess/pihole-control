# Passwords in the system log (PHC-003)

## What was exposed

Every build up to and including `b801acf`, **debug and release**, wrote complete HTTP traffic to the Android system log:

- the Pi-hole password, on every login and every automatic session renewal, right or wrong;
- session ids, in the login response, the cookie and the header of every request;
- the Basic Auth header, if a proxy was configured;
- queried domains, client names and addresses, filter rules and local DNS records, on every refresh.

HTTP logging has been in the app since its first version (June 2023). The full-traffic logger was added in January 2025 with support for the Pi-hole v6 API, whose login sends the password.

## Who could read it

Ordinary apps cannot read another app's log. It can be read over USB debugging, by system or manufacturer apps, on rooted phones, and **by anyone who receives a bug report or a saved log**.

## Advice for users of an earlier build

1. Update once a fixed build is available.
2. Change the Pi-hole password, and the proxy password if there is one, if a log or bug report from the phone was ever shared, or if the phone was connected to a computer that is not trusted. Use a new password everywhere the old one was reused.
3. Delete saved logs and bug reports, and ask anyone who received one to do the same.
4. End old sessions in the Pi-hole web interface.

The update does not remove anything already logged. The live log is small and is overwritten or lost at a restart, but copies stay until someone deletes them. Treat any earlier log as containing the password.

## What the app logs now

| Event | Entry | Debug | Release |
|---|---|---|---|
| Successful request | Method, known path words, status, time | Yes | No |
| Refused or failed request | The same, or the exception type | Yes | Yes |
| Other failures | Exception types and stack frames, never their messages | Yes | Yes |

Unknown path parts become `*`, so a rule's domain never appears: `DELETE /api/domains/deny/exact/*`. The app never logs hosts, queries, headers or bodies. A crash is different: see Limits. `ConnectionEntity.toString()` shows only the id.

Exception messages are left out because they contain hosts, addresses and response text. The HTTP logging libraries are gone, so they cannot be switched back on by accident.

## Verification

Release APK (SHA-256 `02a015bc…ab144`) and debug APK on an Android 15 emulator, against two disposable Pi-holes with marked passwords, domains, rules and host names:

1. Fresh install, wrong password, then the right one.
2. Every main screen, the query log with the marked domains on screen, Local DNS, and one rule deletion.
3. Pi-hole stopped while the app was in use, then started again.
4. Search of all log buffers for both passwords, the wrong password, session ids, domains, rules, record names, addresses.

| Build | Lines from the app | Lines containing a marker |
|---|---|---|
| Original release | – | Passwords present; 183 lines with session ids |
| Release now | 357 | **0** |
| Debug now | 465 | **0** |

`sid=` also appears 4 and 6 times in lines from Android's `servicemanager`. Those are SELinux labels, not sessions. Raw result: [evidence/log-check.txt](evidence/log-check.txt).

In the debug build's private storage, no response was in the HTTP cache. The database does hold the password in clear text; that is PHC-016 and still open.

Automated: `LogPrivacyTest` sends real requests through the production clients and searches the log. `PrivateLogTreeTest` covers messages, nested exceptions and levels.

## Checked again in Batch B

The release APK was used with forced session expiry, shared renewal, a wrong password, two Pi-holes, outages, malformed answers, duplicate records and a proxy with Basic Auth: 1,929 lines from the app, **0** with a marker ([journeys](evidence/emulator-journeys-batch-b.txt)). The debug APK was not run through these.

## Checked again in Batch D

The release APK after fifteen journeys with rules, groups, Local DNS, diagnosis messages, refusals and lost answers on two Pi-holes: 76,451 lines of the whole system log, **0** with a password, address, session, rule, record, group or connection name ([end of the output](evidence/batch-d-journeys-final.txt)).

## Checked again in Batch E

The release APK after repeated outages, a changed password, missing networks, lost answers and the journeys of Batch D: 109,739 lines of the whole system log, **0** with a password, address, session, rule, record, group or connection name ([end of the output](evidence/batch-e-journeys.txt)). A failed refresh is logged with the kind of exception only.

## Checked again in Batch F1

The release APK after creating, testing and editing connections, wrong passwords, unusual queries and the journeys of Batches C to E: 439 lines from the app, **0** with a password, address, session, rule, record, group or connection name. In the 202,528 lines of the whole system log, domain names appear only in the output of the tool that reads the screen for the test ([output](evidence/batch-f1-journeys.txt)).

## Limits

- If the app crashes, Android itself prints the exception message. The app cannot filter that. One such crash printed the address and name of a Local DNS record. It is fixed (PHC-061), but another crash could print other data.
