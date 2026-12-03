package com.myhisab.app.domain.model

enum class AccountType {
    CASH,
    BANK,
    BKASH,
    NAGAD,
    ROCKET,
    SAVINGS,
    CUSTOM
}

enum class TransactionType {
    OPENING_BALANCE,
    OPENING_LIABILITY,
    OTHER_DEPOSIT,
    INCOME,
    EXPENSE,
    BORROWED,
    LENT,
    DEBT_REPAYMENT,
    RECEIVABLE_COLLECTION,
    ACCOUNT_TRANSFER,
    SAVINGS_ALLOCATION
}

enum class CategoryType {
    INCOME,
    EXPENSE
}

enum class LedgerCode {
    ASSET_ACCOUNT,
    EQUITY,
    INCOME,
    EXPENSE,
    LIABILITY,
    RECEIVABLE,
    SAVINGS_RESERVE
}

enum class FundFlow {
    IN,
    OUT
}

enum class PlannedItemType {
    EXPECTED_BORROWING,
    PLANNED_REPAYMENT,
    PLANNED_EXPENSE,
    LIVING_BUDGET
}

enum class PlannedStatus {
    PENDING,
    COMPLETED,
    DEFERRED
}

enum class AppLanguage {
    EN,
    BN
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}
