# Builds

Version 1.5 (`versionCode` 6) is signed with the PesaTraQ release key and is not debuggable.

- `PesaTraq-1.5-universal.apk` — universal release build for arm64, armeabi-v7a, x86 and x86_64.
- `PesaTraq-1.5-arm64.apk` — smaller release build for 64-bit ARM phones only.

SHA-256:

- Universal: `f296e8717b5b174666e0168ee68fe70ad56510383013e13bd43469d45d83a5c1`
- arm64: `e14a0ae562db68d3ae4ce126b94e2fdd0079a48801184b1dc49dffdac42e6718`

Install with `adb install -r <file>`.

The previous 1.0 build was debug-signed. Android refuses to update across signing keys, so
installs of 1.0 must be backed up inside the app, uninstalled, replaced with 1.5, and restored.
Updates from 1.1 onward install normally over the old version and keep data.

Version 1.5 adds tap-through wallet drills that show each wallet's income, expenses and
matching transactions for this month or all time. The Freedom tab now adds Fuliza and other
mobile loan balances automatically from imported messages, with manual debts kept alongside
them. The in-app update checker introduced in 1.3 reads `update.json` from `main` and
downloads the universal APK above after verification. Devices on 1.2 or older must install
1.5 once manually; from 1.3 onward, in-app updates work.
