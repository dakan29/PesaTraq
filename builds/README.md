# Builds

Version 1.1 (`versionCode` 2) is signed with the PesaTraQ release key and is not debuggable.

- `PesaTraq-1.1-universal.apk` — universal release build for arm64, armeabi-v7a, x86 and x86_64.
- `PesaTraq-1.1-arm64.apk` — smaller release build for 64-bit ARM phones only.

Install with `adb install -r <file>`.

The previous 1.0 build was debug-signed. Android refuses to update across signing keys, so
installs of 1.0 must be backed up inside the app, uninstalled, replaced with 1.1, and restored.
Updates from 1.1 onward install normally over the old version.
