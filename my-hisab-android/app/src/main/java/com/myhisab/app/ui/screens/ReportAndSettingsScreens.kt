package com.myhisab.app.ui.screens

import android.app.DatePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.myhisab.app.data.ai.GroqAiClient
import com.myhisab.app.data.local.entity.AuditLogEntity
import com.myhisab.app.data.local.entity.CategoryEntity
import com.myhisab.app.data.preferences.UserPrefsState
import com.myhisab.app.domain.engine.AccountingEngine
import com.myhisab.app.domain.engine.DashboardSnapshot
import com.myhisab.app.domain.engine.IntegrityReport
import com.myhisab.app.domain.engine.MoneyAndDate
import com.myhisab.app.domain.engine.PeriodReport
import com.myhisab.app.domain.model.AppLanguage
import com.myhisab.app.domain.model.CategoryType
import com.myhisab.app.domain.model.ThemeMode
import com.myhisab.app.ui.components.DonutBreakdownChartCard
import com.myhisab.app.ui.components.HisabTopBar
import com.myhisab.app.ui.components.MetricCard
import com.myhisab.app.ui.components.MonthSelectorBar
import com.myhisab.app.ui.components.MonthlyIncomeExpenseChartCard
import com.myhisab.app.ui.components.SimpleBarChartCard
import com.myhisab.app.ui.components.formatMonthLabel
import com.myhisab.app.ui.i18n.AppStrings
import com.myhisab.app.ui.theme.DebtAmber
import com.myhisab.app.ui.theme.EmeraldDeep
import com.myhisab.app.ui.theme.EmeraldPrimary
import com.myhisab.app.ui.theme.ExpenseRed
import java.time.LocalDate
import java.time.YearMonth

enum class ReportTab { DAILY, MONTHLY, YEARLY, CUSTOM }

