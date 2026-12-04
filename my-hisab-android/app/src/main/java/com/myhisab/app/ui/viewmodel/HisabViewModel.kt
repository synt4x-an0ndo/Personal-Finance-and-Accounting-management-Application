package com.myhisab.app.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.DocumentsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.myhisab.app.data.backup.ReportExporter
import com.myhisab.app.data.local.HisabDatabase
import com.myhisab.app.data.local.entity.AccountEntity
import com.myhisab.app.data.local.entity.AuditLogEntity
import com.myhisab.app.data.local.entity.CategoryEntity
import com.myhisab.app.data.local.entity.FundEntity
import com.myhisab.app.data.local.entity.PersonEntity
import com.myhisab.app.data.local.entity.PlannedItemEntity
import com.myhisab.app.data.local.entity.TransactionEntity
import com.myhisab.app.data.preferences.UserPreferences
import com.myhisab.app.data.preferences.UserPrefsState
import com.myhisab.app.data.repository.HisabRepository
import com.myhisab.app.domain.engine.AccountingEngine
import com.myhisab.app.domain.engine.DashboardSnapshot
import com.myhisab.app.domain.engine.IntegrityReport
import com.myhisab.app.domain.engine.MoneyAndDate
import com.myhisab.app.domain.engine.PeriodReport
import com.myhisab.app.domain.engine.TransactionRequest
import com.myhisab.app.domain.model.AccountType
import com.myhisab.app.domain.model.AppLanguage
import com.myhisab.app.domain.model.CategoryType
import com.myhisab.app.domain.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

class HisabViewModel(application: Application) : AndroidViewModel(application) {
    private val db = HisabDatabase.getInstance(application)
    private val engine = AccountingEngine()
    private val repo = HisabRepository(db, engine)
    val prefs = UserPreferences(application)

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _selectedMonth = MutableStateFlow(YearMonth.from(MoneyAndDate.todayDhaka()))
    val selectedMonth: StateFlow<YearMonth> = _selectedMonth.asStateFlow()

