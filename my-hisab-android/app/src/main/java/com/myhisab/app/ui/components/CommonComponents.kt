package com.myhisab.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.myhisab.app.data.local.entity.AccountEntity
import com.myhisab.app.data.local.entity.CategoryEntity
import com.myhisab.app.data.local.entity.PersonEntity
import com.myhisab.app.data.local.entity.TransactionEntity
import com.myhisab.app.domain.engine.AccountingEngine
import com.myhisab.app.domain.engine.MoneyAndDate
import com.myhisab.app.domain.model.AppLanguage
import com.myhisab.app.domain.model.TransactionType
import com.myhisab.app.ui.i18n.AppStrings
import com.myhisab.app.ui.theme.DebtAmber
import com.myhisab.app.ui.theme.EmeraldDeep
import com.myhisab.app.ui.theme.ExpenseRed
import com.myhisab.app.ui.theme.TransferBlue
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HisabTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    TopAppBar(
        title = { Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        },
        actions = { actions() },
        windowInsets = WindowInsets(0, 0, 0, 0),
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

@Composable
fun MetricCard(
    label: String,
    valuePoisha: Long,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    subtitle: String? = null
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = MoneyAndDate.formatPoisha(valuePoisha),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun TransactionRowCard(
    tx: TransactionEntity,
    accounts: Map<Long, AccountEntity>,
    categories: Map<Long, CategoryEntity>,
    people: Map<Long, PersonEntity>,
    strings: AppStrings? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val isBn = strings?.isBn == true
    val (badgeColor, icon) = when (tx.type) {
        TransactionType.INCOME, TransactionType.OPENING_BALANCE, TransactionType.OTHER_DEPOSIT, TransactionType.RECEIVABLE_COLLECTION ->
            EmeraldDeep to Icons.Default.ArrowDownward
        TransactionType.EXPENSE, TransactionType.DEBT_REPAYMENT ->
            ExpenseRed to Icons.Default.ArrowUpward
        TransactionType.BORROWED, TransactionType.OPENING_LIABILITY, TransactionType.LENT ->
            DebtAmber to Icons.Default.SwapHoriz
        TransactionType.ACCOUNT_TRANSFER, TransactionType.SAVINGS_ALLOCATION ->
            TransferBlue to Icons.Default.SwapHoriz
    }

    val subParts = buildList {
        add(tx.dateDdMmYyyy)
        if (tx.type == TransactionType.ACCOUNT_TRANSFER) {
            add("${accounts[tx.fromAccountId]?.name ?: "?"} -> ${accounts[tx.toAccountId]?.name ?: "?"}")
        } else {
            tx.accountId?.let { accounts[it]?.name }?.let { add(it) }
        }
        tx.categoryId?.let { categories[it] }?.let { add(if (isBn) it.nameBn else it.name) }
        tx.personId?.let { people[it]?.name }?.let { add(it) }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onEdit != null && !tx.isOpeningRecord) Modifier.clickable { onEdit() } else Modifier),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier.size(38.dp),
                shape = RoundedCornerShape(10.dp),
                color = badgeColor.copy(alpha = 0.12f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = badgeColor, modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(tx.description, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    subParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = MoneyAndDate.formatPoisha(tx.amountPoisha),
                    style = MaterialTheme.typography.titleMedium,
                    color = badgeColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = strings?.txTypeLabel(tx.type) ?: tx.type.name.replace("_", " "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if ((onEdit != null && !tx.isOpeningRecord) || onDelete != null) {
                Row {
                    if (onEdit != null && !tx.isOpeningRecord) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp))
                        }
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ExpenseRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

private val BN_MONTHS = listOf(
    "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
    "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
)

private val BN_MONTHS_SHORT = listOf(
    "জানু", "ফেব্রু", "মার্চ", "এপ্রি", "মে", "জুন",
    "জুলা", "আগ", "সেপ্টে", "অক্টো", "নভে", "ডিসে"
)

fun formatMonthLabel(ym: YearMonth, language: AppLanguage): String {
    return if (language == AppLanguage.BN) {
        "${BN_MONTHS[ym.monthValue - 1]} ${ym.year}"
    } else {
        "${ym.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${ym.year}"
    }
}

fun formatShortDateLabel(date: LocalDate, language: AppLanguage): String {
    return if (language == AppLanguage.BN) {
        "${date.dayOfMonth} ${BN_MONTHS_SHORT[date.monthValue - 1]} ${date.year}"
    } else {
        "${date.dayOfMonth} ${date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} ${date.year}"
    }
}

fun formatDateRangeLabel(start: LocalDate, end: LocalDate, language: AppLanguage): String {
    return "${formatShortDateLabel(start, language)} – ${formatShortDateLabel(end, language)}"
}

@Composable
fun MonthSelectorBar(
    selectedMonth: YearMonth,
    language: AppLanguage,
    onSelectMonth: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
    cycleStartDay: Int = 1,
    onChangeCycleStartDay: ((Int) -> Unit)? = null
) {
    var showPicker by remember { mutableStateOf(false) }
    val (periodStart, periodEnd) = remember(selectedMonth, cycleStartDay) {
        AccountingEngine.computeCyclePeriod(selectedMonth, cycleStartDay)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onSelectMonth(selectedMonth.minusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month", tint = EmeraldDeep)
                }
                Column(
                    modifier = Modifier
                        .clickable { showPicker = true }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = EmeraldDeep, modifier = Modifier.size(18.dp))
                        Text(
                            text = formatMonthLabel(selectedMonth, language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldDeep
                        )
                    }
                    Text(
                        text = if (onChangeCycleStartDay != null) {
                            if (language == AppLanguage.BN) {
                                "${formatDateRangeLabel(periodStart, periodEnd, language)} • শুরুর দিন: ${cycleStartDay} ▾"
                            } else {
                                "${formatDateRangeLabel(periodStart, periodEnd, language)} • Day $cycleStartDay ▾"
                            }
                        } else {
                            formatDateRangeLabel(periodStart, periodEnd, language)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { onSelectMonth(selectedMonth.plusMonths(1)) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month", tint = EmeraldDeep)
                }
            }
        }
    }

    if (showPicker) {
        var pickerYear by remember(selectedMonth) { mutableIntStateOf(selectedMonth.year) }
        var draftStartDay by remember(cycleStartDay) { mutableIntStateOf(cycleStartDay.coerceIn(1, 31)) }
        val previewRange = remember(selectedMonth, draftStartDay) {
            AccountingEngine.computeCyclePeriod(selectedMonth, draftStartDay)
        }
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { pickerYear -= 1 }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous year")
                    }
                    Text(
                        pickerYear.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldDeep
                    )
                    IconButton(onClick = { pickerYear += 1 }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next year")
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (0 until 4).forEach { rowIdx ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            (1..3).forEach { colIdx ->
                                val monthNum = rowIdx * 3 + colIdx
                                val ym = YearMonth.of(pickerYear, monthNum)
                                val shortLabel = if (language == AppLanguage.BN) {
                                    BN_MONTHS[monthNum - 1].take(4)
                                } else {
                                    Month.of(monthNum).getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                                }
                                FilterChip(
                                    selected = ym == selectedMonth,
                                    onClick = {
                                        onSelectMonth(ym)
                                        onChangeCycleStartDay?.invoke(draftStartDay)
                                        showPicker = false
                                    },
                                    label = { Text(shortLabel, maxLines = 1) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (onChangeCycleStartDay != null) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        Text(
                            text = if (language == AppLanguage.BN) {
                                "মাসের হিসাব শুরুর তারিখ: প্রতি মাসের $draftStartDay তারিখ"
                            } else {
                                "Monthly cycle starts on day $draftStartDay"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = EmeraldDeep
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(1, 3, 5, 10, 15, 20, 25).forEach { presetDay ->
                                FilterChip(
                                    selected = draftStartDay == presetDay,
                                    onClick = { draftStartDay = presetDay },
                                    label = { Text(if (language == AppLanguage.BN) "$presetDay তাং" else "Day $presetDay") }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { if (draftStartDay > 1) draftStartDay -= 1 },
                                enabled = draftStartDay > 1
                            ) { Text("-1") }
                            Text(
                                text = formatDateRangeLabel(previewRange.first, previewRange.second, language),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = { if (draftStartDay < 31) draftStartDay += 1 },
                                enabled = draftStartDay < 31
                            ) { Text("+1") }
                        }
                        Button(
                            onClick = {
                                onChangeCycleStartDay(draftStartDay)
                                showPicker = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (language == AppLanguage.BN) "এই তারিখ থেকে হিসাব চালু করুন" else "Apply Start Day $draftStartDay")
                        }
                    }
                }
            },
            confirmButton = {
                val todayYm = YearMonth.from(MoneyAndDate.todayDhaka())
                TextButton(onClick = {
                    onSelectMonth(todayYm)
                    onChangeCycleStartDay?.invoke(draftStartDay)
                    showPicker = false
                }) {
                    Text(if (language == AppLanguage.BN) "চলতি মাস" else "Current Month")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text(if (language == AppLanguage.BN) "বন্ধ" else "Close")
                }
            }
        )
    }
}
