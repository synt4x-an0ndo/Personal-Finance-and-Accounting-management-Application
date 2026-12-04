package com.myhisab.app.data.repository

import androidx.room.withTransaction
import com.myhisab.app.data.ai.AiOperation
import com.myhisab.app.data.ai.AiTransactionProposal
import com.myhisab.app.data.backup.BackupPayload
import com.myhisab.app.data.backup.BackupSerializer
import com.myhisab.app.data.local.HisabDatabase
import com.myhisab.app.data.local.dao.HisabDao
import com.myhisab.app.data.local.entity.AccountEntity
import com.myhisab.app.data.local.entity.AuditLogEntity
import com.myhisab.app.data.local.entity.CategoryEntity
import com.myhisab.app.data.local.entity.FundEntity
import com.myhisab.app.data.local.entity.FundMovementEntity
import com.myhisab.app.data.local.entity.LedgerEntryEntity
import com.myhisab.app.data.local.entity.PersonEntity
import com.myhisab.app.data.local.entity.PlannedItemEntity
import com.myhisab.app.data.local.entity.TransactionEntity
import com.myhisab.app.domain.engine.AccountingEngine
import com.myhisab.app.domain.engine.DashboardSnapshot
import com.myhisab.app.domain.engine.IntegrityReport
import com.myhisab.app.domain.engine.LedgerStore
import com.myhisab.app.domain.engine.MoneyAndDate
import com.myhisab.app.domain.engine.PeriodReport
import com.myhisab.app.domain.engine.TransactionRequest
import com.myhisab.app.domain.model.AccountType
import com.myhisab.app.domain.model.CategoryType
import com.myhisab.app.domain.model.PlannedItemType
import com.myhisab.app.domain.model.PlannedStatus
import com.myhisab.app.domain.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth

private class RoomLedgerStore(private val dao: HisabDao) : LedgerStore {
    override suspend fun getAccounts() = dao.getAllAccounts()
    override suspend fun getCategories() = dao.getAllCategories()
    override suspend fun getPeople() = dao.getAllPeople()
    override suspend fun getFunds() = dao.getAllFunds()
    override suspend fun getTransactions() = dao.getAllTransactions()
    override suspend fun getLedgerEntries() = dao.getAllLedgerEntries()
    override suspend fun getFundMovements() = dao.getAllFundMovements()
    override suspend fun getPlannedItems() = dao.getAllPlannedItems()
    override suspend fun getAuditLogs() = dao.getAllAuditLogs()
    override suspend fun insertAccount(account: AccountEntity) = dao.insertAccount(account)
    override suspend fun updateAccount(account: AccountEntity) = dao.updateAccount(account)
    override suspend fun deleteAccount(id: Long) = dao.deleteAccountById(id)
    override suspend fun insertCategory(category: CategoryEntity) = dao.insertCategory(category)
    override suspend fun updateCategory(category: CategoryEntity) = dao.updateCategory(category)
    override suspend fun deleteCategory(id: Long) = dao.deleteCategoryById(id)
    override suspend fun insertPerson(person: PersonEntity) = dao.insertPerson(person)
    override suspend fun insertFund(fund: FundEntity) = dao.insertFund(fund)
    override suspend fun insertTransaction(transaction: TransactionEntity) = dao.insertTransaction(transaction)
    override suspend fun updateTransaction(transaction: TransactionEntity) = dao.updateTransaction(transaction)
    override suspend fun deleteTransaction(id: Long) = dao.deleteTransactionById(id)
    override suspend fun insertLedgerEntries(entries: List<LedgerEntryEntity>) = dao.insertLedgerEntries(entries)
    override suspend fun deleteLedgerEntriesForTransaction(transactionId: Long) = dao.deleteLedgerEntriesForTransaction(transactionId)
    override suspend fun insertFundMovement(movement: FundMovementEntity) = dao.insertFundMovement(movement)
    override suspend fun deleteFundMovementsForTransaction(transactionId: Long) = dao.deleteFundMovementsForTransaction(transactionId)
    override suspend fun insertPlannedItem(item: PlannedItemEntity) = dao.insertPlannedItem(item)
    override suspend fun updatePlannedItem(item: PlannedItemEntity) = dao.updatePlannedItem(item)
    override suspend fun deletePlannedItem(id: Long) = dao.deletePlannedItemById(id)
    override suspend fun insertAuditLog(log: AuditLogEntity) = dao.insertAuditLog(log)
}