    val prefsState: StateFlow<UserPrefsState> = prefs.stateFlow
        .catch { emit(UserPrefsState()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPrefsState())

    val dashboard: StateFlow<DashboardSnapshot?> = repo.observeDashboard(_selectedMonth)
        .catch { e -> _statusMessage.value = e.message ?: "Unable to load dashboard." }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val categories: StateFlow<List<CategoryEntity>> = repo.categoriesFlow
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactions: StateFlow<List<TransactionEntity>> = repo.transactionsFlow
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val people: StateFlow<List<PersonEntity>> = repo.peopleFlow
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val funds: StateFlow<List<FundEntity>> = repo.fundsFlow
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = repo.auditLogsFlow
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _integrityReport = MutableStateFlow<IntegrityReport?>(null)
    val integrityReport: StateFlow<IntegrityReport?> = _integrityReport.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                repo.initializeEmptyLedger()
            }
        }
    }

    private fun bn(en: String, bn: String): String =
        if (prefsState.value.language == AppLanguage.BN) bn else en

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun unlock() {
        _isUnlocked.value = true
    }

    fun lockApp() {
        _isUnlocked.value = false
    }

    fun showStatus(message: String) {
        _statusMessage.value = message
    }

    fun suggestCategory(description: String, type: CategoryType): CategoryEntity? =
        engine.suggestCategory(description, type, categories.value)

    fun verifyAndUnlock(pin: String): Boolean {
        val ok = prefs.verifyPin(pin, prefsState.value.pinHash)
        if (ok) _isUnlocked.value = true
        return ok
    }

    fun setSelectedMonth(ym: YearMonth) {
        _selectedMonth.value = ym
    }

    fun previousMonth() {
        _selectedMonth.value = _selectedMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        _selectedMonth.value = _selectedMonth.value.plusMonths(1)
    }

    fun completeOnboardingClean() {
        viewModelScope.launch {
            runAction(bn("Started fresh with all balances at ৳0.00.", "সব ব্যালেন্স ৳0.00 দিয়ে নতুন শুরু হয়েছে।")) {
                repo.resetAllToZero()
                prefs.clearActualCashInHand()
                prefs.setOnboardingCompleted(true)
            }
        }
    }

    fun resetAllToZero() {
        viewModelScope.launch {
            runAction(bn("All balances, transactions, debts & funds reset to ৳0.00.", "সব ব্যালেন্স, লেনদেন, দেনা-পাওনা ও ফান্ড ৳0.00-এ রিসেট হয়েছে।")) {
                repo.resetAllToZero()
                prefs.clearActualCashInHand()
                prefs.setOnboardingCompleted(true)
            }
        }
    }

    fun deleteBackupUri(uri: Uri) {
        viewModelScope.launch {
            runAction(bn("Backup file deleted from storage.", "ব্যাকআপ ফাইল স্টোরেজ থেকে ডিলেট হয়েছে।")) {
                val deleted = withContext(Dispatchers.IO) {
                    val cr = getApplication<Application>().contentResolver
                    val docDeleted = runCatching { DocumentsContract.deleteDocument(cr, uri) }.getOrDefault(false)
                    if (docDeleted) true else runCatching { cr.delete(uri, null, null) > 0 }.getOrDefault(false)
                }
                if (!deleted) {
                    error(bn(
                        "This storage provider does not allow deleting that file directly. Delete it from your phone's Files app.",
                        "এই স্টোরেজ প্রোভাইডার সরাসরি ফাইল ডিলেট করতে দেয়নি। ফোনের Files অ্যাপ থেকে ডিলেট করুন।"
                    ))
                }
            }
        }
    }

    fun loadDec2026OpeningDataNow() {
        viewModelScope.launch {
            runAction(bn("Loaded 03-12-2026 opening balances, debts & planned items.", "০৩-১২-২০২৬ ওপেনিং ব্যালেন্স, দেনা ও পরিকল্পিত আইটেম লোড হয়েছে।")) {
                repo.initializeDec2026OpeningData()
                prefs.setOnboardingCompleted(true)
            }
        }
    }

    fun completeOnboardingDec2026() = loadDec2026OpeningDataNow()

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { prefs.setLanguage(lang) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            prefs.setPin(pin)
            _statusMessage.value = if (pin.isBlank()) bn("PIN lock disabled.", "পিন লক বন্ধ করা হয়েছে।") else bn("PIN lock enabled.", "পিন লক চালু করা হয়েছে।")
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setBiometricEnabled(enabled)
            _statusMessage.value = if (enabled) bn("Fingerprint / Biometric lock enabled.", "ফিঙ্গারপ্রিন্ট / বায়োমেট্রিক লক চালু হয়েছে।") else bn("Fingerprint / Biometric lock disabled.", "ফিঙ্গারপ্রিন্ট লক বন্ধ করা হয়েছে।")
        }
    }

    fun saveActualCashInHand(poisha: Long, noteCounts: Map<Int, Int> = emptyMap()) {
        viewModelScope.launch {
            val today = MoneyAndDate.formatDateDdMmYyyy(MoneyAndDate.todayDhaka())
            val encoded = UserPreferences.encodeNoteCounts(noteCounts)
            prefs.setActualCashInHand(poisha, encoded, today)
            _statusMessage.value = "Actual cash in hand saved: ${MoneyAndDate.formatPoisha(poisha)}"
        }
    }

    fun clearActualCashInHand() {
        viewModelScope.launch {
            prefs.clearActualCashInHand()
            _statusMessage.value = "Actual cash count cleared."
        }
    }

    fun createAccount(name: String, type: AccountType, openingBalance: String, makeDefault: Boolean, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            runAction(bn("Account created.", "অ্যাকাউন্ট তৈরি হয়েছে।")) {
                repo.createAccount(name, type, openingBalance, makeDefault)
                onSuccess()
            }
        }
    }

    fun updateAccount(id: Long, name: String, type: AccountType, makeDefault: Boolean, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            runAction(bn("Account updated.", "অ্যাকাউন্ট আপডেট হয়েছে।")) {
                repo.updateAccount(id, name, type, makeDefault)
                onSuccess()
            }
        }
    }

    fun deleteAccount(id: Long) {
        viewModelScope.launch {
            runAction(bn("Account deleted.", "অ্যাকাউন্ট মুছে ফেলা হয়েছে।")) { repo.deleteAccount(id) }
        }
    }

    fun createCategory(name: String, nameBn: String, type: CategoryType) {
        viewModelScope.launch {
            runAction(bn("Category saved.", "ক্যাটাগরি সংরক্ষণ হয়েছে।")) { repo.createCategory(name, nameBn, type) }
        }
    }

    fun updateCategory(id: Long, name: String, nameBn: String) {
        viewModelScope.launch {
            runAction(bn("Category updated.", "ক্যাটাগরি আপডেট হয়েছে।")) { repo.updateCategory(id, name, nameBn) }
        }
    }

    fun deleteCategory(id: Long) {
        viewModelScope.launch {
            runAction(bn("Category deleted.", "ক্যাটাগরি মুছে ফেলা হয়েছে।")) { repo.deleteCategory(id) }
        }
    }

    fun saveTransaction(request: TransactionRequest, onSuccess: () -> Unit) {
        viewModelScope.launch {
            runAction(bn("Transaction saved.", "লেনদেন সংরক্ষণ হয়েছে।")) {
                repo.saveTransaction(request)
                onSuccess()
            }
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            runAction(bn("Transaction deleted.", "লেনদেন মুছে ফেলা হয়েছে।")) { repo.deleteTransaction(id) }
        }
    }

    fun executePlannedItem(item: PlannedItemEntity, accountId: Long) {
        viewModelScope.launch {
            val itemName = if (prefsState.value.language == AppLanguage.BN) item.titleBn else item.title
            runAction(bn("Recorded planned item: $itemName", "পরিকল্পিত আইটেম রেকর্ড হয়েছে: $itemName")) {
                repo.executePlannedItem(item, accountId)
            }
        }
    }

    suspend fun loadReport(from: LocalDate, to: LocalDate, accountId: Long? = null): Result<PeriodReport> =
        withContext(Dispatchers.IO) {
            runCatching { repo.getReport(from, to, accountId) }
        }

    fun runIntegrityCheck() {
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { repo.verifyIntegrity() } }
                .onSuccess { report ->
                    _integrityReport.value = report
                    _statusMessage.value = if (report.isBalanced) {
                        bn(
                            "Ledger verified: Debits = Credits (${MoneyAndDate.formatPoisha(report.totalDebitPoisha)}).",
                            "লেজার যাচাই সফল: ডেবিট = ক্রেডিট (${MoneyAndDate.formatPoisha(report.totalDebitPoisha)})।"
                        )
                    } else {
                        bn(
                            "Integrity warning detected! Unbalanced: ${report.unbalancedTransactions}.",
                            "লেজার অসামঞ্জস্য পাওয়া গেছে! অসামঞ্জস্য: ${report.unbalancedTransactions}।"
                        )
                    }
                }
                .onFailure { _statusMessage.value = it.message ?: bn("Integrity check failed.", "যাচাই ব্যর্থ হয়েছে।") }
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            runAction(bn("Backup exported successfully.", "ব্যাকআপ সফলভাবে এক্সপোর্ট হয়েছে।")) {
                val json = withContext(Dispatchers.IO) { repo.exportBackupJson() }
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot write to selected file.")
                }
            }
        }
    }

    fun restoreBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            runAction(bn("Backup restored & verified.", "ব্যাকআপ রিস্টোর ও যাচাই সফল হয়েছে।")) {
                val json = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { inp ->
                        inp.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Cannot read selected backup file.")
                }
                withContext(Dispatchers.IO) { repo.restoreBackupJson(json) }
            }
        }
    }

    fun exportReportCsvToUri(uri: Uri, report: PeriodReport) {
        viewModelScope.launch {
            runAction(bn("CSV report exported.", "CSV রিপোর্ট এক্সপোর্ট হয়েছে।")) {
                val accountsMap = (dashboard.value?.accounts ?: emptyList()).associate { it.account.id to it.account }
                val catsMap = categories.value.associateBy { it.id }
                val peopleMap = people.value.associateBy { it.id }
                val fundsMap = funds.value.associateBy { it.id }
                val csv = ReportExporter.buildCsv(report, accountsMap, catsMap, peopleMap, fundsMap)
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot write CSV file.")
                }
            }
        }
    }

    fun exportReportPdfToUri(uri: Uri, report: PeriodReport) {
        viewModelScope.launch {
            runAction(bn("PDF report exported.", "PDF রিপোর্ট এক্সপোর্ট হয়েছে।")) {
                val accountsMap = (dashboard.value?.accounts ?: emptyList()).associate { it.account.id to it.account }
                val catsMap = categories.value.associateBy { it.id }
                val peopleMap = people.value.associateBy { it.id }
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        ReportExporter.writeReportPdf(getApplication(), report, accountsMap, catsMap, peopleMap, out)
                    } ?: error("Cannot write PDF file.")
                }
            }
        }
    }

    private suspend fun runAction(successMessage: String? = null, block: suspend () -> Unit) {
        try {
            block()
            if (successMessage != null) _statusMessage.value = successMessage
        } catch (e: Exception) {
            _statusMessage.value = e.message ?: "Operation failed."
        }
    }
}
