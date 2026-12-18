# Builds

Version 1.4 (`versionCode` 5) is signed with the PesaTraQ release key and is not debuggable.

- `PesaTraq-1.4-universal.apk` — universal release build for arm64, armeabi-v7a, x86 and x86_64.
- `PesaTraq-1.4-arm64.apk` — smaller release build for 64-bit ARM phones only.

SHA-256:

- Universal: `0f75f15cd93f4d3e16443ae810582e957b41488cf744cf66295576611faefc4d`
- arm64: `10d62c2b15c3505e702c81ed18431a74f65c73575d79d99149e14d28abdfda79`

Install with `adb install -r <file>`.

The previous 1.0 build was debug-signed. Android refuses to update across signing keys, so
installs of 1.0 must be backed up inside the app, uninstalled, replaced with 1.4, and restored.
Updates from 1.1 onward install normally over the old version and keep data.

Version 1.4 rebuilds the Insights tab as an interactive money dashboard with month filters,
an editable budget, decision cards, Canvas charts, foreign-currency breakdowns and data
tables. The in-app update checker introduced in 1.3 reads `update.json` from `main` and
downloads the universal APK above after verification. Devices on 1.2 or older must install
1.4 once manually; from 1.3 onward, in-app updates work.
