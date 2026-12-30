# PesaTraQ Google Play listing draft

App record created 27 Dec 2026 in Play Console (developer account `dakan29`, developer ID `6633434854153705007`).
App ID: `4972881426296894470` · Package: `ke.pesatrack.app` · App name: **PesaTraQ** · Default language: English (United States)

> New personal developer accounts must run a closed test with **at least 12 testers opted in for at least 14 days** before applying for production. Plan: upload the Play bundle to **Internal testing** first (optional but instant), then set up **Closed testing** to unlock production.

Current target release: **1.8 (`versionCode` 9)**.

## Store listing (Main store listing)

- **App name:** PesaTraQ (≤30 chars ✓)
- **Category:** Finance
- **Short description (≤80 chars):**
  `Offline finance tracker for KES budgets, goals and SMS alerts on Android.` (74 chars)

- **Full description (≤4000 chars):**

```text
PesaTraQ is an offline-first personal-finance app for Kenyans and anyone tracking money in KES or foreign currency. It organizes financial transaction alerts into a clean ledger, then turns them into budgets, savings goals, debt plans, insights and planning — all on your device.

WHAT IT DOES
• Transaction ledger — import financial SMS alerts from an allowlist of trusted senders, or share transaction text into PesaTraQ from any app. Search every transaction and see its exact time, sender, SIM label and reference.
• Home dashboard — this month's income, spending and balance, top categories and recent transactions, with a cleaner colour-coded layout.
• Insights — filter-aware category pie charts, a generated money brief, fees and Fuliza breakdowns, top payees, likely recurring bills, a needs vs wants chart, customizable keyword insights, and an AI-agent share flow where you share an aggregate summary and save the reply back. Includes a live Nairobi clock.
• Budgets and goals — itemized budgets whose totals add up automatically, variable budget periods, category budgets, savings goals and freedom planning with automatic mobile-loan tracking.
• Debt management — add debts with lender and due day, compare snowball and avalanche payoff plans, and schedule repeating payout plans with reminders.
• Wallets — tap-through wallet balances including Airtel Money and per-wallet drills.
• Smart parsing — handles masked M-PESA recipient names, till-to-till payments, Loop wallet and PesaLink transfers alongside M-PESA/Fuliza, Airtel Money, Equitel and bank alerts. Dual-SIM tracking with editable SIM names.
• Privacy controls — hide balances with a PIN/biometric reveal, choose your default launch page, and keep custom categories across updates.
• App lock — fingerprint, face or device PIN lock, on by default when you have a secure lock set up.
• Home-screen widget — monthly totals at a glance; amounts hidden by default for privacy.
• Safer updates — saves and verifies an encrypted pre-update snapshot and restores it if needed.
• Launcher shortcuts, subtle haptics, light/dark themes, 200% font support, English and Kiswahili.

PRIVACY FIRST
• Your data stays on your device in an encrypted database (Android Keystore-protected).
• This Google Play build uses no Internet connection at all — Google Play delivers updates.
• Nothing is uploaded, sold or shared. No ads, no tracking, no analytics. The AI-agent Insights flow only opens Android's share chooser at your request; PesaTraQ itself makes no network request.
• Optional encrypted backups and CSV exports go only to a location you choose.

PERMISSIONS
• SMS (optional, requested during onboarding) — import financial alerts from allowlisted senders and process new transaction alerts. Decline it and manual entry, share-import, budgets, goals and insights still work.
• Notifications (optional) — budget, money and scheduled payout reminders.

PesaTraQ is a personal utility: amounts are kept as exact Long cents, totals are in KES, foreign-currency amounts are never auto-converted, and date logic follows Africa/Nairobi.

Feedback and support: dakan29@yahoo.com
```

- **Privacy policy URL:** `https://pesatraq.vercel.app/privacy.html` (public page updated 30 Dec 2026 to distinguish the Play build — no Internet permission, Play delivers updates — from the direct APK build, and to cover update-safety snapshots and the optional AI-agent share flow).

## App content declarations

- **Privacy policy:** the URL above (Play build has no network use; policy distinguishes the direct GitHub build's update-only network use).
- **Ads:** No (no monetization is implemented).
- **App access:** No account needed. Provide reviewer note: use manual entry / share-import for demo; SMS import requires granting the runtime permission and allowlisted senders; include sanitized steps.
- **Content rating:** complete the questionnaire (expect Everyone; no user-generated content, no location, no violence/sex).
- **Target audience / age:** 18+ (financial tool, not directed at children); no Families Program content.
- **Data safety:** answer **No** to both "Does your app collect or share any types of user data?" and "Is data encrypted in transit?" is N/A — the Play build never leaves the device. The AI-agent flow only opens the system share sheet when the user chooses; it does not collect data in the Play build. Verify against the final signed bundle before submitting.
- **Sensitive permissions (SMS/Call Log):** submit the permissions declaration from `PLAY_DECLARATION.md` (use-case text ready). Approval is discretionary; if Play Console offers no eligible use case, options are (a) keep the declaration and appeal, or (b) publish a Play build without `READ_SMS`/`RECEIVE_SMS` and rely on share-import/manual entry. Decide before final submission.
- **Data deletion:** local-only data is deleted by uninstalling; provide contact email in the form.

## Build

- Play bundle: `./gradlew :app:bundlePlay` (offline, signed with the existing release key via the env file).
- The `play` build type strips the GitHub self-updater UI and removes `INTERNET`, `REQUEST_INSTALL_PACKAGES`, the package-archive query and the update FileProvider; `PLAY_BUILD=true` BuildConfig flag gates the updater code paths.
- Verify merged manifest of the bundle before upload; the `release` type (GitHub distribution) is unchanged.

## Play App Signing

- Accept the Play App Signing ToS (already accepted when creating the app).
- The existing release key is the current app key; in Play App Signing the upload key signs bundles and Google holds the app-signing key. Upload key = existing release keystore (same passwords); Google generates the app-signing key. Keep backups; losing the upload key requires a key-reset process.
- Note: Play Console showed "You'll get automatic protection / installer check" for the app — standard Play integrity feature, applies to Play-distributed installs only.

## Remaining before release

1. `bundlePlay` build complete for 1.8; verify signer, permissions and updater code absence on the final AAB.
2. Upload to Internal testing (confirm with user first) or go straight to Closed testing setup.
3. Store listing, screenshots (PII-free 1.4 assets — must be re-shot for Play or confirmed acceptable), icon 512×512 + feature graphic 1024×500.
4. Data safety, content rating, target audience, permissions declaration.
5. Closed test with 12 testers for 14 days → apply for production → confirm before submitting.
