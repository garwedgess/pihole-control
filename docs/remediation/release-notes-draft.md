# Release notes, draft

Not a release. Nothing is published, and the verdict is HOLD. This collects what users must be told when the work of
PA-1 Batch F2 is released.

## Saved passwords are encrypted

The passwords of your Pi-holes and of a proxy in front of them, and the sign-in the app keeps, are now encrypted with a
key that stays on your phone. Earlier versions stored them in clear text.

**After updating.** Your connections are converted when the app first opens. You should not have to enter anything.

**You may be asked for a password again** when the phone can no longer use its key, for example after the app's data was
copied to another phone by a tool that copies everything. The connection keeps its name and address; open it and enter
the password again, and that of the proxy if it has one.

**If a password could not be converted**, the app does not use it and says so on the connection. Try again later, enter
it again, or delete the old one there.

## Backup and moving to a new phone

Connections are not part of Android's backup or device transfer. On a new phone, add your Pi-holes again. There is no
export.

## Going back to an earlier version is not supported

An earlier version cannot read what this one stored. Installing one over it does not work without removing the app's
data.

## What updating cannot undo

- Earlier versions kept passwords readable on the phone. Updating removes them from the app's current files; it cannot
  show that no copy remains in storage, in a backup made before, or in a copy you or a tool made.
- Earlier versions wrote passwords and sign-ins to Android's log. Updating does not remove logs that were already
  written, shared or attached to a report. If a log left your phone, change the password on the Pi-hole.

## Certificates

- "Trust All Certificates" is removed. It accepted any server, so anyone on the way could read the password.
- A connection that had it on is checked once, without sending anything. If Android accepts the certificate, nothing
  changes for you. If not, the app sends nothing until you have looked at the certificate and approved it.
- Over HTTP nothing is protected, and the app now says so.
- A reverse proxy that redirects the app to **another path** is no longer followed. Put the final path in "API Path".
- A Pi-hole with its own certificate is used after you have compared and approved that certificate.
- **A Pi-hole makes itself a new certificate about every 45 days.** With its default settings you will be asked to
  approve it again each time. A certificate from an authority you install on the phone, or from a public one, avoids that.

## Android 7.0

On Android 7.0 (not 7.1 or later) the app cannot connect over HTTPS to the certificate a Pi-hole makes itself. Android
7.0 lacks what that certificate needs. Use a certificate with a P-256 key, or a newer Android.

## Smaller changes

- The field "Basic Auth Realm" is gone. It never did anything except overwrite the user name.
- The app keeps no copy of a Pi-hole's answers on disk.
