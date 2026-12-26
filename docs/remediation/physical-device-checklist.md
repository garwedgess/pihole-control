# Checks on a real phone, for the owner

Nothing here needs your signing key to leave you.

## Before you update

- **Do not install the APKs made during verification over your app.** They are signed with a throwaway key. Android
  refuses the update, and the only way to install them would be to remove your app first. **Removing it deletes every
  saved connection, password, approved certificate and setting**, and they cannot be restored.
- An update installs only over an app signed with **the same key**. Build the APK yourself with your key, or take it from
  your own CI. To compare before installing, `apksigner verify --print-certs <file.apk>` shows the signer of an APK; do
  the same with the installed one (`adb shell pm path eu.wedgess.piholecontrol`, then `adb pull` that path). The two
  SHA-256 digests must be equal.
- **The update cannot be undone.** An older version cannot open the new database; going back means removing the app.
- Write down, for each connection: name, address, port, path, and which settings it uses. Keep the Pi-hole passwords at
  hand. The app is excluded from Android's backup.
- If you can, try a spare phone first.

## Checks

| # | Do | Expect |
|---|---|---|
| 1 | Update over the installed app and open it | All connections are there, same names, same one selected |
| 2 | Open each connection that uses HTTP | Works as before; the list says "Not encrypted" |
| 3 | Open each connection that had "Trust all certificates" | Either it works (the certificate passes the normal check) or it says it has to be looked at, and nothing is sent |
| 4 | Look at the certificate; compare the fingerprint with the one on the Pi-hole | They are equal. Trust, then save |
| 5 | Close the app fully, open it again | Still signed in, no new question |
| 6 | On a Pi-hole, make a new certificate | "The certificate has changed", and no data. Approve the new one |
| 7 | A publicly trusted certificate, if you have one | Works without any question. **Not tried by anyone yet** |
| 8 | Your own authority: install it in Android's settings, tick the choice | Works. Remove the authority: refused within one refresh |
| 9 | Dashboard, statistics, query log, filters | Figures match the Pi-hole's web pages |
| 10 | Add, edit and delete a rule, also a regex; assign a group | The web pages show the same |
| 11 | Add and delete a local DNS record | The same |
| 12 | With two Pi-holes, disable blocking | Only the one shown changes, unless "all connections" is on |
| 13 | Flight mode on, then off | It says the data is old, then recovers without help |
| 14 | Rotate; put the app in the background for an hour; return | No sign-in loop, no crash. Forms may forget what was typed (PHC-020) |
| 15 | TalkBack on: walk through the connection form and the certificate dialog | Every control is read and can be used |
| 16 | Restart the phone | Passwords still usable (hardware key store) |
| 17 | Start filtering the log by a client, switch to another Pi-hole, return to the log | No client filter from the first one |
| 18 | Delete a connection, rotate the phone, press Undo | The connection is back |

On Android 7.0, step 4 is expected to fail with a Pi-hole's own certificate (PHC-114).

Note what differs, with the Android version and phone model. Do not send logs or screenshots that show your addresses.
