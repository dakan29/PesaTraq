# Builds

Version 1.3 (`versionCode` 4) is signed with the PesaTraQ release key and is not debuggable.

- `PesaTraq-1.3-universal.apk` — universal release build for arm64, armeabi-v7a, x86 and x86_64.
- `PesaTraq-1.3-arm64.apk` — smaller release build for 64-bit ARM phones only.

SHA-256:

- Universal: `5e5ffe44b2cc80b414029ca934c0e50de720ebdcf89fee2feb692ec04ca8af57`
- arm64: `b932db23025908ce33ddf9ae3fbfddd01fa436bd457d8a77eefb80c0029edf34`

Install with `adb install -r <file>`.

The previous 1.0 build was debug-signed. Android refuses to update across signing keys, so
installs of 1.0 must be backed up inside the app, uninstalled, replaced with 1.3, and restored.
Updates from 1.1 onward install normally over the old version and keep data.

Version 1.3 adds the Freedom bottom tab and an in-app update checker. The checker reads
`update.json` from `main` and downloads the universal APK above after verification. Devices on
1.2 or older must install 1.3 once manually; from 1.3 onward, in-app updates work.
