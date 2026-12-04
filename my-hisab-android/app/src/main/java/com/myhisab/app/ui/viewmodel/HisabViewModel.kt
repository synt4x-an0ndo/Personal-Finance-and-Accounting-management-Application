package com.myhisab.app.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.DocumentsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.myhisab.app.data.ai.AiActionType
import com.myhisab.app.data.ai.AiChatTurn
import com.myhisab.app.data.ai.AiOperation
import com.myhisab.app.data.ai.AiTransactionProposal
import com.myhisab.app.data.ai.GroqAiClient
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

enum class AiProposalStatus {
    NONE,
    PENDING,
    CONFIRMED,
    REJECTED
}

data class AiUiMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val proposal: AiTransactionProposal? = null,
    val proposalStatus: AiProposalStatus = AiProposalStatus.NONE,
    val isUnclear: Boolean = false
)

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

    val dashboard: StateFlow<DashboardSnapshot?> = repo.observeDashboard(
        selectedMonthFlow = _selectedMonth,
        cycleStartDayFlow = prefs.stateFlow.map { it.cycleStartDay }.distinctUntilChanged()
    )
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

    private val _aiMessages = MutableStateFlow<List<AiUiMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiUiMessage>> = _aiMessages.asStateFlow()

    private val _aiBusy = MutableStateFlow(false)
    val aiBusy: StateFlow<Boolean> = _aiBusy.asStateFlow()

    private val _availableGroqModels = MutableStateFlow(
        listOf("openai/gpt-oss-120b", "openai/gpt-oss-20b", "qwen/qwen3.8-27b")
    )
    val availableGroqModels: StateFlow<List<String>> = _availableGroqModels.asStateFlow()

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

    fun setAiServerUrl(url: String) {
        viewModelScope.launch {
            prefs.setAiServerUrl(url)
            _statusMessage.value = bn("AI server URL saved.", "AI সার্ভার URL সেভ হয়েছে।")
        }
    }

    fun setGroqApiKey(key: String) {
        viewModelScope.launch {
            val trimmed = key.trim()
            prefs.setGroqApiKey(trimmed)
            if (trimmed.isNotEmpty()) {
                refreshGroqModels(trimmed, silent = true)
            }
            _statusMessage.value = bn("AI access key saved locally.", "AI অ্যাক্সেস কী সেভ হয়েছে।")
        }
    }

    fun setGroqModel(model: String) {
        viewModelScope.launch {
            prefs.setGroqModel(model)
            _statusMessage.value = bn("AI engine updated.", "AI ইঞ্জিন আপডেট হয়েছে।")
        }
    }

    fun refreshGroqModels(overrideKey: String? = null, silent: Boolean = false) {
        val key = (overrideKey ?: prefsState.value.groqApiKey).trim()
        val serverUrl = prefsState.value.aiServerUrl.trim()
        if (key.isEmpty() && serverUrl.isEmpty()) {
            if (!silent) {
                _statusMessage.value = bn("Configure AI server URL or access key first.", "আগে AI সার্ভার URL বা অ্যাক্সেস কী দিন।")
            }
            return
        }
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { GroqAiClient.fetchAvailableChatModels(key, serverUrl) }
            }.onSuccess { models ->
                if (models.isNotEmpty()) {
                    _availableGroqModels.value = models
                    if (prefsState.value.groqModel !in models) {
                        prefs.setGroqModel(models.first())
                    }
                    if (!silent) {
                        _statusMessage.value = bn(
                            "Loaded ${models.size} active AI models.",
                            "${models.size}টি সক্রিয় AI মডেল লোড হয়েছে।"
                        )
                    }
                }
            }.onFailure { err ->
                if (!silent) {
                    _statusMessage.value = bn(
                        "Could not load models: ${err.message}",
                        "মডেল লোড করা যায়নি: ${err.message}"
                    )
                }
            }
        }
    }

    fun clearAiChat() {
        _aiMessages.value = emptyList()
    }

    private fun isAffirmativeReply(text: String): Boolean {
        val norm = text.trim().lowercase().trimEnd('.', '!', '?')
        return norm in setOf(
            "yes", "y", "yeah", "yep", "yup", "yess", "ok", "okay", "sure", "confirm", "do it",
            "হ্যাঁ", "হ্যা", "হু", "হুঁ", "হুম", "হুম্ম", "জি", "জ্বি", "ঠিক আছে", "ঠিক আছে করো",
            "করো", "করুন", "করে দাও", "দাও", "মুছে দাও", "মুছে ফেলো", "অবশ্যই", "ওকে", "কনফার্ম",
            "ha", "haa", "hae", "hu", "hum", "humm", "hmm", "haan", "oboshshoi"
        )
    }

    private fun isNegativeReply(text: String): Boolean {
        val norm = text.trim().lowercase().trimEnd('.', '!', '?')
        return norm in setOf(
            "no", "n", "nope", "cancel", "stop", "don't", "dont",
            "না", "নাহ", "বাতিল", "করবেন না", "লাগবে না", "na", "nah"
        )
    }

    fun sendAiMessage(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty() || _aiBusy.value) return

        val pendingMsg = _aiMessages.value.lastOrNull {
            !it.isUser && it.proposal != null && it.proposalStatus == AiProposalStatus.PENDING
        }

        _aiMessages.value = _aiMessages.value + AiUiMessage(isUser = true, text = trimmed)

        if (pendingMsg != null && isAffirmativeReply(trimmed)) {
            confirmAiProposal(pendingMsg.id)
            return
        }
        if (pendingMsg != null && isNegativeReply(trimmed)) {
            rejectAiProposal(pendingMsg.id)
            return
        }

        val apiKey = prefsState.value.groqApiKey.trim()
        val serverUrl = prefsState.value.aiServerUrl.trim()
        if (apiKey.isEmpty() && serverUrl.isEmpty()) {
            _aiMessages.value = _aiMessages.value + AiUiMessage(
                isUser = false,
                text = bn(
                    "AI server is not configured. Open Settings to set the AI Server URL.",
                    "AI সার্ভার সেট করা নেই। Settings থেকে AI সার্ভার URL সেভ করুন।"
                ),
                isUnclear = true
            )
            return
        }

        viewModelScope.launch {
            _aiBusy.value = true
            try {
                val systemPrompt = buildAiSystemPrompt()
                val history = _aiMessages.value
                    .dropLast(1)
                    .takeLast(8)
                    .map { AiChatTurn(role = if (it.isUser) "user" else "assistant", content = it.text) }

                val execResult = withContext(Dispatchers.IO) {
                    GroqAiClient.sendChatCompletion(
                        apiKey = apiKey,
                        model = prefsState.value.groqModel,
                        systemPrompt = systemPrompt,
                        history = history,
                        userMessage = trimmed,
                        serverUrl = serverUrl
                    )
                }
                if (execResult.usedModel != prefsState.value.groqModel) {
                    prefs.setGroqModel(execResult.usedModel)
                    if (execResult.usedModel !in _availableGroqModels.value) {
                        _availableGroqModels.value = listOf(execResult.usedModel) + _availableGroqModels.value
                    }
                }
                val parsed = execResult.response

                // Mark any earlier pending proposal superseded if AI issued a new proposal
                val baseList = if (parsed.action == AiActionType.CONFIRM_ACTION) {
                    _aiMessages.value.map {
                        if (it.proposalStatus == AiProposalStatus.PENDING) it.copy(proposalStatus = AiProposalStatus.REJECTED) else it
                    }
                } else {
                    _aiMessages.value
                }

                val aiMsg = AiUiMessage(
                    isUser = false,
                    text = parsed.reply,
                    proposal = parsed.proposal,
                    proposalStatus = if (parsed.action == AiActionType.CONFIRM_ACTION && parsed.proposal != null) {
                        AiProposalStatus.PENDING
                    } else {
                        AiProposalStatus.NONE
                    },
                    isUnclear = parsed.action == AiActionType.UNCLEAR
                )
                _aiMessages.value = baseList + aiMsg
            } catch (e: Exception) {
                _aiMessages.value = _aiMessages.value + AiUiMessage(
                    isUser = false,
                    text = bn(
                        "AI request failed: ${e.message ?: "Check your internet connection & AI settings."}",
                        "AI সংযোগে সমস্যা হয়েছে: ${e.message ?: "ইন্টারনেট ও AI সেটিংস যাচাই করুন।"}"
                    ),
                    isUnclear = true
                )
            } finally {
                _aiBusy.value = false
            }
        }
    }

    fun transcribeAndSendVoice(audioFile: File) {
        val apiKey = prefsState.value.groqApiKey.trim()
        val serverUrl = prefsState.value.aiServerUrl.trim()
        if (apiKey.isEmpty() && serverUrl.isEmpty()) {
            runCatching { audioFile.delete() }
            _statusMessage.value = bn("Configure AI server URL or access key in Settings first.", "ভয়েস ইনপুটের জন্য Settings-এ AI সার্ভার সেভ করুন।")
            return
        }
        viewModelScope.launch {
            _aiBusy.value = true
            try {
                val transcript = withContext(Dispatchers.IO) {
                    try {
                        GroqAiClient.transcribeAudio(apiKey, audioFile, serverUrl)
                    } finally {
                        runCatching { audioFile.delete() }
                    }
                }
                _aiBusy.value = false
                if (transcript.isBlank()) {
                    _aiMessages.value = _aiMessages.value + AiUiMessage(
                        isUser = false,
                        text = bn(
                            "Sorry, I couldn't hear anything clearly. Please speak again.",
                            "দুঃখিত, আপনার কথা স্পষ্ট শোনা যায়নি। অনুগ্রহ করে আবার বলুন।"
                        ),
                        isUnclear = true
                    )
                } else {
                    sendAiMessage(transcript)
                }
            } catch (e: Exception) {
                _aiBusy.value = false
                _aiMessages.value = _aiMessages.value + AiUiMessage(
                    isUser = false,
                    text = bn(
                        "Voice recognition failed: ${e.message ?: "Check internet & AI settings."}",
                        "ভয়েস বুঝতে সমস্যা হয়েছে: ${e.message ?: "ইন্টারনেট ও AI সেটিংস যাচাই করুন।"}"
                    ),
                    isUnclear = true
                )
            }
        }
    }

    fun confirmAiProposal(messageId: String) {
        val target = _aiMessages.value.firstOrNull { it.id == messageId } ?: return
        val proposal = target.proposal ?: return
        if (target.proposalStatus != AiProposalStatus.PENDING) return

        viewModelScope.launch {
            _aiBusy.value = true
            try {
                val savedTx = repo.executeAiProposal(proposal)
                val catText = proposal.newCategory?.let {
                    if (prefsState.value.language == AppLanguage.BN) "নতুন ক্যাটাগরি '${it.nameBn}' তৈরি সহ " else "with new category '${it.name}' "
                }.orEmpty()
                val doneMsg = when (proposal.operation) {
                    AiOperation.DELETE -> bn(
                        "Done! Deleted ${MoneyAndDate.formatPoisha(savedTx.amountPoisha)} (${savedTx.description}) and updated all balances automatically.",
                        "সম্পন্ন! ${MoneyAndDate.formatPoisha(savedTx.amountPoisha)} (${savedTx.description}) এন্ট্রিটি মুছে ফেলা হয়েছে এবং সব ব্যালেন্স অটো আপডেট হয়েছে।"
                    )
                    AiOperation.EDIT -> bn(
                        "Done! Updated to ${MoneyAndDate.formatPoisha(savedTx.amountPoisha)} (${savedTx.description}) and recalculated all balances.",
                        "সম্পন্ন! এন্ট্রিটি ${MoneyAndDate.formatPoisha(savedTx.amountPoisha)} (${savedTx.description})-এ আপডেট হয়েছে এবং সব ব্যালেন্স সমন্বয় হয়েছে।"
                    )
                    AiOperation.ADD -> bn(
                        "Done! Recorded ${MoneyAndDate.formatPoisha(savedTx.amountPoisha)} (${savedTx.description}) ${catText}and updated all balances automatically.",
                        "সম্পন্ন! ${MoneyAndDate.formatPoisha(savedTx.amountPoisha)} (${savedTx.description}) ${catText}হিসাবে লেখা হয়েছে এবং সব ব্যালেন্স অটো আপডেট হয়েছে।"
                    )
                }
                _aiMessages.value = _aiMessages.value.map {
                    if (it.id == messageId) it.copy(proposalStatus = AiProposalStatus.CONFIRMED) else it
                } + AiUiMessage(
                    isUser = false,
                    text = doneMsg
                )
            } catch (e: Exception) {
                _aiMessages.value = _aiMessages.value + AiUiMessage(
                    isUser = false,
                    text = bn(
                        "Could not apply action: ${e.message ?: "Invalid transaction."}",
                        "কাজটি সম্পন্ন করা যায়নি: ${e.message ?: "তথ্যে সমস্যা আছে।"}"
                    ),
                    isUnclear = true
                )
            } finally {
                _aiBusy.value = false
            }
        }
    }

    fun rejectAiProposal(messageId: String) {
        val target = _aiMessages.value.firstOrNull { it.id == messageId } ?: return
        if (target.proposalStatus != AiProposalStatus.PENDING) return
        _aiMessages.value = _aiMessages.value.map {
            if (it.id == messageId) it.copy(proposalStatus = AiProposalStatus.REJECTED) else it
        } + AiUiMessage(
            isUser = false,
            text = bn(
                "Cancelled. Nothing was added to your ledger.",
                "বাতিল করা হয়েছে। হিসাবে কোনো এন্ট্রি যোগ করা হয়নি।"
            )
        )
    }

    private fun buildAiSystemPrompt(): String {
        val snap = dashboard.value
        val cats = categories.value
        val txs = transactions.value
        val todayStr = MoneyAndDate.formatDateDdMmYyyy(MoneyAndDate.todayDhaka())
        val langPref = if (prefsState.value.language == AppLanguage.BN) "Bangla (বাংলা)" else "English"

        val contextJson = JSONObject().apply {
            put("todayDateDdMmYyyy", todayStr)
            put("selectedMonth", _selectedMonth.value.toString())
            put("cycleStartDay", prefsState.value.cycleStartDay)
            put("appLanguage", langPref)
            if (snap != null) {
                put("activePeriodStart", MoneyAndDate.formatDateDdMmYyyy(snap.periodStartDate))
                put("activePeriodEnd", MoneyAndDate.formatDateDdMmYyyy(snap.periodEndDate))
                put("summaryBDT", JSONObject().apply {
                    put("cashInHand", MoneyAndDate.formatPoisha(snap.cashBalancePoisha))
                    put("bankBalance", MoneyAndDate.formatPoisha(snap.bankBalancePoisha))
                    put("totalCashAndBank", MoneyAndDate.formatPoisha(snap.totalAvailableBalancePoisha))
                    put("outstandingDebt", MoneyAndDate.formatPoisha(snap.outstandingDebtPoisha))
                    put("remainingInBankIfAllDebtsPaidFromBank", MoneyAndDate.formatPoisha(snap.bankBalancePoisha - snap.outstandingDebtPoisha))
                    put("outstandingReceivables", MoneyAndDate.formatPoisha(snap.outstandingReceivablesPoisha))
                    put("loanFundRemaining", MoneyAndDate.formatPoisha(snap.restrictedFundRemainingPoisha))
                    put("netWorth", MoneyAndDate.formatPoisha(snap.netWorthPoisha))
                    put("selectedMonthIncome", MoneyAndDate.formatPoisha(snap.thisMonthIncomePoisha))
                    put("selectedMonthExpenses", MoneyAndDate.formatPoisha(snap.thisMonthExpensesPoisha))
                    put("selectedMonthOpeningCarryOver", MoneyAndDate.formatPoisha(snap.selectedMonthOpeningBalancePoisha))
                    put("selectedMonthClosing", MoneyAndDate.formatPoisha(snap.selectedMonthClosingBalancePoisha))
                })
                put("accounts", JSONArray().apply {
                    snap.accounts.forEach { a ->
                        put(JSONObject().apply {
                            put("name", a.account.name)
                            put("type", a.account.type.name)
                            put("balance", MoneyAndDate.formatPoisha(a.currentBalancePoisha))
                            put("isDefault", a.account.isDefault)
                        })
                    }
                })
                put("debtsAndReceivables", JSONArray().apply {
                    snap.debts.forEach { d ->
                        put(JSONObject().apply {
                            put("person", d.person.name)
                            put("remainingDebt", MoneyAndDate.formatPoisha(d.remainingDebtPoisha))
                            put("remainingReceivable", MoneyAndDate.formatPoisha(d.remainingReceivablePoisha))
                        })
                    }
                })
                put("loanFunds", JSONArray().apply {
                    snap.funds.forEach { f ->
                        put(JSONObject().apply {
                            put("name", f.fund.name)
                            put("remaining", MoneyAndDate.formatPoisha(f.remainingPoisha))
                        })
                    }
                })
            }
            put("categories", JSONArray().apply {
                cats.forEach { c ->
                    put(JSONObject().apply {
                        put("name", c.name)
                        put("nameBn", c.nameBn)
                        put("type", c.type.name)
                    })
                }
            })
            val accountsMap = snap?.accounts?.associate { it.account.id to it.account.name }.orEmpty()
            put("recentTransactions", JSONArray().apply {
                txs.take(30).forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("date", t.dateDdMmYyyy)
                        put("type", t.type.name)
                        put("amount", MoneyAndDate.formatPoisha(t.amountPoisha))
                        put("description", t.description)
                        put("account", accountsMap[t.accountId] ?: "")
                        put("isOpeningRecord", t.isOpeningRecord)
                    })
                }
            })
        }

        return """
You are "My Hisab AI", the intelligent personal accounting assistant inside the My Hisab Android app (currency BDT ৳, date format DD-MM-YYYY, timezone Asia/Dhaka).
You understand Bangla (বাংলা), Banglish (e.g. "khoroch 500", "bank theke"), and English fluently.

LIVE LEDGER DATA:
$contextJson

STRICT RULES:
1. NEVER HALLUCINATE ACTIONS:
   - You do NOT execute database changes directly. You CANNOT add, edit, or delete an entry by returning "action": "answer".
   - NEVER reply "মুছে ফেলা হয়েছে", "যোগ করা হয়েছে", or "আপডেট হয়েছে" inside "action": "answer". Only the app executes changes AFTER returning "action": "confirm_action" with a valid "proposal" and receiving user confirmation!
2. NEVER guess or make a wrong accounting entry:
   - If the user message is vague, missing an amount, missing whether an item is an EXPENSE/purchase (কেনা/খরচ) vs INCOME/sale (বিক্রি/আয়), or ambiguous about which transaction to edit/delete, set "action": "unclear", set "proposal": null, and ask specifically what is missing.
3. ADDING / EDITING / DELETING ALWAYS REQUIRES "confirm_action":
   - ADD: When user asks to record a new entry or open a new category, set "action": "confirm_action", "proposal.operation": "ADD", and ask a clear Yes/No confirmation question in "reply".
     - If opening a new category or no existing category matches, set "proposal.newCategory": {"name": "...", "nameBn": "...", "type": "EXPENSE" or "INCOME"}.
     - SOLD ("বিক্রি", "বিক্রয়", "sold") = INCOME; BOUGHT/SPENT ("কিনায়", "কেনা", "খরচ", "bought", "spent") = EXPENSE.
   - DELETE / REMOVE ("রিমুভ", "মুছ", "ডিলেট", "ডিলিট", "delete", "remove"): Find the exact matching entry in "recentTransactions" from LIVE LEDGER DATA, set "action": "confirm_action", "proposal.operation": "DELETE", "proposal.targetTransactionId": <exact numeric id>, plus its amount/date/description/transactionType/accountName, and ask Yes/No confirmation in "reply".
   - EDIT / UPDATE ("এডিট", "পরিবর্তন", "বদলে দাও", "update", "change"): Find the exact entry id in "recentTransactions", set "action": "confirm_action", "proposal.operation": "EDIT", "proposal.targetTransactionId": <exact numeric id>, and include the updated fields.
4. ACCOUNT DEFAULTS:
   - If the user mentions bank/ব্যাংক, set accountName to the BANK account's exact name.
   - If the user mentions cash/ক্যাশ/হাতে, set accountName to the CASH account's exact name.
   - For DEBT_REPAYMENT when no account is specified, prefer the BANK account.
   - Otherwise use the default account's exact name.
5. QUESTIONS & INSIGHTS ("action": "answer"):
   - Answer balance, debt, receivable, monthly income/expense, and accounting questions accurately from LIVE LEDGER DATA above.
6. REPLY LANGUAGE:
   - Reply in Bangla if the user writes in Bangla/Banglish (or if appLanguage is Bangla), otherwise English.
7. OUTPUT FORMAT:
   Respond ONLY with a single valid JSON object matching this exact schema (no markdown outside JSON):
   {
     "action": "answer" | "confirm_action" | "unclear",
     "reply": "string",
     "proposal": {
       "operation": "ADD" | "EDIT" | "DELETE",
       "targetTransactionId": null or numeric id from recentTransactions (REQUIRED for EDIT and DELETE),
       "transactionType": "EXPENSE" | "INCOME" | "ACCOUNT_TRANSFER" | "BORROWED" | "LENT" | "DEBT_REPAYMENT" | "RECEIVABLE_COLLECTION" | "SAVINGS_ALLOCATION" | "OTHER_DEPOSIT",
       "amount": "numeric string like 3000",
       "date": "DD-MM-YYYY",
       "description": "short clear description",
       "accountName": "exact account name from LIVE LEDGER DATA",
       "fromAccountName": "",
       "toAccountName": "",
       "existingCategoryName": "exact category name if reusing existing, else empty",
       "newCategory": {"name": "English Name", "nameBn": "বাংলা নাম", "type": "EXPENSE" | "INCOME"} | null,
       "personName": "person name for debt/lent/repay/collect, else empty",
       "fundName": "",
       "notes": ""
     } | null
   }
""".trimIndent()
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

    fun setCycleStartDay(day: Int) {
        val safeDay = day.coerceIn(1, 31)
        viewModelScope.launch {
            prefs.setCycleStartDay(safeDay)
            _statusMessage.value = bn(
                "Monthly cycle now starts on day $safeDay.",
                "মাসের হিসাব এখন থেকে প্রতি মাসের $safeDay তারিখ থেকে চলবে।"
            )
        }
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
