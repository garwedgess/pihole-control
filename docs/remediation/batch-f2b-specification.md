# Batch F2b: certificate trust (specification, nothing implemented)

Finding **PHC-017**: "Trust All Certificates" removes the protection of HTTPS. It stays open until this is implemented and
accepted. This replaces the certificate part of the [F2 proposal](batch-f2-proposal.md), which has the threat model and how
a Pi-hole makes its certificate, and takes in the owner's seven decisions on it.

## 1. Trust policy of a connection

One value for each HTTPS connection. There is no policy that accepts everything.

| Policy | Accepts | Name | Dates | When the certificate changes |
|---|---|---|---|---|
| `Standard` (default) | What Android's system CAs confirm | Checked | Checked | Nothing is asked if the new one passes |
| `UserCertificateAuthorities` | System CAs and CAs the user installed in Android | Checked | Checked | Nothing is asked if the new one passes |
| `ApprovedCertificate(sha256)` | Exactly that certificate, whatever Android thinks of it | Not compared | Checked | Everything stops until the new one is approved |

- A connection changes policy only by the user's choice. An approved connection does not fall back to `Standard` because a new
  certificate happens to pass Android's check.
- The fingerprint is the SHA-256 of the whole certificate (DER). It is not a public key pin.
- Storage: two columns, the policy and the fingerprint, added by the next schema migration. Neither is a secret. The approval
  belongs to the connection and to its scheme, canonical host and port. When one of those changes, the policy returns to
  `Standard` and the fingerprint is removed, in the same transaction.
- The base path is **not** part of the approval: it does not change who holds the other end of TLS. It does change which
  service behind a proxy gets the credentials, and a changed path is already tested as a new connection before it is saved.

## 2. User-installed certificate authorities

Only for a connection that chose it. The network security configuration cannot do this: its trust anchors are declared for
the app or for domain names fixed at build time, so `src="user"` would widen trust for every connection.

