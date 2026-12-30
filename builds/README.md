# Builds

Version 1.8 (`versionCode` 9) is signed with the PesaTraQ release key and is not debuggable.

- `PesaTraq-1.8-universal.apk` — universal release build for arm64, armeabi-v7a, x86 and x86_64 (10,978,397 bytes).
- `PesaTraq-1.8-arm64.apk` — smaller release build for 64-bit ARM phones only (5,324,875 bytes).

SHA-256:

- Universal: `6e86c211917c86d8aec69682215de2b481fb9645675f2460ae023cf11cf70d0f`
- arm64: `7640f9ffda73e6928ccc3b0cfc76ff4becb705381e77b5447632c4b7793760d6`

Install with `adb install -r <file>`.

The 1.0 build was debug-signed. Android refuses to update across signing keys, so
installs of 1.0 must be backed up inside the app, uninstalled, replaced with the
current release, and restored. Updates from 1.1 onward install normally over the
old version and keep data.

Version 1.8 adds transaction search and exact transaction times, itemized budgets
with variable periods, debt management and scheduled payout plans, needs vs wants
and customizable keyword insights, an AI-agent Insights share-and-save flow,
dual-SIM labels, masked-name and till-to-till M-PESA parsing plus Loop and PesaLink,
balance hiding with PIN/biometric reveal, a selectable default launch page,
persistent custom categories, a cleaner colour-coded UI and encrypted pre-update
snapshots that are verified and restored at launch. It includes the 1.7 app lock,
home-screen widget, share-to-PesaTraQ import, launcher shortcuts and haptics, the
1.6 Insights Money brief and the 1.4/1.5 dashboards. The in-app update checker reads
`update.json` from `main` and downloads the universal APK above after verification.
Devices on 1.2 or older must install the current release once manually; from 1.3
onward, in-app updates work.

Older releases (`PesaTraq-1.5-*`, `PesaTraq-1.6-*`, `PesaTraq-1.7-*`) are kept here for reference.
