package com.myhisab.app

import com.myhisab.app.data.ai.AiActionType
import com.myhisab.app.data.ai.AiOperation
import com.myhisab.app.data.ai.GroqAiClient
import com.myhisab.app.data.backup.BackupPayload
import com.myhisab.app.data.backup.BackupSerializer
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
import com.myhisab.app.domain.engine.LedgerStore
import com.myhisab.app.domain.engine.MoneyAndDate
import com.myhisab.app.domain.engine.TransactionRequest
import com.myhisab.app.domain.model.AccountType
import com.myhisab.app.domain.model.CategoryType
import com.myhisab.app.domain.model.TransactionType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

private class InMemoryLedgerStore : LedgerStore {
    private var nextId = 1L
    private fun genId() = nextId++

    val accounts = mutableListOf<AccountEntity>()
    val categories = mutableListOf<CategoryEntity>()
    val people = mutableListOf<PersonEntity>()
    val funds = mutableListOf<FundEntity>()
    val transactions = mutableListOf<TransactionEntity>()
    val ledgerEntries = mutableListOf<LedgerEntryEntity>()
    val fundMovements = mutableListOf<FundMovementEntity>()
    val plannedItems = mutableListOf<PlannedItemEntity>()
    val auditLogs = mutableListOf<AuditLogEntity>()

    override suspend fun getAccounts() = accounts.toList()
    override suspend fun getCategories() = categories.toList()
    override suspend fun getPeople() = people.toList()
    override suspend fun getFunds() = funds.toList()
    override suspend fun getTransactions() = transactions.toList()
    override suspend fun getLedgerEntries() = ledgerEntries.toList()
    override suspend fun getFundMovements() = fundMovements.toList()
    override suspend fun getPlannedItems() = plannedItems.toList()
    override suspend fun getAuditLogs() = auditLogs.toList()

    override suspend fun insertAccount(account: AccountEntity): Long {
        val id = if (account.id > 0) account.id else genId()
        accounts += account.copy(id = id)
        return id
    }

    override suspend fun updateAccount(account: AccountEntity) {
        val idx = accounts.indexOfFirst { it.id == account.id }
        if (idx >= 0) accounts[idx] = account
    }

    override suspend fun deleteAccount(id: Long) {
        accounts.removeAll { it.id == id }
    }

    override suspend fun insertCategory(category: CategoryEntity): Long {
        val id = if (category.id > 0) category.id else genId()
        categories += category.copy(id = id)
        return id
    }

    override suspend fun updateCategory(category: CategoryEntity) {
        val idx = categories.indexOfFirst { it.id == category.id }
        if (idx >= 0) categories[idx] = category
    }

    override suspend fun deleteCategory(id: Long) {
        categories.removeAll { it.id == id }
    }

    override suspend fun insertPerson(person: PersonEntity): Long {
        val id = if (person.id > 0) person.id else genId()
        people += person.copy(id = id)
        return id
    }

    override suspend fun insertFund(fund: FundEntity): Long {
        val id = if (fund.id > 0) fund.id else genId()
        funds += fund.copy(id = id)
        return id
    }

    override suspend fun insertTransaction(transaction: TransactionEntity): Long {
        val id = if (transaction.id > 0) transaction.id else genId()
        transactions += transaction.copy(id = id)
        return id
    }

    override suspend fun updateTransaction(transaction: TransactionEntity) {
        val idx = transactions.indexOfFirst { it.id == transaction.id }
        if (idx >= 0) transactions[idx] = transaction
    }

    override suspend fun deleteTransaction(id: Long) {
        transactions.removeAll { it.id == id }
    }

    override suspend fun insertLedgerEntries(entries: List<LedgerEntryEntity>) {
        entries.forEach { e ->
            val id = if (e.id > 0) e.id else genId()
            ledgerEntries += e.copy(id = id)
        }
    }

    override suspend fun deleteLedgerEntriesForTransaction(transactionId: Long) {
        ledgerEntries.removeAll { it.transactionId == transactionId }
    }

    override suspend fun insertFundMovement(movement: FundMovementEntity): Long {
        val id = if (movement.id > 0) movement.id else genId()
        fundMovements += movement.copy(id = id)
        return id
    }

    override suspend fun deleteFundMovementsForTransaction(transactionId: Long) {
        fundMovements.removeAll { it.transactionId == transactionId }
    }

    override suspend fun insertPlannedItem(item: PlannedItemEntity): Long {
        val id = if (item.id > 0) item.id else genId()
        plannedItems += item.copy(id = id)
        return id
    }

    override suspend fun updatePlannedItem(item: PlannedItemEntity) {
        val idx = plannedItems.indexOfFirst { it.id == item.id }
        if (idx >= 0) plannedItems[idx] = item
    }

