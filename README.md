# Ledger — Personal Finance

A local-first personal accounting app built with Next.js, TypeScript, Prisma, and SQLite. Money values are stored as integer poisha and financial movements are written as balanced double-entry ledger records.

## Run locally

Requirements: Node.js 20.9 or later and npm.

**macOS / Linux:**
```bash
npm install
cp .env.example .env
npm run db:push
npm run db:seed
npm run dev
```

**Windows (PowerShell):**
```powershell
npm install
Copy-Item .env.example .env
npm run db:push
npm run db:seed
npm run dev
```

Open http://localhost:3000. On first load, a **Cash in Hand** account is created automatically and used as the default account for ordinary entries. You can add or manage additional accounts anytime from the **Accounts** tab. The default SQLite database is `prisma/dev.db`; keep it backed up.

To run tests, lint, and production build checks:
```bash
npm test
npm run lint
npm run build
```

## Native Android App — My Hisab (`আমার হিসাব`) (`v1.3.0`)

A 100% offline native Kotlin + Jetpack Compose + Room SQLite Android app (`com.myhisab.app`) built by **Gazi Mohammad Anondo (`synt4x-an0ndo`)** is available in [`my-hisab-android/`](./my-hisab-android):

- **GitHub Releases (1-Click Download):** [`Releases → my-hisab-v1.3.0`](https://github.com/synt4x-an0ndo/Personal-Finance-and-Accounting-management-Application/releases/download/my-hisab-v1.3.0/my-hisab-v1.3.0-release.apk)
- **Direct Signed Release APK (`2.2 MB`, recommended):** [`public/downloads/my-hisab-v1.3.0-release.apk`](https://github.com/synt4x-an0ndo/Personal-Finance-and-Accounting-management-Application/raw/main/public/downloads/my-hisab-v1.3.0-release.apk) (also at `my-hisab-android/apk/my-hisab-v1.3.0-release.apk`)
- **Debug APK (`19 MB`):** [`public/downloads/my-hisab-v1.3.0-debug.apk`](https://github.com/synt4x-an0ndo/Personal-Finance-and-Accounting-management-Application/raw/main/public/downloads/my-hisab-v1.3.0-debug.apk) (also at `my-hisab-android/apk/my-hisab-v1.3.0-debug.apk`)
- **Legacy Capacitor Web-Wrapper APK (`v1.0.0`):** [`public/downloads/ledger-personal-finance-v1.0.0.apk`](https://github.com/synt4x-an0ndo/Personal-Finance-and-Accounting-management-Application/raw/main/public/downloads/ledger-personal-finance-v1.0.0.apk)
- When running the web app (`npm run dev` / `npm run start`), you can also download **My Hisab APK v1.3.0** directly from the sidebar/header button.

### Building My Hisab from `my-hisab-android/`

```bash
cd my-hisab-android
./gradlew testDebugUnitTest assembleDebug assembleRelease
```

The native Android app uses Room SQLite double-entry poisha accounting (`Long`), Jetpack Compose Material 3, English + বাংলা localization, Light & Dark mode, PIN/Biometric lock, 5 Canvas charts, SAF JSON Backup/Restore, CSV export, and native Android PDF export.

## Accounting behavior

- Income and expenses are reported separately from borrowing, lending, repayments, and transfers.
- Borrowing increases cash and a named liability; its fund movement tracks borrowed cash separately.
- Expenses and repayments can be assigned to an existing fund. Paying debt from a different source leaves the loan fund unchanged.
- Lending creates a receivable, and returning principal reduces that receivable rather than increasing income.
- Transfers debit one account and credit another; they do not affect income or expenses.
- “Other deposit (not income)” increases an account and opening equity without adding income.
- A “Cash in Hand” account is created automatically for first-time use; transactions use it by default until you add more accounts.
- Editing and deleting transactions update their ledger entries atomically. Edit/delete snapshots are retained in the audit table.

## Current implementation boundaries

This runnable first version includes account setup, custom categories, transaction create/edit/delete, source-based loan funds, debt and receivable balances, dashboard, daily/weekly/monthly/yearly and custom-range reports, transaction filters, and CSV export. Authentication, attachments, PDF export, backup/restore UI, and full bilingual localization are not implemented yet.

For an online deployment, configure a production database and authentication before exposing the app publicly. Do not expose this local-only instance to the internet.
