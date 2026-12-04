package com.myhisab.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.myhisab.app.domain.model.TransactionType
import com.myhisab.app.ui.i18n.stringsFor
import com.myhisab.app.ui.screens.AccountDetailsScreen
import com.myhisab.app.ui.screens.AccountsScreen
import com.myhisab.app.ui.screens.AddTransactionHubScreen
import com.myhisab.app.ui.screens.AiAssistantScreen
import com.myhisab.app.ui.screens.AppLockScreen
import com.myhisab.app.ui.screens.BackupRestoreScreen
import com.myhisab.app.ui.screens.BuildInfoScreen
import com.myhisab.app.ui.screens.CategoriesScreen
import com.myhisab.app.ui.screens.DebtDetailsScreen
import com.myhisab.app.ui.screens.DebtsScreen
import com.myhisab.app.ui.screens.FundsScreen
import com.myhisab.app.ui.screens.OnboardingScreen
import com.myhisab.app.ui.screens.OverviewScreen
import com.myhisab.app.ui.screens.ReportsScreen
import com.myhisab.app.ui.screens.SettingsScreen
import com.myhisab.app.ui.screens.SplashScreen
import com.myhisab.app.ui.screens.TransactionFormScreen
import com.myhisab.app.ui.screens.TransactionsScreen
import com.myhisab.app.ui.theme.EmeraldDeep
import com.myhisab.app.ui.theme.MyHisabTheme
import com.myhisab.app.ui.viewmodel.HisabViewModel

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: HisabViewModel = viewModel()
            MyHisabRoot(vm)
        }
    }
}

