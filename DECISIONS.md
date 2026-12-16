# Decisions

- The empty workspace is being initialized as a native Kotlin/Compose Android application using the requested package name and minimum/target SDK levels.
- The initial theme follows the device light/dark setting; explicit theme and language controls are added with Settings in a later milestone.
- The month period and financial strings are deferred until their screens and data behavior are implemented, rather than introducing unused translations.
- The M-Pesa example code `SHK1A2B3C4D` is 11 characters although the shared CODE pattern specifies 10, so parsing accepts both 10- and 11-character codes.
- Airtel has no concrete message templates in the PRD; its parser and fixtures use conservative transaction phrases and dates that are easy to extend when real samples are available.
- "Loan to" and "Loan from" are transfer categories and do not inflate income or spending; "Gift to" is expense and "Gift from" is income. Home and Insights summarize all recorded dates, while budgets remain calendar-month based.
- Backup format 2 is an encrypted snapshot (PBKDF2-HMAC-SHA256 and AES-GCM) covering transactions, budgets, goals/contributions, recurring items, the sender allowlist, and budget-alert preference. It merges transactions on the dedupe key and keeps format 1 compatible.
- The Freedom plan moved from a Home card to its own bottom navigation tab. The Home card was removed; Freedom detail screens keep the bottom bar visible and omit the back arrow on the root tab.
- In-app updates use a small JSON manifest committed to the public GitHub repo (`update.json`) and served from raw.githubusercontent.com, Vercel and GitHub Pages as fallbacks. The `INTERNET` permission was added solely for the manifest request and approved APK download; privacy policy and Play declaration now disclose this.
- Update downloads must be HTTPS, match the manifest SHA-256 digest, have the PesaTraQ package name, a higher version code, and the same signing certificate before Android's installer opens. Declining a release records its version code so startup does not prompt again until a newer release appears.