@Composable
fun ReportsScreen(
    strings: AppStrings,
    language: AppLanguage,
    selectedMonth: YearMonth,
    cycleStartDay: Int = 1,
    snapshot: DashboardSnapshot?,
    onSelectMonth: (YearMonth) -> Unit,
    onChangeCycleStartDay: (Int) -> Unit = {},
    loadReport: suspend (LocalDate, LocalDate) -> Result<PeriodReport>,
    onExportCsv: (android.net.Uri, PeriodReport) -> Unit,
    onExportPdf: (android.net.Uri, PeriodReport) -> Unit
) {
    val context = LocalContext.current
    val today = remember { MoneyAndDate.todayDhaka() }
    var activeTab by remember { mutableStateOf(ReportTab.MONTHLY) }
    var selectedYear by remember(selectedMonth) { mutableIntStateOf(selectedMonth.year) }
    var customFrom by remember { mutableStateOf(today.withDayOfMonth(1)) }
    var customTo by remember { mutableStateOf(today) }
    var report by remember { mutableStateOf<PeriodReport?>(null) }

    val (fromDate, toDate) = remember(activeTab, selectedMonth, cycleStartDay, selectedYear, customFrom, customTo, today) {
        when (activeTab) {
            ReportTab.DAILY -> today to today
            ReportTab.MONTHLY -> AccountingEngine.computeCyclePeriod(selectedMonth, cycleStartDay)
            ReportTab.YEARLY -> LocalDate.of(selectedYear, 1, 1) to LocalDate.of(selectedYear, 12, 31)
            ReportTab.CUSTOM -> customFrom to customTo
        }
    }

    LaunchedEffect(fromDate, toDate) {
        loadReport(fromDate, toDate).onSuccess { report = it }
    }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val rep = report
        if (uri != null && rep != null) onExportCsv(uri, rep)
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val rep = report
        if (uri != null && rep != null) onExportPdf(uri, rep)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.reportsTitle, style = MaterialTheme.typography.titleLarge)
        }
        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = activeTab == ReportTab.DAILY, onClick = { activeTab = ReportTab.DAILY }, label = { Text(strings.daily) })
                FilterChip(selected = activeTab == ReportTab.MONTHLY, onClick = { activeTab = ReportTab.MONTHLY }, label = { Text(strings.monthly) })
                FilterChip(selected = activeTab == ReportTab.YEARLY, onClick = { activeTab = ReportTab.YEARLY }, label = { Text(strings.yearly) })
                FilterChip(selected = activeTab == ReportTab.CUSTOM, onClick = { activeTab = ReportTab.CUSTOM }, label = { Text(strings.custom) })
            }
        }

        if (activeTab == ReportTab.MONTHLY) {
            item {
                MonthSelectorBar(
                    selectedMonth = selectedMonth,
                    language = language,
                    onSelectMonth = onSelectMonth,
                    cycleStartDay = cycleStartDay,
                    onChangeCycleStartDay = onChangeCycleStartDay
                )
            }
        }

        if (activeTab == ReportTab.YEARLY) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { selectedYear -= 1 }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous year", tint = EmeraldDeep)
                        }
                        Text(selectedYear.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = EmeraldDeep)
                        IconButton(onClick = { selectedYear += 1 }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next year", tint = EmeraldDeep)
                        }
                    }
                }
            }
        }

        if (activeTab == ReportTab.CUSTOM) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            DatePickerDialog(context, { _, y, m, d -> customFrom = LocalDate.of(y, m + 1, d) }, customFrom.year, customFrom.monthValue - 1, customFrom.dayOfMonth).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text((if (strings.isBn) "শুরু: " else "From: ") + MoneyAndDate.formatDateDdMmYyyy(customFrom)) }
                    OutlinedButton(
                        onClick = {
                            DatePickerDialog(context, { _, y, m, d -> customTo = LocalDate.of(y, m + 1, d) }, customTo.year, customTo.monthValue - 1, customTo.dayOfMonth).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text((if (strings.isBn) "শেষ: " else "To: ") + MoneyAndDate.formatDateDdMmYyyy(customTo)) }
                }
            }
        }

        val rep = report
        if (rep != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val msg = if (activeTab == ReportTab.MONTHLY) {
                        val prevLabel = formatMonthLabel(selectedMonth.minusMonths(1), language)
                        val currLabel = formatMonthLabel(selectedMonth, language)
                        if (language == AppLanguage.BN) {
                            "$prevLabel-এর শেষ জের ${MoneyAndDate.formatPoisha(rep.openingBalancePoisha)} স্বয়ংক্রিয়ভাবে $currLabel-এ যোগ হয়েছে (আয়-খরচ শুধু $currLabel-এর আলাদা হিসাব)।"
                        } else {
                            "Closing balance from $prevLabel (${MoneyAndDate.formatPoisha(rep.openingBalancePoisha)}) carries over into $currLabel. Income & expenses below are for $currLabel only."
                        }
                    } else {
                        if (language == AppLanguage.BN) {
                            "শুরুর জের: ${MoneyAndDate.formatPoisha(rep.openingBalancePoisha)} → শেষ জের: ${MoneyAndDate.formatPoisha(rep.closingBalancePoisha)}"
                        } else {
                            "Opening carry-over: ${MoneyAndDate.formatPoisha(rep.openingBalancePoisha)} → Closing: ${MoneyAndDate.formatPoisha(rep.closingBalancePoisha)}"
                        }
                    }
                    Text(msg, style = MaterialTheme.typography.labelMedium, color = EmeraldDeep, modifier = Modifier.padding(12.dp))
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { pdfLauncher.launch("my-hisab-report-${MoneyAndDate.formatDateDdMmYyyy(toDate)}.pdf") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, null)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.exportPdf)
                    }
                    OutlinedButton(
                        onClick = { csvLauncher.launch("my-hisab-report-${MoneyAndDate.formatDateDdMmYyyy(toDate)}.csv") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, null)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.exportCsv)
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard(if (strings.isBn) "শুরুর ব্যালেন্স" else "Opening Balance", rep.openingBalancePoisha, Modifier.weight(1f))
                        MetricCard(if (strings.isBn) "শেষের ব্যালেন্স" else "Closing Balance", rep.closingBalancePoisha, Modifier.weight(1f), EmeraldDeep)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard(strings.totalIncome, rep.totalIncomePoisha, Modifier.weight(1f), EmeraldDeep)
                        MetricCard(strings.totalExpenses, rep.totalExpensesPoisha, Modifier.weight(1f), ExpenseRed)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard(if (strings.isBn) "নতুন ধার গ্রহণ" else "New Borrowings", rep.newBorrowingsPoisha, Modifier.weight(1f), DebtAmber)
                        MetricCard(if (strings.isBn) "দেনা পরিশোধ" else "Debt Repayments", rep.debtRepaymentsPoisha, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard(if (strings.isBn) "ধার প্রদান" else "Money Lent", rep.moneyLentPoisha, Modifier.weight(1f))
                        MetricCard(if (strings.isBn) "পাওনা আদায়" else "Collected Back", rep.moneyReceivedBackPoisha, Modifier.weight(1f), EmeraldDeep)
                    }
                }
            }
        }

        // All 5 Native Canvas Charts
        if (snapshot != null) {
            item {
                MonthlyIncomeExpenseChartCard(
                    title = if (strings.isBn) "মাসিক আয় বনাম খরচ" else "Monthly Income vs Expense",
                    points = snapshot.monthlyChart,
                    incomeLabel = strings.totalIncome,
                    expenseLabel = strings.totalExpenses
                )
            }
            item {
                SimpleBarChartCard(
                    title = if (strings.isBn) "দৈনিক খরচ (গত ৭ দিন)" else "Daily Spending (Last 7 Days)",
                    slices = snapshot.dailySpendingChart,
                    barColor = ExpenseRed,
                    isBn = strings.isBn
                )
            }
            item {
                DonutBreakdownChartCard(
                    title = if (strings.isBn) "খরচের ক্যাটাগরি বিভাজন" else "Expense Category Breakdown",
                    slices = snapshot.expenseByCategoryChart,
                    isBn = strings.isBn
                )
            }
            item {
                DonutBreakdownChartCard(
                    title = if (strings.isBn) "অ্যাকাউন্ট ব্যালেন্স বিভাজন" else "Account Balance Distribution",
                    slices = snapshot.accountDistributionChart,
                    isBn = strings.isBn
                )
            }
            item {
                SimpleBarChartCard(
                    title = if (strings.isBn) "দেনা-পাওনা সারসংক্ষেপ (ব্যক্তি অনুযায়ী)" else "Debt Overview (Remaining by Person)",
                    slices = snapshot.debtOverviewChart,
                    barColor = EmeraldPrimary,
                    isBn = strings.isBn
                )
            }
        }

        item { Spacer(Modifier.height(64.dp)) }
    }
}

