# Builds

Version 1.7 (`versionCode` 8) is signed with the PesaTraQ release key and is not debuggable.

- `PesaTraq-1.7-universal.apk` — universal release build for arm64, armeabi-v7a, x86 and x86_64.
- `PesaTraq-1.7-arm64.apk` — smaller release build for 64-bit ARM phones only.

SHA-256:

- Universal: `85e1aa38e9d64ff83c5e215db90ce8216476510b816a752bf7e5dfffded0b09e`
- arm64: `730741f8631019b2d794c75581a5f8a278ed9901237c1d9ab756e8539a5adc63`

Install with `adb install -r <file>`.

The 1.0 build was debug-signed. Android refuses to update across signing keys, so
installs of 1.0 must be backed up inside the app, uninstalled, replaced with the
current release, and restored. Updates from 1.1 onward install normally over the
old version and keep data.

Version 1.7 adds an app lock (fingerprint, face or device PIN/pattern/password), a
privacy-aware home-screen widget, share-to-PesaTraQ text import with a confirmation
preview, launcher shortcuts, and subtle haptics, on top of the 1.6 Insights Money
brief and the 1.4/1.5 dashboards. The in-app update checker introduced in 1.3 reads
`update.json` from `main` and downloads the universal APK above after verification.
Devices on 1.2 or older must install the current release once manually; from 1.3
onward, in-app updates work.

Older releases (`PesaTraq-1.5-*`, `PesaTraq-1.6-*`) are kept here for reference.