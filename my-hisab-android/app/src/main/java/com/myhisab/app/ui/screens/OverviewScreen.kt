package com.myhisab.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myhisab.app.data.local.entity.AccountEntity
import com.myhisab.app.data.local.entity.CategoryEntity
import com.myhisab.app.data.local.entity.PersonEntity
import com.myhisab.app.data.local.entity.PlannedItemEntity
import com.myhisab.app.data.local.entity.TransactionEntity
import com.myhisab.app.domain.engine.DashboardSnapshot
import com.myhisab.app.domain.engine.MoneyAndDate
import com.myhisab.app.domain.model.AppLanguage
import com.myhisab.app.domain.model.PlannedItemType
import com.myhisab.app.domain.model.PlannedStatus
import com.myhisab.app.domain.model.TransactionType
import com.myhisab.app.ui.components.MetricCard
import com.myhisab.app.ui.components.MonthSelectorBar
import com.myhisab.app.ui.components.TransactionRowCard
import com.myhisab.app.ui.components.formatDateRangeLabel
import com.myhisab.app.ui.components.formatMonthLabel
import com.myhisab.app.ui.i18n.AppStrings
import com.myhisab.app.ui.theme.DebtAmber
import com.myhisab.app.ui.theme.EmeraldDeep
import com.myhisab.app.ui.theme.EmeraldPrimary
import com.myhisab.app.ui.theme.ExpenseRed
import java.time.YearMonth

