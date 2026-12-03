package com.myhisab.app.data.repository

import androidx.room.withTransaction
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

    fun observeDashboard(selectedMonthFlow: Flow<YearMonth>): Flow<DashboardSnapshot> = combine(
        dao.observeAccounts(),
        dao.observeTransactions(),
        dao.observeLedgerEntries(),
        dao.observeFundMovements(),
        dao.observePlannedItems(),
        selectedMonthFlow
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        arr[5] as YearMonth
    }
        .conflate()
        .map { selectedMonth ->
            db.withTransaction { engine.computeDashboard(store, selectedMonth = selectedMonth) }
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