@Composable
private fun MyHisabRoot(vm: HisabViewModel) {
    val prefsState by vm.prefsState.collectAsStateWithLifecycle()
    val selectedMonth by vm.selectedMonth.collectAsStateWithLifecycle()
    val dashboard by vm.dashboard.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val people by vm.people.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
    val statusMsg by vm.statusMessage.collectAsStateWithLifecycle()
    val isUnlocked by vm.isUnlocked.collectAsStateWithLifecycle()
    val integrity by vm.integrityReport.collectAsStateWithLifecycle()
    val aiMessages by vm.aiMessages.collectAsStateWithLifecycle()
    val aiBusy by vm.aiBusy.collectAsStateWithLifecycle()
    val availableGroqModels by vm.availableGroqModels.collectAsStateWithLifecycle()

    val strings = stringsFor(prefsState.language)
    val snackbarHostState = remember { SnackbarHostState() }
    var splashFinished by remember { mutableStateOf(false) }

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearStatus()
        }
    }

    MyHisabTheme(themeMode = prefsState.themeMode) {
        if (!splashFinished) {
            SplashScreen(strings = strings, onDone = { splashFinished = true })
            return@MyHisabTheme
        }

        val hasLock = prefsState.pinHash.isNotEmpty() || prefsState.biometricEnabled
        if (hasLock && !isUnlocked) {
            AppLockScreen(
                strings = strings,
                hasPin = prefsState.pinHash.isNotEmpty(),
                biometricEnabled = prefsState.biometricEnabled,
                onVerifyPin = vm::verifyAndUnlock,
                onBiometricSuccess = vm::unlock
            )
            return@MyHisabTheme
        }

        if (!prefsState.onboardingCompleted) {
            OnboardingScreen(
                strings = strings,
                language = prefsState.language,
                onLanguageChange = vm::setLanguage,
                onStartClean = vm::completeOnboardingClean,
                onStartDec2026 = vm::completeOnboardingDec2026
            )
            return@MyHisabTheme
        }

        val navController = rememberNavController()
        val backEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backEntry?.destination?.route ?: "overview"
        val bottomRoutes = setOf("overview", "transactions", "accounts", "reports", "debts")
        val showBottomBar = currentRoute in bottomRoutes

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (showBottomBar) {
                    FloatingActionButton(
                        onClick = { navController.navigate("add_hub") },
                        containerColor = EmeraldDeep,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add")
                    }
                }
            },
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar {
                        val tabs = listOf(
                            Triple("overview", strings.tabOverview, Icons.Default.Dashboard),
                            Triple("transactions", strings.tabTransactions, Icons.AutoMirrored.Filled.ReceiptLong),
                            Triple("accounts", strings.tabAccounts, Icons.Default.AccountBalance),
                            Triple("reports", strings.tabReports, Icons.Default.Assessment),
                            Triple("debts", strings.tabDebts, Icons.Default.Handshake)
                        )
                        tabs.forEach { (route, label, icon) ->
                            NavigationBarItem(
                                selected = currentRoute == route,
                                onClick = {
                                    navController.navigate(route) {
                                        popUpTo("overview") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
            }
        ) { pad ->
            Box(modifier = Modifier.padding(pad)) {
                NavHost(navController = navController, startDestination = "overview") {
                    composable("overview") {
                        OverviewScreen(
                            strings = strings,
                            language = prefsState.language,
                            selectedMonth = selectedMonth,
                            cycleStartDay = prefsState.cycleStartDay,
                            snapshot = dashboard,
                            recentTransactions = transactions,
                            categories = categories,
                            people = people,
                            onSelectMonth = vm::setSelectedMonth,
                            onChangeCycleStartDay = vm::setCycleStartDay,
                            onNavigateForm = { type -> navController.navigate("form/${type.name}?txId=-1&person=&amount=&accountId=-1") },
                            onNavigateAi = { navController.navigate("ai") },
                            onNavigateFunds = { navController.navigate("funds") },
                            onNavigateTransactions = { navController.navigate("transactions") },
                            onNavigateCategories = { navController.navigate("categories") },
                            onNavigateBackup = { navController.navigate("backup") },
                            onNavigateSettings = { navController.navigate("settings") },
                            onNavigateBuild = { navController.navigate("build") },
                            onEditTransaction = { tx -> navController.navigate("form/${tx.type.name}?txId=${tx.id}&person=&amount=&accountId=-1") },
                            onDeleteTransaction = vm::deleteTransaction,
                            onExecutePlannedItem = vm::executePlannedItem
                        )
                    }
                    composable("transactions") {
                        TransactionsScreen(
                            strings = strings,
                            transactions = transactions,
                            accounts = dashboard?.accounts?.map { it.account } ?: emptyList(),
                            categories = categories,
                            people = people,
                            onEditTransaction = { tx -> navController.navigate("form/${tx.type.name}?txId=${tx.id}&person=") },
                            onDeleteTransaction = vm::deleteTransaction
                        )
                    }
                    composable("accounts") {
                        AccountsScreen(
                            strings = strings,
                            accounts = dashboard?.accounts ?: emptyList(),
                            funds = dashboard?.funds ?: emptyList(),
                            onAccountClick = { id -> navController.navigate("account_detail/$id") },
                            onTransferClick = { navController.navigate("form/${TransactionType.ACCOUNT_TRANSFER.name}?txId=-1&person=") },
                            onFundsClick = { navController.navigate("funds") },
                            onCreateAccount = { n, t, o, d -> vm.createAccount(n, t, o, d) },
                            onUpdateAccount = { id, n, t, d -> vm.updateAccount(id, n, t, d) },
                            onDeleteAccount = vm::deleteAccount
                        )
                    }
                    composable("reports") {
                        ReportsScreen(
                            strings = strings,
                            language = prefsState.language,
                            selectedMonth = selectedMonth,
                            cycleStartDay = prefsState.cycleStartDay,
                            snapshot = dashboard,
                            onSelectMonth = vm::setSelectedMonth,
                            onChangeCycleStartDay = vm::setCycleStartDay,
                            loadReport = { from, to -> vm.loadReport(from, to) },
                            onExportCsv = vm::exportReportCsvToUri,
                            onExportPdf = vm::exportReportPdfToUri
                        )
                    }
                    composable("debts") {
                        DebtsScreen(
                            strings = strings,
                            language = prefsState.language,
                            snapshot = dashboard,
                            onPersonClick = { pid -> navController.navigate("debt_detail/$pid") },
                            onActionForm = { type, person -> navController.navigate("form/${type.name}?txId=-1&person=${Uri.encode(person)}") },
                            onExecutePlannedItem = vm::executePlannedItem
                        )
                    }
                    composable("add_hub") {
                        AddTransactionHubScreen(
                            strings = strings,
                            onBack = { navController.popBackStack() },
                            onSelectType = { type ->
                                navController.popBackStack()
                                navController.navigate("form/${type.name}?txId=-1&person=")
                            },
                            onOpenAi = {
                                navController.popBackStack()
                                navController.navigate("ai")
                            }
                        )
                    }
                    composable("ai") {
                        AiAssistantScreen(
                            strings = strings,
                            groqApiKey = prefsState.groqApiKey,
                            messages = aiMessages,
                            isBusy = aiBusy,
                            onBack = { navController.popBackStack() },
                            onSaveApiKey = vm::setGroqApiKey,
                            onSendMessage = vm::sendAiMessage,
                            onSendVoiceFile = vm::transcribeAndSendVoice,
                            onConfirmProposal = vm::confirmAiProposal,
                            onRejectProposal = vm::rejectAiProposal,
                            onClearChat = vm::clearAiChat,
                            onError = vm::showStatus
                        )
                    }
                    composable(
                        route = "form/{type}?txId={txId}&person={person}&amount={amount}&accountId={accountId}",
                        arguments = listOf(
                            navArgument("type") { type = NavType.StringType },
                            navArgument("txId") { type = NavType.LongType; defaultValue = -1L },
                            navArgument("person") { type = NavType.StringType; defaultValue = "" },
                            navArgument("amount") { type = NavType.StringType; defaultValue = "" },
                            navArgument("accountId") { type = NavType.LongType; defaultValue = -1L }
                        )
                    ) { entry ->
                        val typeArg = entry.arguments?.getString("type") ?: TransactionType.EXPENSE.name
                        val type = runCatching { TransactionType.valueOf(typeArg) }.getOrDefault(TransactionType.EXPENSE)
                        val txId = entry.arguments?.getLong("txId") ?: -1L
                        val person = entry.arguments?.getString("person").orEmpty()
                        val amount = entry.arguments?.getString("amount").orEmpty()
                        val accId = (entry.arguments?.getLong("accountId") ?: -1L).takeIf { it > 0L }
                        val editingTx = if (txId > 0L) transactions.firstOrNull { it.id == txId } else null
                        TransactionFormScreen(
                            strings = strings,
                            language = prefsState.language,
                            initialType = type,
                            editingTransaction = editingTx,
                            accounts = dashboard?.accounts ?: emptyList(),
                            categories = categories,
                            funds = dashboard?.funds ?: emptyList(),
                            people = people,
                            debts = dashboard?.debts ?: emptyList(),
                            initialPersonName = person,
                            initialAmount = amount,
                            initialAccountId = accId,
                            onSuggestCategory = vm::suggestCategory,
                            onBack = { navController.popBackStack() },
                            onSubmit = { req ->
                                vm.saveTransaction(req) { navController.popBackStack() }
                            }
                        )
                    }
                    composable(
                        route = "account_detail/{id}",
                        arguments = listOf(navArgument("id") { type = NavType.LongType })
                    ) { entry ->
                        val id = entry.arguments?.getLong("id") ?: 0L
                        AccountDetailsScreen(
                            strings = strings,
                            accountId = id,
                            accounts = dashboard?.accounts ?: emptyList(),
                            transactions = transactions,
                            categories = categories,
                            people = people,
                            onBack = { navController.popBackStack() },
                            onAddTransaction = { type -> navController.navigate("form/${type.name}?txId=-1&person=") },
                            onEditTransaction = { tx -> navController.navigate("form/${tx.type.name}?txId=${tx.id}&person=") }
                        )
                    }
                    composable("funds") {
                        FundsScreen(
                            strings = strings,
                            funds = dashboard?.funds ?: emptyList(),
                            transactions = transactions,
                            accounts = dashboard?.accounts ?: emptyList(),
                            categories = categories,
                            people = people,
                            onBack = { navController.popBackStack() },
                            onSpendFromFund = { navController.navigate("form/${TransactionType.EXPENSE.name}?txId=-1&person=") }
                        )
                    }
                    composable(
                        route = "debt_detail/{id}",
                        arguments = listOf(navArgument("id") { type = NavType.LongType })
                    ) { entry ->
                        val id = entry.arguments?.getLong("id") ?: 0L
                        DebtDetailsScreen(
                            strings = strings,
                            personId = id,
                            snapshot = dashboard,
                            transactions = transactions,
                            categories = categories,
                            people = people,
                            onBack = { navController.popBackStack() },
                            onRepay = { name -> navController.navigate("form/${TransactionType.DEBT_REPAYMENT.name}?txId=-1&person=${Uri.encode(name)}") },
                            onCollect = { name -> navController.navigate("form/${TransactionType.RECEIVABLE_COLLECTION.name}?txId=-1&person=${Uri.encode(name)}") }
                        )
                    }
                    composable("categories") {
                        CategoriesScreen(
                            strings = strings,
                            categories = categories,
                            onBack = { navController.popBackStack() },
                            onCreateCategory = vm::createCategory,
                            onUpdateCategory = vm::updateCategory,
                            onDeleteCategory = vm::deleteCategory
                        )
                    }
                    composable("settings") {
                        SettingsScreen(
                            strings = strings,
                            prefsState = prefsState,
                            integrityReport = integrity,
                            auditLogs = auditLogs,
                            onBack = { navController.popBackStack() },
                            onLanguageChange = vm::setLanguage,
                            onThemeChange = vm::setThemeMode,
                            onSetPin = vm::setPin,
                            onToggleBiometric = vm::setBiometricEnabled,
                            onBiometricError = vm::showStatus,
                            onLockNow = vm::lockApp,
                            onVerifyIntegrity = vm::runIntegrityCheck,
                            onOpenCategories = { navController.navigate("categories") },
                            onOpenBackupRestore = { navController.navigate("backup") },
                            onOpenBuild = { navController.navigate("build") },
                            availableGroqModels = availableGroqModels,
                            onSetAiServerUrl = vm::setAiServerUrl,
                            onSetGroqApiKey = vm::setGroqApiKey,
                            onSetGroqModel = vm::setGroqModel,
                            onRefreshGroqModels = { vm.refreshGroqModels() },
                            onResetAllToZero = vm::resetAllToZero
                        )
                    }
                    composable("build") {
                        BuildInfoScreen(
                            strings = strings,
                            integrityReport = integrity,
                            onBack = { navController.popBackStack() },
                            onVerifyIntegrity = vm::runIntegrityCheck
                        )
                    }
                    composable("backup") {
                        BackupRestoreScreen(
                            strings = strings,
                            onBack = { navController.popBackStack() },
                            onExportBackup = vm::exportBackupToUri,
                            onRestoreBackup = vm::restoreBackupFromUri,
                            onDeleteBackupFile = vm::deleteBackupUri,
                            onResetAllToZero = vm::resetAllToZero,
                            onLoadDec2026Opening = vm::loadDec2026OpeningDataNow
                        )
                    }
                }
            }
        }
    }
}