class HisabRepository(
    private val db: HisabDatabase,
    private val engine: AccountingEngine = AccountingEngine()
) {
    private val dao = db.hisabDao()
    private val store: LedgerStore = RoomLedgerStore(dao)

    val categoriesFlow: Flow<List<CategoryEntity>> = dao.observeCategories()
    val transactionsFlow: Flow<List<TransactionEntity>> = dao.observeTransactions()
    val peopleFlow: Flow<List<PersonEntity>> = dao.observePeople()
    val fundsFlow: Flow<List<FundEntity>> = dao.observeFunds()
    val auditLogsFlow: Flow<List<AuditLogEntity>> = dao.observeAuditLogs()

    fun observeDashboard(
        selectedMonthFlow: Flow<YearMonth>,
        cycleStartDayFlow: Flow<Int>
    ): Flow<DashboardSnapshot> = combine(
        dao.observeAccounts(),
        dao.observeTransactions(),
        dao.observeLedgerEntries(),
        dao.observeFundMovements(),
        dao.observePlannedItems(),
        selectedMonthFlow,
        cycleStartDayFlow
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        (arr[5] as YearMonth) to (arr[6] as Int)
    }
        .conflate()
        .map { (selectedMonth, cycleStartDay) ->
            db.withTransaction {
                engine.computeDashboard(
                    store = store,
                    selectedMonth = selectedMonth,
                    cycleStartDay = cycleStartDay
                )
            }
        }
        .flowOn(Dispatchers.IO)

    suspend fun resetAllToZero() {
        db.withTransaction {
            dao.clearAuditLogs()
            dao.clearPlannedItems()
            dao.clearFundMovements()
            dao.clearLedgerEntries()
            dao.clearTransactions()
            dao.clearFunds()
            dao.clearPeople()
            dao.clearAccounts()
            engine.resetAllToZero(store)
        }
    }

    suspend fun initializeEmptyLedger() {
        db.withTransaction {
            engine.ensureSeedCategories(store)
            engine.ensureDefaultCashAccount(store)
        }
    }

    suspend fun initializeDec2026OpeningData() {
        db.withTransaction {
            val existingTxs = dao.getAllTransactions()
            if (existingTxs.isNotEmpty()) {
                throw IllegalStateException("Existing transactions already present. Export/restore a backup if you want to reset.")
            }
            // Remove auto-created empty placeholder rows so Dec 2026 opening data loads cleanly
            dao.clearPlannedItems()
            dao.clearFunds()
            dao.clearPeople()
            dao.clearAccounts()
            engine.initializeUserOpeningDataDec2026(store)
        }
    }

    suspend fun createAccount(name: String, type: AccountType, openingBalanceText: String, makeDefault: Boolean) {
        db.withTransaction {
            engine.createAccount(store, name = name, type = type, openingBalanceText = openingBalanceText, isDefault = makeDefault)
        }
    }

    suspend fun updateAccount(id: Long, name: String, type: AccountType, makeDefault: Boolean) {
        db.withTransaction {
            engine.updateAccount(store, id, name, type, makeDefault)
        }
    }

    suspend fun deleteAccount(id: Long) {
        db.withTransaction {
            engine.deleteAccount(store, id)
        }
    }

    suspend fun createCategory(name: String, nameBn: String, type: CategoryType) {
        db.withTransaction {
            engine.createCategory(store, name, nameBn, type)
        }
    }

    suspend fun updateCategory(id: Long, name: String, nameBn: String) {
        db.withTransaction {
            engine.updateCategory(store, id, name, nameBn)
        }
    }

    suspend fun deleteCategory(id: Long) {
        db.withTransaction {
            engine.deleteCategory(store, id)
        }
    }

    suspend fun saveTransaction(request: TransactionRequest): TransactionEntity =
        db.withTransaction {
            engine.saveTransaction(store, request)
        }

    suspend fun executeAiProposal(proposal: AiTransactionProposal): TransactionEntity =
        db.withTransaction {
            if (proposal.operation == AiOperation.DELETE) {
                val targetId = proposal.targetTransactionId
                    ?: throw IllegalArgumentException("Missing transaction ID to delete.")
                val targetTx = dao.getAllTransactions().firstOrNull { it.id == targetId }
                    ?: throw IllegalArgumentException("Transaction #$targetId was not found.")
                engine.deleteTransaction(store, targetId)
                return@withTransaction targetTx
            }

            engine.ensureSeedCategories(store)
            val defaultCash = engine.ensureDefaultCashAccount(store)
            val allAccounts = dao.getAllAccounts()
            val bankAccount = allAccounts.firstOrNull { it.type == AccountType.BANK }
            val cashAccount = allAccounts.firstOrNull { it.type == AccountType.CASH } ?: defaultCash

            fun findAccountId(hint: String, fallback: AccountEntity): Long {
                val h = hint.trim().lowercase()
                if (h.isEmpty()) return fallback.id
                allAccounts.firstOrNull { it.name.equals(h, ignoreCase = true) }?.let { return it.id }
                allAccounts.firstOrNull { it.name.lowercase().contains(h) || h.contains(it.name.lowercase()) }?.let { return it.id }
                if (h.contains("bank") || h.contains("ব্যাংক")) return bankAccount?.id ?: fallback.id
                if (h.contains("cash") || h.contains("ক্যাশ") || h.contains("হাত")) return cashAccount.id
                if (h.contains("bkash") || h.contains("বিকাশ")) {
                    allAccounts.firstOrNull { it.type == AccountType.BKASH }?.let { return it.id }
                }
                if (h.contains("nagad") || h.contains("নগদ")) {
                    allAccounts.firstOrNull { it.type == AccountType.NAGAD }?.let { return it.id }
                }
                if (h.contains("rocket") || h.contains("রকেট")) {
                    allAccounts.firstOrNull { it.type == AccountType.ROCKET }?.let { return it.id }
                }
                if (h.contains("wallet")) {
                    allAccounts.firstOrNull { it.type in setOf(AccountType.BKASH, AccountType.NAGAD, AccountType.ROCKET) }?.let { return it.id }
                }
                return fallback.id
            }

            var categoryId: Long? = null
            if (proposal.transactionType == TransactionType.INCOME || proposal.transactionType == TransactionType.EXPENSE) {
                val desiredCatType = if (proposal.transactionType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                val allCats = dao.getAllCategories()
                val newCat = proposal.newCategory
                if (newCat != null) {
                    val existing = allCats.firstOrNull {
                        it.type == desiredCatType &&
                            (it.name.equals(newCat.name, ignoreCase = true) || it.nameBn.equals(newCat.nameBn, ignoreCase = true))
                    }
                    categoryId = existing?.id ?: engine.createCategory(store, newCat.name, newCat.nameBn, desiredCatType).id
                } else if (proposal.existingCategoryName.isNotBlank()) {
                    val q = proposal.existingCategoryName.trim().lowercase()
                    categoryId = allCats.firstOrNull {
                        it.type == desiredCatType &&
                            (it.name.lowercase() == q || it.nameBn.lowercase() == q || it.name.lowercase().contains(q) || it.nameBn.lowercase().contains(q))
                    }?.id
                }
                if (categoryId == null) {
                    categoryId = engine.suggestCategory(proposal.description, desiredCatType, dao.getAllCategories())?.id
                        ?: dao.getAllCategories().firstOrNull { it.type == desiredCatType && it.name.startsWith("Other", ignoreCase = true) }?.id
                        ?: dao.getAllCategories().firstOrNull { it.type == desiredCatType }?.id
                }
            }

            val preferredFallback = if (proposal.transactionType == TransactionType.DEBT_REPAYMENT) {
                bankAccount ?: defaultCash
            } else {
                defaultCash
            }
            val accountId = findAccountId(proposal.accountName, preferredFallback)
            val fromAccountId = findAccountId(proposal.fromAccountName, cashAccount)
            val toAccountId = findAccountId(proposal.toAccountName, bankAccount ?: defaultCash)

            val fundId = if (proposal.fundName.isNotBlank()) {
                val fHint = proposal.fundName.trim().lowercase()
                dao.getAllFunds().firstOrNull {
                    it.name.lowercase() == fHint || it.name.lowercase().contains(fHint)
                }?.id
            } else null

            val todayStr = MoneyAndDate.formatDateDdMmYyyy(MoneyAndDate.todayDhaka())
            val dateStr = proposal.dateDdMmYyyy.takeIf {
                runCatching { MoneyAndDate.parseDateDdMmYyyy(it) }.isSuccess
            } ?: todayStr

            engine.saveTransaction(
                store,
                TransactionRequest(
                    id = if (proposal.operation == AiOperation.EDIT) proposal.targetTransactionId else null,
                    type = proposal.transactionType,
                    amountText = proposal.amount,
                    dateDdMmYyyy = dateStr,
                    description = proposal.description.ifBlank { proposal.transactionType.name.replace("_", " ") },
                    accountId = accountId,
                    fromAccountId = fromAccountId,
                    toAccountId = toAccountId,
                    categoryId = categoryId,
                    personName = proposal.personName,
                    fundName = proposal.fundName,
                    fundId = fundId,
                    notes = proposal.notes
                )
            )
        }

    suspend fun deleteTransaction(id: Long) {
        db.withTransaction {
            engine.deleteTransaction(store, id)
        }
    }

    suspend fun executePlannedItem(item: PlannedItemEntity, accountId: Long) {
        db.withTransaction {
            val todayStr = MoneyAndDate.formatDateDdMmYyyy(MoneyAndDate.todayDhaka())
            val amountStr = MoneyAndDate.poishaToInputString(item.amountPoisha)
            val tx = when (item.itemType) {
                PlannedItemType.EXPECTED_BORROWING -> engine.saveTransaction(
                    store,
                    TransactionRequest(
                        type = TransactionType.BORROWED,
                        amountText = amountStr,
                        dateDdMmYyyy = todayStr,
                        description = item.title,
                        accountId = accountId,
                        personName = item.personName,
                        fundName = item.fundName.ifEmpty { "${item.personName} Loan Fund" },
                        notes = "Received from expected borrowing"
                    )
                )
                PlannedItemType.PLANNED_REPAYMENT -> engine.saveTransaction(
                    store,
                    TransactionRequest(
                        type = TransactionType.DEBT_REPAYMENT,
                        amountText = amountStr,
                        dateDdMmYyyy = todayStr,
                        description = item.title,
                        accountId = accountId,
                        personName = item.personName,
                        notes = "Executed planned repayment"
                    )
                )
                PlannedItemType.PLANNED_EXPENSE -> {
                    val cats = dao.getAllCategories()
                    val catId = cats.firstOrNull { it.type == CategoryType.EXPENSE && it.name == "AI Tools" }?.id
                        ?: cats.firstOrNull { it.type == CategoryType.EXPENSE }?.id
                    engine.saveTransaction(
                        store,
                        TransactionRequest(
                            type = TransactionType.EXPENSE,
                            amountText = amountStr,
                            dateDdMmYyyy = todayStr,
                            description = item.title,
                            accountId = accountId,
                            categoryId = catId,
                            fundName = item.fundName,
                            notes = "Executed planned expense"
                        )
                    )
                }
                PlannedItemType.LIVING_BUDGET -> return@withTransaction
            }
            dao.updatePlannedItem(item.copy(status = PlannedStatus.COMPLETED, linkedTransactionId = tx.id))
        }
    }

    suspend fun getReport(fromDate: LocalDate, toDate: LocalDate, accountId: Long? = null): PeriodReport =
        engine.computeReport(store, fromDate, toDate, accountId)

    suspend fun verifyIntegrity(): IntegrityReport = engine.verifyIntegrity(store)

    suspend fun exportBackupJson(): String = db.withTransaction {
        val payload = BackupPayload(
            accounts = dao.getAllAccounts(),
            categories = dao.getAllCategories(),
            people = dao.getAllPeople(),
            funds = dao.getAllFunds(),
            transactions = dao.getAllTransactions(),
            ledgerEntries = dao.getAllLedgerEntries(),
            fundMovements = dao.getAllFundMovements(),
            plannedItems = dao.getAllPlannedItems(),
            auditLogs = dao.getAllAuditLogs()
        )
        BackupSerializer.toJsonString(payload)
    }

    suspend fun restoreBackupJson(json: String) {
        val payload = BackupSerializer.fromJsonString(json)
        db.withTransaction {
            dao.clearAuditLogs()
            dao.clearPlannedItems()
            dao.clearFundMovements()
            dao.clearLedgerEntries()
            dao.clearTransactions()
            dao.clearFunds()
            dao.clearPeople()
            dao.clearCategories()
            dao.clearAccounts()

            payload.accounts.forEach { dao.insertAccount(it) }
            payload.categories.forEach { dao.insertCategory(it) }
            payload.people.forEach { dao.insertPerson(it) }
            payload.funds.forEach { dao.insertFund(it) }
            payload.transactions.forEach { dao.insertTransaction(it) }
            dao.insertLedgerEntries(payload.ledgerEntries)
            payload.fundMovements.forEach { dao.insertFundMovement(it) }
            payload.plannedItems.forEach { dao.insertPlannedItem(it) }
            payload.auditLogs.forEach { dao.insertAuditLog(it) }
            dao.insertAuditLog(AuditLogEntity(action = "RESTORE", summary = "Database restored from backup (${payload.transactions.size} transactions)"))
        }
    }
}
