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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.myhisab.app.data.local.entity.AccountEntity
import com.myhisab.app.data.local.entity.CategoryEntity
import com.myhisab.app.data.local.entity.PersonEntity
import com.myhisab.app.data.local.entity.PlannedItemEntity
import com.myhisab.app.data.local.entity.TransactionEntity
import com.myhisab.app.domain.engine.DashboardSnapshot
import com.myhisab.app.domain.engine.DebtPosition
import com.myhisab.app.domain.engine.MoneyAndDate
import com.myhisab.app.domain.model.AppLanguage
import com.myhisab.app.domain.model.PlannedItemType
import com.myhisab.app.domain.model.PlannedStatus
import com.myhisab.app.domain.model.TransactionType
import com.myhisab.app.ui.components.HisabTopBar
import com.myhisab.app.ui.components.MetricCard
import com.myhisab.app.ui.components.TransactionRowCard
import com.myhisab.app.ui.i18n.AppStrings
import com.myhisab.app.ui.theme.DebtAmber
import com.myhisab.app.ui.theme.EmeraldDeep
import com.myhisab.app.ui.theme.ExpenseRed

@Composable
fun DebtsScreen(
    strings: AppStrings,
    language: AppLanguage,
    snapshot: DashboardSnapshot?,
    onPersonClick: (Long) -> Unit,
    onActionForm: (TransactionType, String) -> Unit,
    onExecutePlannedItem: (PlannedItemEntity, Long) -> Unit
) {
    val snap = snapshot ?: return
    var pendingPlanned by remember { mutableStateOf<PlannedItemEntity?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.debtsTitle, style = MaterialTheme.typography.titleLarge)
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricCard(strings.outstandingDebt, snap.outstandingDebtPoisha, Modifier.weight(1f), ExpenseRed)
                MetricCard(strings.outstandingReceivables, snap.outstandingReceivablesPoisha, Modifier.weight(1f), EmeraldDeep)
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onActionForm(TransactionType.BORROWED, "") }, modifier = Modifier.weight(1f)) {
                    Text(strings.borrowMoney)
                }
                OutlinedButton(onClick = { onActionForm(TransactionType.LENT, "") }, modifier = Modifier.weight(1f)) {
                    Text(strings.lendMoney)
                }
                OutlinedButton(onClick = { onActionForm(TransactionType.DEBT_REPAYMENT, "") }, modifier = Modifier.weight(1f)) {
                    Text(if (strings.isBn) "পরিশোধ" else "Repay")
                }
            }
        }

        if (snap.debts.isEmpty()) {
            item {
                Text(
                    if (strings.isBn) "এখনো কোনো ধার, ওপেনিং দেনা বা পাওনা নেই।" else "No borrowings, opening debts, or receivables recorded yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(snap.debts, key = { it.person.id }) { d ->
                DebtPositionCard(d = d, isBn = strings.isBn, onClick = { onPersonClick(d.person.id) })
            }
        }

        val debtPlanned = snap.plannedItems.filter {
            it.itemType == PlannedItemType.EXPECTED_BORROWING || it.itemType == PlannedItemType.PLANNED_REPAYMENT
        }
        if (debtPlanned.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(if (strings.isBn) "পরিকল্পিত ধার ও পরিশোধ" else "Planned Borrowings & Repayments", style = MaterialTheme.typography.titleMedium)
            }
            items(debtPlanned, key = { it.id }) { item ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (language == AppLanguage.BN) item.titleBn else item.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${MoneyAndDate.formatPoisha(item.amountPoisha)} • ${item.status.name} • ${item.notes}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (item.status == PlannedStatus.PENDING) {
                            OutlinedButton(onClick = { pendingPlanned = item }) {
                                Text(strings.executeNow)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }

    pendingPlanned?.let { item ->
        val accountList = snap.accounts.map { it.account }
        var chosenAcc by remember(item) { mutableStateOf(accountList.firstOrNull { it.isDefault } ?: accountList.firstOrNull()) }
        AlertDialog(
            onDismissRequest = { pendingPlanned = null },
            title = { Text(if (language == AppLanguage.BN) item.titleBn else item.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text((if (strings.isBn) "পরিমাণ: " else "Amount: ") + MoneyAndDate.formatPoisha(item.amountPoisha))
                    accountList.forEach { acc ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { chosenAcc = acc }.padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(acc.name, fontWeight = if (chosenAcc?.id == acc.id) FontWeight.Bold else FontWeight.Normal)
                            if (chosenAcc?.id == acc.id) Text(if (strings.isBn) "নির্বাচিত" else "Selected", color = EmeraldDeep)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    chosenAcc?.let { onExecutePlannedItem(item, it.id) }
                    pendingPlanned = null
                }) { Text(strings.executeNow) }
            },
            dismissButton = { TextButton(onClick = { pendingPlanned = null }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun DebtPositionCard(d: DebtPosition, isBn: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(d.person.name, style = MaterialTheme.typography.titleMedium)
                if (d.latestBorrowingDate.isNotEmpty()) {
                    Text(d.latestBorrowingDate, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (d.totalDebtOriginalPoisha > 0L) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text((if (isBn) "ধার: " else "Borrowed / Debt: ") + MoneyAndDate.formatPoisha(d.totalDebtOriginalPoisha), style = MaterialTheme.typography.bodyMedium)
                    Text((if (isBn) "পরিশোধ: " else "Repaid: ") + MoneyAndDate.formatPoisha(d.debtRepaidPoisha), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        (if (isBn) "বাকি দেনা: " else "Owe: ") + MoneyAndDate.formatPoisha(d.remainingDebtPoisha),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (d.remainingDebtPoisha > 0L) ExpenseRed else EmeraldDeep
                    )
                }
            }
            if (d.totalLentPoisha > 0L) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text((if (isBn) "ধার দেওয়া: " else "Lent: ") + MoneyAndDate.formatPoisha(d.totalLentPoisha), style = MaterialTheme.typography.bodyMedium)
                    Text((if (isBn) "আদায়: " else "Collected: ") + MoneyAndDate.formatPoisha(d.receivableCollectedPoisha), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        (if (isBn) "পাওনা: " else "Receivable: ") + MoneyAndDate.formatPoisha(d.remainingReceivablePoisha),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = DebtAmber
                    )
                }
            }
            if (d.fundNames.isNotEmpty()) {
                Text((if (isBn) "লোন ফান্ড: " else "Loan Funds: ") + d.fundNames.joinToString(", "), style = MaterialTheme.typography.labelMedium, color = EmeraldDeep)
            }
        }
    }
}

@Composable
fun DebtDetailsScreen(
    strings: AppStrings,
    personId: Long,
    snapshot: DashboardSnapshot?,
    transactions: List<TransactionEntity>,
    categories: List<CategoryEntity>,
    people: List<PersonEntity>,
    onBack: () -> Unit,
    onRepay: (String) -> Unit,
    onCollect: (String) -> Unit
) {
    val snap = snapshot ?: return
    val pos = snap.debts.firstOrNull { it.person.id == personId }
    val accMap = snap.accounts.associate { it.account.id to it.account }
    val catMap = categories.associateBy { it.id }
    val personMap = people.associateBy { it.id }
    val personTxs = transactions.filter { it.personId == personId }

    Scaffold(
        topBar = { HisabTopBar(pos?.person?.name ?: (if (strings.isBn) "দেনা-পাওনার বিবরণ" else "Debt Details"), onBack = onBack) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (pos != null) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard(if (strings.isBn) "বকেয়া দেনা" else "Remaining Debt", pos.remainingDebtPoisha, Modifier.weight(1f), ExpenseRed)
                        MetricCard(if (strings.isBn) "বকেয়া পাওনা" else "Remaining Receivable", pos.remainingReceivablePoisha, Modifier.weight(1f), EmeraldDeep)
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (pos.remainingDebtPoisha > 0L) {
                            Button(onClick = { onRepay(pos.person.name) }, modifier = Modifier.weight(1f)) {
                                Text(if (strings.isBn) "${pos.person.name}-কে পরিশোধ" else "Repay ${pos.person.name}")
                            }
                        }
                        if (pos.remainingReceivablePoisha > 0L) {
                            OutlinedButton(onClick = { onCollect(pos.person.name) }, modifier = Modifier.weight(1f)) {
                                Text(if (strings.isBn) "${pos.person.name} থেকে আদায়" else "Collect from ${pos.person.name}")
                            }
                        }
                    }
                }
            }
            items(personTxs, key = { it.id }) { tx ->
                TransactionRowCard(tx = tx, accounts = accMap, categories = catMap, people = personMap, strings = strings)
            }
        }
    }
}
