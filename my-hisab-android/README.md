# My Hisab (`আমার হিসাব`) — Native Android App

A 100% offline, double-entry BDT (`৳`) personal finance and accounting Android application built natively in **Kotlin + Jetpack Compose + Material 3 + Room SQLite + MVVM**.

## Highlights
- **Zero Network Permissions**: Does not request `INTERNET` permission. All data stays on-device in Room SQLite (`my_hisab_ledger.db`) and DataStore Preferences.
- **Integer Poisha Precision**: All monetary values are stored in `Long` poisha (`100 poisha = ৳1.00`) — zero floating-point drift.
- **Double-Entry Ledger Engine**: Every transaction writes balanced `LedgerEntryEntity` rows (`sum(debit) == sum(credit)`).
- **Restricted Loan Fund Separation**: Borrowing from a person creates both a `LIABILITY` and a tracked Loan Fund (e.g., `Jasmine Loan Fund`). Spending from that fund reduces its remaining balance while keeping the debt liability intact until repaid.
- **Bilingual & Dual Theme**: Instant switching between **English** and **বাংলা** (`আমার হিসাব`), and **Light** (White + Emerald Green), **Dark**, or **System** themes.
- **Security**: SHA-256 salted PIN lock + Android `BiometricPrompt` fingerprint/face unlock.
- **Reports & Exports**: Daily, Monthly, Yearly, and Custom date-range reports (`DD-MM-YYYY`, `Asia/Dhaka`), 5 native Compose `Canvas` charts, SAF JSON Backup/Restore with integrity verification, CSV export, and native Android `PdfDocument` export.

## Database Schema (`HisabDatabase` v1)
- `accounts` — Cash, Bank, bKash, Nagad, Rocket, Savings, Custom
- `categories` — Income & Expense categories (`name`, `nameBn`, `type`, `isDefault`)
- `people` — Lenders and borrowers
- `funds` — Restricted / Loan funds linked to source person
- `transactions` — Single source of truth for all financial events (`OPENING_BALANCE`, `OPENING_LIABILITY`, `OTHER_DEPOSIT`, `INCOME`, `EXPENSE`, `BORROWED`, `LENT`, `DEBT_REPAYMENT`, `RECEIVABLE_COLLECTION`, `ACCOUNT_TRANSFER`, `SAVINGS_ALLOCATION`)
- `ledger_entries` — Double-entry debit/credit rows (`ASSET_ACCOUNT`, `EQUITY`, `INCOME`, `EXPENSE`, `LIABILITY`, `RECEIVABLE`, `SAVINGS_RESERVE`)
- `fund_movements` — `IN` / `OUT` tracking per fund
- `planned_items` — Expected borrowing, planned repayments, planned expenses, and living budget
- `audit_logs` — Create / Edit / Delete / Restore audit trail

Exported Room schema JSON: `app/schemas/com.myhisab.app.data.local.HisabDatabase/1.json`.

## Build & Run
```bash
cd my-hisab-android
./gradlew testDebugUnitTest --no-daemon --max-workers=1
./gradlew assembleDebug --no-daemon --max-workers=1
./gradlew assembleRelease --no-daemon --max-workers=1
```

## Pre-built Installable APKs
- **Signed Release APK** (`2.2 MB`, R8 minified): `my-hisab-android/apk/my-hisab-v1.2.0-release.apk`
- **Debug APK** (`19 MB`): `my-hisab-android/apk/my-hisab-v1.2.0-debug.apk`

### Installing on Android
1. Copy `my-hisab-v1.2.0-release.apk` to your Android device (Android 7.0 / API 24 or newer).
2. Tap the APK file and enable **"Install unknown apps"** for your file manager/browser if prompted.
3. Open **My Hisab** (`আমার হিসাব`). On first launch, choose either:
   - **Load 03-12-2026 Opening Ledger** (৳19,000 bank opening balance, ৳7,500 + ৳1,000 opening debts, and pending planned items), or
   - **Start Clean (Zero Balances)**.

## Backup & Restore Guide
1. **Export Backup**: Open **Overview -> Backup icon** (or **Settings -> Backup & Restore**) -> tap **Export Full JSON Backup** -> pick a folder in Android's Storage Access Framework (Documents, Downloads, SD card, or Drive).
2. **Restore Backup**: Open **Backup & Restore** -> tap **Restore from JSON Backup** -> choose your `.json` backup file. My Hisab verifies `sum(debit) == sum(credit)` integrity before replacing the local database inside an atomic Room transaction.
