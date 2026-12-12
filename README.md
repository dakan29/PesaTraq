# PesaTraQ

PesaTraQ is an offline-first Android personal-finance app for organizing financial SMS messages into a transaction ledger, monthly dashboard, configurable-period insights, budgets, and savings goals. Transaction data stays on the device.

## Download and install

The current Android build is available without an account or the Play Store:

- **Download page and install guide:** <https://pesatraq.vercel.app>
- **GitHub Pages mirror:** <https://dakan29.github.io/PesaTraq/>
- **Direct APK:** <https://pesatraq.vercel.app/builds/PesaTraq-debug.apk>
- **Privacy policy (public):** <https://pesatraq.vercel.app/privacy.html>
- **APK in this repository:** [`builds/PesaTraq-debug.apk`](./builds/PesaTraq-debug.apk)

| | |
|---|---|
| Version | 1.0 (versionCode 1), debug-signed test build |
| Size | About 37 MB |
| Requirements | Android 8.0 (API 26) or newer, SMS access |
| Package | `ke.pesatrack.app` |
| Permissions | `READ_SMS`, `RECEIVE_SMS`, notifications (Android 13+). No `INTERNET` permission. |

To install on a phone:

1. Open <https://pesatraq.vercel.app> on the Android phone and tap **Download for Android**. If Chrome warns about APK files, choose **Download anyway**.
2. Open the downloaded `PesaTraq-debug.apk` from the notification or from **Files → Downloads**.
3. If Android blocks the install, allow **Install unknown apps** for the browser or Files app under **Settings → Apps → Special app access**, then tap **Install**.
4. If Play Protect shows “Unsafe app blocked”, tap **More details → Install anyway**. This build is not distributed through Google Play.
5. Open PesaTraQ, allow SMS access, then use **Settings → Read all available financial SMS**.

Install a newer APK over the old one to update without losing data. Uninstalling erases the encrypted database, so create a backup first in **Settings → Create encrypted backup**.

The `builds/PesaTraq-release.apk` file is an older release-signed artifact and is not linked from the download page; use the debug build above unless you are testing a signed release.

## Requirements

- Android SDK 35 and a Java 17 JDK
- Android device or emulator running Android 8.0 (API 26) or later
- Gradle wrapper included in this repository

## Build and test

```sh
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest
./gradlew lintDebug
./gradlew assembleDebug
```

Install the debug APK on a connected device:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Create a Play release

Use the same private upload keystore for every update to this Play application. Keep the keystore and its passwords out of source control and make secure backups. Do not use a debug key for a Play upload.

Release signing can be configured with these keys in the ignored root `local.properties` file, or with environment variables of the same names:

```properties
PESATRAQ_RELEASE_STORE_FILE=/absolute/path/to/upload-key.jks
PESATRAQ_RELEASE_STORE_PASSWORD=
PESATRAQ_RELEASE_KEY_ALIAS=
PESATRAQ_RELEASE_KEY_PASSWORD=
```

Do not commit passwords or keystores. A release build can be assembled without signing configuration for local inspection, but it is not upload-ready until signed with the Play upload key.

Build and validate the release bundle:

```sh
./gradlew testDebugUnitTest connectedDebugAndroidTest lintRelease bundleRelease
```

The Android App Bundle is written to `app/build/outputs/bundle/release/`. Verify that it is signed with the intended upload key before uploading it in Play Console. The release APK, if produced, is in `app/build/outputs/apk/release/`.

## Store readiness

- Package: `ke.pesatrack.app`
- Current version: `1.0` (`versionCode` 1)
- Minimum Android version: 8.0 (API 26)
- Target SDK: 35
- Requested sensitive permissions: `READ_SMS`, `RECEIVE_SMS`; notifications on Android 13+
- No Internet permission is declared. Confirm this on the merged release manifest before each submission.
- The SMS access is used to import financial alerts from allowlisted sender addresses and process incoming financial SMS. Google Play approval for restricted SMS permissions is separate from build success; complete and submit the permissions declaration and provide a review/demo path in Play Console.

Before publishing, provide the publisher's legal/contact details and public privacy-policy URL, complete the Play Data safety form based on the final release, create store screenshots and graphics with sanitized sample data, set content rating and audience, and verify SMS permission eligibility. See [PLAY_DECLARATION.md](./PLAY_DECLARATION.md) and [PRIVACY_POLICY.md](./PRIVACY_POLICY.md).

## Release checks

Run the release validation listed above, then inspect the signed bundle, merged manifest, supported ABIs, and installed release on test devices. Test SMS permission grant/denial, historical import, incoming SMS, offline behavior, encrypted database access, exports, backup/restore, and app upgrade while preserving existing user data.
