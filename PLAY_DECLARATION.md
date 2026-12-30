# Google Play SMS permissions declaration draft

Complete this declaration in Play Console for the exact release being reviewed. This draft does not grant permission-policy approval.

## Application

- App: PesaTraQ
- Package: `ke.pesatrack.app`
- Core purpose: personal-finance tracking and budgeting from transaction alerts.
- Restricted permissions: `READ_SMS`, `RECEIVE_SMS`

## Proposed use-case explanation

PesaTraQ is a personal-finance app. With the user's permission, the user can import available inbox messages from financial sender addresses in an editable allowlist. The app also processes new SMS messages from allowlisted financial senders to add transaction alerts to the on-device ledger. The app extracts transaction details such as amount, date, sender/counterparty, and balance for budgeting and financial summaries. Messages from addresses outside the allowlist are excluded from app import/processing.

Financial messages, transaction data and manually added or imported income data (CSV/TXT statements, payslips and profit-and-loss files) are processed on the device. The Google Play build requests no Internet or install-unknown-apps permission and is updated by Google Play. The separate direct APK build uses Internet permission only to check the official PesaTraQ GitHub repository for app updates and to download a release APK the user approves, and the install-unknown-apps permission only lets Android show its installer for that approved APK. No financial data is transmitted to the developer or third parties. Transaction and income records are stored in the app's encrypted local database. A user may create a password-encrypted backup or export a CSV to a location selected through Android's document picker; a CSV export is not encrypted by the app.

## Reviewer access and demonstration

Before submission:

1. Provide a review device/account path if requested by Play Console; this app does not require an online account.
2. Provide concise steps to grant SMS permission, allow a financial sender, start an import, and inspect imported transactions.
3. Use a sanitized sample inbox/device for the review. Do not provide real financial messages or personal data in review materials.
4. Explain the import button and live SMS receiver behavior, and provide a short screen recording if the declaration flow requests one.
5. Confirm that permission denial does not cause repeated prompts and that core non-SMS app features (manual income entry, freedom planning and local alerts) remain accessible.

## Policy and release checks

- Confirm the current Play SMS/Call Log policy permits this application's use case before publishing. Approval is discretionary and cannot be guaranteed.
- Request only permissions necessary for the declared function.
- Ensure the in-app privacy disclosure appears before the permission request and accurately describes SMS access and on-device processing.
- Ensure the public privacy policy matches the release's actual behavior and includes a working publisher contact.
- Check the final merged manifest for permissions introduced by dependencies.
- Re-test the review steps against the exact signed release bundle.

## Data safety notes for the publisher

Review the Data safety form against the actual signed release, including libraries, backups, user-initiated exports, crash/diagnostic tooling, and any future SDKs. The app is designed not to transmit SMS or financial records, but the publisher must verify the final artifact and attest to the declaration. Do not rely on this draft as a substitute for the Play Console questionnaire or legal review.
