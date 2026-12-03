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

## Android APK (v1.0.0 — 100% Offline)

An offline-ready Android APK (`v1.0.0`, package `com.ledger.personalfinance`) is included in the repository:

- **Direct APK Download (`v1.0.0`):** [`public/downloads/ledger-personal-finance-v1.0.0.apk`](https://github.com/synt4x-an0ndo/Personal-Finance-and-Accounting-management-Application/raw/main/public/downloads/ledger-personal-finance-v1.0.0.apk)
- When running the web app locally (`npm run dev` / `npm run start`), you can also download it directly from the sidebar/header via **Android APK · v1.0.0**.

### Building the APK from `mobile/`

```bash
cd mobile
npm install
npm run apk:debug
```

The offline mobile app runs the same double-entry poisha accounting logic locally on the device (`IndexedDB` + `localStorage`) with no server required, and supports native CSV sharing via Capacitor.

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