Planned: a trust manager from `TrustManagerFactory`, initialised with `KeyStore.getInstance("AndroidCAStore")`, which holds
the system and the user's authorities; OkHttp's own host name check stays. **To prove on a device before building the rest:**
that this trust manager accepts a user CA on API 24 and on the newest version, rejects an unknown CA, and what the
network security configuration and certificate transparency do with it (Android's
[documentation](https://developer.android.com/privacy-and-security/security-config) does not say).

The switch says: "Certificates issued by authorities installed on this phone, by you or by whoever manages it, are accepted
for this connection."

## 3. Approving one certificate

### Discovery

1. Only after the user asks, from the failed state of an HTTPS connection or the form.
2. A TLS handshake on a socket of its own, with a trust manager that records the chain and then **always throws**. The
   handshake cannot complete, so the socket cannot carry a request. No HTTP client, pool or session cache is shared with it.
3. Shown: endpoint, SHA-256 in groups, subject names, issuer, first and last day, why Android refused it, and whether the
   name matches.
4. Comparing: on the Pi-hole itself, `openssl x509 -in /etc/pihole/tls.pem -noout -fingerprint -sha256`. The dialog says that
   only a comparison over another way protects this first approval: an attacker who is present now would be approved.
5. "Not now" is the prominent button.

The request with the credentials is checked again by the client of the connection (below). A certificate that changes between
discovery and that request is refused there.

### What cannot be approved

| Certificate | Result |
|---|---|
| Expired or not yet valid | Refused, without an approval button. Correct the server's certificate or the clock of the phone or server |
| Weak or unsupported signature, key or protocol, as the platform defines them | Refused. The app does not lower TLS settings |
| Wrong name | Can be approved. The dialog says so, shows the names it has and the address used, and why that happens: a Pi-hole's own certificate names `pi.hole`, never an IP address |

Accepting a wrong name is an alternative identity check, not no check: the name says which certificate belongs to a server,
and here the user has named the exact certificate for this endpoint. Any other certificate is refused, also with the right name.

## 4. Enforcement

- `ApprovedCertificate`: an `X509TrustManager` that compares the SHA-256 of the leaf with the approved one and calls
  `checkValidity()`, in an `SSLContext` of its own. Its host name verifier accepts a name only when the peer's leaf has that
  same fingerprint. Both live in one small class. There is no verifier that returns true.
- One client for each approved connection, derived from the shared OkHttp client with **its own connection pool and its own
  SSL context**. `newBuilder()` shares the pool unless told otherwise. `Standard` connections share one client, as do the
  user CA connections. No client is made for a request; they are kept by (connection, endpoint, policy, fingerprint).
- Pooled connections and resumed sessions do not call the trust manager again. So when a certificate is forgotten, the policy
  or endpoint changes or the connection is removed, its client is dropped: cancel its calls, evict its pool, and discard its
  SSL context with the session cache.
- A network interceptor checks before each request that the certificate of the pooled connection has not expired since the
  handshake, and for an approved connection that its fingerprint is still the approved one.
- HTTP/1.1 only, as today, so no connection is shared between hosts by coalescing.
- Redirects stay as `RequestSafetyInterceptor` has them: only to the same host, and from HTTP to HTTPS. Never to HTTP.
  For an approved connection also not to another port.
- A request that was refused by the policy is not retried. The connection goes into "certificate changed" or "certificate not
  accepted", which polling treats like a refused sign-in: it waits for the user. No password, session or proxy header has been
  sent, because the handshake failed.
- Deleted: `AllCertsTrustManager`, `AllowAllHostnameVerifier`, the trust-all client, its annotation and the lint suppressions.

## 5. Changed certificate

The connection stops and says "The certificate of this Pi-hole has changed", with the old and new fingerprint and dates. If the
old one was about to expire it adds that a Pi-hole renews its own certificate about every 45 days and that this **may** be the
reason; the app cannot know. In "all connections" it counts as a failed instance. Approving renews the fingerprint;
"use normal checking instead" is a separate choice.

Recommended to users, in this order: a certificate that Android trusts by itself; a private CA; approval with a comparison at
each change. A longer validity on the Pi-hole (`webserver.tls.validity`) is possible, and a very long one is not the answer.
The app never changes a Pi-hole's certificate settings.

## 6. Existing connections

| Today | After the update |
|---|---|
| HTTP with the switch on | Switch removed. Nothing else changes: it had no effect |
| HTTPS with the switch off | `Standard` |
| HTTPS with the switch on | "Certificate review needed". It keeps all its settings and sends nothing |

For a connection under review the app may first make a handshake under `Standard`, which sends nothing of the connection. If that
passes, the connection becomes `Standard`. If not, the user chooses: approve the certificate, use installed authorities, or
leave it. Nothing is approved by being seen first. One notice after the update says what the switch did, that it is gone, and
which connections need a look.

## 7. HTTP

Kept. One line in the form: "Not encrypted. Others on the network can read the password and your DNS queries." A small symbol
with a text for screen readers beside the connection, no repeated dialog. A stronger line when the address does not look local
(not private, link-local or unique local, not a single label or `.local`/`.lan`/`.home.arpa`): "This address may be reachable
from outside your network." Neither a private address nor a local name is called safe. HTTPS is never changed to HTTP, and a
certificate failure does not suggest it.

## 8. Verification

Real TLS from nginx in front of disposable Pi-holes, with certificates from a disposable CA, on an isolated network, with a
server that records every byte after the handshake. A mocked failure proves nothing about TLS.

| Group | Cases |
|---|---|
| Standard | Trusted certificate; wrong name; expired; not yet valid; incomplete chain; renewal that stays trusted |
| User CA | Installed and chosen; installed and not chosen; not installed |
| Approval | Self-made; wrong name; expired (no button); changed; changed to a system-trusted one; changed between discovery and sign-in; forgotten |
| Isolation | Two connections with opposite policies; one host with two ports; endpoint edited; connection deleted |
| Proxy | Base path; Basic Authentication; redirect to another host; HTTPS to HTTP |
| Reuse | Pooled connection and resumed session after forgetting; expiry while pooled |
| Nothing leaks | No request before approval, after a change or after forgetting |
| Migration | Switch on with HTTPS (trusted and not) and with HTTP |
| Logs | Release build: no password, session, host or fingerprint |

The "public CA" is played by a disposable CA in the emulator's system store. That shows the path through the system store, not
compatibility with public CAs: certificate transparency is on by default for apps that target API 37, and a test CA in the
system store has no transparency records. Plan for a debug-only network security configuration for that CA, or run this case on
API 36, and say which was done. A physical phone is needed for installing a CA through current settings screens.

## 9. Order of work

1. The device test of section 2. If it fails, stop and bring alternatives (importing a CA file in the app). It needs
   Android 7 (API 24) as well: only an API 35 emulator was available for F2a, so an image or a device is a prerequisite.
2. Schema and policy, with the migration of section 6.
3. Clients and enforcement, with the TLS tests, before any dialog.
4. Screens and texts.
5. Delete the trust-all code.

## Open for the owner

| Question | Recommended |
|---|---|
| A connection under review whose certificate passes `Standard` changes over without asking (section 6). Acceptable? | Yes: it is what a new connection would do, and the notice names it |
| Certificate transparency applies to `Standard` connections because the app targets API 37. A certificate from a public CA passes; keep the platform default? | Yes, keep the default |
