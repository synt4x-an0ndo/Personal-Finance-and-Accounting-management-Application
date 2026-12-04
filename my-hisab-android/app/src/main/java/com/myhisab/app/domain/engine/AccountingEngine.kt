package com.myhisab.app.domain.engine

import com.myhisab.app.data.local.entity.AccountEntity
import com.myhisab.app.data.local.entity.AuditLogEntity
import com.myhisab.app.data.local.entity.CategoryEntity
import com.myhisab.app.data.local.entity.FundEntity
import com.myhisab.app.data.local.entity.FundMovementEntity
import com.myhisab.app.data.local.entity.LedgerEntryEntity
import com.myhisab.app.data.local.entity.PersonEntity
import com.myhisab.app.data.local.entity.PlannedItemEntity
import com.myhisab.app.data.local.entity.TransactionEntity
import com.myhisab.app.domain.model.AccountType
import com.myhisab.app.domain.model.CategoryType
import com.myhisab.app.domain.model.FundFlow
import com.myhisab.app.domain.model.LedgerCode
import com.myhisab.app.domain.model.PlannedItemType
import com.myhisab.app.domain.model.PlannedStatus
import com.myhisab.app.domain.model.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

interface LedgerStore {
    suspend fun getAccounts(): List<AccountEntity>
    suspend fun getCategories(): List<CategoryEntity>
    suspend fun getPeople(): List<PersonEntity>
    suspend fun getFunds(): List<FundEntity>
    suspend fun getTransactions(): List<TransactionEntity>
    suspend fun getLedgerEntries(): List<LedgerEntryEntity>
    suspend fun getFundMovements(): List<FundMovementEntity>
    suspend fun getPlannedItems(): List<PlannedItemEntity>
    suspend fun getAuditLogs(): List<AuditLogEntity>

    suspend fun insertAccount(account: AccountEntity): Long
    suspend fun updateAccount(account: AccountEntity)
    suspend fun deleteAccount(id: Long)

    suspend fun insertCategory(category: CategoryEntity): Long
    suspend fun updateCategory(category: CategoryEntity)
    suspend fun deleteCategory(id: Long)

    suspend fun insertPerson(person: PersonEntity): Long
    suspend fun insertFund(fund: FundEntity): Long

    suspend fun insertTransaction(transaction: TransactionEntity): Long
    suspend fun updateTransaction(transaction: TransactionEntity)
    suspend fun deleteTransaction(id: Long)

    suspend fun insertLedgerEntries(entries: List<LedgerEntryEntity>)
    suspend fun deleteLedgerEntriesForTransaction(transactionId: Long)

    suspend fun insertFundMovement(movement: FundMovementEntity): Long
    suspend fun deleteFundMovementsForTransaction(transactionId: Long)

    suspend fun insertPlannedItem(item: PlannedItemEntity): Long
    suspend fun updatePlannedItem(item: PlannedItemEntity)
    suspend fun deletePlannedItem(id: Long)

    suspend fun insertAuditLog(log: AuditLogEntity): Long
}

data class TransactionRequest(
    val id: Long? = null,
    val type: TransactionType,
    val amountText: String,
    val dateDdMmYyyy: String,
    val description: String,
    val accountId: Long? = null,
    val fromAccountId: Long? = null,
    val toAccountId: Long? = null,
    val categoryId: Long? = null,
    val personName: String = "",
    val fundName: String = "",
    val fundId: Long? = null,
    val incomeSource: String = "",
    val notes: String = "",
    val attachmentUri: String = "",
    val isOpeningRecord: Boolean = false
)

data class AccountSummary(
    val account: AccountEntity,
    val currentBalancePoisha: Long
)

data class FundSummary(
    val fund: FundEntity,
    val sourcePersonName: String,
    val originalAmountPoisha: Long,
    val spentPoisha: Long,
    val remainingPoisha: Long
)

data class DebtPosition(
    val person: PersonEntity,
    val openingDebtPoisha: Long,
    val newBorrowedPoisha: Long,
    val totalDebtOriginalPoisha: Long,
    val debtRepaidPoisha: Long,
    val remainingDebtPoisha: Long,
    val totalLentPoisha: Long,
    val receivableCollectedPoisha: Long,
    val remainingReceivablePoisha: Long,
    val latestBorrowingDate: String,
    val fundNames: List<String>
)

data class ChartSlice(
    val label: String,
    val valuePoisha: Long
)

data class MonthlyBarPoint(
    val label: String,
    val incomePoisha: Long,
    val expensePoisha: Long
)

data class DashboardSnapshot(
    val selectedMonth: YearMonth,
    val periodStartDate: LocalDate,
    val periodEndDate: LocalDate,
    val cycleStartDay: Int,
    val selectedMonthOpeningBalancePoisha: Long,
    val selectedMonthClosingBalancePoisha: Long,
    val totalAvailableBalancePoisha: Long,
    val ownMoneyBalancePoisha: Long,
    val restrictedFundRemainingPoisha: Long,
    val cashBalancePoisha: Long,
    val cashInflowsPoisha: Long,
    val cashOutflowsPoisha: Long,
    val bankBalancePoisha: Long,
    val totalIncomePoisha: Long,
    val totalExpensesPoisha: Long,
    val totalBorrowedPoisha: Long,
    val totalLentPoisha: Long,
    val outstandingDebtPoisha: Long,
    val outstandingReceivablesPoisha: Long,
    val netWorthPoisha: Long,
    val thisMonthIncomePoisha: Long,
    val thisMonthExpensesPoisha: Long,
    val thisMonthSavingsPoisha: Long,
    val dailyAverageExpensePoisha: Long,
    val accounts: List<AccountSummary>,
    val funds: List<FundSummary>,
    val debts: List<DebtPosition>,
    val plannedItems: List<PlannedItemEntity>,
    val livingBudgetSpentPoisha: Long,
    val livingBudgetTotalPoisha: Long,
    val monthlyChart: List<MonthlyBarPoint>,
    val dailySpendingChart: List<ChartSlice>,
    val expenseByCategoryChart: List<ChartSlice>,
    val accountDistributionChart: List<ChartSlice>,
    val debtOverviewChart: List<ChartSlice>
)

data class PeriodReport(
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val openingBalancePoisha: Long,
    val closingBalancePoisha: Long,
    val totalIncomePoisha: Long,
    val totalExpensesPoisha: Long,
    val netSavingsPoisha: Long,
    val newBorrowingsPoisha: Long,
    val debtRepaymentsPoisha: Long,
    val moneyLentPoisha: Long,
    val moneyReceivedBackPoisha: Long,
    val transfersPoisha: Long,
    val otherDepositsPoisha: Long,
    val outstandingDebtAtEndPoisha: Long,
    val outstandingReceivableAtEndPoisha: Long,
    val closingAccountBalances: List<AccountSummary>,
    val transactions: List<TransactionEntity>
)

data class IntegrityReport(
    val isBalanced: Boolean,
    val totalDebitPoisha: Long,
    val totalCreditPoisha: Long,
    val unbalancedTransactions: Int,
    val negativeFundCount: Int,
    val negativeDebtCount: Int,
    val negativeReceivableCount: Int,
    val totalTransactions: Int,
    val totalLedgerEntries: Int
)

object DefaultCategories {
    val income = listOf(
        "Freelancing" to "ফ্রিল্যান্সিং",
        "Client Projects" to "ক্লায়েন্ট প্রজেক্ট",
        "Business" to "ব্যবসা",
        "Tuition" to "টিউশন",
        "Salary" to "বেতন",
        "Other Income" to "অন্যান্য আয়"
    )

