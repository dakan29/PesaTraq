# Builds

Version 1.6 (`versionCode` 7) is signed with the PesaTraQ release key and is not debuggable.

- `PesaTraq-1.6-universal.apk` — universal release build for arm64, armeabi-v7a, x86 and x86_64.
- `PesaTraq-1.6-arm64.apk` — smaller release build for 64-bit ARM phones only.

SHA-256:

- Universal: `c26ba96402490e88d753e0105bda0905c9021f0bf76da9706e01fe58387851b6`
- arm64: `59513271816c2e0ba694c41d7be1fd133b7ab9f1b75cf17ed66d12246bb89e97`

Install with `adb install -r <file>`.

The 1.0 build was debug-signed. Android refuses to update across signing keys, so
installs of 1.0 must be backed up inside the app, uninstalled, replaced with 1.6, and restored.
Updates from 1.1 onward install normally over the old version and keep data.

Version 1.6 adds a Money brief at the top of Insights, generated entirely on the device
from local data: headline summary cards, a spend-by-month chart, a category ranking,
fee and Fuliza breakdowns, top payees, foreign currency and likely recurring bills,
with Refresh brief and Open transactions actions. It also upgrades the Android
toolchain and Compose used to build the app. The in-app update checker introduced in
1.3 reads `update.json` from `main` and downloads the universal APK above after
verification. Devices on 1.2 or older must install 1.6 once manually; from 1.3
onward, in-app updates work.
