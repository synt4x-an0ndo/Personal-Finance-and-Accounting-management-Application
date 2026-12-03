package com.myhisab.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.myhisab.app.data.preferences.UserPreferences
import com.myhisab.app.data.preferences.UserPrefsState
import com.myhisab.app.domain.engine.DashboardSnapshot
import com.myhisab.app.domain.engine.MoneyAndDate
import com.myhisab.app.domain.model.AccountType
import com.myhisab.app.domain.model.TransactionType
import com.myhisab.app.ui.components.HisabTopBar
import com.myhisab.app.ui.i18n.AppStrings
import com.myhisab.app.ui.theme.DebtAmber
import com.myhisab.app.ui.theme.EmeraldDeep
import com.myhisab.app.ui.theme.EmeraldPrimary
import com.myhisab.app.ui.theme.ExpenseRed

@Composable
fun HandCalculatorScreen(
    strings: AppStrings,
    snapshot: DashboardSnapshot?,
    prefsState: UserPrefsState,
    onBack: () -> Unit,
    onSaveActualCash: (Long, Map<Int, Int>) -> Unit,
    onClearActualCash: () -> Unit,
    onQuickTransaction: (TransactionType, String, Long?) -> Unit
) {
    val snap = snapshot
    val cashAccountId = snap?.accounts?.firstOrNull { it.account.type == AccountType.CASH }?.account?.id
    val expectedCashPoisha = snap?.cashBalancePoisha ?: 0L

    var expr by remember(prefsState.actualCashInHandPoisha) {
        mutableStateOf(
            prefsState.actualCashInHandPoisha?.let { MoneyAndDate.poishaToCleanInputString(it) } ?: ""
        )
    }
    val noteCounts = remember(prefsState.noteCountsSerialized) {
        mutableStateMapOf<Int, Int>().apply {
            putAll(UserPreferences.decodeNoteCounts(prefsState.noteCountsSerialized))
        }
    }

    val liveCalcPoisha = remember(expr) { MoneyAndDate.tryEvaluatePoishaAllowZero(expr) }
    val noteTotalPoisha = remember(noteCounts.toMap()) {
        UserPreferences.BDT_DENOMINATIONS.sumOf { denom ->
            (noteCounts[denom] ?: 0).toLong() * denom.toLong() * 100L
        }
    }

    // Active actual cash value: saved value, or live calculator/note value if user is editing
    val comparisonActualPoisha = prefsState.actualCashInHandPoisha ?: liveCalcPoisha ?: if (noteTotalPoisha > 0L) noteTotalPoisha else null
    val diffPoisha = comparisonActualPoisha?.let { it - expectedCashPoisha }

    Scaffold(topBar = { HisabTopBar(strings.openCalculator, onBack = onBack) }) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Card 1: হাতে কত আছে vs হাতে থাকার কথা
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, EmeraldDeep.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.handReconciliationTitle, style = MaterialTheme.typography.titleMedium, color = EmeraldDeep)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.shouldBeInHand, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    MoneyAndDate.formatPoisha(expectedCashPoisha),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldDeep
                                )
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text(strings.actualInHand, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    comparisonActualPoisha?.let { MoneyAndDate.formatPoisha(it) } ?: strings.notCountedYet,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (comparisonActualPoisha != null) MaterialTheme.colorScheme.onSurface else DebtAmber
                                )
                            }
                        }

                        if (snap != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "ক্যাশ হিসাব / Cash Math:  +${MoneyAndDate.formatPoisha(snap.cashInflowsPoisha)}  −  ${MoneyAndDate.formatPoisha(snap.cashOutflowsPoisha)}  =  ${MoneyAndDate.formatPoisha(snap.cashBalancePoisha)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        "${strings.bankBalance}: ${MoneyAndDate.formatPoisha(snap.bankBalancePoisha)}  •  ${strings.ownMoneyBalance}: ${MoneyAndDate.formatPoisha(snap.ownMoneyBalancePoisha)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (diffPoisha != null) {
                            val badgeColor = when {
                                diffPoisha == 0L -> EmeraldDeep
                                diffPoisha > 0L -> EmeraldPrimary
                                else -> ExpenseRed
                            }
                            val statusText = when {
                                diffPoisha == 0L -> "${strings.perfectMatch} (৳0.00)"
                                diffPoisha > 0L -> "${MoneyAndDate.formatPoisha(diffPoisha, showPlus = true)} • ${strings.surplusLabel}"
                                else -> "${MoneyAndDate.formatPoisha(diffPoisha)} • ${strings.shortageLabel}"
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = badgeColor.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(strings.differenceLabel, style = MaterialTheme.typography.labelMedium, color = badgeColor)
                                        Text(statusText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = badgeColor)
                                    }
                                    if (diffPoisha == 0L) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = badgeColor)
                                    }
                                }
                            }

                            if (diffPoisha > 0L) {
                                val amtStr = MoneyAndDate.poishaToCleanInputString(diffPoisha)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { onQuickTransaction(TransactionType.INCOME, amtStr, cashAccountId) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("+ Add Surplus as Income")
                                    }
                                    OutlinedButton(
                                        onClick = { onQuickTransaction(TransactionType.OTHER_DEPOSIT, amtStr, cashAccountId) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("+ Add Cash Deposit")
                                    }
                                }
                            } else if (diffPoisha < 0L) {
                                val amtStr = MoneyAndDate.poishaToCleanInputString(-diffPoisha)
                                OutlinedButton(
                                    onClick = { onQuickTransaction(TransactionType.EXPENSE, amtStr, cashAccountId) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Record Missing ${MoneyAndDate.formatPoisha(-diffPoisha)} as Expense")
                                }
                            }
                        }

                        if (prefsState.actualCashInHandPoisha != null) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Saved on ${prefsState.lastCountedDate.ifBlank { "Today" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(onClick = onClearActualCash) { Text("Clear Saved Count") }
                            }
                        }
                    }
                }
            }

            // Card 2: Full Working Calculator (Perfect BigDecimal + % + Parentheses)
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Calculate, contentDescription = null, tint = EmeraldDeep)
                            Text("Smart Accounting Calculator", style = MaterialTheme.typography.titleMedium, color = EmeraldDeep)
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.End) {
                                Text(
                                    expr.ifEmpty { "0" },
                                    style = MaterialTheme.typography.titleLarge,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    liveCalcPoisha?.let { "= ${MoneyAndDate.formatPoisha(it)}" }
                                        ?: if (expr.isEmpty()) "= ৳0.00" else "...",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldDeep,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        CalculatorKeypad(
                            expr = expr,
                            onExprChange = { expr = it },
                            onEquals = {
                                if (liveCalcPoisha != null) {
                                    expr = MoneyAndDate.poishaToCleanInputString(liveCalcPoisha)
                                }
                            }
                        )

                        Button(
                            onClick = {
                                val target = liveCalcPoisha ?: 0L
                                expr = MoneyAndDate.poishaToCleanInputString(target)
                                onSaveActualCash(target, noteCounts.toMap())
                            },
                            enabled = expr.isEmpty() || liveCalcPoisha != null,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldDeep)
                        ) {
                            Text("Save as Actual Cash in Hand (হাতে আছে সেট করুন)")
                        }

                        if (liveCalcPoisha != null && liveCalcPoisha > 0L) {
                            val cleanAmt = MoneyAndDate.poishaToCleanInputString(liveCalcPoisha)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onQuickTransaction(TransactionType.INCOME, cleanAmt, cashAccountId) },
                                    modifier = Modifier.weight(1f)
                                ) { Text("+ Income") }
                                OutlinedButton(
                                    onClick = { onQuickTransaction(TransactionType.EXPENSE, cleanAmt, cashAccountId) },
                                    modifier = Modifier.weight(1f)
                                ) { Text("- Expense") }
                            }
                        }
                    }
                }
            }

            // Card 3: BDT Note & Coin Counter (নোট গণনা)
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("BDT Note Counter (টাকার নোট গুনুন)", style = MaterialTheme.typography.titleMedium, color = EmeraldDeep)
                                Text("Total Counted: ${MoneyAndDate.formatPoisha(noteTotalPoisha)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(onClick = { noteCounts.clear() }) { Text("Reset") }
                        }

                        UserPreferences.BDT_DENOMINATIONS.forEach { denom ->
                            val count = noteCounts[denom] ?: 0
                            val linePoisha = denom.toLong() * count.toLong() * 100L
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "৳$denom",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.width(64.dp)
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = { if (count > 0) noteCounts[denom] = count - 1 },
                                        modifier = Modifier.size(34.dp)
                                    ) { Icon(Icons.Default.Remove, contentDescription = "Decrease") }
                                    Text(
                                        count.toString(),
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.width(34.dp),
                                        textAlign = TextAlign.Center
                                    )
                                    IconButton(
                                        onClick = { noteCounts[denom] = count + 1 },
                                        modifier = Modifier.size(34.dp)
                                    ) { Icon(Icons.Default.Add, contentDescription = "Increase") }
                                }
                                Text(
                                    MoneyAndDate.formatPoisha(linePoisha),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (count > 0) EmeraldDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.width(108.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = {
                                expr = MoneyAndDate.poishaToCleanInputString(noteTotalPoisha)
                                onSaveActualCash(noteTotalPoisha, noteCounts.toMap())
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldDeep)
                        ) {
                            Text("Save Note Count (${MoneyAndDate.formatPoisha(noteTotalPoisha)})")
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(64.dp)) }
        }
    }
}

