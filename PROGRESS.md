# PesaTrack progress

- [x] M0 Project setup — app shell, bilingual resources, Hilt/Compose/navigation; `testDebugUnitTest` and `assembleDebug` pass.
- [x] M1 Database — SQLCipher initialization, seeding, and DAO integration tests pass on the connected Redmi.
- [x] M2 Parsing engine — parsers and pipeline cover M-Pesa, Airtel, built-in bank templates, loan messages, and ignored messages; 79 fixtures pass.
- [x] M3 Ingestion
- [x] M4 Categorization and deduplication
- [x] M5 Analytics
- [x] M6 Onboarding and Home — first-run privacy intro and data-backed monthly dashboard with SMS import.
- [x] M7 Transactions — searchable ledger, category editing with learned merchant rules, hide action, and CSV export.
- [x] M8 Budgets and goals — category budgets and savings goals with recorded contributions.
- [x] M9 Insights and Recurring — monthly category analytics and conservative recurring-payment detection.
- [x] M10 Notifications — opt-in, permission-gated monthly budget overspend alerts on manual and incoming-message imports.
- [x] M11 Settings, security, backup, export — sender allowlist, CSV export, and a password-encrypted snapshot backup/merge-restore cover transactions, budgets, goals/contributions, recurring items, sender allowlist, and budget alerts.
- [x] M12 Polish and release — debug and locally signed release APKs build and verify; physical device acceptance remains an external environment check.
- [x] M13 Freedom tab and in-app updates — Freedom plan moved to its own bottom tab; startup and Settings update checks read the GitHub manifest, show release notes with install/decline, and verify downloaded APKs by SHA-256 and signing key. English/Swahili strings stay at parity.
- [x] M14 Insights money dashboard — rebuilt Insights with month filters, saved monthly budget, four tiles, three decision cards, six Canvas charts with tap captions, foreign-currency breakdown, data tables and notes. KES drives all totals while foreign amounts stay in their own currency; dates use Africa/Nairobi. Layouts were verified at 100% and 200% text in light and dark themes, with English/Swahili strings at parity.

- [x] M15 Wallet drills and automatic mobile loans — tapping any wallet card opens a period-filtered drill-down of that wallet’s income, expenses and matching transactions. Freedom automatically includes Fuliza and other mobile-loan balances from imported messages alongside manual debts, with automatic entries marked read-only and manual debts taking precedence by name.

- [x] M16 Offline OpenUI money brief — Insights opens with an OpenUI-rendered brief generated on device from the dashboard: summary cards, spend-by-month chart, category ranking, fee and Fuliza breakdowns, top payees, foreign currency and recurring bills, plus refresh and open-transactions actions. The toolchain moved to Gradle 9.8.2, AGP 9.5.3, Compose BOM 2026.09.00, compileSdk 37 and OpenUI 1.3.1.

- [x] Insights and Home usability pass (post-1.6) — Insights "Spend by month" charts became filter-driven top-5 KES spending pie charts; the Nairobi time badge became a live clock with an explanatory dialog; Home recent transactions open category-filtered Activity; monetization plan parked. English/Swahili string parity retained.

- [x] Android feature batch (post-1.6) — static launcher shortcuts (Import SMS, Add expense, Open Insights, Open Freedom); privacy-aware home-screen widget showing KES month spend vs budget and safe daily spend with amounts hidden by default and a quick import action; share-to-PesaTraQ text import with parser pipeline, confirmation preview and duplicate checks; subtle haptic confirmation on budget save, import completion, goal contribution, transaction category changes and shared-import saves; BiometricPrompt app lock on open/resume with device PIN/pattern/password fallback, enabled by default and bypassed when the device has no secure screen lock. English/Swahili string parity retained at 603 keys each.

- [x] M17 Release 1.7 (`versionCode` 8) — ships the Insights/Home usability pass and the Android feature batch as a signed, non-debuggable release. Adds app lock, home-screen widget, share-to-PesaTraQ import, launcher shortcuts and haptics on top of 1.6. Universal and arm64 release APKs are rebuilt, committed under `builds/`, published to the Vercel/GitHub mirrors, and installed over 1.6 on the connected device.

Current validation: all 151 `testDebugUnitTest` cases pass; `lintDebug` passes (0 errors, 78 warnings); `assembleDebug` and `assembleRelease` succeed. Release APK 1.7 (`versionCode` 8) is signed with v2/v3 schemes, non-debuggable, and keeps `INTERNET`/`REQUEST_INSTALL_PACKAGES` for update checks and approved APK installs.
