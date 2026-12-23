# PesaTraQ

PesaTraQ is an offline-first Android personal-finance app for organizing financial SMS messages into a transaction ledger, monthly dashboard, configurable-period insights, budgets, and savings goals. Version 1.6 adds a Money brief at the top of Insights, generated entirely on the device: summary cards, a spend-by-month chart, a category ranking, fee and Fuliza breakdowns, top payees, foreign currency and likely recurring bills, with refresh and open-transactions actions. Version 1.5 added tap-through wallet drills showing each wallet's income, expenses and matching transactions for this month or all time, and made the Freedom tab track Fuliza and other mobile loan balances automatically from your messages. Version 1.4 rebuilt the Insights tab as an interactive money dashboard with month filters, an editable monthly budget, decision cards, six Canvas charts with tap-to-view details, foreign-currency breakdowns, and data tables. Transaction and income data stay on the device; Internet access is used only for update checks and approved APK downloads.

## Download and install

The current Android build is available without an account or the Play Store:

- **Download page and install guide:** <https://pesatraq.vercel.app>
- **GitHub Pages mirror:** <https://dakan29.github.io/PesaTraq/>
- **Universal APK (all ABIs):** <https://pesatraq.vercel.app/builds/PesaTraq-1.6-universal.apk>
- **arm64-only APK (smaller):** <https://pesatraq.vercel.app/builds/PesaTraq-1.6-arm64.apk>
- **Update manifest:** <https://pesatraq.vercel.app/update.json>
- **Privacy policy (public):** <https://pesatraq.vercel.app/privacy.html>

| | |
|---|---|
| Version | 1.6 (versionCode 7), release-signed, not debuggable |
| Size | Universal about 10.2 MB; arm64 about 4.6 MB |
| Requirements | Android 8.0 (API 26) or newer; SMS access is optional |
| Package | `ke.pesatrack.app` |
| Permissions | `READ_SMS`, `RECEIVE_SMS`, notifications (Android 13+), `INTERNET` and install-unknown-apps (`REQUEST_INSTALL_PACKAGES`) for in-app updates, plus WorkManager-injected network-state/boot/wake-lock permissions. No storage or camera permission. |

To install on a phone:

1. Open <https://pesatraq.vercel.app> on the Android phone and tap **Download for Android**. If Chrome warns about APK files, choose **Download anyway**. The universal APK works on every supported ABI; the arm64-only APK is smaller for modern phones.
2. Open the downloaded APK from the notification or from **Files → Downloads**.
3. If Android blocks the install, allow **Install unknown apps** for the browser or Files app under **Settings → Apps → Special app access**, then tap **Install**.
4. If Play Protect shows “Unsafe app blocked”, tap **More details → Install anyway**. This build is not distributed through Google Play.
5. Open PesaTraQ. SMS access is optional: grant it and use **Settings → Read all available financial SMS** for message import, or skip it and add income manually from the home screen.

**Upgrading from version 1.0:** 1.0 was debug-signed, so Android will not install release-signed builds over it. In 1.0, create a backup in **Settings → Create encrypted backup** and note the password. Then uninstall PesaTraQ, install 1.6, and restore the backup from **Settings**. From 1.1 onward, install newer APKs straight over the old version; do not uninstall first. Encrypted backups from 1.1 onward restore into 1.6, including budgets, goals, recurring items, income entries, documents metadata, the freedom plan and debts.

**In-app updates:** PesaTraQ checks the update manifest at startup and from **Settings → Check for updates**. A newer release opens on a details screen with its changes and install/decline actions. The downloaded APK must match the manifest's SHA-256 digest and be signed with the PesaTraQ release key before Android's installer opens. Declining a release hides that startup prompt until a newer version appears.

The checked-in APKs are [`builds/PesaTraq-1.6-universal.apk`](./builds/PesaTraq-1.6-universal.apk) and [`builds/PesaTraq-1.6-arm64.apk`](./builds/PesaTraq-1.6-arm64.apk).

| APK | SHA-256 |
|---|---|
| Universal | `c26ba96402490e88d753e0105bda0905c9021f0bf76da9706e01fe58387851b6` |
| arm64 | `59513271816c2e0ba694c41d7be1fd133b7ab9f1b75cf17ed66d12246bb89e97` |

## Requirements

- Android SDK 37 and a Java 17 JDK
- Android device or emulator running Android 8.0 (API 26) or later
- Gradle wrapper included in this repository

## Build and test

```sh
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest
./gradlew lintDebug
./gradlew assembleDebug
```

ABI splits are enabled, so each variant produces a universal APK and an arm64-only APK:

- Debug: `app/build/outputs/apk/debug/app-universal-debug.apk` and `app-arm64-v8a-debug.apk`
- Release: `app/build/outputs/apk/release/app-universal-release.apk` and `app-arm64-v8a-release.apk`

Install the universal debug APK on a connected device:

```sh
adb install -r app/build/outputs/apk/debug/app-universal-debug.apk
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
- Current version: `1.6` (`versionCode` 7), release-signed and not debuggable
- Minimum Android version: 8.0 (API 26)
- Target SDK: 35
- Requested sensitive permissions: `READ_SMS`, `RECEIVE_SMS`; notifications on Android 13+
- `INTERNET` is declared only for update checks against the official GitHub repository and approved APK downloads; `REQUEST_INSTALL_PACKAGES` lets Android show its installer for an update you approve, after you grant the install-unknown-apps setting. Confirm the final merged permission list on the release manifest before each submission.
- The SMS access is used to import financial alerts from allowlisted sender addresses and process incoming financial SMS. Google Play approval for restricted SMS permissions is separate from build success; complete and submit the permissions declaration and provide a review/demo path in Play Console.

Before publishing, provide the publisher's legal/contact details and public privacy-policy URL, complete the Play Data safety form based on the final release, create store screenshots and graphics with sanitized sample data, set content rating and audience, and verify SMS permission eligibility. See [PLAY_DECLARATION.md](./PLAY_DECLARATION.md) and [PRIVACY_POLICY.md](./PRIVACY_POLICY.md).

## Release checks

Run the release validation listed above, then inspect the signed bundle, merged manifest, supported ABIs, and installed release on test devices. Test SMS permission grant/denial, historical import, incoming SMS, offline behavior, encrypted database access, exports, backup/restore, update checks (up to date, available, offline failure, decline, download digest/signature verification, unknown-sources permission), and app upgrade while preserving existing user data.