    override suspend fun deletePlannedItem(id: Long) {
        plannedItems.removeAll { it.id == id }
    }

    override suspend fun insertAuditLog(log: AuditLogEntity): Long {
        val id = if (log.id > 0) log.id else genId()
        auditLogs += log.copy(id = id)
        return id
    }
}

class AccountingEngineTest {
    private val engine = AccountingEngine()
    private val decDate = LocalDate.of(2026, 12, 3)

    @Test
    fun test01_openingBalancesAndDebtsDec2026() = runBlocking {
        val store = InMemoryLedgerStore()
        engine.initializeUserOpeningDataDec2026(store)

        val snap = engine.computeDashboard(store, decDate)
        assertEquals(1_900_000L, snap.bankBalancePoisha) // ৳19,000.00
        assertEquals(0L, snap.cashBalancePoisha)
        assertEquals(1_900_000L, snap.totalAvailableBalancePoisha)
        assertEquals(0L, snap.totalIncomePoisha) // Opening is NOT income
        assertEquals(0L, snap.totalExpensesPoisha)
        assertEquals(0L, snap.totalBorrowedPoisha) // Pre-existing opening debt is separate
        assertEquals(850_000L, snap.outstandingDebtPoisha) // 7,500 + 1,000 = ৳8,500.00
        assertEquals(1_050_000L, snap.netWorthPoisha) // 19,000 - 8,500 = ৳10,500.00

        val integrity = engine.verifyIntegrity(store)
        assertTrue(integrity.isBalanced)
    }

