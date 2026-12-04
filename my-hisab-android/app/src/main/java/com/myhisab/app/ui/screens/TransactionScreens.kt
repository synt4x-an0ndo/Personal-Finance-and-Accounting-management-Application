package com.myhisab.app.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.myhisab.app.data.local.entity.AccountEntity
import com.myhisab.app.data.local.entity.CategoryEntity
import com.myhisab.app.data.local.entity.PersonEntity
import com.myhisab.app.data.local.entity.TransactionEntity
import com.myhisab.app.domain.engine.AccountSummary
import com.myhisab.app.domain.engine.DebtPosition
import com.myhisab.app.domain.engine.FundSummary
import com.myhisab.app.domain.engine.MoneyAndDate
import com.myhisab.app.domain.engine.TransactionRequest
import com.myhisab.app.domain.model.AccountType
import com.myhisab.app.domain.model.AppLanguage
import com.myhisab.app.domain.model.CategoryType
import com.myhisab.app.domain.model.TransactionType
import com.myhisab.app.ui.components.HisabTopBar
import com.myhisab.app.ui.components.TransactionRowCard
import com.myhisab.app.ui.i18n.AppStrings
import com.myhisab.app.ui.theme.EmeraldDeep

@Composable
fun AddTransactionHubScreen(
    strings: AppStrings,
    onBack: () -> Unit,
    onSelectType: (TransactionType) -> Unit,
    onOpenAi: () -> Unit = {}
) {
    val options = listOf(
        Triple(TransactionType.INCOME, strings.addIncome, strings.descIncome),
        Triple(TransactionType.EXPENSE, strings.addExpense, strings.descExpense),
        Triple(TransactionType.ACCOUNT_TRANSFER, strings.transferMoney, strings.descTransfer),
        Triple(TransactionType.BORROWED, strings.borrowMoney, strings.descBorrow),
        Triple(TransactionType.LENT, strings.lendMoney, strings.descLend),
        Triple(TransactionType.DEBT_REPAYMENT, strings.repayDebt, strings.descRepayDebt),
        Triple(TransactionType.RECEIVABLE_COLLECTION, strings.collectReceivable, strings.descCollectReceivable),
        Triple(TransactionType.SAVINGS_ALLOCATION, strings.savingsAllocation, strings.descSavingsAllocation),
        Triple(TransactionType.OTHER_DEPOSIT, strings.otherDeposit, strings.descOtherDeposit)
    )

    Scaffold(
        topBar = { HisabTopBar(strings.recordEntryTitle, onBack = onBack) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenAi() },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    border = BorderStroke(1.dp, EmeraldDeep.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = EmeraldDeep)
                        Column {
                            Text(strings.aiQuickChip, style = MaterialTheme.typography.titleMedium, color = EmeraldDeep)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                if (strings.isBn) "ভয়েস বা চ্যাটে বলুন — AI বুঝে Yes/No নিশ্চিত করে হিসাব লিখে দেবে"
                                else "Speak or chat naturally — AI confirms Yes/No and records automatically",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
            items(options) { (type, title, desc) ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onSelectType(type) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = EmeraldDeep)
                        Spacer(Modifier.height(2.dp))
                        Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormScreen(
    strings: AppStrings,
    language: AppLanguage,
    initialType: TransactionType,
    editingTransaction: TransactionEntity? = null,
    accounts: List<AccountSummary>,
    categories: List<CategoryEntity>,
    funds: List<FundSummary>,
    people: List<PersonEntity>,
    debts: List<DebtPosition> = emptyList(),
    initialPersonName: String = "",
    initialAmount: String = "",
    initialAccountId: Long? = null,
    onSuggestCategory: (String, CategoryType) -> CategoryEntity? = { _, _ -> null },
    onBack: () -> Unit,
    onSubmit: (TransactionRequest) -> Unit
) {
    val context = LocalContext.current
    val txType = editingTransaction?.type ?: initialType

    var amount by remember(editingTransaction, initialAmount) {
        mutableStateOf(editingTransaction?.let { MoneyAndDate.poishaToInputString(it.amountPoisha) } ?: initialAmount)
    }
    var dateText by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.dateDdMmYyyy ?: MoneyAndDate.formatDateDdMmYyyy(MoneyAndDate.todayDhaka()))
    }
    var description by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.description ?: "")
    }
    var notes by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.notes ?: "")
    }
    var incomeSource by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.incomeSource ?: "")
    }
    var attachmentUri by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.attachmentUri ?: "")
    }

    val defaultAccId = initialAccountId?.takeIf { id -> accounts.any { it.account.id == id } }
        ?: if (txType == TransactionType.DEBT_REPAYMENT) {
            accounts.firstOrNull { it.account.type == AccountType.BANK }?.account?.id
        } else {
            null
        }
        ?: accounts.firstOrNull { it.account.isDefault }?.account?.id
        ?: accounts.firstOrNull()?.account?.id
    var accountId by remember(editingTransaction, accounts, initialAccountId) {
        mutableStateOf(editingTransaction?.accountId ?: defaultAccId)
    }
    var fromAccountId by remember(editingTransaction, accounts) {
        mutableStateOf(editingTransaction?.fromAccountId ?: defaultAccId)
    }
    var toAccountId by remember(editingTransaction, accounts) {
        mutableStateOf(
            editingTransaction?.toAccountId
                ?: accounts.firstOrNull { it.account.id != defaultAccId }?.account?.id
                ?: defaultAccId
        )
    }

    val relevantCategories = remember(txType, categories) {
        when (txType) {
            TransactionType.INCOME -> categories.filter { it.type == CategoryType.INCOME }
            TransactionType.EXPENSE -> categories.filter { it.type == CategoryType.EXPENSE }
            else -> emptyList()
        }
    }
    var categoryId by remember(editingTransaction, relevantCategories) {
        mutableStateOf(editingTransaction?.categoryId ?: relevantCategories.firstOrNull()?.id)
    }
    var userPickedCategory by remember(editingTransaction) { mutableStateOf(editingTransaction != null) }
    var autoMatchedCatName by remember { mutableStateOf<String?>(null) }

    var personName by remember(editingTransaction, initialPersonName) {
        val fromTx = editingTransaction?.personId?.let { pid -> people.firstOrNull { it.id == pid }?.name }
        mutableStateOf(fromTx ?: initialPersonName)
    }
    var selectedFundId by remember(editingTransaction) { mutableStateOf(editingTransaction?.fundId) }
    var fundName by remember(editingTransaction, funds) {
        val fName = editingTransaction?.fundId?.let { fid -> funds.firstOrNull { it.fund.id == fid }?.fund?.name } ?: ""
        mutableStateOf(fName)
    }
    val evaluatedPoisha = remember(amount) { MoneyAndDate.tryEvaluatePoisha(amount) }
    val hasMathOperators = remember(amount) {
        amount.any { it in setOf('+', '-', '*', '×', 'x', '/', '÷', '(') }
    }
    var addBorrowToAccount by remember(editingTransaction) { mutableStateOf(true) }

    val title = when (txType) {
        TransactionType.INCOME -> if (editingTransaction != null) (if (strings.isBn) "আয় সম্পাদনা" else "Edit Income") else strings.addIncome
        TransactionType.EXPENSE -> if (editingTransaction != null) (if (strings.isBn) "খরচ সম্পাদনা" else "Edit Expense") else strings.addExpense
        TransactionType.ACCOUNT_TRANSFER -> strings.transferMoney
        TransactionType.BORROWED -> strings.borrowMoney
        TransactionType.LENT -> strings.lendMoney
        TransactionType.DEBT_REPAYMENT -> strings.repayDebt
        TransactionType.RECEIVABLE_COLLECTION -> strings.collectReceivable
        TransactionType.SAVINGS_ALLOCATION -> strings.savingsAllocation
        TransactionType.OTHER_DEPOSIT -> strings.otherDeposit
        else -> if (strings.isBn) "লেনদেন" else "Transaction"
    }

    Scaffold(
        topBar = { HisabTopBar(title, onBack = onBack) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text(strings.amount) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("+", "-", "×", "÷", "00", "000").forEach { op ->
                    FilterChip(
                        selected = false,
                        onClick = { amount += op },
                        label = { Text(op, fontWeight = FontWeight.Bold) }
                    )
                }
                if (hasMathOperators && evaluatedPoisha != null) {
                    FilterChip(
                        selected = true,
                        onClick = { amount = MoneyAndDate.poishaToInputString(evaluatedPoisha) },
                        label = { Text("= ${MoneyAndDate.formatPoisha(evaluatedPoisha)}") }
                    )
                }
            }
            if (evaluatedPoisha != null && hasMathOperators) {
                Text(
                    if (strings.isBn) {
                        "স্বয়ংক্রিয় হিসাব: ${MoneyAndDate.formatPoisha(evaluatedPoisha)} (বসাতে = চিপে চাপুন)"
                    } else {
                        "Auto-calculated: ${MoneyAndDate.formatPoisha(evaluatedPoisha)} (tap = chip to lock result)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldDeep
                )
            }

            OutlinedTextField(
                value = dateText,
                onValueChange = { dateText = it },
                label = { Text(strings.dateDdMmYyyy) },
                singleLine = true,
                trailingIcon = {
                    IconButton(onClick = {
                        val d = runCatching { MoneyAndDate.parseDateDdMmYyyy(dateText) }.getOrElse { MoneyAndDate.todayDhaka() }
                        DatePickerDialog(context, { _, y, m, day ->
                            dateText = String.format("%02d-%02d-%04d", day, m + 1, y)
                        }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                    }) {
                        Icon(Icons.Default.CalendarToday, contentDescription = "Pick date")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { text ->
                    description = text
                    if (!userPickedCategory && (txType == TransactionType.EXPENSE || txType == TransactionType.INCOME)) {
                        val expectedCatType = if (txType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                        val matched = onSuggestCategory(text, expectedCatType)
                        if (matched != null) {
                            categoryId = matched.id
                            autoMatchedCatName = if (language == AppLanguage.BN) matched.nameBn else matched.name
                        } else {
                            autoMatchedCatName = null
                        }
                    }
                },
                label = { Text(strings.description) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (autoMatchedCatName != null) {
                Text(
                    if (strings.isBn) "স্বয়ংক্রিয় ক্যাটাগরি: $autoMatchedCatName" else "Auto-matched category: $autoMatchedCatName",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldDeep
                )
            }

            if (txType == TransactionType.BORROWED && editingTransaction == null) {
                Text(
                    if (strings.isBn) "ধার নেওয়া টাকা কোথায় যোগ হবে?" else "Where should this borrowed money go?",
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldDeep
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = addBorrowToAccount,
                        onClick = { addBorrowToAccount = true },
                        label = { Text(if (strings.isBn) "অ্যাকাউন্টে যোগ করুন (ক্যাশ/ব্যাংক)" else "Add to Account (Cash/Bank)") }
                    )
                    FilterChip(
                        selected = !addBorrowToAccount,
                        onClick = { addBorrowToAccount = false },
                        label = { Text(if (strings.isBn) "শুধু দেনা রাখুন (ব্যাংক/ক্যাশে নয়)" else "Debt Only (Don't add to Bank/Cash)") }
                    )
                }
            }

            if (txType == TransactionType.ACCOUNT_TRANSFER || txType == TransactionType.SAVINGS_ALLOCATION) {
                AccountDropdown(
                    label = strings.fromAccount,
                    accounts = accounts,
                    selectedId = fromAccountId,
                    onSelect = { fromAccountId = it }
                )
                AccountDropdown(
                    label = strings.toAccount,
                    accounts = accounts,
                    selectedId = toAccountId,
                    onSelect = { toAccountId = it }
                )
            } else if (!(txType == TransactionType.BORROWED && !addBorrowToAccount)) {
                AccountDropdown(
                    label = strings.account,
                    accounts = accounts,
                    selectedId = accountId,
                    onSelect = { accountId = it }
                )
            }

            if (relevantCategories.isNotEmpty()) {
                var expanded by remember { mutableStateOf(false) }
                val selectedCat = relevantCategories.firstOrNull { it.id == categoryId }
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                    OutlinedTextField(
                        value = selectedCat?.let { if (language == AppLanguage.BN) it.nameBn else it.name } ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.category) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        relevantCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(if (language == AppLanguage.BN) cat.nameBn else cat.name) },
                                onClick = {
                                    categoryId = cat.id
                                    userPickedCategory = true
                                    autoMatchedCatName = null
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }

            if (txType == TransactionType.INCOME) {
                OutlinedTextField(
                    value = incomeSource,
                    onValueChange = { incomeSource = it },
                    label = { Text(if (strings.isBn) "আয়ের উৎস / ক্লায়েন্ট (ঐচ্ছিক)" else "Income Source / Client (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (txType in setOf(TransactionType.BORROWED, TransactionType.LENT, TransactionType.DEBT_REPAYMENT, TransactionType.RECEIVABLE_COLLECTION)) {
                OutlinedTextField(
                    value = personName,
                    onValueChange = { personName = it },
                    label = { Text(strings.personName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (people.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        people.forEach { p ->
                            FilterChip(selected = personName.equals(p.name, true), onClick = { personName = p.name }, label = { Text(p.name) })
                        }
                    }
                }
                val matchedDebt = debts.firstOrNull { it.person.name.equals(personName.trim(), ignoreCase = true) }
                if (matchedDebt != null && txType == TransactionType.DEBT_REPAYMENT && matchedDebt.remainingDebtPoisha > 0L) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = evaluatedPoisha == matchedDebt.remainingDebtPoisha,
                            onClick = { amount = MoneyAndDate.poishaToInputString(matchedDebt.remainingDebtPoisha) },
                            label = { Text((if (strings.isBn) "সম্পূর্ণ দেনা: " else "Full Debt: ") + MoneyAndDate.formatPoisha(matchedDebt.remainingDebtPoisha)) }
                        )
                        if (matchedDebt.remainingDebtPoisha >= 200L) {
                            FilterChip(
                                selected = false,
                                onClick = { amount = MoneyAndDate.poishaToInputString(matchedDebt.remainingDebtPoisha / 2L) },
                                label = { Text((if (strings.isBn) "অর্ধেক: " else "Half: ") + MoneyAndDate.formatPoisha(matchedDebt.remainingDebtPoisha / 2L)) }
                            )
                        }
                    }
                }
                if (matchedDebt != null && txType == TransactionType.RECEIVABLE_COLLECTION && matchedDebt.remainingReceivablePoisha > 0L) {
                    FilterChip(
                        selected = evaluatedPoisha == matchedDebt.remainingReceivablePoisha,
                        onClick = { amount = MoneyAndDate.poishaToInputString(matchedDebt.remainingReceivablePoisha) },
                        label = { Text((if (strings.isBn) "সম্পূর্ণ পাওনা: " else "Full Receivable: ") + MoneyAndDate.formatPoisha(matchedDebt.remainingReceivablePoisha)) }
                    )
                }
            }

            if (txType == TransactionType.BORROWED && addBorrowToAccount) {
                OutlinedTextField(
                    value = fundName,
                    onValueChange = { fundName = it },
                    label = { Text(strings.fundName) },
                    placeholder = { Text(if (strings.isBn) "যেমন: জেসমিন লোন ফান্ড" else "e.g. Jasmine Loan Fund") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if ((txType == TransactionType.EXPENSE || txType == TransactionType.DEBT_REPAYMENT) && funds.isNotEmpty()) {
                var fExpanded by remember { mutableStateOf(false) }
                val chosenFund = funds.firstOrNull { it.fund.id == selectedFundId }
                val noFundLabel = if (strings.isBn) "সাধারণ অ্যাকাউন্ট ব্যালেন্স (ফান্ড ছাড়া)" else "General Account Balance (No Fund)"
                val leftWord = if (strings.isBn) "বাকি" else "left"
                ExposedDropdownMenuBox(expanded = fExpanded, onExpandedChange = { fExpanded = !fExpanded }) {
                    OutlinedTextField(
                        value = chosenFund?.let { "${it.fund.name} (${MoneyAndDate.formatPoisha(it.remainingPoisha)} $leftWord)" } ?: noFundLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.optionalFund) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(fExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = fExpanded, onDismissRequest = { fExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(noFundLabel) },
                            onClick = { selectedFundId = null; fundName = ""; fExpanded = false }
                        )
                        funds.filter { it.remainingPoisha > 0L }.forEach { f ->
                            DropdownMenuItem(
                                text = { Text("${f.fund.name} (${MoneyAndDate.formatPoisha(f.remainingPoisha)} $leftWord)") },
                                onClick = { selectedFundId = f.fund.id; fundName = f.fund.name; fExpanded = false }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(strings.notes) },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = attachmentUri,
                onValueChange = { attachmentUri = it },
                label = { Text(if (strings.isBn) "রসিদ রেফারেন্স / নোট (ঐচ্ছিক)" else "Receipt Reference / Note (Optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (evaluatedPoisha != null && editingTransaction == null) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (strings.isBn) "লাইভ হিসাব প্রিভিউ" else "Live Auto-Hisab Preview",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldDeep,
                            fontWeight = FontWeight.Bold
                        )
                        when (txType) {
                            TransactionType.ACCOUNT_TRANSFER, TransactionType.SAVINGS_ALLOCATION -> {
                                val fromAcc = accounts.firstOrNull { it.account.id == fromAccountId }
                                val toAcc = accounts.firstOrNull { it.account.id == toAccountId }
                                if (fromAcc != null) {
                                    Text("${fromAcc.account.name}: ${MoneyAndDate.formatPoisha(fromAcc.currentBalancePoisha)} -> ${MoneyAndDate.formatPoisha(fromAcc.currentBalancePoisha - evaluatedPoisha)}", style = MaterialTheme.typography.bodyMedium)
                                }
                                if (toAcc != null) {
                                    Text("${toAcc.account.name}: ${MoneyAndDate.formatPoisha(toAcc.currentBalancePoisha)} -> ${MoneyAndDate.formatPoisha(toAcc.currentBalancePoisha + evaluatedPoisha)}", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            else -> {
                                val effectiveBorrowDebtOnly = txType == TransactionType.BORROWED && !addBorrowToAccount
                                val acc = accounts.firstOrNull { it.account.id == accountId }
                                val delta = when {
                                    effectiveBorrowDebtOnly -> 0L
                                    txType in setOf(TransactionType.INCOME, TransactionType.BORROWED, TransactionType.RECEIVABLE_COLLECTION, TransactionType.OTHER_DEPOSIT) -> evaluatedPoisha
                                    txType in setOf(TransactionType.EXPENSE, TransactionType.LENT, TransactionType.DEBT_REPAYMENT) -> -evaluatedPoisha
                                    else -> 0L
                                }
                                if (acc != null && !effectiveBorrowDebtOnly) {
                                    Text("${acc.account.name}: ${MoneyAndDate.formatPoisha(acc.currentBalancePoisha)} -> ${MoneyAndDate.formatPoisha(acc.currentBalancePoisha + delta)}", style = MaterialTheme.typography.bodyMedium)
                                } else if (effectiveBorrowDebtOnly) {
                                    Text(
                                        if (strings.isBn) "ব্যাংক ও ক্যাশ ব্যালেন্স অপরিবর্তিত থাকবে" else "Bank & Cash balances stay unchanged",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                val chosenFund = funds.firstOrNull { it.fund.id == selectedFundId }
                                if (chosenFund != null) {
                                    Text("${chosenFund.fund.name}: ${MoneyAndDate.formatPoisha(chosenFund.remainingPoisha)} -> ${MoneyAndDate.formatPoisha(chosenFund.remainingPoisha - evaluatedPoisha)}", style = MaterialTheme.typography.bodyMedium)
                                }
                                val matchedDebt = debts.firstOrNull { it.person.name.equals(personName.trim(), ignoreCase = true) }
                                if (txType == TransactionType.BORROWED && personName.isNotBlank()) {
                                    val beforeDebt = matchedDebt?.remainingDebtPoisha ?: 0L
                                    Text("Debt (${personName.trim()}): ${MoneyAndDate.formatPoisha(beforeDebt)} -> ${MoneyAndDate.formatPoisha(beforeDebt + evaluatedPoisha)}", style = MaterialTheme.typography.bodyMedium)
                                } else if (txType == TransactionType.DEBT_REPAYMENT && matchedDebt != null) {
                                    Text("Debt (${matchedDebt.person.name}): ${MoneyAndDate.formatPoisha(matchedDebt.remainingDebtPoisha)} -> ${MoneyAndDate.formatPoisha(matchedDebt.remainingDebtPoisha - evaluatedPoisha)}", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Button(
                onClick = {
                    val effectiveType = if (txType == TransactionType.BORROWED && !addBorrowToAccount) {
                        TransactionType.OPENING_LIABILITY
                    } else txType
                    val autoFund = if (effectiveType == TransactionType.BORROWED && fundName.isBlank() && personName.isNotBlank()) {
                        "${personName.trim()} Loan Fund"
                    } else if (effectiveType == TransactionType.BORROWED) fundName else ""
                    onSubmit(
                        TransactionRequest(
                            id = editingTransaction?.id,
                            type = effectiveType,
                            amountText = amount,
                            dateDdMmYyyy = dateText,
                            description = description.ifBlank { title },
                            accountId = if (effectiveType == TransactionType.OPENING_LIABILITY) null else accountId,
                            fromAccountId = fromAccountId,
                            toAccountId = toAccountId,
                            categoryId = categoryId,
                            personName = personName,
                            fundName = autoFund,
                            fundId = selectedFundId,
                            incomeSource = incomeSource,
                            notes = notes,
                            attachmentUri = attachmentUri,
                            isOpeningRecord = false
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldDeep)
            ) {
                Text(strings.save, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountDropdown(
    label: String,
    accounts: List<AccountSummary>,
    selectedId: Long?,
    onSelect: (Long) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = accounts.firstOrNull { it.account.id == selectedId }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
            OutlinedTextField(
                value = selected?.let { "${it.account.name} (${MoneyAndDate.formatPoisha(it.currentBalancePoisha)})" } ?: "",
                onValueChange = {},
                readOnly = true,
                label = { Text(label) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                accounts.forEach { acc ->
                    DropdownMenuItem(
                        text = { Text("${acc.account.name} — ${MoneyAndDate.formatPoisha(acc.currentBalancePoisha)}") },
                        onClick = { onSelect(acc.account.id); expanded = false }
                    )
                }
            }
        }
        if (accounts.size > 1) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                accounts.forEach { acc ->
                    FilterChip(
                        selected = acc.account.id == selectedId,
                        onClick = { onSelect(acc.account.id) },
                        label = { Text("${acc.account.name} (${MoneyAndDate.formatPoisha(acc.currentBalancePoisha)})") }
                    )
                }
            }
        }
    }
}

@Composable
fun TransactionsScreen(
    strings: AppStrings,
    transactions: List<TransactionEntity>,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    people: List<PersonEntity>,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (Long) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<TransactionType?>(null) }
    var deleteCandidate by remember { mutableStateOf<TransactionEntity?>(null) }

    val accMap = accounts.associateBy { it.id }
    val catMap = categories.associateBy { it.id }
    val personMap = people.associateBy { it.id }

    val filtered = remember(transactions, searchQuery, selectedType) {
        transactions.filter { tx ->
            val typeOk = selectedType == null || tx.type == selectedType
            val q = searchQuery.trim().lowercase()
            val queryOk = q.isEmpty() ||
                tx.description.lowercase().contains(q) ||
                tx.notes.lowercase().contains(q) ||
                tx.dateDdMmYyyy.contains(q) ||
                (catMap[tx.categoryId]?.name?.lowercase()?.contains(q) == true) ||
                (personMap[tx.personId]?.name?.lowercase()?.contains(q) == true)
            typeOk && queryOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(strings.tabTransactions, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(strings.searchTransactions) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = selectedType == null, onClick = { selectedType = null }, label = { Text(strings.filterAll) })
            listOf(
                TransactionType.INCOME to strings.filterIncome,
                TransactionType.EXPENSE to strings.filterExpense,
                TransactionType.BORROWED to strings.filterBorrowed,
                TransactionType.LENT to strings.filterLent,
                TransactionType.DEBT_REPAYMENT to strings.filterRepaid,
                TransactionType.ACCOUNT_TRANSFER to strings.filterTransfer
            ).forEach { (type, label) ->
                FilterChip(selected = selectedType == type, onClick = { selectedType = type }, label = { Text(label) })
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 72.dp)
        ) {
            if (filtered.isEmpty()) {
                item { Text(strings.emptyTransactions, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(filtered, key = { it.id }) { tx ->
                    TransactionRowCard(
                        tx = tx,
                        accounts = accMap,
                        categories = catMap,
                        people = personMap,
                        strings = strings,
                        onEdit = { onEditTransaction(tx) },
                        onDelete = { deleteCandidate = tx }
                    )
                }
            }
        }
    }

    deleteCandidate?.let { tx ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text(strings.delete) },
            text = { Text(strings.confirmDelete) },
            confirmButton = {
                Button(onClick = {
                    onDeleteTransaction(tx.id)
                    deleteCandidate = null
                }) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text(strings.cancel) }
            }
        )
    }
}