@Composable
fun CalculatorKeypad(
    expr: String,
    onExprChange: (String) -> Unit,
    onEquals: () -> Unit
) {
    val rows = listOf(
        listOf("C", "(", ")", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "-"),
        listOf("1", "2", "3", "+"),
        listOf("0", "00", ".", "%")
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { key ->
                    val isOp = key in setOf("C", "(", ")", "÷", "×", "-", "+", "%")
                    FilledTonalButton(
                        onClick = {
                            when (key) {
                                "C" -> onExprChange("")
                                else -> onExprChange(expr + key)
                            }
                        },
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = when {
                                key == "C" -> ExpenseRed.copy(alpha = 0.14f)
                                isOp -> EmeraldDeep.copy(alpha = 0.14f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = when {
                                key == "C" -> ExpenseRed
                                isOp -> EmeraldDeep
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    ) {
                        Text(key, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilledTonalButton(
                onClick = { if (expr.isNotEmpty()) onExprChange(expr.dropLast(1)) },
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", modifier = Modifier.size(18.dp))
            }
            Button(
                onClick = onEquals,
                modifier = Modifier.weight(2f).height(46.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldDeep)
            ) {
                Text("=", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
fun CalculatorPadDialog(
    initialExpr: String,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit
) {
    var expr by remember { mutableStateOf(initialExpr) }
    val evaluated = remember(expr) { MoneyAndDate.tryEvaluatePoishaAllowZero(expr) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Calculator") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.End) {
                        Text(expr.ifEmpty { "0" }, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
                        Text(
                            evaluated?.let { "= ${MoneyAndDate.formatPoisha(it)}" } ?: "= ...",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldDeep,
                            textAlign = TextAlign.End
                        )
                    }
                }
                CalculatorKeypad(
                    expr = expr,
                    onExprChange = { expr = it },
                    onEquals = {
                        if (evaluated != null) {
                            expr = MoneyAndDate.poishaToCleanInputString(evaluated)
                        }
                    }
                )
            }
        },
        confirmButton = {
            Button(
                enabled = evaluated != null && evaluated > 0L,
                onClick = {
                    val v = evaluated ?: return@Button
                    onApply(MoneyAndDate.poishaToCleanInputString(v))
                }
            ) { Text("Use Amount") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