    val expense = listOf(
        "Food" to "খাবার",
        "Accommodation" to "বাসা ও আবাসন",
        "Internet" to "ইন্টারনেট",
        "Transportation" to "যাতায়াত",
        "Shopping" to "কেনাকাটা",
        "Subscription" to "সাবস্ক্রিপশন",
        "AI Tools" to "এআই টুলস",
        "Education" to "শিক্ষা",
        "Family" to "পরিবার",
        "Healthcare" to "স্বাস্থ্যসেবা",
        "Business Expenses" to "ব্যবসায়িক খরচ",
        "Other" to "অন্যান্য"
    )

    fun allSeedEntities(): List<CategoryEntity> =
        income.map { (en, bn) -> CategoryEntity(name = en, nameBn = bn, type = CategoryType.INCOME, isDefault = true) } +
            expense.map { (en, bn) -> CategoryEntity(name = en, nameBn = bn, type = CategoryType.EXPENSE, isDefault = true) }
}

class AccountingEngine {

    suspend fun ensureSeedCategories(store: LedgerStore) {
        val existing = store.getCategories()
        val existingKeys = existing.map { "${it.type}:${it.name.lowercase()}" }.toSet()
        for (cat in DefaultCategories.allSeedEntities()) {
            val key = "${cat.type}:${cat.name.lowercase()}"
            if (key !in existingKeys) {
                store.insertCategory(cat)
            }
        }
    }

    suspend fun ensureDefaultCashAccount(store: LedgerStore): AccountEntity {
        val initial = store.getAccounts()
        if (initial.none { it.type == AccountType.CASH } && initial.none { it.isDefault }) {
            store.insertAccount(
                AccountEntity(
                    name = "Cash in Hand",
                    type = AccountType.CASH,
                    openingBalancePoisha = 0L,
                    isDefault = true
                )
            )
        }
        if (store.getAccounts().none { it.type == AccountType.BANK }) {
            store.insertAccount(
                AccountEntity(
                    name = "Bank Account",
                    type = AccountType.BANK,
                    openingBalancePoisha = 0L,
                    isDefault = false
                )
            )
        }
        val refreshed = store.getAccounts()
        return refreshed.firstOrNull { it.isDefault }
            ?: refreshed.firstOrNull { it.name.equals("Cash in Hand", ignoreCase = true) }
            ?: refreshed.firstOrNull { it.type == AccountType.CASH }
            ?: refreshed.first()
    }