@Composable
fun OverviewScreen(
    strings: AppStrings,
    language: AppLanguage,
    selectedMonth: YearMonth,
    cycleStartDay: Int = 1,
    snapshot: DashboardSnapshot?,
    recentTransactions: List<TransactionEntity>,
    categories: List<CategoryEntity>,
    people: List<PersonEntity>,
    onSelectMonth: (YearMonth) -> Unit,
    onChangeCycleStartDay: (Int) -> Unit = {},
    onNavigateForm: (TransactionType) -> Unit,
    onNavigateAi: () -> Unit = {},
    onNavigateFunds: () -> Unit,
    onNavigateTransactions: () -> Unit,
    onNavigateCategories: () -> Unit,
    onNavigateBackup: () -> Unit,
    onNavigateSettings: () -> Unit,
    onNavigateBuild: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onExecutePlannedItem: (PlannedItemEntity, Long) -> Unit
) {
    val snap = snapshot ?: return
    val accountsMap = snap.accounts.associate { it.account.id to it.account }
    val catsMap = categories.associateBy { it.id }
    val peopleMap = people.associateBy { it.id }

    var pendingExecuteItem by remember { mutableStateOf<PlannedItemEntity?>(null) }
    var pendingDeleteTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var showHandBreakdown by remember { mutableStateOf(false) }

    val monthStartMs = remember(snap.periodStartDate) { MoneyAndDate.dateToStartMillis(snap.periodStartDate) }
    val monthEndMs = remember(snap.periodEndDate) { MoneyAndDate.dateToEndMillis(snap.periodEndDate) }
    val monthTransactions = remember(recentTransactions, monthStartMs, monthEndMs) {
        recentTransactions.filter { it.occurredAtMillis in monthStartMs..monthEndMs }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(strings.appName, style = MaterialTheme.typography.titleLarge, color = EmeraldDeep)
                    Text("BDT (৳) • Asia/Dhaka", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row {
                    IconButton(onClick = onNavigateAi) { Icon(Icons.Default.AutoAwesome, contentDescription = strings.aiAssistantTitle, tint = EmeraldDeep) }
                    IconButton(onClick = onNavigateCategories) { Icon(Icons.Default.Category, contentDescription = strings.categoriesTitle) }
                    IconButton(onClick = onNavigateBackup) { Icon(Icons.Default.Backup, contentDescription = strings.backupRestoreTitle) }
                    IconButton(onClick = onNavigateBuild) { Icon(Icons.Default.Build, contentDescription = strings.buildPageTitle) }
                    IconButton(onClick = onNavigateSettings) { Icon(Icons.Default.Settings, contentDescription = strings.settingsTitle) }
                }
            }
        }

        // Month Selector + Carry-over Summary
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MonthSelectorBar(
                    selectedMonth = selectedMonth,
                    language = language,
                    onSelectMonth = onSelectMonth,
                    cycleStartDay = cycleStartDay,
                    onChangeCycleStartDay = onChangeCycleStartDay
                )
                val prevMonthLabel = formatMonthLabel(selectedMonth.minusMonths(1), language)
                val rangeLabel = formatDateRangeLabel(snap.periodStartDate, snap.periodEndDate, language)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = if (language == AppLanguage.BN) {
                                "$prevMonthLabel থেকে জের: ${MoneyAndDate.formatPoisha(snap.selectedMonthOpeningBalancePoisha)}  •  পিরিয়ড শেষে: ${MoneyAndDate.formatPoisha(snap.selectedMonthClosingBalancePoisha)}"
                            } else {
                                "Carried from $prevMonthLabel: ${MoneyAndDate.formatPoisha(snap.selectedMonthOpeningBalancePoisha)}  •  Period End: ${MoneyAndDate.formatPoisha(snap.selectedMonthClosingBalancePoisha)}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldDeep
                        )
                        Text(
                            text = if (language == AppLanguage.BN) {
                                "$rangeLabel • আয়: ${MoneyAndDate.formatPoisha(snap.thisMonthIncomePoisha)}  •  খরচ: ${MoneyAndDate.formatPoisha(snap.thisMonthExpensesPoisha)}"
                            } else {
                                "$rangeLabel • Income: ${MoneyAndDate.formatPoisha(snap.thisMonthIncomePoisha)}  •  Expense: ${MoneyAndDate.formatPoisha(snap.thisMonthExpensesPoisha)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Primary Hero Balance Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(EmeraldDeep, EmeraldPrimary)))
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val netAfterDebtsHero = snap.totalAvailableBalancePoisha - snap.outstandingDebtPoisha
                        Text(
                            if (strings.isBn) "মোট ব্যালেন্স (ক্যাশ + ব্যাংক)" else "Total Balance (Cash + Bank)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Text(
                            MoneyAndDate.formatPoisha(snap.totalAvailableBalancePoisha),
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(strings.cashBalance, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                                Text(MoneyAndDate.formatPoisha(snap.cashBalancePoisha), color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                            Column {
                                Text(strings.bankBalance, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                                Text(MoneyAndDate.formatPoisha(snap.bankBalancePoisha), color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(strings.outstandingDebt, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                                Text(MoneyAndDate.formatPoisha(snap.outstandingDebtPoisha), color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Text(
                            if (strings.isBn) {
                                "দেনা বাদে নিজের টাকা: ${MoneyAndDate.formatPoisha(netAfterDebtsHero)}  •  ${strings.netWorth}: ${MoneyAndDate.formatPoisha(snap.netWorthPoisha)}"
                            } else {
                                "After Debts: ${MoneyAndDate.formatPoisha(netAfterDebtsHero)}  •  ${strings.netWorth}: ${MoneyAndDate.formatPoisha(snap.netWorthPoisha)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        // Auto-Calculated Expected In-Hand Balance Card (clean)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, EmeraldDeep.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth().clickable { showHandBreakdown = true }
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.handReconciliationTitle, style = MaterialTheme.typography.titleMedium, color = EmeraldDeep)
                        Text(
                            if (language == AppLanguage.BN) "বিস্তারিত ›" else "Details ›",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldDeep
                        )
                    }
                    val netAfterDebtsPoisha = snap.totalAvailableBalancePoisha - snap.outstandingDebtPoisha
                    val bankAfterDebtPoisha = snap.bankBalancePoisha - snap.outstandingDebtPoisha
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.shouldBeInHand, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                MoneyAndDate.formatPoisha(snap.cashBalancePoisha),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldDeep
                            )
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text(
                                if (strings.isBn) "সব দেনা বাদে নিজের টাকা" else "Own Money (After Debts)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                MoneyAndDate.formatPoisha(netAfterDebtsPoisha),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (netAfterDebtsPoisha >= 0L) EmeraldPrimary else ExpenseRed
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                if (language == AppLanguage.BN) {
                                    "ক্যাশ হিসাব: +${MoneyAndDate.formatPoisha(snap.cashInflowsPoisha)} − ${MoneyAndDate.formatPoisha(snap.cashOutflowsPoisha)} = ${MoneyAndDate.formatPoisha(snap.cashBalancePoisha)}"
                                } else {
                                    "Cash Math: +${MoneyAndDate.formatPoisha(snap.cashInflowsPoisha)} − ${MoneyAndDate.formatPoisha(snap.cashOutflowsPoisha)} = ${MoneyAndDate.formatPoisha(snap.cashBalancePoisha)}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                if (language == AppLanguage.BN) {
                                    "ব্যাংক (${MoneyAndDate.formatPoisha(snap.bankBalancePoisha)}) − দেনা (${MoneyAndDate.formatPoisha(snap.outstandingDebtPoisha)}) = ব্যাংকে বাকি ${MoneyAndDate.formatPoisha(bankAfterDebtPoisha)} • পাওনা সহ নিট: ${MoneyAndDate.formatPoisha(snap.netWorthPoisha)}"
                                } else {
                                    "Bank (${MoneyAndDate.formatPoisha(snap.bankBalancePoisha)}) − Debt (${MoneyAndDate.formatPoisha(snap.outstandingDebtPoisha)}) = Bank left ${MoneyAndDate.formatPoisha(bankAfterDebtPoisha)} • Net Worth: ${MoneyAndDate.formatPoisha(snap.netWorthPoisha)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions Strip
        item {
            Text(strings.quickActions, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(onClick = onNavigateAi, label = { Text(strings.aiQuickChip) }, leadingIcon = { Icon(Icons.Default.AutoAwesome, null, Modifier.size(16.dp), tint = EmeraldDeep) })
                AssistChip(onClick = { onNavigateForm(TransactionType.INCOME) }, label = { Text(strings.addIncome) }, leadingIcon = { Icon(Icons.Default.Add, null, Modifier.size(16.dp)) })
                AssistChip(onClick = { onNavigateForm(TransactionType.EXPENSE) }, label = { Text(strings.addExpense) }, leadingIcon = { Icon(Icons.Default.Add, null, Modifier.size(16.dp)) })
                AssistChip(onClick = { onNavigateForm(TransactionType.OTHER_DEPOSIT) }, label = { Text(strings.addBalanceChip) }, leadingIcon = { Icon(Icons.Default.AccountBalance, null, Modifier.size(16.dp)) })
                AssistChip(onClick = { onNavigateForm(TransactionType.ACCOUNT_TRANSFER) }, label = { Text(strings.transferMoney) }, leadingIcon = { Icon(Icons.Default.SwapHoriz, null, Modifier.size(16.dp)) })
                AssistChip(onClick = { onNavigateForm(TransactionType.BORROWED) }, label = { Text(strings.borrowMoney) }, leadingIcon = { Icon(Icons.Default.AccountBalance, null, Modifier.size(16.dp)) })
                AssistChip(onClick = { onNavigateForm(TransactionType.LENT) }, label = { Text(strings.lendMoney) })
                AssistChip(onClick = { onNavigateForm(TransactionType.DEBT_REPAYMENT) }, label = { Text(strings.repayDebt) })
                AssistChip(onClick = onNavigateFunds, label = { Text(strings.manageFunds) }, leadingIcon = { Icon(Icons.Default.Savings, null, Modifier.size(16.dp)) })
            }
        }

        // All Remaining Dashboard Metrics (Period activity + Period-end debt/receivables)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCard(if (strings.isBn) "আয় (এই পিরিয়ড)" else "Income (Period)", snap.totalIncomePoisha, Modifier.weight(1f), EmeraldDeep)
                    MetricCard(if (strings.isBn) "খরচ (এই পিরিয়ড)" else "Expense (Period)", snap.totalExpensesPoisha, Modifier.weight(1f), ExpenseRed)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCard(if (strings.isBn) "ধার গ্রহণ (এই পিরিয়ড)" else "Borrowed (Period)", snap.totalBorrowedPoisha, Modifier.weight(1f), DebtAmber)
                    MetricCard(if (strings.isBn) "ধার দেওয়া (এই পিরিয়ড)" else "Lent (Period)", snap.totalLentPoisha, Modifier.weight(1f), EmeraldPrimary)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCard(strings.outstandingDebt, snap.outstandingDebtPoisha, Modifier.weight(1f), ExpenseRed)
                    MetricCard(strings.outstandingReceivables, snap.outstandingReceivablesPoisha, Modifier.weight(1f), EmeraldDeep)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCard(
                        strings.thisMonthSavings,
                        snap.thisMonthSavingsPoisha,
                        Modifier.weight(1f),
                        if (snap.thisMonthSavingsPoisha >= 0) EmeraldDeep else ExpenseRed
                    )
                    MetricCard(strings.dailyAverageSpend, snap.dailyAverageExpensePoisha, Modifier.weight(1f), ExpenseRed)
                }
            }
        }

        // Living Budget tracker if present
        if (snap.livingBudgetTotalPoisha > 0L) {
            item {
                val ratio = (snap.livingBudgetSpentPoisha.toFloat() / snap.livingBudgetTotalPoisha.toFloat()).coerceIn(0f, 1f)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.livingBudget, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${MoneyAndDate.formatPoisha(snap.livingBudgetSpentPoisha)} / ${MoneyAndDate.formatPoisha(snap.livingBudgetTotalPoisha)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldDeep
                            )
                        }
                        LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth().height(8.dp))
                    }
                }
            }
        }

        // Funds summary card if any exist
        if (snap.funds.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().clickable { onNavigateFunds() }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.fundsTitle, style = MaterialTheme.typography.titleMedium)
                            Text(strings.viewAll, color = EmeraldDeep, style = MaterialTheme.typography.labelMedium)
                        }
                        snap.funds.forEach { f ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(f.fund.name, style = MaterialTheme.typography.bodyMedium)
                                val leftWord = if (strings.isBn) "বাকি" else "left"
                                Text(
                                    "${MoneyAndDate.formatPoisha(f.remainingPoisha)} $leftWord / ${MoneyAndDate.formatPoisha(f.originalAmountPoisha)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldDeep
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pending Planned Items
        val pendingItems = snap.plannedItems.filter { it.itemType != PlannedItemType.LIVING_BUDGET && it.status == PlannedStatus.PENDING }
        if (pendingItems.isNotEmpty()) {
            item {
                Text(strings.plannedAndOpening, style = MaterialTheme.typography.titleMedium)
            }
            items(pendingItems, key = { it.id }) { item ->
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
                                "${MoneyAndDate.formatPoisha(item.amountPoisha)} • ${item.notes}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { pendingExecuteItem = item }) {
                            Text(strings.executeNow)
                        }
                    }
                }
            }
        }

        // Recent Transactions (for selected period)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${strings.recentTransactions} (${formatDateRangeLabel(snap.periodStartDate, snap.periodEndDate, language)})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onNavigateTransactions) { Text(strings.viewAll) }
            }
        }
        if (monthTransactions.isEmpty()) {
            item {
                Text(strings.emptyTransactions, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            items(monthTransactions.take(6), key = { it.id }) { tx ->
                TransactionRowCard(
                    tx = tx,
                    accounts = accountsMap,
                    categories = catsMap,
                    people = peopleMap,
                    strings = strings,
                    onEdit = { onEditTransaction(tx) },
                    onDelete = { pendingDeleteTx = tx }
                )
            }
        }
        item { Spacer(Modifier.height(64.dp)) }
    }

    pendingExecuteItem?.let { item ->
        val accountList = snap.accounts.map { it.account }
        var chosenAccount by remember(item) { mutableStateOf(accountList.firstOrNull { it.isDefault } ?: accountList.firstOrNull()) }
        AlertDialog(
            onDismissRequest = { pendingExecuteItem = null },
            title = { Text(if (language == AppLanguage.BN) item.titleBn else item.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text((if (strings.isBn) "পরিমাণ: " else "Amount: ") + MoneyAndDate.formatPoisha(item.amountPoisha))
                    Text(if (strings.isBn) "আজ রেকর্ড করার জন্য অ্যাকাউন্ট বাছাই করুন:" else "Select account to record this today:")
                    accountList.forEach { acc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { chosenAccount = acc }
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(acc.name, fontWeight = if (chosenAccount?.id == acc.id) FontWeight.Bold else FontWeight.Normal)
                            if (chosenAccount?.id == acc.id) Text(if (strings.isBn) "নির্বাচিত" else "Selected", color = EmeraldDeep)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val acc = chosenAccount
                    if (acc != null) onExecutePlannedItem(item, acc.id)
                    pendingExecuteItem = null
                }) { Text(strings.executeNow) }
            },
            dismissButton = {
                TextButton(onClick = { pendingExecuteItem = null }) { Text(strings.cancel) }
            }
        )
    }

    pendingDeleteTx?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTx = null },
            title = { Text(strings.delete) },
            text = { Text(strings.confirmDelete) },
            confirmButton = {
                Button(onClick = {
                    onDeleteTransaction(tx.id)
                    pendingDeleteTx = null
                }) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTx = null }) { Text(strings.cancel) }
            }
        )
    }

    if (showHandBreakdown) {
        val ownAfterDebts = snap.totalAvailableBalancePoisha - snap.outstandingDebtPoisha
        val bankAfterDebts = snap.bankBalancePoisha - snap.outstandingDebtPoisha
        AlertDialog(
            onDismissRequest = { showHandBreakdown = false },
            title = { Text(strings.handReconciliationTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BreakdownRow(if (strings.isBn) "মোট ক্যাশ প্রবেশ (+)" else "Cash Inflows (+)", MoneyAndDate.formatPoisha(snap.cashInflowsPoisha))
                    BreakdownRow(if (strings.isBn) "মোট ক্যাশ বাহির (−)" else "Cash Outflows (−)", MoneyAndDate.formatPoisha(snap.cashOutflowsPoisha))
                    HorizontalDivider()
                    BreakdownRow(strings.shouldBeInHand, MoneyAndDate.formatPoisha(snap.cashBalancePoisha), bold = true)
                    BreakdownRow("${strings.bankBalance} (+)", MoneyAndDate.formatPoisha(snap.bankBalancePoisha))
                    BreakdownRow(strings.totalPhysicalBalance, MoneyAndDate.formatPoisha(snap.totalAvailableBalancePoisha), bold = true)
                    BreakdownRow("${strings.outstandingDebt} (−)", MoneyAndDate.formatPoisha(snap.outstandingDebtPoisha))
                    HorizontalDivider()
                    BreakdownRow(
                        if (strings.isBn) "সব দেনা বাদে নিজের টাকা" else "Own Money (After Debts)",
                        MoneyAndDate.formatPoisha(ownAfterDebts),
                        bold = true
                    )
                    BreakdownRow(
                        if (strings.isBn) "• ব্যাংক থেকে দেনা দিলে ব্যাংকে বাকি" else "• Bank left if debts paid from Bank",
                        MoneyAndDate.formatPoisha(bankAfterDebts)
                    )
                    BreakdownRow(
                        if (strings.isBn) "• অব্যবহৃত লোন ফান্ড (দেনার অংশ)" else "• Unspent Loan Funds (inside debt)",
                        MoneyAndDate.formatPoisha(snap.restrictedFundRemainingPoisha)
                    )
                    BreakdownRow("${strings.outstandingReceivables} (+)", MoneyAndDate.formatPoisha(snap.outstandingReceivablesPoisha))
                    HorizontalDivider()
                    BreakdownRow(strings.netWorth, MoneyAndDate.formatPoisha(snap.netWorthPoisha), bold = true)
                }
            },
            confirmButton = {
                Button(onClick = { showHandBreakdown = false }) { Text(if (strings.isBn) "ঠিক আছে" else "OK") }
            }
        )
    }
}

@Composable
private fun BreakdownRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = if (bold) EmeraldDeep else MaterialTheme.colorScheme.onSurface
        )
    }
}
