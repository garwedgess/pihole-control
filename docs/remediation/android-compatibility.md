# Android versions

`minSdk` is 24 (Android 7.0), `targetSdk` 37. The minimum is unchanged, by decision of the owner.

## Obtaining an Android 7 phone

It was possible after all. Google's official repository has a system image for API 24 (x86_64, 419 MB, SHA-1
`f6559e1949a5879f31a9662f4f0e50ad60181684`). It is unpacked under the cache directory of this project and mounted into
the disposable emulator container; nothing on the host changes. Start it with
`PIHOLE_DEV_ANDROID_API=24 scripts/limited.py lab-up --emulator`.

It was then run: see the matrix. HTTPS to a Pi-hole's own certificate does **not** work on 7.0 (PHC-114).

The image has no Google services and is an emulator: it says nothing about a manufacturer's own Android 7 or about
hardware key stores.

## Matrix

See the [PA-1 acceptance report](pa-1-acceptance.md#android-versions) for what was run on which version.

## Dependencies

The release build and lint pass with `minSdk` 24, so no library declares a higher minimum and lint finds no call that is
missing there. That is a build-time statement only.

## Raising the minimum

Raising it to 25 would avoid PHC-114 by dropping Android 7.0. That is the owner's choice; the proposal is to keep 24 and
say what does not work.
