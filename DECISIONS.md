# Decisions

- The empty workspace is being initialized as a native Kotlin/Compose Android application using the requested package name and minimum/target SDK levels.
- The initial theme follows the device light/dark setting; explicit theme and language controls are added with Settings in a later milestone.
- The month period and financial strings are deferred until their screens and data behavior are implemented, rather than introducing unused translations.
- The M-Pesa example code `SHK1A2B3C4D` is 11 characters although the shared CODE pattern specifies 10, so parsing accepts both 10- and 11-character codes.
- Airtel has no concrete message templates in the PRD; its parser and fixtures use conservative transaction phrases and dates that are easy to extend when real samples are available.
- "Loan to" and "Loan from" are transfer categories and do not inflate income or spending; "Gift to" is expense and "Gift from" is income. Home and Insights summarize all recorded dates, while budgets remain calendar-month based.
- Backup format 2 is an encrypted snapshot (PBKDF2-HMAC-SHA256 and AES-GCM) covering transactions, budgets, goals/contributions, recurring items, the sender allowlist, and budget-alert preference. It merges transactions on the dedupe key and keeps format 1 compatible.
