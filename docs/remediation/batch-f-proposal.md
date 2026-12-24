# Proposal for PA-1 Batch F: log, chart, connection form and secrets

**Status: proposal. Nothing here is implemented.** Covers the last open P1 findings: PHC-006, 010, 013, 016 and 017.
PHC-015 is not part of it any more, see the [Batch E report](batch-e-report.md#phc-015).

## Order

| | Findings | Why here | Size | Needs |
|---|---|---|---|---|
| **F1** | PHC-013 with the rest of 023, and 021 | The only crash an ordinary user meets on the first screen. One form, one ViewModel. The later steps change the same form | M | – |
| **F2** | PHC-006 | One unusual query makes a main screen unusable. Independent | M | – |
| **F3** | PHC-010 | Wrong times on Home. Small and independent | S | – |
| **F4** | PHC-016 | Passwords in clear text. Brings the first database migration | M | F1, so that the form is tested before its storage changes |
| **F5** | PHC-017 | Certificates | M–L | F4: the approved certificate needs a new column. F1: the form asks for it |
| **F6** | PHC-030, unused part | Remove code | S | – |

F1 to F3 and F6 need no decision and can be one review. **F4 and F5 should be a review of their own**: they change what is stored on every
user's phone, and a mistake there loses connections or locks people out. If the batch has to be cut, cut there.

## F1: the connection form

**Now:** an empty port crashes the app when saving. Addresses ending in .250 to .255, names without a dot and IPv6 are called invalid.
The message is literally "%s is not a valid host". Save works although errors are shown. An edit is saved without trying it, so a wrong password shows up
later. The Realm field changes the user name.

| | |
|---|---|
| Change | One function turns the form into a connection or a list of errors, and Save uses its result. Hosts are checked by OkHttp's own parser, not by a regular expression. IPv6 is accepted with and without brackets. The port is a number from 1 to 65535 |
| Editing | Signs in first, like adding. If that fails: "Save anyway" or go back. Only a changed name is saved without trying |
| Realm | Edits itself. Removing the field is possible too, because the app sends the user name and password anyway. That is a question for the owner |
| Not included | Trying HTTPS first and warning about HTTP (PHC-048), keeping the form on rotation (PHC-020) |

**Tests:** a table of hosts and ports, valid and invalid; Save with errors sends nothing and does not crash; an edit with a wrong password is not saved without "Save anyway"; typing in each field changes only that field; an edit during a sign-in renewal survives (exists since Batch B).
**Journey:** add by IP, by name, by IPv6; empty port; edit with a wrong password, both answers.
**Accepted when** every row of the table behaves as listed, nothing crashes, and no edit is saved untested without the user saying so.

## F2: the query log

**Now:** query type, status, reply and DNSSEC state are closed lists. A value that is not in them throws, and with it the whole log. The lists exist
twice, in the data and in the domain layer.

| | |
|---|---|
| Change | One definition for each. An unknown value keeps its raw text and is shown as it is ("TYPE257"). An unknown *status* gets a neutral colour and is counted neither as blocked nor as allowed |
| One broken row | A row without an id or a time is left out and counted, and the others are shown |
| Filter | A type that only appears in the suggestions can be chosen like any other |
| Not included | Loading more rows (PHC-025), filters that work before the log has loaded (PHC-026) |

**Tests:** recorded answers with TYPE257, unknown status, reply and DNSSEC values, a missing field, an empty list; the filter with an unknown type; the exact number of rows.
**Journey:** a CAA query on a real Pi-hole with the log open, old and new app.
**Accepted when** a log with any unknown value shows all its rows.

## F3: the chart

**Now:** one conversion stores milliseconds and another reads them as seconds, so the labels are meaningless. A test locks that in.

| | |
|---|---|
| Change | One type for a moment (`Instant`) from the answer to the label, and one place that writes the label, in the time zone and the 12/24-hour setting of the phone |
| The test | `QueriesOverTimeMapperTest` asserts the wrong value. It is corrected, not removed |

**Tests:** known times in two time zones, on both days the clocks change, with 12 and 24 hours; both charts give the same label for the same moment.
**Journey:** both charts next to the time of the server.
**Accepted when** both charts show the server's times.

## F4: secrets on the phone

**Now** (PHC-016): the Pi-hole password, the proxy password and the session id are plain columns in the database. Other apps cannot read them;
a rooted phone, a copy of the storage or a transfer to a new phone can.

| | |
|---|---|
| Change | The three values are encrypted with AES-GCM and a key in the Android Keystore. The rest of the database stays readable |
| Bound to the row | The id of the connection and the name of the column go into the encryption, so values cannot be swapped |
| Migration | The first of this database. It adds columns, encrypts in a transaction, reads back and compares, and only then clears the old columns. Interrupted at any point, it starts again |
| Traces of the old values | SQLite keeps deleted text in free pages. `secure_delete` on, then `VACUUM`, and a test that searches the file |
| The key is gone | Happens after a restore to another phone. The connections stay, their passwords are empty, and each shows "Sign-in needed" (the state from Batch E) |
| Backup | The database is excluded from cloud backup and from transfer to another phone |
| Not chosen | SQLCipher: a large native library for three values. The Jetpack security library: no longer maintained |

**Tests:** migration from the current schema with 0, 1 and 20 connections and with special characters; interrupted after each step; the file holds none of the old
values; a lost key; sign-in, edit and renewal as before. The Keystore itself does not exist in unit tests, so these cases need **instrumented tests**.
**Journey:** install the old app with two connections, update to the new one, both work, the file on the phone is clean.
**Accepted when** a dump of the database holds no credential and no connection is lost in any of these cases.
**Cannot be undone:** the previous version of the app cannot read the migrated database. The release notes must say so.

## F5: certificates

**Now** (PHC-017): "Trust all certificates" accepts anything for good. A Pi-hole has a self-made certificate, so people have to choose between that and no encryption.

| | |
|---|---|
| Change | When a certificate is not trusted by Android, the app shows its SHA-256 fingerprint and asks once. The answer is stored for that connection, and only that certificate is accepted there |
| The certificate changes | The connection stops with "the certificate has changed", old and new fingerprint, and a choice. The app never sends the password before that. This is a new reason next to "sign-in needed", without automatic retries |
| Existing connections with the old option | Stay blocked until the user has approved the certificate once. Accepting the next one silently would be the old hole again |
| Host name | A pinned certificate may have another name (`pi.hole` instead of the address). It is accepted because the certificate itself was approved |
| Proxies with a public certificate | Checked by Android as usual, nothing is asked |
| Then removed | `AllCertsTrustManager` and two of the four HTTP clients (part of PHC-044) |

**Tests**, with real TLS on test servers: approved, not approved, changed, expired but approved, public certificate; two connections with different certificates do not mix; no request with a password reaches a server that is not approved.
**Journey:** a disposable Pi-hole with its own certificate, then with a new one.
**Accepted when** no path in the code accepts a certificate nobody approved.

## F6: group code (PHC-030)

Creating, changing and deleting groups exists in the API layer, is not reachable from any screen, uses the wrong method and does not encode names.
The remaining part of the finding is only that code.

**Recommended: remove it now.** It is about as long as writing it correctly, nothing tests it against a real Pi-hole, and whoever builds group management later
would have to doubt every line. Reading groups stays. Managing groups is a feature for PA-6 with a design of its own. **Accepted when** no unused group request is left.

## Not in Batch F

| | |
|---|---|
| New in Batch E, small | See the [Batch E report](batch-e-report.md#new-findings) |
| PHC-051 and 088, messages lost on a change of tab | Small, touches every screen. Fits best with PHC-022 |
| PHC-048, warning for HTTP | After F5, when HTTPS is a real choice |
| PHC-049 | Mostly answered by Batch E: polling no longer depends on what Android says. What is left is the banner |

## Risks

| Risk | Answer |
|---|---|
| A migration loses connections | Read back before the old values are cleared, tests with an interruption after each step, and an update from the real old app |
| People are locked out by the certificate question | Only connections with the old option are asked, once, with the fingerprint and where to find it on the Pi-hole |
| The batch is large | Two reviews. F1–F3 and F6 are useful without F4 and F5 |

## Decisions for the owner

1. One batch, or F1–F3 with F6 first and F4–F5 as a batch of their own? Recommended: two.
2. After the update, connections with "Trust all certificates" stop until their certificate is approved. Agreed?
3. The realm field: repair or remove?
4. Remove the unused group code now?