    @Test
    fun test02_to_09_fullDoubleEntryFlowWithJasmineLoanFund() = runBlocking {
        val store = InMemoryLedgerStore()
        engine.initializeUserOpeningDataDec2026(store)

        val cashId = store.accounts.first { it.type == AccountType.CASH }.id
        val bankId = store.accounts.first { it.type == AccountType.BANK }.id
        val freelanceCat = store.categories.first { it.type == CategoryType.INCOME && it.name == "Freelancing" }.id
        val foodCat = store.categories.first { it.type == CategoryType.EXPENSE && it.name == "Food" }.id
        val aiCat = store.categories.first { it.type == CategoryType.EXPENSE && it.name == "AI Tools" }.id

        // 2. Income: ৳12,000 into Bank
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.INCOME,
                amountText = "12000",
                dateDdMmYyyy = "05-12-2026",
                description = "Client website milestone",
                accountId = bankId,
                categoryId = freelanceCat
            )
        )

        // 3. Expense: ৳1,500 Food from Bank
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.EXPENSE,
                amountText = "1500",
                dateDdMmYyyy = "06-12-2026",
                description = "Weekly groceries",
                accountId = bankId,
                categoryId = foodCat
            )
        )

        // 4. Borrow ৳6,000 from Jasmine into Cash -> creates Jasmine Loan Fund = ৳6,000
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.BORROWED,
                amountText = "6000",
                dateDdMmYyyy = "07-12-2026",
                description = "Loan from Jasmine",
                accountId = cashId,
                personName = "Jasmine",
                fundName = "Jasmine Loan Fund"
            )
        )

        var snap = engine.computeDashboard(store, LocalDate.of(2026, 12, 10))
        assertEquals(600_000L, snap.cashBalancePoisha)
        assertEquals(2_950_000L, snap.bankBalancePoisha) // 19,000 + 12,000 - 1,500 = 29,500
        assertEquals(1_200_000L, snap.totalIncomePoisha) // Borrowing NOT counted as income
        assertEquals(600_000L, snap.totalBorrowedPoisha)
        assertEquals(1_450_000L, snap.outstandingDebtPoisha) // 8,500 + 6,000 = 14,500

        // 5. Spend ৳3,000 Claude Pro from Jasmine Loan Fund (via Cash)
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.EXPENSE,
                amountText = "3000",
                dateDdMmYyyy = "08-12-2026",
                description = "Claude Pro subscription",
                accountId = cashId,
                categoryId = aiCat,
                fundName = "Jasmine Loan Fund"
            )
        )

        snap = engine.computeDashboard(store, LocalDate.of(2026, 12, 10))
        assertEquals(300_000L, snap.cashBalancePoisha) // Cash reduced by 3,000
        assertEquals(450_000L, snap.totalExpensesPoisha) // 1,500 + 3,000 = 4,500
        val jFund = snap.funds.first { it.fund.name == "Jasmine Loan Fund" }
        assertEquals(300_000L, jFund.remainingPoisha) // Fund remaining = 3,000
        val jDebt = snap.debts.first { it.person.name == "Jasmine" }
        assertEquals(600_000L, jDebt.remainingDebtPoisha) // Debt to Jasmine STILL 6,000!

        // 6. Lend ৳2,000 to Rahim from Bank -> Receivable = 2,000, NOT an expense
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.LENT,
                amountText = "2000",
                dateDdMmYyyy = "09-12-2026",
                description = "Lent to Rahim",
                accountId = bankId,
                personName = "Rahim"
            )
        )

        // 7. Repay ৳2,000 to Jasmine from Bank -> Debt to Jasmine drops to 4,000, NOT an expense
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.DEBT_REPAYMENT,
                amountText = "2000",
                dateDdMmYyyy = "10-12-2026",
                description = "Partial repayment to Jasmine",
                accountId = bankId,
                personName = "Jasmine"
            )
        )

        // 8. Collect ৳1,500 back from Rahim into Cash -> Receivable drops to 500, NOT income
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.RECEIVABLE_COLLECTION,
                amountText = "1500",
                dateDdMmYyyy = "11-12-2026",
                description = "Rahim returned partial loan",
                accountId = cashId,
                personName = "Rahim"
            )
        )

        // 9. Transfer ৳5,000 from Bank -> Cash
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.ACCOUNT_TRANSFER,
                amountText = "5000",
                dateDdMmYyyy = "12-12-2026",
                description = "ATM cash withdrawal",
                fromAccountId = bankId,
                toAccountId = cashId
            )
        )

        snap = engine.computeDashboard(store, LocalDate.of(2026, 12, 12))
        // Bank: 29,500 - 2,000 - 2,000 - 5,000 = 20,500
        // Cash: 3,000 + 1,500 + 5,000 = 9,500
        assertEquals(2_050_000L, snap.bankBalancePoisha)
        assertEquals(950_000L, snap.cashBalancePoisha)
        assertEquals(3_000_000L, snap.totalAvailableBalancePoisha)
        assertEquals(1_200_000L, snap.totalIncomePoisha)
        assertEquals(450_000L, snap.totalExpensesPoisha)
        assertEquals(400_000L, snap.debts.first { it.person.name == "Jasmine" }.remainingDebtPoisha)
        assertEquals(50_000L, snap.debts.first { it.person.name == "Rahim" }.remainingReceivablePoisha)
        assertEquals(1_250_000L, snap.outstandingDebtPoisha) // 8,500 + 4,000 = 12,500
        assertEquals(50_000L, snap.outstandingReceivablesPoisha) // 500
        assertEquals(3_000_000L + 50_000L - 1_250_000L, snap.netWorthPoisha)

        assertTrue(engine.verifyIntegrity(store).isBalanced)
    }

    @Test
    fun test10_editDeleteAndGuards() = runBlocking {
        val store = InMemoryLedgerStore()
        engine.ensureSeedCategories(store)
        val cash = engine.createAccount(store, "Cash", AccountType.CASH, "5000", "01-12-2026")
        val foodCat = store.categories.first { it.type == CategoryType.EXPENSE && it.name == "Food" }.id

        val exp = engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.EXPENSE,
                amountText = "1000",
                dateDdMmYyyy = "05-12-2026",
                description = "Dinner",
                accountId = cash.id,
                categoryId = foodCat
            )
        )
        assertEquals(400_000L, engine.computeDashboard(store, decDate).cashBalancePoisha)

        // Edit expense from 1,000 to 1,500
        engine.saveTransaction(
            store,
            TransactionRequest(
                id = exp.id,
                type = TransactionType.EXPENSE,
                amountText = "1500",
                dateDdMmYyyy = "05-12-2026",
                description = "Dinner edited",
                accountId = cash.id,
                categoryId = foodCat
            )
        )
        assertEquals(350_000L, engine.computeDashboard(store, decDate).cashBalancePoisha)

        // Delete expense -> cash returns to 5,000
        engine.deleteTransaction(store, exp.id)
        assertEquals(500_000L, engine.computeDashboard(store, decDate).cashBalancePoisha)

        // Overdraft blocked
        var overdraftBlocked = false
        try {
            engine.saveTransaction(
                store,
                TransactionRequest(
                    type = TransactionType.EXPENSE,
                    amountText = "6000",
                    dateDdMmYyyy = "05-12-2026",
                    description = "Too expensive",
                    accountId = cash.id,
                    categoryId = foodCat
                )
            )
        } catch (_: IllegalArgumentException) {
            overdraftBlocked = true
        }
        assertTrue(overdraftBlocked)
        assertTrue(engine.verifyIntegrity(store).isBalanced)
    }

    @Test
    fun test11_and_12_reportsAndBackupIntegrity() = runBlocking {
        val store = InMemoryLedgerStore()
        engine.initializeUserOpeningDataDec2026(store)
        val bankId = store.accounts.first { it.type == AccountType.BANK }.id
        val freelanceCat = store.categories.first { it.type == CategoryType.INCOME && it.name == "Freelancing" }.id

        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.INCOME,
                amountText = "5000",
                dateDdMmYyyy = "15-12-2026",
                description = "Dec payout",
                accountId = bankId,
                categoryId = freelanceCat
            )
        )

        val decReport = engine.computeReport(store, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))
        assertEquals(0L, decReport.openingBalancePoisha) // Opening balances happened on 03-12-2026 inside Dec
        assertEquals(2_400_000L, decReport.closingBalancePoisha) // 19,000 + 5,000 = 24,000
        assertEquals(500_000L, decReport.totalIncomePoisha)

        val janReport = engine.computeReport(store, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31))
        assertEquals(2_400_000L, janReport.openingBalancePoisha)
        assertEquals(2_400_000L, janReport.closingBalancePoisha)

        // Backup roundtrip + corruption guard
        val payload = BackupPayload(
            accounts = store.getAccounts(),
            categories = store.getCategories(),
            people = store.getPeople(),
            funds = store.getFunds(),
            transactions = store.getTransactions(),
            ledgerEntries = store.getLedgerEntries(),
            fundMovements = store.getFundMovements(),
            plannedItems = store.getPlannedItems(),
            auditLogs = store.getAuditLogs()
        )
        val json = BackupSerializer.toJsonString(payload)
        val restored = BackupSerializer.fromJsonString(json)
        assertEquals(payload.transactions.size, restored.transactions.size)
        assertEquals(payload.ledgerEntries.size, restored.ledgerEntries.size)

        // Corrupt a debit value and verify BackupSerializer rejects it
        val corrupted = json.replaceFirst("\"debitPoisha\": 500000", "\"debitPoisha\": 400000")
        var rejected = false
        try {
            BackupSerializer.fromJsonString(corrupted)
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test
    fun test13_autoCalculationsExpressionAndCategorySuggestion() = runBlocking {
        assertEquals(49_000L, MoneyAndDate.parsePoisha("250+120*2"))
        assertEquals(7_500L, MoneyAndDate.parsePoisha("(100+50)/2"))
        assertEquals(40_000L, MoneyAndDate.parsePoisha("1200÷3"))
        assertEquals(30_000L, MoneyAndDate.parsePoisha("150×2"))

        val store = InMemoryLedgerStore()
        engine.ensureSeedCategories(store)
        val cats = store.getCategories()

        assertEquals("Food", engine.suggestCategory("Lunch biryani", CategoryType.EXPENSE, cats)?.name)
        assertEquals("AI Tools", engine.suggestCategory("Claude Pro subscription", CategoryType.EXPENSE, cats)?.name)
        assertEquals("Internet", engine.suggestCategory("Monthly wifi bill", CategoryType.EXPENSE, cats)?.name)
        assertEquals("Freelancing", engine.suggestCategory("Upwork payout", CategoryType.INCOME, cats)?.name)
    }

    @Test
    fun test14_cashAndBankSeparatedAndOwnMoneyExcludesLoanFunds() = runBlocking {
        val store = InMemoryLedgerStore()
        engine.ensureSeedCategories(store)
        engine.ensureDefaultCashAccount(store)

        val accounts = store.getAccounts()
        val cashAcc = accounts.first { it.type == AccountType.CASH }
        val bankAcc = accounts.first { it.type == AccountType.BANK }

        // Put 19,000 in Bank (not income)
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.OTHER_DEPOSIT,
                amountText = "19000",
                dateDdMmYyyy = "03-12-2026",
                description = "Initial bank balance",
                accountId = bankAcc.id
            )
        )

        // Borrow 6,000 into Cash (Bank stays 19,000; Own balance stays 19,000)
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.BORROWED,
                amountText = "6000",
                dateDdMmYyyy = "04-12-2026",
                description = "Cash loan from Jasmine",
                accountId = cashAcc.id,
                personName = "Jasmine",
                fundName = "Jasmine Loan Fund"
            )
        )

        // Record 8,000 Debt-Only liability (does NOT add to Bank or Cash)
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.OPENING_LIABILITY,
                amountText = "8000",
                dateDdMmYyyy = "04-12-2026",
                description = "Previous debt to Mother",
                personName = "Mother",
                isOpeningRecord = false
            )
        )

        val snap = engine.computeDashboard(store, LocalDate.of(2026, 12, 4))
        assertEquals(1_900_000L, snap.bankBalancePoisha) // Bank untouched at 19,000
        assertEquals(600_000L, snap.cashBalancePoisha) // Cash holds 6,000 loan
        assertEquals(600_000L, snap.restrictedFundRemainingPoisha) // Loan fund = 6,000
        assertEquals(1_900_000L, snap.ownMoneyBalancePoisha) // Own cash & bank = 19,000 (excludes 6,000 loan fund!)
        assertEquals(1_400_000L, snap.outstandingDebtPoisha) // Total debt = 6,000 + 8,000 = 14,000
        assertEquals(1_400_000L, snap.totalBorrowedPoisha)
        assertTrue(engine.verifyIntegrity(store).isBalanced)
    }

    @Test
    fun test15_perfectCalculatorBanglaPercentAndCashInflowOutflow() = runBlocking {
        // BigDecimal precision & Bengali digits & percentage
        assertEquals(30L, MoneyAndDate.parsePoisha("0.1+0.2"))
        assertEquals(110_000L, MoneyAndDate.parsePoisha("1000+10%"))
        assertEquals(85_000L, MoneyAndDate.parsePoisha("1000-15%"))
        assertEquals(5_000L, MoneyAndDate.parsePoisha("500*10%"))
        assertEquals(150_000L, MoneyAndDate.parsePoisha("১২৫০+২৫০"))
        assertEquals(0L, MoneyAndDate.parsePoisha("0", allowZero = true))

        // Cash inflow vs outflow reconciliation identity: inflows - outflows == cashBalancePoisha
        val store = InMemoryLedgerStore()
        engine.ensureSeedCategories(store)
        engine.ensureDefaultCashAccount(store)
        val cashAcc = store.accounts.first { it.type == AccountType.CASH }
        val incCat = store.categories.first { it.type == CategoryType.INCOME && it.name == "Salary" }.id
        val expCat = store.categories.first { it.type == CategoryType.EXPENSE && it.name == "Food" }.id

        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.INCOME,
                amountText = "5000",
                dateDdMmYyyy = "03-12-2026",
                description = "Cash salary",
                accountId = cashAcc.id,
                categoryId = incCat
            )
        )
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.EXPENSE,
                amountText = "1250.50",
                dateDdMmYyyy = "03-12-2026",
                description = "Lunch & groceries",
                accountId = cashAcc.id,
                categoryId = expCat
            )
        )

        val snap = engine.computeDashboard(store, decDate)
        assertEquals(500_000L, snap.cashInflowsPoisha)
        assertEquals(125_050L, snap.cashOutflowsPoisha)
        assertEquals(374_950L, snap.cashBalancePoisha)
        assertEquals(snap.cashBalancePoisha, snap.cashInflowsPoisha - snap.cashOutflowsPoisha)
    }

    @Test
    fun test16_restoreDec2026OpeningWorksAfterEmptyAccountsCleared() = runBlocking {
        val store = InMemoryLedgerStore()
        engine.ensureSeedCategories(store)
        engine.ensureDefaultCashAccount(store) // Simulates HisabViewModel.init pre-seeding empty accounts
        assertEquals(2, store.accounts.size)

        // When no transactions exist, clearing placeholder accounts allows Dec 2026 opening data to load
        if (store.transactions.isEmpty()) {
            store.plannedItems.clear()
            store.accounts.clear()
        }
        engine.initializeUserOpeningDataDec2026(store)

        val snap = engine.computeDashboard(store, decDate)
        assertEquals(1_900_000L, snap.bankBalancePoisha)
        assertEquals(850_000L, snap.outstandingDebtPoisha)
        assertEquals(1_050_000L, snap.netWorthPoisha)
        assertTrue(snap.plannedItems.isNotEmpty())
    }

    @Test
    fun test17_backupSerializerHandlesNullOptionalIds() {
        val json = """
            {
              "app": "MyHisab",
              "schemaVersion": 1,
              "accounts": [],
              "categories": [],
              "people": [],
              "funds": [{"id": 1, "name": "F", "sourcePersonId": null}],
              "transactions": [],
              "ledgerEntries": [],
              "fundMovements": [],
              "plannedItems": [
                {"id": 1, "itemType": "LIVING_BUDGET", "title": "Budget", "amountPoisha": 1000, "linkedTransactionId": null}
              ],
              "auditLogs": [
                {"id": 1, "transactionId": null, "action": "CREATE", "summary": "Test"}
              ]
            }
        """.trimIndent()
        val parsed = BackupSerializer.fromJsonString(json)
        assertEquals(1, parsed.funds.size)
        assertEquals(null, parsed.funds.first().sourcePersonId)
        assertEquals(1, parsed.plannedItems.size)
        assertEquals(null, parsed.plannedItems.first().linkedTransactionId)
        assertEquals(1, parsed.auditLogs.size)
        assertEquals(null, parsed.auditLogs.first().transactionId)
    }

    @Test
    fun test18_monthCarryOverFromNovemberToDecember() = runBlocking {
        val store = InMemoryLedgerStore()
        engine.ensureSeedCategories(store)
        engine.ensureDefaultCashAccount(store)

        val cashId = store.accounts.first { it.type == AccountType.CASH }.id
        val incCat = store.categories.first { it.type == CategoryType.INCOME && it.name == "Salary" }.id
        val expCat = store.categories.first { it.type == CategoryType.EXPENSE && it.name == "Food" }.id

        // November: +10,000 income, -3,000 expense => November closing = 7,000
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.INCOME,
                amountText = "10000",
                dateDdMmYyyy = "10-11-2026",
                description = "Nov Salary",
                accountId = cashId,
                categoryId = incCat
            )
        )
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.EXPENSE,
                amountText = "3000",
                dateDdMmYyyy = "20-11-2026",
                description = "Nov Food",
                accountId = cashId,
                categoryId = expCat
            )
        )

        // December: +5,000 income, -1,000 expense => December closing = 7,000 + 4,000 = 11,000
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.INCOME,
                amountText = "5000",
                dateDdMmYyyy = "02-12-2026",
                description = "Dec Freelance",
                accountId = cashId,
                categoryId = incCat
            )
        )
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.EXPENSE,
                amountText = "1000",
                dateDdMmYyyy = "03-12-2026",
                description = "Dec Lunch",
                accountId = cashId,
                categoryId = expCat
            )
        )

        val novSnap = engine.computeDashboard(store, LocalDate.of(2026, 12, 3), YearMonth.of(2026, 11))
        assertEquals(0L, novSnap.selectedMonthOpeningBalancePoisha)
        assertEquals(1_000_000L, novSnap.thisMonthIncomePoisha)
        assertEquals(300_000L, novSnap.thisMonthExpensesPoisha)
        assertEquals(700_000L, novSnap.selectedMonthClosingBalancePoisha)

        val decSnap = engine.computeDashboard(store, LocalDate.of(2026, 12, 3), YearMonth.of(2026, 12))
        assertEquals(700_000L, decSnap.selectedMonthOpeningBalancePoisha) // Carried over from Nov!
        assertEquals(500_000L, decSnap.thisMonthIncomePoisha) // Dec only
        assertEquals(100_000L, decSnap.thisMonthExpensesPoisha) // Dec only
        assertEquals(1_100_000L, decSnap.selectedMonthClosingBalancePoisha) // 7,000 + 5,000 - 1,000 = 11,000
    }

    @Test
    fun test19_resetAllToZeroAndDeleteOpeningTx() = runBlocking {
        val store = InMemoryLedgerStore()
        engine.initializeUserOpeningDataDec2026(store)
        assertEquals(1_900_000L, engine.computeDashboard(store, decDate).bankBalancePoisha)

        // Delete one of the opening balance entries cleanly
        val firstOpening = store.transactions.first { it.type == TransactionType.OPENING_BALANCE }
        engine.deleteTransaction(store, firstOpening.id)
        assertEquals(900_000L, engine.computeDashboard(store, decDate).bankBalancePoisha)
        assertTrue(engine.verifyIntegrity(store).isBalanced)

        // Reset all to zero
        store.auditLogs.clear()
        store.plannedItems.clear()
        store.fundMovements.clear()
        store.ledgerEntries.clear()
        store.transactions.clear()
        store.funds.clear()
        store.people.clear()
        store.accounts.clear()
        engine.resetAllToZero(store)

        val zeroSnap = engine.computeDashboard(store, decDate)
        assertEquals(0L, zeroSnap.totalAvailableBalancePoisha)
        assertEquals(0L, zeroSnap.ownMoneyBalancePoisha)
        assertEquals(0L, zeroSnap.outstandingDebtPoisha)
        assertEquals(0L, zeroSnap.netWorthPoisha)
        assertEquals(2, zeroSnap.accounts.size)
        assertTrue(engine.verifyIntegrity(store).isBalanced)
    }

    @Test
    fun test20_groqAiResponseParsingAndConfirmationFlow() {
        val confirmJson = """
            ```json
            {
              "action": "confirm_action",
              "reply": "আমি কি 'খেলনা গাড়ি' নামে একটি নতুন খরচ ক্যাটাগরি খুলে ৳৩,০০০.০০ খরচ হিসেবে এন্ট্রি করবো?",
              "proposal": {
                "transactionType": "EXPENSE",
                "amount": "3000",
                "date": "04-12-2026",
                "description": "খেলনা গাড়ি কেনা",
                "accountName": "Cash in Hand",
                "fromAccountName": "",
                "toAccountName": "",
                "existingCategoryName": "",
                "newCategory": {
                  "name": "Toy Car",
                  "nameBn": "খেলনা গাড়ি",
                  "type": "EXPENSE"
                },
                "personName": "",
                "fundName": "",
                "notes": ""
              }
            }
            ```
        """.trimIndent()
        val parsed = GroqAiClient.parseAiResponseJson(confirmJson)
        assertEquals(AiActionType.CONFIRM_ACTION, parsed.action)
        assertNotNull(parsed.proposal)
        assertEquals(TransactionType.EXPENSE, parsed.proposal?.transactionType)
        assertEquals("3000", parsed.proposal?.amount)
        assertEquals("খেলনা গাড়ি", parsed.proposal?.newCategory?.nameBn)
        assertEquals(CategoryType.EXPENSE, parsed.proposal?.newCategory?.type)

        val unclearJson = """
            {"action":"unclear","reply":"দুঃখিত, আমি বুঝতে পারিনি — এটি কি কেনা (খরচ) নাকি বিক্রি (আয়)?","proposal":null}
        """.trimIndent()
        val unclear = GroqAiClient.parseAiResponseJson(unclearJson)
        assertEquals(AiActionType.UNCLEAR, unclear.action)
        assertNull(unclear.proposal)

        val answerJson = """
            {"action":"answer","reply":"ব্যাংকে ৳19,000 আছে, ৳15,000 দেনা শোধ করলে ব্যাংকে ৳4,000 বাকি থাকবে।","proposal":null}
        """.trimIndent()
        val answer = GroqAiClient.parseAiResponseJson(answerJson)
        assertEquals(AiActionType.ANSWER, answer.action)
        assertNull(answer.proposal)
    }

    @Test
    fun test21_groqModelsJsonParsingFiltersNonChatAndPrioritizesActive() {
        val raw = """
            {
              "object": "list",
              "data": [
                {"id": "whisper-large-v3-turbo", "active": true},
                {"id": "canopylabs/orpheus-v1-english", "active": true},
                {"id": "meta-llama/llama-prompt-guard-2-86m", "active": true},
                {"id": "qwen/qwen3.8-27b", "active": true},
                {"id": "openai/gpt-oss-20b", "active": true},
                {"id": "openai/gpt-oss-120b", "active": true},
                {"id": "inactive-model", "active": false}
              ]
            }
        """.trimIndent()
        val parsed = GroqAiClient.parseChatModelsFromJson(raw)
        assertEquals(
            listOf("openai/gpt-oss-120b", "openai/gpt-oss-20b", "qwen/qwen3.8-27b"),
            parsed
        )
    }

    @Test
    fun test22_monthSwitchUpdatesAllDashboardMetricsAndCustomCycleStartDay() = runBlocking {
        val store = InMemoryLedgerStore()
        engine.ensureSeedCategories(store)
        engine.ensureDefaultCashAccount(store)
        val bankId = store.accounts.first { it.type == AccountType.BANK }.id
        val cashId = store.accounts.first { it.type == AccountType.CASH }.id
        val foodCat = store.categories.first { it.type == CategoryType.EXPENSE && it.name == "Food" }.id
        val salCat = store.categories.first { it.type == CategoryType.INCOME && it.name == "Salary" }.id

        // Dec 2026 transactions: 03-12 income 10,000 into Bank, 04-12 borrow 5,000 into Cash, 05-12 spend 2,000 from Cash
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.INCOME,
                amountText = "10000",
                dateDdMmYyyy = "03-12-2026",
                description = "Dec salary",
                accountId = bankId,
                categoryId = salCat
            )
        )
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.BORROWED,
                amountText = "5000",
                dateDdMmYyyy = "04-12-2026",
                description = "Loan from Jasmine",
                accountId = cashId,
                personName = "Jasmine",
                fundName = "Jasmine Loan Fund"
            )
        )
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.EXPENSE,
                amountText = "2000",
                dateDdMmYyyy = "05-12-2026",
                description = "Dec groceries",
                accountId = cashId,
                categoryId = foodCat
            )
        )
        // Jan 02, 2027 expense: 1,000 (falls in Dec cycle if cycleStartDay=3, or Jan if cycleStartDay=1)
        engine.saveTransaction(
            store,
            TransactionRequest(
                type = TransactionType.EXPENSE,
                amountText = "1000",
                dateDdMmYyyy = "02-01-2027",
                description = "Jan 2 lunch",
                accountId = cashId,
                categoryId = foodCat
            )
        )

        // 1) Standard day=1 cycle:
        // November 2026 has ZERO activity & ZERO balances (nothing leaked from Dec!)
        val novSnap = engine.computeDashboard(store, LocalDate.of(2026, 12, 5), YearMonth.of(2026, 11), cycleStartDay = 1)
        assertEquals(0L, novSnap.totalAvailableBalancePoisha)
        assertEquals(0L, novSnap.totalIncomePoisha)
        assertEquals(0L, novSnap.totalExpensesPoisha)
        assertEquals(0L, novSnap.totalBorrowedPoisha)
        assertEquals(0L, novSnap.outstandingDebtPoisha)

        // December 2026 (01-12..31-12): Income=10k, Expense=2k, Borrowed=5k, Bank=10k, Cash=3k, Debt=5k
        val decSnap = engine.computeDashboard(store, LocalDate.of(2026, 12, 5), YearMonth.of(2026, 12), cycleStartDay = 1)
        assertEquals(0L, decSnap.selectedMonthOpeningBalancePoisha)
        assertEquals(1_000_000L, decSnap.totalIncomePoisha)
        assertEquals(200_000L, decSnap.totalExpensesPoisha)
        assertEquals(500_000L, decSnap.totalBorrowedPoisha)
        assertEquals(1_300_000L, decSnap.totalAvailableBalancePoisha)
        assertEquals(500_000L, decSnap.outstandingDebtPoisha)

        // January 2027 (01-01..31-01): Carried opening = 13,000, Jan income=0, Jan expense=1,000, closing=12,000, Debt=5,000
        val janSnap = engine.computeDashboard(store, LocalDate.of(2026, 12, 5), YearMonth.of(2027, 1), cycleStartDay = 1)
        assertEquals(1_300_000L, janSnap.selectedMonthOpeningBalancePoisha)
        assertEquals(0L, janSnap.totalIncomePoisha)
        assertEquals(100_000L, janSnap.totalExpensesPoisha)
        assertEquals(0L, janSnap.totalBorrowedPoisha)
        assertEquals(1_200_000L, janSnap.totalAvailableBalancePoisha)
        assertEquals(500_000L, janSnap.outstandingDebtPoisha)

        // 2) Custom cycleStartDay = 3 (Dec cycle = 03-12-2026..02-01-2027; Jan cycle = 03-01-2027..02-02-2027)
        val decCycle3 = engine.computeDashboard(store, LocalDate.of(2026, 12, 5), YearMonth.of(2026, 12), cycleStartDay = 3)
        assertEquals(LocalDate.of(2026, 12, 3), decCycle3.periodStartDate)
        assertEquals(LocalDate.of(2027, 1, 2), decCycle3.periodEndDate)
        assertEquals(300_000L, decCycle3.totalExpensesPoisha) // Includes Jan 2 lunch!
        assertEquals(1_200_000L, decCycle3.totalAvailableBalancePoisha)

        val janCycle3 = engine.computeDashboard(store, LocalDate.of(2026, 12, 5), YearMonth.of(2027, 1), cycleStartDay = 3)
        assertEquals(LocalDate.of(2027, 1, 3), janCycle3.periodStartDate)
        assertEquals(LocalDate.of(2027, 2, 2), janCycle3.periodEndDate)
        assertEquals(1_200_000L, janCycle3.selectedMonthOpeningBalancePoisha)
        assertEquals(0L, janCycle3.totalExpensesPoisha)
        assertEquals(1_200_000L, janCycle3.totalAvailableBalancePoisha)
    }

    @Test
    fun test23_aiDeleteAndEditProposalParsing() {
        val deleteJson = """
            {
              "action": "confirm_action",
              "reply": "আমি কি ০৪-১২-২০২৬ তারিখের ১৯,০০০ টাকা (ব্যালেন্স যোগ) এন্ট্রিটি মুছে ফেলবো?",
              "proposal": {
                "operation": "DELETE",
                "targetTransactionId": 42,
                "transactionType": "OTHER_DEPOSIT",
                "amount": "19000",
                "date": "04-12-2026",
                "description": "ব্যালেন্স যোগ",
                "accountName": "Bank Account"
              }
            }
        """.trimIndent()
        val delParsed = GroqAiClient.parseAiResponseJson(deleteJson)
        assertEquals(AiActionType.CONFIRM_ACTION, delParsed.action)
        assertEquals(AiOperation.DELETE, delParsed.proposal?.operation)
        assertEquals(42L, delParsed.proposal?.targetTransactionId)
        assertEquals("19000", delParsed.proposal?.amount)

        val editJson = """
            {
              "action": "confirm_action",
              "reply": "আমি কি এন্ট্রিটি আপডেট করে ৫০০ টাকা করবো?",
              "proposal": {
                "operation": "EDIT",
                "targetTransactionId": 7,
                "transactionType": "EXPENSE",
                "amount": "500",
                "date": "04-12-2026",
                "description": "Lunch",
                "accountName": "Cash in Hand",
                "existingCategoryName": "Food"
              }
            }
        """.trimIndent()
        val editParsed = GroqAiClient.parseAiResponseJson(editJson)
        assertEquals(AiActionType.CONFIRM_ACTION, editParsed.action)
        assertEquals(AiOperation.EDIT, editParsed.proposal?.operation)
        assertEquals(7L, editParsed.proposal?.targetTransactionId)
        assertEquals("500", editParsed.proposal?.amount)
    }

    @Test
    fun test24_builtInSecretKeyDecodesCorrectly() {
        val key = GroqAiClient.getBuiltInSecretKey()
        assertEquals(56, key.length)
        assertTrue(key.startsWith("gsk_"))
    }
}