    suspend fun createAccount(
        store: LedgerStore,
        name: String,
        type: AccountType,
        openingBalanceText: String,
        openingDateDdMmYyyy: String = MoneyAndDate.formatDateDdMmYyyy(MoneyAndDate.todayDhaka()),
        description: String = "Opening balance",
        isDefault: Boolean = false
    ): AccountEntity {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) throw IllegalArgumentException("Enter an account name.")
        val rawOpening = openingBalanceText.trim().ifEmpty { "0" }
        val openingPoisha = MoneyAndDate.parsePoisha(rawOpening, allowZero = true)
        val existing = store.getAccounts()
        if (existing.any { it.name.equals(trimmed, ignoreCase = true) }) {
            throw IllegalArgumentException("An account named '$trimmed' already exists.")
        }
        val shouldBeDefault = isDefault || existing.isEmpty()
        if (shouldBeDefault) {
            existing.filter { it.isDefault }.forEach { store.updateAccount(it.copy(isDefault = false)) }
        }
        val accountId = store.insertAccount(
            AccountEntity(
                name = trimmed,
                type = type,
                openingBalancePoisha = openingPoisha,
                isDefault = shouldBeDefault
            )
        )
        if (openingPoisha > 0L) {
            val date = MoneyAndDate.parseDateDdMmYyyy(openingDateDdMmYyyy)
            val millis = MoneyAndDate.dateToStartMillis(date)
            val txId = store.insertTransaction(
                TransactionEntity(
                    type = TransactionType.OPENING_BALANCE,
                    amountPoisha = openingPoisha,
                    occurredAtMillis = millis,
                    dateDdMmYyyy = MoneyAndDate.formatDateDdMmYyyy(date),
                    accountId = accountId,
                    description = description.trim().ifEmpty { "Opening balance" },
                    isOpeningRecord = true
                )
            )
            store.insertLedgerEntries(
                listOf(
                    LedgerEntryEntity(transactionId = txId, accountId = accountId, code = LedgerCode.ASSET_ACCOUNT, debitPoisha = openingPoisha),
                    LedgerEntryEntity(transactionId = txId, code = LedgerCode.EQUITY, creditPoisha = openingPoisha)
                )
            )
            store.insertAuditLog(
                AuditLogEntity(
                    transactionId = txId,
                    action = "CREATE",
                    summary = "Account '$trimmed' created with opening balance ${MoneyAndDate.formatPoisha(openingPoisha)}"
                )
            )
        }
        return store.getAccounts().first { it.id == accountId }
    }

    suspend fun updateAccount(store: LedgerStore, id: Long, name: String, type: AccountType, makeDefault: Boolean) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) throw IllegalArgumentException("Enter an account name.")
        val accounts = store.getAccounts()
        val current = accounts.firstOrNull { it.id == id } ?: throw IllegalArgumentException("Account not found.")
        if (accounts.any { it.id != id && it.name.equals(trimmed, ignoreCase = true) }) {
            throw IllegalArgumentException("An account named '$trimmed' already exists.")
        }
        if (makeDefault) {
            accounts.filter { it.id != id && it.isDefault }.forEach { store.updateAccount(it.copy(isDefault = false)) }
        }
        store.updateAccount(current.copy(name = trimmed, type = type, isDefault = makeDefault || current.isDefault))
    }

    suspend fun deleteAccount(store: LedgerStore, id: Long) {
        val entries = store.getLedgerEntries()
        val txs = store.getTransactions()
        if (entries.any { it.accountId == id } || txs.any { it.accountId == id || it.fromAccountId == id || it.toAccountId == id }) {
            throw IllegalArgumentException("This account has ledger history and cannot be deleted.")
        }
        store.deleteAccount(id)
    }

    suspend fun createCategory(store: LedgerStore, name: String, nameBn: String, type: CategoryType): CategoryEntity {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) throw IllegalArgumentException("Enter a category name.")
        val existing = store.getCategories()
        if (existing.any { it.type == type && it.name.equals(trimmed, ignoreCase = true) }) {
            throw IllegalArgumentException("Category '$trimmed' already exists.")
        }
        val id = store.insertCategory(
            CategoryEntity(
                name = trimmed,
                nameBn = nameBn.trim().ifEmpty { trimmed },
                type = type,
                isDefault = false
            )
        )
        return store.getCategories().first { it.id == id }
    }

    suspend fun updateCategory(store: LedgerStore, id: Long, name: String, nameBn: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) throw IllegalArgumentException("Enter a category name.")
        val categories = store.getCategories()
        val existing = categories.firstOrNull { it.id == id } ?: throw IllegalArgumentException("Category not found.")
        if (existing.isDefault) throw IllegalArgumentException("Default categories cannot be modified.")
        if (categories.any { it.id != id && it.type == existing.type && it.name.equals(trimmed, ignoreCase = true) }) {
            throw IllegalArgumentException("Category '$trimmed' already exists.")
        }
        store.updateCategory(existing.copy(name = trimmed, nameBn = nameBn.trim().ifEmpty { trimmed }))
    }

    suspend fun deleteCategory(store: LedgerStore, id: Long) {
        val existing = store.getCategories().firstOrNull { it.id == id } ?: throw IllegalArgumentException("Category not found.")
        if (existing.isDefault) throw IllegalArgumentException("Default categories cannot be deleted.")
        if (store.getTransactions().any { it.categoryId == id }) {
            throw IllegalArgumentException("This category is used by existing transactions and cannot be deleted.")
        }
        store.deleteCategory(id)
    }

    suspend fun saveTransaction(store: LedgerStore, request: TransactionRequest): TransactionEntity {
        val amountPoisha = MoneyAndDate.parsePoisha(request.amountText)
        val date = MoneyAndDate.parseDateDdMmYyyy(request.dateDdMmYyyy)
        val occurredAtMillis = MoneyAndDate.dateToStartMillis(date)
        val formattedDate = MoneyAndDate.formatDateDdMmYyyy(date)
        val description = request.description.trim()
        if (description.isEmpty()) throw IllegalArgumentException("Enter a description.")

        val isEditing = request.id != null
        val previousTx = if (isEditing) {
            store.getTransactions().firstOrNull { it.id == request.id }
                ?: throw IllegalArgumentException("Transaction not found.")
        } else null

        if (previousTx != null) {
            if (previousTx.type == TransactionType.OPENING_BALANCE || previousTx.type == TransactionType.OPENING_LIABILITY) {
                throw IllegalArgumentException("Opening records are protected. Record new adjustments or repayments instead.")
            }
            store.deleteLedgerEntriesForTransaction(previousTx.id)
            store.deleteFundMovementsForTransaction(previousTx.id)
        }

        val accounts = store.getAccounts()
        val resolvedAccountId: Long?
        val resolvedFromId: Long?
        val resolvedToId: Long?

        when (request.type) {
            TransactionType.ACCOUNT_TRANSFER -> {
                if (request.fromAccountId == null || request.toAccountId == null || request.fromAccountId == request.toAccountId) {
                    throw IllegalArgumentException("Choose two different accounts for transfer.")
                }
                if (accounts.none { it.id == request.fromAccountId } || accounts.none { it.id == request.toAccountId }) {
                    throw IllegalArgumentException("Selected transfer account was not found.")
                }
                resolvedAccountId = null
                resolvedFromId = request.fromAccountId
                resolvedToId = request.toAccountId
            }
            TransactionType.SAVINGS_ALLOCATION -> {
                if (request.fromAccountId != null && request.toAccountId != null && request.fromAccountId != request.toAccountId) {
                    resolvedAccountId = null
                    resolvedFromId = request.fromAccountId
                    resolvedToId = request.toAccountId
                } else {
                    val acc = request.accountId?.let { id -> accounts.firstOrNull { it.id == id } }
                        ?: ensureDefaultCashAccount(store)
                    resolvedAccountId = acc.id
                    resolvedFromId = null
                    resolvedToId = null
                }
            }
            TransactionType.OPENING_LIABILITY -> {
                resolvedAccountId = null
                resolvedFromId = null
                resolvedToId = null
            }
            else -> {
                val acc = if (request.accountId != null) {
                    accounts.firstOrNull { it.id == request.accountId }
                        ?: throw IllegalArgumentException("Selected account was not found.")
                } else {
                    ensureDefaultCashAccount(store)
                }
                resolvedAccountId = acc.id
                resolvedFromId = null
                resolvedToId = null
            }
        }

        // Validate category for INCOME and EXPENSE
        val usesCategory = request.type == TransactionType.INCOME || request.type == TransactionType.EXPENSE
        val resolvedCategoryId = if (usesCategory) request.categoryId else null
        if (usesCategory) {
            if (resolvedCategoryId == null) throw IllegalArgumentException("Select a category.")
            val cat = store.getCategories().firstOrNull { it.id == resolvedCategoryId }
                ?: throw IllegalArgumentException("Selected category was not found.")
            val expectedType = if (request.type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
            if (cat.type != expectedType) {
                throw IllegalArgumentException("Selected category does not match ${request.type.name.lowercase()}.")
            }
        }

        // Person resolution
        val usesPerson = request.type in setOf(
            TransactionType.OPENING_LIABILITY,
            TransactionType.BORROWED,
            TransactionType.LENT,
            TransactionType.DEBT_REPAYMENT,
            TransactionType.RECEIVABLE_COLLECTION
        )
        var resolvedPersonId: Long? = null
        if (usesPerson) {
            val personName = request.personName.trim()
            if (personName.isEmpty()) throw IllegalArgumentException("Enter the person's name.")
            val existingPerson = store.getPeople().firstOrNull { it.name.equals(personName, ignoreCase = true) }
            resolvedPersonId = existingPerson?.id ?: store.insertPerson(PersonEntity(name = personName))
        }

        // Fund resolution
        var resolvedFundId: Long? = null
        if (request.type == TransactionType.BORROWED) {
            val fundName = request.fundName.trim()
            if (fundName.isEmpty()) throw IllegalArgumentException("Name the loan fund so its unspent balance can be tracked.")
            val existingFund = store.getFunds().firstOrNull { it.name.equals(fundName, ignoreCase = true) }
            resolvedFundId = existingFund?.id ?: store.insertFund(FundEntity(name = fundName, sourcePersonId = resolvedPersonId))
        } else if (request.type == TransactionType.EXPENSE || request.type == TransactionType.DEBT_REPAYMENT) {
            val trimmedFund = request.fundName.trim()
            if (request.fundId != null) {
                store.getFunds().firstOrNull { it.id == request.fundId }
                    ?: throw IllegalArgumentException("Selected fund was not found.")
                resolvedFundId = request.fundId
            } else if (trimmedFund.isNotEmpty()) {
                val found = store.getFunds().firstOrNull { it.name.equals(trimmedFund, ignoreCase = true) }
                    ?: throw IllegalArgumentException("Fund '$trimmedFund' was not found.")
                resolvedFundId = found.id
            }
        }

        // Check sufficient balances BEFORE writing
        val ledgerEntries = store.getLedgerEntries()
        fun accountBalance(accId: Long): Long =
            ledgerEntries.filter { it.accountId == accId }.sumOf { it.debitPoisha - it.creditPoisha }

        when (request.type) {
            TransactionType.EXPENSE, TransactionType.LENT, TransactionType.DEBT_REPAYMENT -> {
                val accId = resolvedAccountId!!
                if (accountBalance(accId) < amountPoisha) {
                    val accName = store.getAccounts().first { it.id == accId }.name
                    throw IllegalArgumentException("Insufficient balance in $accName (${MoneyAndDate.formatPoisha(accountBalance(accId))}).")
                }
            }
            TransactionType.ACCOUNT_TRANSFER -> {
                val fromId = resolvedFromId!!
                if (accountBalance(fromId) < amountPoisha) {
                    val accName = store.getAccounts().first { it.id == fromId }.name
                    throw IllegalArgumentException("Insufficient balance in $accName (${MoneyAndDate.formatPoisha(accountBalance(fromId))}).")
                }
            }
            TransactionType.SAVINGS_ALLOCATION -> {
                if (resolvedFromId != null && accountBalance(resolvedFromId) < amountPoisha) {
                    val accName = store.getAccounts().first { it.id == resolvedFromId }.name
                    throw IllegalArgumentException("Insufficient balance in $accName (${MoneyAndDate.formatPoisha(accountBalance(resolvedFromId))}).")
                }
            }
            else -> Unit
        }

        if (request.type == TransactionType.DEBT_REPAYMENT) {
            val outstanding = ledgerEntries
                .filter { it.personId == resolvedPersonId && it.code == LedgerCode.LIABILITY }
                .sumOf { it.creditPoisha - it.debitPoisha }
            if (outstanding < amountPoisha) {
                throw IllegalArgumentException("Repayment (${MoneyAndDate.formatPoisha(amountPoisha)}) cannot exceed remaining debt (${MoneyAndDate.formatPoisha(outstanding)}).")
            }
        }
        if (request.type == TransactionType.RECEIVABLE_COLLECTION) {
            val outstanding = ledgerEntries
                .filter { it.personId == resolvedPersonId && it.code == LedgerCode.RECEIVABLE }
                .sumOf { it.debitPoisha - it.creditPoisha }
            if (outstanding < amountPoisha) {
                throw IllegalArgumentException("Collection (${MoneyAndDate.formatPoisha(amountPoisha)}) cannot exceed remaining receivable (${MoneyAndDate.formatPoisha(outstanding)}).")
            }
        }
        if ((request.type == TransactionType.EXPENSE || request.type == TransactionType.DEBT_REPAYMENT) && resolvedFundId != null) {
            val available = store.getFundMovements()
                .filter { it.fundId == resolvedFundId }
                .sumOf { if (it.flow == FundFlow.IN) it.amountPoisha else -it.amountPoisha }
            if (available < amountPoisha) {
                val fundLabel = store.getFunds().first { it.id == resolvedFundId }.name
                throw IllegalArgumentException("$fundLabel only has ${MoneyAndDate.formatPoisha(available)} remaining.")
            }
        }

        val now = System.currentTimeMillis()
        val txEntity = if (previousTx != null) {
            val updated = previousTx.copy(
                type = request.type,
                amountPoisha = amountPoisha,
                occurredAtMillis = occurredAtMillis,
                dateDdMmYyyy = formattedDate,
                accountId = resolvedAccountId,
                fromAccountId = resolvedFromId,
                toAccountId = resolvedToId,
                categoryId = resolvedCategoryId,
                personId = resolvedPersonId,
                fundId = resolvedFundId,
                incomeSource = request.incomeSource.trim(),
                description = description,
                notes = request.notes.trim(),
                attachmentUri = request.attachmentUri.trim(),
                updatedAt = now
            )
            store.updateTransaction(updated)
            updated
        } else {
            val newTx = TransactionEntity(
                type = request.type,
                amountPoisha = amountPoisha,
                occurredAtMillis = occurredAtMillis,
                dateDdMmYyyy = formattedDate,
                accountId = resolvedAccountId,
                fromAccountId = resolvedFromId,
                toAccountId = resolvedToId,
                categoryId = resolvedCategoryId,
                personId = resolvedPersonId,
                fundId = resolvedFundId,
                incomeSource = request.incomeSource.trim(),
                description = description,
                notes = request.notes.trim(),
                attachmentUri = request.attachmentUri.trim(),
                isOpeningRecord = request.isOpeningRecord || request.type == TransactionType.OPENING_BALANCE,
                createdAt = now,
                updatedAt = now
            )
            val newId = store.insertTransaction(newTx)
            newTx.copy(id = newId)
        }

        val pairEntries = when (request.type) {
            TransactionType.OPENING_BALANCE, TransactionType.OTHER_DEPOSIT -> listOf(
                LedgerEntryEntity(transactionId = txEntity.id, accountId = resolvedAccountId, code = LedgerCode.ASSET_ACCOUNT, debitPoisha = amountPoisha),
                LedgerEntryEntity(transactionId = txEntity.id, code = LedgerCode.EQUITY, creditPoisha = amountPoisha)
            )
            TransactionType.OPENING_LIABILITY -> listOf(
                LedgerEntryEntity(transactionId = txEntity.id, code = LedgerCode.EQUITY, debitPoisha = amountPoisha),
                LedgerEntryEntity(transactionId = txEntity.id, personId = resolvedPersonId, code = LedgerCode.LIABILITY, creditPoisha = amountPoisha)
            )
            TransactionType.INCOME -> listOf(
                LedgerEntryEntity(transactionId = txEntity.id, accountId = resolvedAccountId, code = LedgerCode.ASSET_ACCOUNT, debitPoisha = amountPoisha),
                LedgerEntryEntity(transactionId = txEntity.id, code = LedgerCode.INCOME, creditPoisha = amountPoisha)
            )
            TransactionType.EXPENSE -> listOf(
                LedgerEntryEntity(transactionId = txEntity.id, code = LedgerCode.EXPENSE, debitPoisha = amountPoisha),
                LedgerEntryEntity(transactionId = txEntity.id, accountId = resolvedAccountId, code = LedgerCode.ASSET_ACCOUNT, creditPoisha = amountPoisha)
            )
            TransactionType.BORROWED -> listOf(
                LedgerEntryEntity(transactionId = txEntity.id, accountId = resolvedAccountId, code = LedgerCode.ASSET_ACCOUNT, debitPoisha = amountPoisha),
                LedgerEntryEntity(transactionId = txEntity.id, personId = resolvedPersonId, code = LedgerCode.LIABILITY, creditPoisha = amountPoisha)
            )
            TransactionType.LENT -> listOf(
                LedgerEntryEntity(transactionId = txEntity.id, personId = resolvedPersonId, code = LedgerCode.RECEIVABLE, debitPoisha = amountPoisha),
                LedgerEntryEntity(transactionId = txEntity.id, accountId = resolvedAccountId, code = LedgerCode.ASSET_ACCOUNT, creditPoisha = amountPoisha)
            )
            TransactionType.DEBT_REPAYMENT -> listOf(
                LedgerEntryEntity(transactionId = txEntity.id, personId = resolvedPersonId, code = LedgerCode.LIABILITY, debitPoisha = amountPoisha),
                LedgerEntryEntity(transactionId = txEntity.id, accountId = resolvedAccountId, code = LedgerCode.ASSET_ACCOUNT, creditPoisha = amountPoisha)
            )
            TransactionType.RECEIVABLE_COLLECTION -> listOf(
                LedgerEntryEntity(transactionId = txEntity.id, accountId = resolvedAccountId, code = LedgerCode.ASSET_ACCOUNT, debitPoisha = amountPoisha),
                LedgerEntryEntity(transactionId = txEntity.id, personId = resolvedPersonId, code = LedgerCode.RECEIVABLE, creditPoisha = amountPoisha)
            )
            TransactionType.ACCOUNT_TRANSFER -> listOf(
                LedgerEntryEntity(transactionId = txEntity.id, accountId = resolvedToId, code = LedgerCode.ASSET_ACCOUNT, debitPoisha = amountPoisha),
                LedgerEntryEntity(transactionId = txEntity.id, accountId = resolvedFromId, code = LedgerCode.ASSET_ACCOUNT, creditPoisha = amountPoisha)
            )
            TransactionType.SAVINGS_ALLOCATION -> if (resolvedFromId != null && resolvedToId != null) {
                listOf(
                    LedgerEntryEntity(transactionId = txEntity.id, accountId = resolvedToId, code = LedgerCode.ASSET_ACCOUNT, debitPoisha = amountPoisha),
                    LedgerEntryEntity(transactionId = txEntity.id, accountId = resolvedFromId, code = LedgerCode.ASSET_ACCOUNT, creditPoisha = amountPoisha)
                )
            } else {
                listOf(
                    LedgerEntryEntity(transactionId = txEntity.id, code = LedgerCode.SAVINGS_RESERVE, debitPoisha = amountPoisha),
                    LedgerEntryEntity(transactionId = txEntity.id, code = LedgerCode.SAVINGS_RESERVE, creditPoisha = amountPoisha)
                )
            }
        }
        store.insertLedgerEntries(pairEntries)

        if (request.type == TransactionType.BORROWED && resolvedFundId != null) {
            store.insertFundMovement(FundMovementEntity(transactionId = txEntity.id, fundId = resolvedFundId, amountPoisha = amountPoisha, flow = FundFlow.IN))
        }
        if ((request.type == TransactionType.EXPENSE || request.type == TransactionType.DEBT_REPAYMENT) && resolvedFundId != null) {
            store.insertFundMovement(FundMovementEntity(transactionId = txEntity.id, fundId = resolvedFundId, amountPoisha = amountPoisha, flow = FundFlow.OUT))
        }

        // Re-verify constraints after edit so editing a borrow/income never breaks downstream balances
        assertConstraints(store)

        store.insertAuditLog(
            AuditLogEntity(
                transactionId = txEntity.id,
                action = if (isEditing) "EDIT" else "CREATE",
                summary = "${txEntity.type.name}: ${txEntity.description} (${MoneyAndDate.formatPoisha(txEntity.amountPoisha)})"
            )
        )
        return txEntity
    }

    suspend fun deleteTransaction(store: LedgerStore, transactionId: Long) {
        val existing = store.getTransactions().firstOrNull { it.id == transactionId }
            ?: throw IllegalArgumentException("Transaction not found.")
        store.deleteFundMovementsForTransaction(transactionId)
        store.deleteLedgerEntriesForTransaction(transactionId)
        store.deleteTransaction(transactionId)
        assertConstraints(store)
        store.insertAuditLog(
            AuditLogEntity(
                transactionId = null,
                action = "DELETE",
                summary = "Deleted ${existing.type.name}: ${existing.description} (${MoneyAndDate.formatPoisha(existing.amountPoisha)})"
            )
        )
    }

    suspend fun resetAllToZero(store: LedgerStore) {
        ensureSeedCategories(store)
        store.insertAccount(
            AccountEntity(
                name = "Cash in Hand",
                type = AccountType.CASH,
                openingBalancePoisha = 0L,
                isDefault = true
            )
        )
        store.insertAccount(
            AccountEntity(
                name = "Bank Account",
                type = AccountType.BANK,
                openingBalancePoisha = 0L,
                isDefault = false
            )
        )
        store.insertAuditLog(
            AuditLogEntity(
                action = "RESET",
                summary = "All balances, transactions, debts, and funds reset to ৳0.00"
            )
        )
    }

    private suspend fun assertConstraints(store: LedgerStore) {
        val accounts = store.getAccounts()
        val entries = store.getLedgerEntries()
        for (account in accounts) {
            val bal = entries.filter { it.accountId == account.id }.sumOf { it.debitPoisha - it.creditPoisha }
            if (bal < 0L) {
                throw IllegalArgumentException("This change would make ${account.name}'s balance negative (${MoneyAndDate.formatPoisha(bal)}).")
            }
        }
        val people = store.getPeople()
        for (person in people) {
            val debt = entries.filter { it.personId == person.id && it.code == LedgerCode.LIABILITY }.sumOf { it.creditPoisha - it.debitPoisha }
            if (debt < 0L) throw IllegalArgumentException("This change would make ${person.name}'s debt balance negative.")
            val rec = entries.filter { it.personId == person.id && it.code == LedgerCode.RECEIVABLE }.sumOf { it.debitPoisha - it.creditPoisha }
            if (rec < 0L) throw IllegalArgumentException("This change would make ${person.name}'s receivable balance negative.")
        }
        val funds = store.getFunds()
        val movements = store.getFundMovements()
        for (fund in funds) {
            val rem = movements.filter { it.fundId == fund.id }.sumOf { if (it.flow == FundFlow.IN) it.amountPoisha else -it.amountPoisha }
            if (rem < 0L) throw IllegalArgumentException("This change would make ${fund.name} negative.")
        }
    }

    suspend fun initializeUserOpeningDataDec2026(store: LedgerStore) {
        ensureSeedCategories(store)
        if (store.getAccounts().isNotEmpty() || store.getTransactions().isNotEmpty()) {
            return
        }
        val openingDate = "03-12-2026"
        val openingDateParsed = MoneyAndDate.parseDateDdMmYyyy(openingDate)
        val openingMillis = MoneyAndDate.dateToStartMillis(openingDateParsed)

        // Cash in Hand (0 opening) + Bank Account (৳19,000 = ৳10,000 initial + ৳9,000 addition)
        store.insertAccount(AccountEntity(name = "Cash in Hand", type = AccountType.CASH, openingBalancePoisha = 0L, isDefault = true))
        val bankId = store.insertAccount(AccountEntity(name = "Bank Account", type = AccountType.BANK, openingBalancePoisha = 1_900_000L, isDefault = false))

        // Record the two opening bank parts clearly while keeping total opening bank balance = ৳19,000 (not income!)
        val part1Id = store.insertTransaction(
            TransactionEntity(
                type = TransactionType.OPENING_BALANCE,
                amountPoisha = 1_000_000L,
                occurredAtMillis = openingMillis,
                dateDdMmYyyy = openingDate,
                accountId = bankId,
                description = "Initial bank balance",
                notes = "Opening balance part 1 (not counted as income)",
                isOpeningRecord = true
            )
        )
        store.insertLedgerEntries(
            listOf(
                LedgerEntryEntity(transactionId = part1Id, accountId = bankId, code = LedgerCode.ASSET_ACCOUNT, debitPoisha = 1_000_000L),
                LedgerEntryEntity(transactionId = part1Id, code = LedgerCode.EQUITY, creditPoisha = 1_000_000L)
            )
        )

        val part2Id = store.insertTransaction(
            TransactionEntity(
                type = TransactionType.OPENING_BALANCE,
                amountPoisha = 900_000L,
                occurredAtMillis = openingMillis,
                dateDdMmYyyy = openingDate,
                accountId = bankId,
                description = "Subsequent bank balance addition",
                notes = "Opening balance part 2 (total ৳19,000, not income)",
                isOpeningRecord = true
            )
        )
        store.insertLedgerEntries(
            listOf(
                LedgerEntryEntity(transactionId = part2Id, accountId = bankId, code = LedgerCode.ASSET_ACCOUNT, debitPoisha = 900_000L),
                LedgerEntryEntity(transactionId = part2Id, code = LedgerCode.EQUITY, creditPoisha = 900_000L)
            )
        )

        // Existing opening debts: Jasmine's Mother ৳7,500 + Yasin ৳1,000 = ৳8,500
        saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.OPENING_LIABILITY,
                amountText = "7500",
                dateDdMmYyyy = openingDate,
                description = "Opening debt to Jasmine's Mother",
                personName = "Jasmine's Mother",
                notes = "Pre-existing liability before Dec 2026",
                isOpeningRecord = true
            )
        )
        saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.OPENING_LIABILITY,
                amountText = "1000",
                dateDdMmYyyy = openingDate,
                description = "Opening debt to Yasin",
                personName = "Yasin",
                notes = "Pre-existing liability before Dec 2026",
                isOpeningRecord = true
            )
        )

        // Planned / Expected items (Pending until executed by user)
        store.insertPlannedItem(
            PlannedItemEntity(
                itemType = PlannedItemType.EXPECTED_BORROWING,
                title = "Expected loan from Jasmine",
                titleBn = "জেসমিনের কাছ থেকে প্রত্যাশিত ধার",
                personName = "Jasmine",
                fundName = "Jasmine Loan Fund",
                amountPoisha = 600_000L,
                targetDateDdMmYyyy = openingDate,
                status = PlannedStatus.PENDING,
                notes = "Pending until cash/bank is actually received"
            )
        )
        store.insertPlannedItem(
            PlannedItemEntity(
                itemType = PlannedItemType.PLANNED_REPAYMENT,
                title = "Repay Jasmine's Mother",
                titleBn = "জেসমিনের মাকে পরিশোধ পরিকল্পনা",
                personName = "Jasmine's Mother",
                amountPoisha = 750_000L,
                targetDateDdMmYyyy = openingDate,
                status = PlannedStatus.PENDING,
                notes = "Planned repayment (not completed until paid)"
            )
        )
        store.insertPlannedItem(
            PlannedItemEntity(
                itemType = PlannedItemType.PLANNED_REPAYMENT,
                title = "Repay Yasin",
                titleBn = "ইয়াসিনকে পরিশোধ পরিকল্পনা",
                personName = "Yasin",
                amountPoisha = 100_000L,
                targetDateDdMmYyyy = openingDate,
                status = PlannedStatus.PENDING,
                notes = "Planned repayment (not completed until paid)"
            )
        )
        store.insertPlannedItem(
            PlannedItemEntity(
                itemType = PlannedItemType.PLANNED_REPAYMENT,
                title = "Jasmine loan repayment (deferred)",
                titleBn = "জেসমিন পরিশোধ (আপাতত পরিশোধ নয়)",
                personName = "Jasmine",
                amountPoisha = 600_000L,
                targetDateDdMmYyyy = openingDate,
                status = PlannedStatus.DEFERRED,
                notes = "Deferred for now"
            )
        )
        store.insertPlannedItem(
            PlannedItemEntity(
                itemType = PlannedItemType.PLANNED_EXPENSE,
                title = "Claude Pro Subscription",
                titleBn = "Claude Pro সাবস্ক্রিপশন (পরিকল্পিত)",
                fundName = "Jasmine Loan Fund",
                amountPoisha = 300_000L,
                targetDateDdMmYyyy = openingDate,
                status = PlannedStatus.PENDING,
                notes = "Planned from Jasmine Loan Fund once received"
            )
        )
        store.insertPlannedItem(
            PlannedItemEntity(
                itemType = PlannedItemType.LIVING_BUDGET,
                title = "December Living Budget (Food, Accommodation, Internet)",
                titleBn = "ডিসেম্বর জীবনযাপন বাজেট (খাবার, বাসা, ইন্টারনেট)",
                amountPoisha = 1_000_000L,
                targetDateDdMmYyyy = "01-12-2026",
                status = PlannedStatus.PENDING,
                notes = "Combined budget ৳10,000 for Internet, Accommodation & Food"
            )
        )
    }

    suspend fun computeDashboard(
        store: LedgerStore,
        referenceDate: LocalDate = MoneyAndDate.todayDhaka(),
        selectedMonth: YearMonth = YearMonth.from(referenceDate),
        cycleStartDay: Int = 1
    ): DashboardSnapshot {
        val accounts = store.getAccounts()
        val categories = store.getCategories()
        val people = store.getPeople()
        val funds = store.getFunds()
        val transactions = store.getTransactions()
        val entries = store.getLedgerEntries()
        val movements = store.getFundMovements()
        val plannedItems = store.getPlannedItems()

        val safeCycleDay = cycleStartDay.coerceIn(1, 31)
        val (periodStart, periodEnd) = computeCyclePeriod(selectedMonth, safeCycleDay)
        val periodStartMs = MoneyAndDate.dateToStartMillis(periodStart)
        val periodEndMs = MoneyAndDate.dateToEndMillis(periodEnd)
        val txTimeMap = transactions.associate { it.id to it.occurredAtMillis }

        // Cumulative standing as of the end of the selected period (<= periodEndMs)
        val entriesUpToEnd = entries.filter { (txTimeMap[it.transactionId] ?: Long.MAX_VALUE) <= periodEndMs }
        val txsUpToEnd = transactions.filter { it.occurredAtMillis <= periodEndMs }
        val movementsUpToEnd = movements.filter { (txTimeMap[it.transactionId] ?: Long.MAX_VALUE) <= periodEndMs }

        val accountSummaries = accounts.map { acc ->
            val bal = entriesUpToEnd.filter { it.accountId == acc.id }.sumOf { it.debitPoisha - it.creditPoisha }
            AccountSummary(account = acc, currentBalancePoisha = bal)
        }
        val totalAvailable = accountSummaries.sumOf { it.currentBalancePoisha }
        val cashAccountIds = accounts.filter { it.type == AccountType.CASH }.map { it.id }.toSet()
        val cashInflows = entriesUpToEnd.filter { it.accountId in cashAccountIds }.sumOf { it.debitPoisha }
        val cashOutflows = entriesUpToEnd.filter { it.accountId in cashAccountIds }.sumOf { it.creditPoisha }
        val cashBalance = cashInflows - cashOutflows
        val bankBalance = accountSummaries.filter { it.account.type == AccountType.BANK }.sumOf { it.currentBalancePoisha }

        val outstandingDebt = entriesUpToEnd.filter { it.code == LedgerCode.LIABILITY }.sumOf { it.creditPoisha - it.debitPoisha }
        val outstandingReceivables = entriesUpToEnd.filter { it.code == LedgerCode.RECEIVABLE }.sumOf { it.debitPoisha - it.creditPoisha }
        val netWorth = totalAvailable + outstandingReceivables - outstandingDebt

        val selectedMonthOpeningBalance = entries
            .filter { e -> e.accountId != null && (txTimeMap[e.transactionId] ?: Long.MAX_VALUE) < periodStartMs }
            .sumOf { it.debitPoisha - it.creditPoisha }
        val selectedMonthClosingBalance = totalAvailable

        // Period activity strictly inside [periodStartMs .. periodEndMs]
        val periodTxs = transactions.filter { it.occurredAtMillis in periodStartMs..periodEndMs }
        val monthIncome = periodTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPoisha }
        val monthExpenses = periodTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPoisha }
        val periodBorrowed = periodTxs.filter {
            (it.type == TransactionType.BORROWED || it.type == TransactionType.OPENING_LIABILITY) && !it.isOpeningRecord
        }.sumOf { it.amountPoisha }
        val periodLent = periodTxs.filter { it.type == TransactionType.LENT }.sumOf { it.amountPoisha }

        val livingCategoryNames = setOf("Food", "Accommodation", "Internet")
        val livingCatIds = categories.filter { it.name in livingCategoryNames }.map { it.id }.toSet()
        val livingSpent = periodTxs.filter { it.type == TransactionType.EXPENSE && it.categoryId in livingCatIds }.sumOf { it.amountPoisha }
        val livingBudgetTotal = plannedItems.filter { it.itemType == PlannedItemType.LIVING_BUDGET }.sumOf { it.amountPoisha }

        val fundSummaries = funds.map { fund ->
            val fMoves = movementsUpToEnd.filter { it.fundId == fund.id }
            val original = fMoves.filter { it.flow == FundFlow.IN }.sumOf { it.amountPoisha }
            val spent = fMoves.filter { it.flow == FundFlow.OUT }.sumOf { it.amountPoisha }
            val personName = fund.sourcePersonId?.let { pid -> people.firstOrNull { it.id == pid }?.name } ?: ""
            FundSummary(
                fund = fund,
                sourcePersonName = personName,
                originalAmountPoisha = original,
                spentPoisha = spent,
                remainingPoisha = original - spent
            )
        }

        val debtPositions = people.map { person ->
            val personTxs = txsUpToEnd.filter { it.personId == person.id }
            val openingDebt = personTxs.filter { it.type == TransactionType.OPENING_LIABILITY }.sumOf { it.amountPoisha }
            val newBorrowed = personTxs.filter { it.type == TransactionType.BORROWED }.sumOf { it.amountPoisha }
            val repaid = personTxs.filter { it.type == TransactionType.DEBT_REPAYMENT }.sumOf { it.amountPoisha }
            val lent = personTxs.filter { it.type == TransactionType.LENT }.sumOf { it.amountPoisha }
            val collected = personTxs.filter { it.type == TransactionType.RECEIVABLE_COLLECTION }.sumOf { it.amountPoisha }
            val latestDate = personTxs
                .filter { it.type == TransactionType.BORROWED || it.type == TransactionType.OPENING_LIABILITY }
                .maxByOrNull { it.occurredAtMillis }?.dateDdMmYyyy ?: ""
            val pFunds = funds.filter { it.sourcePersonId == person.id }.map { it.name }
            DebtPosition(
                person = person,
                openingDebtPoisha = openingDebt,
                newBorrowedPoisha = newBorrowed,
                totalDebtOriginalPoisha = openingDebt + newBorrowed,
                debtRepaidPoisha = repaid,
                remainingDebtPoisha = openingDebt + newBorrowed - repaid,
                totalLentPoisha = lent,
                receivableCollectedPoisha = collected,
                remainingReceivablePoisha = lent - collected,
                latestBorrowingDate = latestDate,
                fundNames = pFunds
            )
        }

        // Charts anchored around selectedMonth + cycleStartDay
        val currentYm = selectedMonth
        val monthlyChart = (5 downTo 0).map { offset ->
            val ym = currentYm.minusMonths(offset.toLong())
            val (cStart, cEnd) = computeCyclePeriod(ym, safeCycleDay)
            val start = MoneyAndDate.dateToStartMillis(cStart)
            val end = MoneyAndDate.dateToEndMillis(cEnd)
            val sliceTxs = transactions.filter { it.occurredAtMillis in start..end }
            MonthlyBarPoint(
                label = ym.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() },
                incomePoisha = sliceTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPoisha },
                expensePoisha = sliceTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPoisha }
            )
        }

        val dailyAnchor = when {
            !referenceDate.isBefore(periodStart) && !referenceDate.isAfter(periodEnd) -> referenceDate
            else -> periodEnd
        }
        val dailySpendingChart = (6 downTo 0).map { offset ->
            val d = dailyAnchor.minusDays(offset.toLong())
            val start = MoneyAndDate.dateToStartMillis(d)
            val end = MoneyAndDate.dateToEndMillis(d)
            val spent = transactions
                .filter { it.type == TransactionType.EXPENSE && it.occurredAtMillis in start..end }
                .sumOf { it.amountPoisha }
            ChartSlice(label = d.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }, valuePoisha = spent)
        }

        val expenseByCategoryChart = periodTxs
            .filter { it.type == TransactionType.EXPENSE && it.categoryId != null }
            .groupBy { it.categoryId!! }
            .map { (catId, txs) ->
                val catName = categories.firstOrNull { it.id == catId }?.name ?: "Other"
                ChartSlice(label = catName, valuePoisha = txs.sumOf { it.amountPoisha })
            }
            .sortedByDescending { it.valuePoisha }

        val accountDistributionChart = accountSummaries
            .filter { it.currentBalancePoisha > 0L }
            .map { ChartSlice(label = it.account.name, valuePoisha = it.currentBalancePoisha) }

        val debtOverviewChart = debtPositions
            .filter { it.remainingDebtPoisha > 0L }
            .map { ChartSlice(label = it.person.name, valuePoisha = it.remainingDebtPoisha) }

        val elapsedDays = when {
            referenceDate.isBefore(periodStart) -> 1L
            !referenceDate.isAfter(periodEnd) -> (ChronoUnit.DAYS.between(periodStart, referenceDate) + 1L).coerceAtLeast(1L)
            else -> (ChronoUnit.DAYS.between(periodStart, periodEnd) + 1L).coerceAtLeast(1L)
        }
        val dailyAverage = monthExpenses / elapsedDays
        val restrictedFundRemaining = fundSummaries.sumOf { it.remainingPoisha }.coerceAtLeast(0L)
        val ownMoneyBalance = totalAvailable - restrictedFundRemaining

        return DashboardSnapshot(
            selectedMonth = selectedMonth,
            periodStartDate = periodStart,
            periodEndDate = periodEnd,
            cycleStartDay = safeCycleDay,
            selectedMonthOpeningBalancePoisha = selectedMonthOpeningBalance,
            selectedMonthClosingBalancePoisha = selectedMonthClosingBalance,
            totalAvailableBalancePoisha = totalAvailable,
            ownMoneyBalancePoisha = ownMoneyBalance,
            restrictedFundRemainingPoisha = restrictedFundRemaining,
            cashBalancePoisha = cashBalance,
            cashInflowsPoisha = cashInflows,
            cashOutflowsPoisha = cashOutflows,
            bankBalancePoisha = bankBalance,
            totalIncomePoisha = monthIncome,
            totalExpensesPoisha = monthExpenses,
            totalBorrowedPoisha = periodBorrowed,
            totalLentPoisha = periodLent,
            outstandingDebtPoisha = outstandingDebt,
            outstandingReceivablesPoisha = outstandingReceivables,
            netWorthPoisha = netWorth,
            thisMonthIncomePoisha = monthIncome,
            thisMonthExpensesPoisha = monthExpenses,
            thisMonthSavingsPoisha = monthIncome - monthExpenses,
            dailyAverageExpensePoisha = dailyAverage,
            accounts = accountSummaries,
            funds = fundSummaries,
            debts = debtPositions,
            plannedItems = plannedItems,
            livingBudgetSpentPoisha = livingSpent,
            livingBudgetTotalPoisha = livingBudgetTotal,
            monthlyChart = monthlyChart,
            dailySpendingChart = dailySpendingChart,
            expenseByCategoryChart = expenseByCategoryChart,
            accountDistributionChart = accountDistributionChart,
            debtOverviewChart = debtOverviewChart
        )
    }

    suspend fun computeReport(
        store: LedgerStore,
        fromDate: LocalDate,
        toDate: LocalDate,
        accountId: Long? = null
    ): PeriodReport {
        if (toDate.isBefore(fromDate)) throw IllegalArgumentException("End date must be on or after start date.")
        val startMs = MoneyAndDate.dateToStartMillis(fromDate)
        val endMs = MoneyAndDate.dateToEndMillis(toDate)

        val accounts = store.getAccounts()
        val transactions = store.getTransactions()
        val entries = store.getLedgerEntries()

        val txTimeMap = transactions.associate { it.id to it.occurredAtMillis }

        val openingBalance = entries
            .filter { entry ->
                val time = txTimeMap[entry.transactionId] ?: return@filter false
                val accMatch = if (accountId != null) entry.accountId == accountId else entry.accountId != null
                accMatch && time < startMs
            }
            .sumOf { it.debitPoisha - it.creditPoisha }

        val periodDelta = entries
            .filter { entry ->
                val time = txTimeMap[entry.transactionId] ?: return@filter false
                val accMatch = if (accountId != null) entry.accountId == accountId else entry.accountId != null
                accMatch && time in startMs..endMs
            }
            .sumOf { it.debitPoisha - it.creditPoisha }

        val periodTxs = transactions
            .filter { tx ->
                tx.occurredAtMillis in startMs..endMs &&
                    (accountId == null || tx.accountId == accountId || tx.fromAccountId == accountId || tx.toAccountId == accountId)
            }
            .sortedWith(compareBy<TransactionEntity> { it.occurredAtMillis }.thenBy { it.id })

        val closingAccountBalances = accounts
            .filter { accountId == null || it.id == accountId }
            .map { acc ->
                val bal = entries
                    .filter { e -> e.accountId == acc.id && (txTimeMap[e.transactionId] ?: Long.MAX_VALUE) <= endMs }
                    .sumOf { it.debitPoisha - it.creditPoisha }
                AccountSummary(acc, bal)
            }

        val debtAtEnd = entries
            .filter { e -> e.code == LedgerCode.LIABILITY && (txTimeMap[e.transactionId] ?: Long.MAX_VALUE) <= endMs }
            .sumOf { it.creditPoisha - it.debitPoisha }

        val recAtEnd = entries
            .filter { e -> e.code == LedgerCode.RECEIVABLE && (txTimeMap[e.transactionId] ?: Long.MAX_VALUE) <= endMs }
            .sumOf { it.debitPoisha - it.creditPoisha }

        fun sumType(t: TransactionType) = periodTxs.filter { it.type == t }.sumOf { it.amountPoisha }

        val income = sumType(TransactionType.INCOME)
        val expenses = sumType(TransactionType.EXPENSE)

        return PeriodReport(
            fromDate = fromDate,
            toDate = toDate,
            openingBalancePoisha = openingBalance,
            closingBalancePoisha = openingBalance + periodDelta,
            totalIncomePoisha = income,
            totalExpensesPoisha = expenses,
            netSavingsPoisha = income - expenses,
            newBorrowingsPoisha = periodTxs.filter { it.type == TransactionType.BORROWED && !it.isOpeningRecord }.sumOf { it.amountPoisha },
            debtRepaymentsPoisha = sumType(TransactionType.DEBT_REPAYMENT),
            moneyLentPoisha = sumType(TransactionType.LENT),
            moneyReceivedBackPoisha = sumType(TransactionType.RECEIVABLE_COLLECTION),
            transfersPoisha = sumType(TransactionType.ACCOUNT_TRANSFER),
            otherDepositsPoisha = sumType(TransactionType.OTHER_DEPOSIT),
            outstandingDebtAtEndPoisha = debtAtEnd,
            outstandingReceivableAtEndPoisha = recAtEnd,
            closingAccountBalances = closingAccountBalances,
            transactions = periodTxs
        )
    }

    suspend fun verifyIntegrity(store: LedgerStore): IntegrityReport {
        val transactions = store.getTransactions()
        val entries = store.getLedgerEntries()
        val people = store.getPeople()
        val funds = store.getFunds()
        val movements = store.getFundMovements()

        val totalDebit = entries.sumOf { it.debitPoisha }
        val totalCredit = entries.sumOf { it.creditPoisha }
        val unbalanced = transactions.count { tx ->
            val txEntries = entries.filter { it.transactionId == tx.id }
            txEntries.isEmpty() || txEntries.sumOf { it.debitPoisha } != txEntries.sumOf { it.creditPoisha }
        }
        val negFunds = funds.count { fund ->
            movements.filter { it.fundId == fund.id }.sumOf { if (it.flow == FundFlow.IN) it.amountPoisha else -it.amountPoisha } < 0L
        }
        val negDebt = people.count { person ->
            entries.filter { it.personId == person.id && it.code == LedgerCode.LIABILITY }.sumOf { it.creditPoisha - it.debitPoisha } < 0L
        }
        val negRec = people.count { person ->
            entries.filter { it.personId == person.id && it.code == LedgerCode.RECEIVABLE }.sumOf { it.debitPoisha - it.creditPoisha } < 0L
        }

        return IntegrityReport(
            isBalanced = totalDebit == totalCredit && unbalanced == 0 && negFunds == 0 && negDebt == 0 && negRec == 0,
            totalDebitPoisha = totalDebit,
            totalCreditPoisha = totalCredit,
            unbalancedTransactions = unbalanced,
            negativeFundCount = negFunds,
            negativeDebtCount = negDebt,
            negativeReceivableCount = negRec,
            totalTransactions = transactions.size,
            totalLedgerEntries = entries.size
        )
    }

    fun suggestCategory(
        description: String,
        type: CategoryType,
        categories: List<CategoryEntity>
    ): CategoryEntity? {
        val text = description.trim().lowercase()
        if (text.isEmpty()) return null
        val candidates = categories.filter { it.type == type }

        val keywordMap: List<Pair<List<String>, String>> = if (type == CategoryType.EXPENSE) {
            listOf(
                listOf("claude", "chatgpt", "openai", "cursor", "gemini", "copilot", "ai ", "midjourney", "anthropic") to "AI Tools",
                listOf("food", "lunch", "dinner", "breakfast", "snack", "tea", "coffee", "biryani", "rice", "bazar", "grocery", "groceries", "khabar", "meal", "restaurant") to "Food",
                listOf("rent", "vara", "bhara", "hostel", "mess", "flat", "room", "accommodation", "basha", "basa", "electricity", "gas", "water", "utility") to "Accommodation",
                listOf("wifi", "internet", "broadband", "mb", "gb", "data", "sim", "recharge", "net bill", "mobile data") to "Internet",
                listOf("uber", "pathao", "rickshaw", "bus", "train", "cng", "fare", "transport", "metro", "fuel", "petrol", "ticket") to "Transportation",
                listOf("netflix", "spotify", "youtube", "subscription", "icloud", "domain", "hosting", "pro plan") to "Subscription",
                listOf("shop", "shirt", "pant", "shoe", "clothes", "daraz", "amazon", "market", "shopping", "kenakata") to "Shopping",
                listOf("book", "course", "exam", "tuition fee", "semester", "university", "college", "school", "education") to "Education",
                listOf("family", "maa", "baba", "mother", "father", "home", "bari", "sister", "brother", "gift") to "Family",
                listOf("doctor", "medicine", "oshudh", "pharmacy", "hospital", "clinic", "test", "health", "medical") to "Healthcare",
                listOf("client", "server", "ads", "marketing", "office", "business") to "Business Expenses"
            )
        } else {
            listOf(
                listOf("freelance", "fiverr", "upwork", "up-work", "remote") to "Freelancing",
                listOf("client", "project", "website", "app", "milestone", "deliverable") to "Client Projects",
                listOf("salary", "beton", "payroll", "stipend", "month pay") to "Salary",
                listOf("tuition", "student", "coaching", "teach") to "Tuition",
                listOf("business", "profit", "sale", "shop", "commission") to "Business"
            )
        }

        val matchedName = keywordMap.firstOrNull { (keys, _) -> keys.any { k -> text.contains(k) } }?.second
        if (matchedName != null) {
            candidates.firstOrNull { it.name.equals(matchedName, ignoreCase = true) }?.let { return it }
        }
        return candidates.firstOrNull { text.contains(it.name.lowercase()) }
    }

    companion object {
        fun computeCyclePeriod(selectedMonth: YearMonth, cycleStartDay: Int): Pair<LocalDate, LocalDate> {
            val safeStart = cycleStartDay.coerceIn(1, 31)
            val start = selectedMonth.atDay(safeStart.coerceAtMost(selectedMonth.lengthOfMonth()))
            val end = if (safeStart == 1) {
                selectedMonth.atEndOfMonth()
            } else {
                val nextMonth = selectedMonth.plusMonths(1)
                val nextStart = nextMonth.atDay(safeStart.coerceAtMost(nextMonth.lengthOfMonth()))
                nextStart.minusDays(1)
            }
            return start to end
        }
    }
}