@Composable
fun CategoriesScreen(
    strings: AppStrings,
    categories: List<CategoryEntity>,
    onBack: () -> Unit,
    onCreateCategory: (String, String, CategoryType) -> Unit,
    onUpdateCategory: (Long, String, String) -> Unit,
    onDeleteCategory: (Long) -> Unit
) {
    var showAdd by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<CategoryEntity?>(null) }
    var selectedType by remember { mutableStateOf(CategoryType.EXPENSE) }

    Scaffold(
        topBar = {
            HisabTopBar(strings.categoriesTitle, onBack = onBack) {
                IconButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, contentDescription = "Add category") }
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = selectedType == CategoryType.EXPENSE, onClick = { selectedType = CategoryType.EXPENSE }, label = { Text(strings.filterExpense) })
                    FilterChip(selected = selectedType == CategoryType.INCOME, onClick = { selectedType = CategoryType.INCOME }, label = { Text(strings.filterIncome) })
                }
            }
            items(categories.filter { it.type == selectedType }, key = { it.id }) { cat ->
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
                        Column {
                            Text(if (strings.isBn) cat.nameBn else cat.name, style = MaterialTheme.typography.titleMedium)
                            val typeTag = if (cat.isDefault) (if (strings.isBn) "ডিফল্ট" else "Default") else (if (strings.isBn) "কাস্টম" else "Custom")
                            val secondaryName = if (strings.isBn) cat.name else cat.nameBn
                            Text("$secondaryName • $typeTag", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!cat.isDefault) {
                            Row {
                                IconButton(onClick = { editTarget = cat }) { Icon(Icons.Default.Edit, contentDescription = strings.edit) }
                                IconButton(onClick = { onDeleteCategory(cat.id) }) { Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = ExpenseRed) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd || editTarget != null) {
        val editing = editTarget
        var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
        var nameBn by remember(editing) { mutableStateOf(editing?.nameBn ?: "") }
        AlertDialog(
            onDismissRequest = { showAdd = false; editTarget = null },
            title = {
                Text(
                    if (editing == null) (if (strings.isBn) "নতুন ক্যাটাগরি" else "Add Category")
                    else (if (strings.isBn) "ক্যাটাগরি সম্পাদনা" else "Edit Category")
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (strings.isBn) "নাম (English)" else "Name (English)") }, singleLine = true)
                    OutlinedTextField(value = nameBn, onValueChange = { nameBn = it }, label = { Text(if (strings.isBn) "নাম (বাংলা)" else "Name (বাংলা)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (editing == null) onCreateCategory(name, nameBn, selectedType) else onUpdateCategory(editing.id, name, nameBn)
                    showAdd = false; editTarget = null
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false; editTarget = null }) { Text(strings.cancel) } }
        )
    }
}

@Composable
fun SettingsScreen(
    strings: AppStrings,
    prefsState: UserPrefsState,
    integrityReport: IntegrityReport?,
    auditLogs: List<AuditLogEntity>,
    onBack: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onSetPin: (String) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onBiometricError: (String) -> Unit,
    onLockNow: () -> Unit,
    onVerifyIntegrity: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onOpenBuild: () -> Unit,
    availableGroqModels: List<String> = listOf("openai/gpt-oss-120b", "openai/gpt-oss-20b", "qwen/qwen3.8-27b"),
    onSetAiServerUrl: (String) -> Unit = {},
    onSetGroqApiKey: (String) -> Unit = {},
    onSetGroqModel: (String) -> Unit = {},
    onRefreshGroqModels: () -> Unit = {},
    onResetAllToZero: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showPinDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var serverUrlDraft by remember(prefsState.aiServerUrl) { mutableStateOf(prefsState.aiServerUrl) }
    var groqKeyDraft by remember(prefsState.groqApiKey) { mutableStateOf(prefsState.groqApiKey) }
    var keyCopied by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { HisabTopBar(strings.settingsTitle, onBack = onBack) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = prefsState.language == AppLanguage.EN, onClick = { onLanguageChange(AppLanguage.EN) }, label = { Text("English") })
                    FilterChip(selected = prefsState.language == AppLanguage.BN, onClick = { onLanguageChange(AppLanguage.BN) }, label = { Text("বাংলা") })
                }
            }
            item {
                Text(strings.themeLabel, style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = prefsState.themeMode == ThemeMode.LIGHT, onClick = { onThemeChange(ThemeMode.LIGHT) }, label = { Text(if (strings.isBn) "লাইট" else "Light") })
                    FilterChip(selected = prefsState.themeMode == ThemeMode.DARK, onClick = { onThemeChange(ThemeMode.DARK) }, label = { Text(if (strings.isBn) "ডার্ক" else "Dark") })
                    FilterChip(selected = prefsState.themeMode == ThemeMode.SYSTEM, onClick = { onThemeChange(ThemeMode.SYSTEM) }, label = { Text(if (strings.isBn) "সিস্টেম" else "System") })
                }
            }
            item {
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(strings.securityPinLabel, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (prefsState.pinHash.isEmpty()) (if (strings.isBn) "সেট করা নেই" else "Not configured")
                                    else (if (strings.isBn) "চালু আছে" else "Enabled"),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { showPinDialog = true }) {
                                    Text(
                                        if (prefsState.pinHash.isEmpty()) (if (strings.isBn) "পিন দিন" else "Set PIN")
                                        else (if (strings.isBn) "পরিবর্তন" else "Change")
                                    )
                                }
                                if (prefsState.pinHash.isNotEmpty()) {
                                    TextButton(onClick = { onSetPin("") }) { Text(if (strings.isBn) "বন্ধ" else "Clear") }
                                }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.biometricLabel, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (prefsState.biometricEnabled) {
                                        if (strings.isBn) "চালু আছে (অ্যাপ খোলার সময় ফিঙ্গারপ্রিন্ট চাইবে)" else "Active (verifies fingerprint on open)"
                                    } else {
                                        if (strings.isBn) "ফিঙ্গারপ্রিন্ট চালু করতে ট্যাপ করুন" else "Tap to verify & enable fingerprint"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = prefsState.biometricEnabled,
                                onCheckedChange = { enable ->
                                    if (!enable) {
                                        onToggleBiometric(false)
                                    } else {
                                        BiometricHelper.launch(
                                            context = context,
                                            title = strings.appName,
                                            subtitle = if (strings.isBn) "লক চালু করতে ফিঙ্গারপ্রিন্ট যাচাই করুন" else "Verify fingerprint to enable lock",
                                            negativeButtonText = strings.cancel,
                                            onSuccess = { onToggleBiometric(true) },
                                            onError = onBiometricError
                                        )
                                    }
                                }
                            )
                        }
                        if (prefsState.pinHash.isNotEmpty() || prefsState.biometricEnabled) {
                            OutlinedButton(onClick = onLockNow, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Lock, null)
                                Spacer(Modifier.width(6.dp))
                                Text(strings.lockAppNow)
                            }
                        }
                    }
                }
            }
            item {
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.aiAssistantTitle, style = MaterialTheme.typography.titleMedium, color = EmeraldDeep)
                        Text(
                            strings.aiSetupHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = serverUrlDraft,
                            onValueChange = { serverUrlDraft = it },
                            label = { Text(if (strings.isBn) "AI সার্ভার URL" else "AI Server URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(GroqAiClient.getBuiltInSecretKey()))
                                keyCopied = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when {
                                    keyCopied && strings.isBn -> "গোপন কী কপি হয়েছে ✓ (এখন নিচে Paste করুন)"
                                    keyCopied -> "Hidden Key Copied ✓ (Paste below)"
                                    strings.isBn -> "গোপন কী কপি করুন"
                                    else -> "Copy Hidden Access Key"
                                }
                            )
                        }
                        OutlinedTextField(
                            value = groqKeyDraft,
                            onValueChange = { groqKeyDraft = it },
                            label = { Text(strings.aiApiKeyLabel) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            trailingIcon = {
                                IconButton(onClick = {
                                    clipboard.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }?.let {
                                        groqKeyDraft = it
                                    }
                                }) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = "Paste")
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                onSetAiServerUrl(serverUrlDraft)
                                if (groqKeyDraft != prefsState.groqApiKey) {
                                    onSetGroqApiKey(groqKeyDraft)
                                }
                            }) {
                                Text(strings.aiSaveKeyBtn)
                            }
                            OutlinedButton(onClick = onRefreshGroqModels) {
                                Text(if (strings.isBn) "মডেল রিফ্রেশ" else "Refresh Models")
                            }
                            if (prefsState.groqApiKey.isNotBlank()) {
                                TextButton(onClick = { groqKeyDraft = ""; onSetGroqApiKey("") }) {
                                    Text(if (strings.isBn) "মুছুন" else "Clear", color = ExpenseRed)
                                }
                            }
                        }
                        Text(strings.aiModelLabel, style = MaterialTheme.typography.labelMedium)
                        val displayModels = (availableGroqModels + prefsState.groqModel).distinct()
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            displayModels.forEach { modelId ->
                                FilterChip(
                                    selected = prefsState.groqModel == modelId,
                                    onClick = { onSetGroqModel(modelId) },
                                    label = { Text(modelId) }
                                )
                            }
                        }
                    }
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenCategories, modifier = Modifier.weight(1f)) { Text(strings.categoriesTitle) }
                    OutlinedButton(onClick = onOpenBackupRestore, modifier = Modifier.weight(1f)) { Text(strings.backupRestoreTitle) }
                }
            }
            item {
                OutlinedButton(onClick = onOpenBuild, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Build, null)
                    Spacer(Modifier.width(6.dp))
                    Text("${strings.buildPageTitle} — Gm millat (Anondo)")
                }
            }
            item {
                Button(onClick = onVerifyIntegrity, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.VerifiedUser, null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.verifyIntegrity)
                }
                if (integrityReport != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (strings.isBn) {
                            "ব্যালেন্স ঠিক: ${if (integrityReport.isBalanced) "হ্যাঁ" else "না"} • ডেবিট: ${MoneyAndDate.formatPoisha(integrityReport.totalDebitPoisha)} • ক্রেডিট: ${MoneyAndDate.formatPoisha(integrityReport.totalCreditPoisha)} • এন্ট্রি: ${integrityReport.totalLedgerEntries}"
                        } else {
                            "Balanced: ${integrityReport.isBalanced} • Debits: ${MoneyAndDate.formatPoisha(integrityReport.totalDebitPoisha)} • Credits: ${MoneyAndDate.formatPoisha(integrityReport.totalCreditPoisha)} • Entries: ${integrityReport.totalLedgerEntries}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (integrityReport.isBalanced) EmeraldDeep else ExpenseRed
                    )
                }
            }
            item {
                OutlinedButton(
                    onClick = { showResetDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, ExpenseRed.copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Default.DeleteForever, null, tint = ExpenseRed)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.resetAllZero, color = ExpenseRed)
                }
            }
            item {
                Text(if (strings.isBn) "সাম্প্রতিক অডিট লগ" else "Recent Audit Trail", style = MaterialTheme.typography.titleMedium)
            }
            items(auditLogs.take(15), key = { it.id }) { log ->
                Text("• [${log.action}] ${log.summary}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(strings.resetAllZero) },
            text = { Text(strings.resetAllConfirm) },
            confirmButton = {
                Button(
                    onClick = {
                        onResetAllToZero()
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)
                ) { Text(strings.delete) }
            },
            dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (strings.isBn) "৪-৬ সংখ্যার পিন সেট করুন" else "Set 4-6 Digit PIN") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    label = { Text(strings.enterPin) },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    enabled = newPin.length >= 4,
                    onClick = { onSetPin(newPin); showPinDialog = false }
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
fun BackupRestoreScreen(
    strings: AppStrings,
    onBack: () -> Unit,
    onExportBackup: (android.net.Uri) -> Unit,
    onRestoreBackup: (android.net.Uri) -> Unit,
    onDeleteBackupFile: (android.net.Uri) -> Unit = {},
    onResetAllToZero: () -> Unit = {},
    onLoadDec2026Opening: () -> Unit = {}
) {
    var pendingDeleteBackupUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) onExportBackup(uri)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onRestoreBackup(uri)
    }
    val deleteBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingDeleteBackupUri = uri
    }

    Scaffold(
        topBar = { HisabTopBar(strings.backupRestoreTitle, onBack = onBack) },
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
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (strings.isBn) "১০০% অফলাইন ব্যাকআপ, রিস্টোর ও ডিলেট" else "100% Offline SAF Backup & Delete",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldDeep
                    )
                    Text(
                        if (strings.isBn) {
                            "আপনার সম্পূর্ণ SQLite লেজার JSON ফাইলে ব্যাকআপ নিন, যেকোনো ব্যাকআপ রিস্টোর করুন, স্টোরেজ থেকে পুরনো .json ব্যাকআপ ফাইল ডিলেট করুন, অথবা সব হিসাব ৳0.00-এ রিসেট করুন।"
                        } else {
                            "Export your entire SQLite ledger to JSON, restore from any backup file, delete an old backup JSON file from storage, or reset all data to ৳0.00."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        if (strings.isBn) {
                            "রিস্টোর করার আগে আমার হিসাব ডেবিট == ক্রেডিট সঠিকতা যাচাই করে নেয়, যাতে ভুল বা নষ্ট ফাইল আপনার ডাটা নষ্ট করতে না পারে।"
                        } else {
                            "Before restoring, My Hisab verifies debit == credit balance integrity so corrupted files never overwrite your data."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Button(
                onClick = { exportLauncher.launch("my-hisab-backup-${MoneyAndDate.formatDateDdMmYyyy(MoneyAndDate.todayDhaka())}.json") },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Default.Download, null)
                Spacer(Modifier.width(8.dp))
                Text(strings.exportBackupJson)
            }

            OutlinedButton(
                onClick = { restoreLauncher.launch(arrayOf("application/json", "*/*")) },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Default.Restore, null)
                Spacer(Modifier.width(8.dp))
                Text(strings.restoreBackupJson)
            }

            OutlinedButton(
                onClick = { deleteBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                border = BorderStroke(1.dp, ExpenseRed.copy(alpha = 0.55f))
            ) {
                Icon(Icons.Default.Delete, null, tint = ExpenseRed)
                Spacer(Modifier.width(8.dp))
                Text(strings.deleteBackupFile, color = ExpenseRed)
            }

            Button(
                onClick = { showResetDialog = true },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed, contentColor = Color.White)
            ) {
                Icon(Icons.Default.DeleteForever, null)
                Spacer(Modifier.width(8.dp))
                Text(strings.resetAllZero)
            }

            OutlinedButton(
                onClick = onLoadDec2026Opening,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(strings.startDec2026Btn)
            }
        }
    }

    pendingDeleteBackupUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingDeleteBackupUri = null },
            title = { Text(strings.deleteBackupFile) },
            text = { Text(if (strings.isBn) "সিলেক্ট করা ব্যাকআপ ফাইলটি ডিভাইস স্টোরেজ থেকে ডিলেট করবেন?" else "Delete the selected backup file from your device storage?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteBackupFile(uri)
                        pendingDeleteBackupUri = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)
                ) { Text(strings.delete) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteBackupUri = null }) { Text(strings.cancel) } }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(strings.resetAllZero) },
            text = { Text(strings.resetAllConfirm) },
            confirmButton = {
                Button(
                    onClick = {
                        onResetAllToZero()
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)
                ) { Text(strings.delete) }
            },
            dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
