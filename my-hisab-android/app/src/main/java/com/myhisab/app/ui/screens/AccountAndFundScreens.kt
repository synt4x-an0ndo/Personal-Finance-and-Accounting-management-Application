package com.myhisab.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.myhisab.app.data.local.entity.AccountEntity
import com.myhisab.app.data.local.entity.CategoryEntity
import com.myhisab.app.data.local.entity.PersonEntity
import com.myhisab.app.data.local.entity.TransactionEntity
import com.myhisab.app.domain.engine.AccountSummary
import com.myhisab.app.domain.engine.FundSummary
import com.myhisab.app.domain.engine.MoneyAndDate
import com.myhisab.app.domain.model.AccountType
import com.myhisab.app.domain.model.TransactionType
import com.myhisab.app.ui.components.HisabTopBar
import com.myhisab.app.ui.components.TransactionRowCard
import com.myhisab.app.ui.i18n.AppStrings
import com.myhisab.app.ui.theme.EmeraldDeep
import com.myhisab.app.ui.theme.ExpenseRed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    strings: AppStrings,
    accounts: List<AccountSummary>,
    funds: List<FundSummary>,
    onAccountClick: (Long) -> Unit,
    onTransferClick: () -> Unit,
    onFundsClick: () -> Unit,
    onCreateAccount: (String, AccountType, String, Boolean) -> Unit,
    onUpdateAccount: (Long, String, AccountType, Boolean) -> Unit,
    onDeleteAccount: (Long) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<AccountEntity?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.accountsTitle, style = MaterialTheme.typography.titleLarge)
                Button(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(strings.addAccount)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onTransferClick, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.transferMoney)
                }
                OutlinedButton(onClick = onFundsClick, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Savings, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("${strings.manageFunds} (${funds.size})")
                }
            }
        }

        items(accounts, key = { it.account.id }) { summary ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onAccountClick(summary.account.id) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(summary.account.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            buildString {
                                append(summary.account.type.name)
                                if (summary.account.isDefault) append(if (strings.isBn) " • ডিফল্ট" else " • Default")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        MoneyAndDate.formatPoisha(summary.currentBalancePoisha),
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldDeep,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { editTarget = summary.account }) {
                        Icon(Icons.Default.Edit, contentDescription = strings.edit)
                    }
                    IconButton(onClick = { onDeleteAccount(summary.account.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = ExpenseRed)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }

    if (showCreateDialog || editTarget != null) {
        val editing = editTarget
        var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
        var type by remember(editing) { mutableStateOf(editing?.type ?: AccountType.BANK) }
        var opening by remember(editing) { mutableStateOf("0") }
        var makeDefault by remember(editing) { mutableStateOf(editing?.isDefault ?: false) }
        var typeExpanded by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false; editTarget = null },
            title = { Text(if (editing == null) strings.addAccount else strings.editAccount) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(strings.accountName) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = !typeExpanded }) {
                        OutlinedTextField(
                            value = type.name,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(strings.accountType) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(typeExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                            AccountType.entries.forEach { t ->
                                DropdownMenuItem(text = { Text(t.name) }, onClick = { type = t; typeExpanded = false })
                            }
                        }
                    }
                    if (editing == null) {
                        OutlinedTextField(
                            value = opening,
                            onValueChange = { opening = it },
                            label = { Text(strings.openingBalance) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = makeDefault, onCheckedChange = { makeDefault = it })
                        Text(strings.setAsDefaultAccount)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (editing == null) {
                        onCreateAccount(name, type, opening, makeDefault)
                    } else {
                        onUpdateAccount(editing.id, name, type, makeDefault)
                    }
                    showCreateDialog = false
                    editTarget = null
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false; editTarget = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
fun AccountDetailsScreen(
    strings: AppStrings,
    accountId: Long,
    accounts: List<AccountSummary>,
    transactions: List<TransactionEntity>,
    categories: List<CategoryEntity>,
    people: List<PersonEntity>,
    onBack: () -> Unit,
    onAddTransaction: (TransactionType) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit
) {
    val summary = accounts.firstOrNull { it.account.id == accountId }
    val accMap = accounts.associate { it.account.id to it.account }
    val catMap = categories.associateBy { it.id }
    val personMap = people.associateBy { it.id }
    val filteredTxs = transactions.filter { it.accountId == accountId || it.fromAccountId == accountId || it.toAccountId == accountId }

    Scaffold(
        topBar = { HisabTopBar(summary?.account?.name ?: (if (strings.isBn) "অ্যাকাউন্ট বিবরণ" else "Account Details"), onBack = onBack) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (summary != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(summary.account.type.name, style = MaterialTheme.typography.labelMedium, color = EmeraldDeep)
                            Spacer(Modifier.height(4.dp))
                            Text(MoneyAndDate.formatPoisha(summary.currentBalancePoisha), style = MaterialTheme.typography.headlineMedium, color = EmeraldDeep)
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onAddTransaction(TransactionType.INCOME) }, modifier = Modifier.weight(1f)) { Text(strings.filterIncome) }
                        OutlinedButton(onClick = { onAddTransaction(TransactionType.EXPENSE) }, modifier = Modifier.weight(1f)) { Text(strings.filterExpense) }
                        OutlinedButton(onClick = { onAddTransaction(TransactionType.ACCOUNT_TRANSFER) }, modifier = Modifier.weight(1f)) { Text(strings.filterTransfer) }
                    }
                }
            }
            items(filteredTxs, key = { it.id }) { tx ->
                TransactionRowCard(
                    tx = tx,
                    accounts = accMap,
                    categories = catMap,
                    people = personMap,
                    strings = strings,
                    onEdit = { onEditTransaction(tx) }
                )
            }
        }
    }
}

@Composable
fun FundsScreen(
    strings: AppStrings,
    funds: List<FundSummary>,
    transactions: List<TransactionEntity>,
    accounts: List<AccountSummary>,
    categories: List<CategoryEntity>,
    people: List<PersonEntity>,
    onBack: () -> Unit,
    onSpendFromFund: () -> Unit
) {
    val accMap = accounts.associate { it.account.id to it.account }
    val catMap = categories.associateBy { it.id }
    val personMap = people.associateBy { it.id }

    Scaffold(
        topBar = { HisabTopBar(strings.fundsTitle, onBack = onBack) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (funds.isEmpty()) {
                item {
                    Text(
                        if (strings.isBn) {
                            "এখনো কোনো লোন ফান্ড নেই। যখন আপনি ধার নেবেন, তখন অবশিষ্ট টাকা ট্র্যাক করতে স্বয়ংক্রিয়ভাবে একটি লোন ফান্ড তৈরি হবে।"
                        } else {
                            "No loan or restricted funds yet. When you record a borrowing, a dedicated Loan Fund is created automatically to track its unspent balance."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(funds, key = { it.fund.id }) { f ->
                    val ratio = if (f.originalAmountPoisha > 0) (f.remainingPoisha.toFloat() / f.originalAmountPoisha.toFloat()).coerceIn(0f, 1f) else 0f
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(f.fund.name, style = MaterialTheme.typography.titleMedium, color = EmeraldDeep)
                                if (f.sourcePersonName.isNotEmpty()) {
                                    Text((if (strings.isBn) "দাতা: " else "From: ") + f.sourcePersonName, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth().height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text((if (strings.isBn) "মোট: " else "Original: ") + MoneyAndDate.formatPoisha(f.originalAmountPoisha), style = MaterialTheme.typography.bodyMedium)
                                Text((if (strings.isBn) "খরচ: " else "Spent: ") + MoneyAndDate.formatPoisha(f.spentPoisha), style = MaterialTheme.typography.bodyMedium, color = ExpenseRed)
                                Text((if (strings.isBn) "বাকি: " else "Remaining: ") + MoneyAndDate.formatPoisha(f.remainingPoisha), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = EmeraldDeep)
                            }
                            val fundTxs = transactions.filter { it.fundId == f.fund.id }
                            if (fundTxs.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                fundTxs.forEach { tx ->
                                    TransactionRowCard(tx = tx, accounts = accMap, categories = catMap, people = personMap, strings = strings)
                                }
                            }
                            if (f.remainingPoisha > 0L) {
                                OutlinedButton(onClick = onSpendFromFund, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (strings.isBn) "${f.fund.name} থেকে খরচ লিখুন" else "Record Expense from ${f.fund.name}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
