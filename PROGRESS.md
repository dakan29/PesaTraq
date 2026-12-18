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

Current validation: all 111 `testDebugUnitTest` cases pass; debug and release builds succeed. Release APK 1.4 (`versionCode` 5) is signed with v2/v3 schemes, non-debuggable, and keeps `INTERNET`/`REQUEST_INSTALL_PACKAGES` for update checks and approved APK installs.
