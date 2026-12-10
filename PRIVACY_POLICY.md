# PesaTraQ privacy policy draft

**Last updated:** 22 November 2026  
**Publisher:** Add the publisher's legal name and contact details before publishing.  
**Public policy URL:** Publish this policy at a stable HTTPS URL and enter that URL in Play Console.

PesaTraQ helps you organize financial transaction alerts on your Android device. The app is designed to work offline and does not declare Internet access.

## SMS and financial information

If you grant SMS permissions and start an import, PesaTraQ reads messages from sender addresses on its financial-sender allowlist. If you grant incoming-SMS permission, new messages from allowlisted senders can be processed for the transaction ledger. Messages outside the allowlist are not imported by the app. You can edit the allowlist in Settings.

The app extracts transaction details and stores transaction records and original message text in its encrypted local database. The database key is protected using Android Keystore. This information remains in app-private storage unless you choose to export or back it up.

## Sharing and exports

PesaTraQ does not upload SMS or transaction information. If you choose to create a backup, the app encrypts the backup with a password you provide and saves it to a destination you select. If you export CSV, the file is written to a destination you select and is not encrypted by the app. Protect exported files and backup passwords yourself.

## Permissions and choices

SMS permissions are used for financial-message import and incoming financial alerts. Notification permission is used for budget notifications. You can deny or revoke permissions in Android settings; SMS import and live SMS processing will not work without the relevant permission. Other app features may continue to work with locally entered planning data.

## Retention and deletion

Your local records remain in app storage until you clear the app's storage or uninstall the app. Clearing storage or uninstalling deletes the local database and settings. Copies you exported or backed up to a location you selected are separate files and must be deleted separately. Keep the password for an encrypted backup; the publisher cannot recover it.

## Children's privacy

PesaTraQ is a personal-finance utility and is not designed to collect information from children. The publisher should complete the Play Console target-audience and Families declarations applicable to the release.

## Changes and contact

The publisher may update this policy when the app's data practices change. Replace this draft's publisher details, publish it at a public HTTPS URL, and provide an address monitored by the publisher before submission.