fun BuildInfoScreen(
    strings: AppStrings,
    integrityReport: IntegrityReport?,
    onBack: () -> Unit,
    onVerifyIntegrity: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    fun openLink(url: String) {
        runCatching { uriHandler.openUri(url) }
    }

    Scaffold(
        topBar = { HisabTopBar(strings.buildPageTitle, onBack = onBack) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (strings.isBn) "নির্মাতা ও রক্ষণাবেক্ষণ" else "Built & Maintained By",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldDeep
                        )
                        Text(
                            "Gm millat (Anondo)",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldDeep
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.clickable { openLink("mailto:eng.gmanondo@gmail.com") }
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, tint = EmeraldDeep)
                            Text(
                                "eng.gmanondo@gmail.com",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            if (strings.isBn) "যোগাযোগ ও পোর্টফোলিও" else "Connect & Portfolio",
                            style = MaterialTheme.typography.titleMedium,
                            color = EmeraldDeep
                        )
                        ProfileLinkRow(
                            label = if (strings.isBn) "পোর্টফোলিও" else "Portfolio",
                            displayUrl = "gmanondo.me",
                            onClick = { openLink("https://gmanondo.me") }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        ProfileLinkRow(
                            label = if (strings.isBn) "ফেসবুক" else "Facebook",
                            displayUrl = "facebook.com/user.fakefox",
                            onClick = { openLink("https://www.facebook.com/user.fakefox") }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        ProfileLinkRow(
                            label = if (strings.isBn) "লিঙ্কডইন" else "LinkedIn",
                            displayUrl = "linkedin.com/in/gm-anondo",
                            onClick = { openLink("https://www.linkedin.com/in/gm-anondo") }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        ProfileLinkRow(
                            label = if (strings.isBn) "ইমেইল" else "Email",
                            displayUrl = "eng.gmanondo@gmail.com",
                            onClick = { openLink("mailto:eng.gmanondo@gmail.com") }
                        )
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            if (strings.isBn) "অ্যাপ্লিকেশন বিল্ড বিবরণ" else "Application Build Details",
                            style = MaterialTheme.typography.titleMedium,
                            color = EmeraldDeep
                        )
                        BuildRow(if (strings.isBn) "অ্যাপের নাম" else "App Name", "My Hisab (আমার হিসাব)")
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        BuildRow(if (strings.isBn) "ভার্সন" else "Version", "1.5.6 (Build 13)")
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        BuildRow(if (strings.isBn) "প্যাকেজ আইডি" else "Package ID", "com.myhisab.app")
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        BuildRow(if (strings.isBn) "মুদ্রা ও সময় অঞ্চল" else "Currency & Timezone", "BDT (৳) • Asia/Dhaka\nDD-MM-YYYY")
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        BuildRow(if (strings.isBn) "আর্কিটেকচার" else "Architecture", "Kotlin • Jetpack Compose\nMaterial 3 • MVVM")
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        BuildRow(
                            if (strings.isBn) "স্টোরেজ" else "Storage",
                            if (strings.isBn) "Room SQLite\nপয়সা-নির্ভুল ডাবল-এন্ট্রি" else "Room SQLite\nInteger Poisha Double-Entry"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        BuildRow(
                            if (strings.isBn) "নেটওয়ার্ক অ্যাক্সেস" else "Network Access",
                            if (strings.isBn) "অফলাইন লেজার\n+ স্মার্ট AI (চ্যাট/ভয়েস)" else "Offline Ledger\n+ Smart AI (Chat/Voice)"
                        )
                    }
                }
            }

            item {
                Button(onClick = onVerifyIntegrity, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.VerifiedUser, null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.verifyIntegrity)
                }
                if (integrityReport != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (strings.isBn) {
                            "ব্যালেন্স ঠিক: ${if (integrityReport.isBalanced) "হ্যাঁ" else "না"} • ডেবিট = ${MoneyAndDate.formatPoisha(integrityReport.totalDebitPoisha)} • ক্রেডিট = ${MoneyAndDate.formatPoisha(integrityReport.totalCreditPoisha)}"
                        } else {
                            "Balanced: ${integrityReport.isBalanced} • Debits = ${MoneyAndDate.formatPoisha(integrityReport.totalDebitPoisha)} • Credits = ${MoneyAndDate.formatPoisha(integrityReport.totalCreditPoisha)}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (integrityReport.isBalanced) EmeraldDeep else ExpenseRed
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileLinkRow(label: String, displayUrl: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Language, contentDescription = null, tint = EmeraldDeep)
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(displayUrl, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = EmeraldDeep)
        }
        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open $label", tint = EmeraldDeep)
    }
}

@Composable
private fun BuildRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.58f)
        )
    }
}
