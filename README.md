# Ledger — Personal Finance

A local-first personal accounting app built with Next.js, TypeScript, Prisma, and SQLite. Money values are stored as integer poisha and financial movements are written as balanced double-entry ledger records.

## Run locally

Requirements: Node.js 20.9 or later and npm.

```powershell
npm install
Copy-Item .env.example .env
npm run db:push
npm run db:seed
npm run dev
```

Open http://localhost:3000. Create an account with its opening balance before entering transactions. The default database is `prisma/dev.db`; keep it backed up.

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
