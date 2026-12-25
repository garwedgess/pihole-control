# 8. Security and privacy

Mapped to OWASP MASVS 2 groups. Scores: security **3/10**, privacy **4/10**. No penetration test or traffic interception was done.

## What is at stake

The app holds the admin password for one or more DNS servers, and shows the browsing history of a household. Whoever has the password can redirect all DNS.

## MASVS summary

| Group | Finding | State |
|---|---|---|
| STORAGE | Passwords and session ids in clear text in the database | PHC-016, reproduced |
| STORAGE | Passwords, session ids and DNS history in the system log of release builds | PHC-003, reproduced |
| STORAGE | Data extraction rules are the empty template | Part of PHC-016 |
| CRYPTO | None used | PHC-016 adds Keystore |
| AUTH | A session id is sent to a different server | PHC-002, reproduced |
| AUTH | No logout, no two-factor login | PHC-040 |
| NETWORK | Trust-all certificates and no hostname check when enabled | PHC-017, confirmed |
| NETWORK | HTTP allowed everywhere with no warning | PHC-048 |
| PLATFORM | Only the launcher activity and the library `ProfileInstallReceiver` are exported | Good |
| PLATFORM | Password field uses the text keyboard | PHC-047, reproduced |
| PLATFORM | Unused CAMERA permission | PHC-038 |
| CODE | One known advisory in 286 packages, low reach | PHC-055 |
| RESILIENCE | No obfuscation or root checks | Accepted: open-source tool, little gain |
| PRIVACY | No analytics or crash reporting in the source | Good |
| PRIVACY | Google DataTransport components arrive with ML Kit | PHC-038. Whether they send anything was not tested |

## Exposure in practice

- **Logs.** Android stops other apps reading logcat. Bug reports, adb and support logs still contain it. For a public app this means passwords in issue reports.
- **Database.** Protected by the app sandbox. The risk is a rooted or seized phone, or data moved to a new one.
- **Trust-all.** The risk is anyone on the same Wi-Fi or path. Pi-hole's own certificate is self-signed, so many HTTPS users will switch this on.

## Certificates: recommended approach

Do not switch checking off. Use trust on first use:

1. On an untrusted certificate, show its SHA-256 fingerprint and the host.
2. The user compares it with the server and accepts it.
3. Store the fingerprint with the connection, and accept only that certificate.
4. If it changes, block and explain. Never accept silently.

Existing trust-all users should be asked to approve a certificate on the next connection.

## Order of work

PHC-003, PHC-002, PHC-016, PHC-017, then PHC-047, 048 and 038. After PHC-003 is released, advise users to change any password that may be in a shared log.
