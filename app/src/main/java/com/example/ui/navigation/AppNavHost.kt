package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.local.entity.TransactionEntity
import com.example.domain.model.AppLanguage
import com.example.domain.model.SmsDirection
import com.example.domain.model.TransactionType
import com.example.ui.components.QuickCashEntrySheet
import com.example.ui.components.TransactionEditorSheet
import com.example.platform.notifications.NotificationHelper
import com.example.ui.screens.budget.BudgetScreen
import com.example.ui.screens.budget.MonthlyReportScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.plans.PlansScreen
import com.example.ui.screens.more.AccountsScreen
import com.example.ui.screens.more.CategoriesScreen
import com.example.ui.screens.more.ExportRestoreScreen
import com.example.ui.screens.more.MoreScreen
import com.example.ui.screens.more.RemindersScreen
import com.example.ui.screens.more.SecurityScreen
import com.example.ui.screens.sms.PasteSmsScreen
import com.example.ui.screens.sms.ReviewInboxScreen
import com.example.ui.screens.sms.SmsPermissionScreen
import com.example.ui.screens.sms.SmsTemplatesScreen
import com.example.ui.screens.transactions.TransactionsScreen
import com.example.ui.util.AppStrings
import com.example.ui.util.DateFormatHelper
import com.example.ui.viewmodel.LedgerViewModel

private data class BottomTab(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private object Routes {
  const val HOME = "home"
  const val TRANSACTIONS = "transactions"
  const val BUDGET = "budget"
  const val PLANS = "plans"
  const val MORE = "more"
  const val ACCOUNTS = "accounts"
  const val CATEGORIES = "categories"
  const val SECURITY = "security"
  const val REMINDERS = "reminders"
  const val EXPORT_RESTORE = "export_restore"
  const val REVIEW_INBOX = "review_inbox"
  const val SMS_TEMPLATES = "sms_templates"
  const val PASTE_SMS = "paste_sms"
  const val SMS_PERMISSIONS = "sms_permissions"
  const val MONTHLY_REPORT = "monthly_report"
}

private fun localizedTabLabel(route: String, lang: AppLanguage): String =
  when (route) {
    Routes.HOME -> AppStrings.navHome(lang)
    Routes.TRANSACTIONS -> AppStrings.navHistory(lang)
    Routes.BUDGET -> AppStrings.navBudget(lang)
    Routes.PLANS -> AppStrings.navPlans(lang)
    else -> AppStrings.navMore(lang)
  }

private val bottomTabs =
  listOf(
    BottomTab(Routes.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "tab_home"),
    BottomTab(Routes.TRANSACTIONS, R.string.nav_transactions, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "tab_transactions"),
    BottomTab(Routes.BUDGET, R.string.nav_budget, Icons.Rounded.PieChart, Icons.Outlined.PieChart, "tab_budget"),
    BottomTab(Routes.PLANS, R.string.nav_plans, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "tab_plans"),
    BottomTab(Routes.MORE, R.string.nav_more, Icons.Rounded.MoreHoriz, Icons.Outlined.MoreHoriz, "tab_more"),
  )

@Composable
fun BirrLedgerAppShell(
  viewModel: LedgerViewModel,
  openInboxSignal: Int = 0,
  openTargetSignal: Pair<Int, String>? = null,
) {
  val navController = rememberNavController()
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val appLang = uiState.settings.appLanguage
  DateFormatHelper.configure(uiState.settings.calendarMode, appLang)
  val aiSmsState by viewModel.aiSmsState.collectAsStateWithLifecycle()
  val message by viewModel.message.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  var showQuickSheet by remember { mutableStateOf(false) }
  var showFullEditor by remember { mutableStateOf(false) }
  var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
  var prefillAmount by remember { mutableStateOf("") }
  var prefillCategoryId by remember { mutableStateOf<Long?>(null) }

  // Passed when user taps "Template" or "Draft Reusable Template" from an Unrecognised SMS in Review Inbox
  var templatePrefillSender by remember { mutableStateOf("") }
  var templatePrefillSample by remember { mutableStateOf("") }
  var templatePrefillName by remember { mutableStateOf("") }
  var templatePrefillPattern by remember { mutableStateOf("") }
  var templatePrefillDirection by remember { mutableStateOf<SmsDirection?>(null) }
  var templatePrefillFromAi by remember { mutableStateOf(false) }

  fun clearTemplatePrefills() {
    templatePrefillSender = ""
    templatePrefillSample = ""
    templatePrefillName = ""
    templatePrefillPattern = ""
    templatePrefillDirection = null
    templatePrefillFromAi = false
  }

  LaunchedEffect(message) {
    val msg = message ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearMessage()
  }

  LaunchedEffect(openInboxSignal) {
    if (openInboxSignal > 0) {
      navController.navigate(Routes.REVIEW_INBOX) { launchSingleTop = true }
    }
  }

  LaunchedEffect(openTargetSignal) {
    val target = openTargetSignal?.second ?: return@LaunchedEffect
    when (target) {
      NotificationHelper.TARGET_PLANS -> {
        navController.navigate(Routes.PLANS) {
          popUpTo(navController.graph.findStartDestination().id) { saveState = true }
          launchSingleTop = true
          restoreState = true
        }
      }
      NotificationHelper.TARGET_BUDGET -> {
        navController.navigate(Routes.BUDGET) {
          popUpTo(navController.graph.findStartDestination().id) { saveState = true }
          launchSingleTop = true
          restoreState = true
        }
      }
      NotificationHelper.TARGET_QUICK_ADD -> {
        editingTransaction = null
        prefillAmount = ""
        prefillCategoryId = null
        showQuickSheet = true
      }
    }
  }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val isTopLevelTab = bottomTabs.any { tab -> currentDestination?.hierarchy?.any { it.route == tab.route } == true }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp
    val isUltraCompact = maxWidth < 360.dp
    val navLabelStyle =
      if (isUltraCompact) MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp)
      else MaterialTheme.typography.labelSmall

    Scaffold(
      snackbarHost = { SnackbarHost(snackbarHostState) },
      bottomBar = {
        if (isTopLevelTab && !useNavRail) {
          NavigationBar {
            bottomTabs.forEach { tab ->
              val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
              NavigationBarItem(
                selected = selected,
                onClick = {
                  navController.navigate(tab.route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = localizedTabLabel(tab.route, appLang),
                  )
                },
                label = {
                  Text(
                    text = localizedTabLabel(tab.route, appLang),
                    style = navLabelStyle,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
        }
      },
      floatingActionButton = {
        if (isTopLevelTab) {
          FloatingActionButton(
            onClick = {
              editingTransaction = null
              prefillAmount = ""
              prefillCategoryId = null
              showQuickSheet = true
            },
            modifier = Modifier.testTag("quick_add_fab"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = AppStrings.quickAdd(appLang))
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (isTopLevelTab && useNavRail) {
          NavigationRail(modifier = Modifier.fillMaxHeight()) {
            Spacer(Modifier.weight(1f))
            bottomTabs.forEach { tab ->
              val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
              NavigationRailItem(
                selected = selected,
                onClick = {
                  navController.navigate(tab.route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = localizedTabLabel(tab.route, appLang),
                  )
                },
                label = {
                  Text(
                    text = localizedTabLabel(tab.route, appLang),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                modifier = Modifier.testTag(tab.testTag),
              )
            }
            Spacer(Modifier.weight(1f))
          }
        }
        Box(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          contentAlignment = Alignment.TopCenter,
        ) {
          NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.fillMaxSize().widthIn(max = 760.dp),
          ) {
        composable(Routes.HOME) {
          HomeScreen(
            uiState = uiState,
            onOpenInbox = { navController.navigate(Routes.REVIEW_INBOX) },
            onOpenBudget = {
              navController.navigate(Routes.BUDGET) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
              }
            },
            onOpenPlans = {
              navController.navigate(Routes.PLANS) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
              }
            },
            onManageAccounts = { navController.navigate(Routes.ACCOUNTS) },
            onViewAllTransactions = {
              navController.navigate(Routes.TRANSACTIONS) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
              }
            },
            onOpenTransaction = { tx ->
              editingTransaction = tx
              prefillAmount = ""
              prefillCategoryId = null
              showFullEditor = true
            },
            onAddEntry = { showQuickSheet = true },
            onToggleAllBalances = viewModel::toggleAllBalances,
            onToggleAccountBalance = viewModel::toggleAccountBalanceVisibility,
            onToggleCurrency = {
              val next =
                if (uiState.settings.primaryCurrency == com.example.domain.model.AppCurrency.ETB)
                  com.example.domain.model.AppCurrency.USD
                else com.example.domain.model.AppCurrency.ETB
              viewModel.setPrimaryCurrency(next)
            },
          )
        }
        composable(Routes.TRANSACTIONS) {
          TransactionsScreen(
            uiState = uiState,
            onQueryChange = viewModel::updateQuery,
            onFiltersChange = viewModel::updateFilters,
            onResetFilters = viewModel::resetFilters,
            onTransactionClick = { tx ->
              editingTransaction = tx
              prefillAmount = ""
              prefillCategoryId = null
              showFullEditor = true
            },
          )
        }
        composable(Routes.BUDGET) {
          BudgetScreen(
            uiState = uiState,
            onSaveBudget = viewModel::saveBudget,
            onDeleteBudget = viewModel::deleteBudget,
            onSetPaydayDay = viewModel::setPaydayStartDay,
            onSaveCategory = viewModel::saveCategory,
            onOpenMonthlyReport = { navController.navigate(Routes.MONTHLY_REPORT) },
          )
        }
        composable(Routes.MONTHLY_REPORT) {
          MonthlyReportScreen(
            uiState = uiState,
            onBack = { navController.popBackStack() },
            onGeneratePdf = viewModel::generateMonthlyReportPdf,
          )
        }
        composable(Routes.PLANS) {
          PlansScreen(
            uiState = uiState,
            onSaveBill = viewModel::saveBill,
            onDeleteBill = viewModel::deleteBill,
            onMarkBillPaid = viewModel::markBillPaid,
            onSaveGoal = viewModel::saveGoal,
            onDeleteGoal = viewModel::deleteGoal,
            onAddGoalContribution = viewModel::addGoalContribution,
            onSaveEqub = viewModel::saveEqub,
            onDeleteEqub = viewModel::deleteEqub,
            onRecordEqubPayment = viewModel::recordEqubPayment,
            onSaveDebt = viewModel::saveDebt,
            onDeleteDebt = viewModel::deleteDebt,
            onRecordDebtRepayment = viewModel::recordDebtRepayment,
          )
        }
        composable(Routes.MORE) {
          MoreScreen(
            uiState = uiState,
            onOpenAccounts = { navController.navigate(Routes.ACCOUNTS) },
            onOpenCategories = { navController.navigate(Routes.CATEGORIES) },
            onOpenReviewInbox = { navController.navigate(Routes.REVIEW_INBOX) },
            onOpenSmsTemplates = {
              clearTemplatePrefills()
              navController.navigate(Routes.SMS_TEMPLATES)
            },
            onOpenPasteSms = { navController.navigate(Routes.PASTE_SMS) },
            onOpenSmsPermissions = { navController.navigate(Routes.SMS_PERMISSIONS) },
            onOpenSecurity = { navController.navigate(Routes.SECURITY) },
            onOpenReminders = { navController.navigate(Routes.REMINDERS) },
            onOpenExportRestore = { navController.navigate(Routes.EXPORT_RESTORE) },
          )
        }
        composable(Routes.ACCOUNTS) {
          AccountsScreen(
            uiState = uiState,
            onBack = { navController.popBackStack() },
            onSaveAccount = viewModel::saveAccount,
            onAddCustomAccountType = viewModel::addCustomAccountType,
            onRemoveCustomAccountType = viewModel::removeCustomAccountType,
            onToggleArchive = viewModel::toggleAccountArchived,
            onDeleteIfEmpty = viewModel::deleteAccountIfEmpty,
            onToggleAllBalances = viewModel::toggleAllBalances,
            onToggleAccountBalance = viewModel::toggleAccountBalanceVisibility,
          )
        }
        composable(Routes.CATEGORIES) {
          CategoriesScreen(
            uiState = uiState,
            onBack = { navController.popBackStack() },
            onSaveCategory = viewModel::saveCategory,
          )
        }
        composable(Routes.SECURITY) {
          SecurityScreen(
            uiState = uiState,
            onBack = { navController.popBackStack() },
            onToggleLock = viewModel::setAppLockEnabled,
            onLockNow = { viewModel.lockManager.lockNow() },
            onSetPaydayDay = viewModel::setPaydayStartDay,
            onSetThemeMode = viewModel::setThemeMode,
            onSetCalendarMode = viewModel::setCalendarMode,
            onSetAppLanguage = viewModel::setAppLanguage,
            onSetPrimaryCurrency = viewModel::setPrimaryCurrency,
            onSetUsdToEtbRate = viewModel::setUsdToEtbRateSantim,
          )
        }
        composable(Routes.REMINDERS) {
          RemindersScreen(
            uiState = uiState,
            onBack = { navController.popBackStack() },
            onSetDailyCashEnabled = viewModel::setDailyCashReminder,
            onSetDailyCashTime = viewModel::setDailyReminderTime,
            onSetBillsEqubEnabled = viewModel::setBillsEqubReminders,
            onSetDebtEnabled = viewModel::setDebtReminders,
            onSetBudgetAlertsEnabled = viewModel::setBudgetAlertsEnabled,
            onSetLeadDays = viewModel::setReminderLeadDays,
            onSendTestNotification = viewModel::sendTestNotification,
          )
        }
        composable(Routes.EXPORT_RESTORE) {
          ExportRestoreScreen(
            uiState = uiState,
            onBack = { navController.popBackStack() },
            onExportJson = viewModel::exportJsonBackup,
            onExportCsv = viewModel::exportCsvTransactions,
            onRestoreSnapshot = viewModel::restoreBackup,
          )
        }
        composable(Routes.REVIEW_INBOX) {
          ReviewInboxScreen(
            uiState = uiState,
            aiSmsState = aiSmsState,
            onBack = { navController.popBackStack() },
            onOpenPermissionScreen = { navController.navigate(Routes.SMS_PERMISSIONS) },
            onOpenPasteSms = { navController.navigate(Routes.PASTE_SMS) },
            onCreateTemplateFromSms = { sender, body ->
              clearTemplatePrefills()
              templatePrefillSender = sender
              templatePrefillSample = body
              navController.navigate(Routes.SMS_TEMPLATES)
            },
            onOpenDraftedTemplate = { sender, body, draft ->
              templatePrefillSender = sender
              templatePrefillSample = body
              templatePrefillName = draft.name
              templatePrefillPattern = draft.pattern
              templatePrefillDirection = draft.direction
              templatePrefillFromAi = true
              navController.navigate(Routes.SMS_TEMPLATES)
            },
            onAiParseSms = viewModel::parseUnrecognisedSmsWithAi,
            onAiDraftTemplate = viewModel::draftTemplateWithAi,
            onClearAiState = viewModel::clearAiSmsState,
            onLookupLastCategory = viewModel::lookupLastCategoryForCounterparty,
            onConfirmPending = viewModel::confirmPendingSms,
            onConfirmWithPlanLink = viewModel::confirmSmsWithPlanLink,
            onIgnorePending = viewModel::ignorePendingSms,
          )
        }
        composable(Routes.SMS_TEMPLATES) {
          SmsTemplatesScreen(
            uiState = uiState,
            prefillSender = templatePrefillSender,
            prefillSample = templatePrefillSample,
            prefillName = templatePrefillName,
            prefillPattern = templatePrefillPattern,
            prefillDirection = templatePrefillDirection,
            prefillFromAi = templatePrefillFromAi,
            onBack = {
              clearTemplatePrefills()
              navController.popBackStack()
            },
            onSaveTemplate = viewModel::saveSmsTemplate,
            onDeleteTemplate = viewModel::deleteSmsTemplate,
            onToggleEnabled = viewModel::setSmsTemplateEnabled,
          )
        }
        composable(Routes.PASTE_SMS) {
          PasteSmsScreen(
            uiState = uiState,
            onBack = { navController.popBackStack() },
            onOpenInbox = {
              navController.navigate(Routes.REVIEW_INBOX) {
                popUpTo(Routes.PASTE_SMS) { inclusive = true }
              }
            },
            onPreview = viewModel::previewPasteSms,
            onCheckDuplicate = viewModel::isSmsAlreadyCaptured,
            onIngest = viewModel::ingestPasteSms,
          )
        }
        composable(Routes.SMS_PERMISSIONS) {
          SmsPermissionScreen(
            onBack = { navController.popBackStack() },
            onOpenPasteSms = { navController.navigate(Routes.PASTE_SMS) },
          )
        }
          }
        }
      }
    }
  }

  if (showQuickSheet) {
    QuickCashEntrySheet(
      accounts = uiState.activeAccounts,
      categories = uiState.categories,
      onDismiss = { showQuickSheet = false },
      onOpenFullEditor = { amt, catId ->
        showQuickSheet = false
        editingTransaction = null
        prefillAmount = amt
        prefillCategoryId = catId
        showFullEditor = true
      },
      onAddAccountClick = { navController.navigate(Routes.ACCOUNTS) },
      onSave = { accountId, categoryId, amountSantim ->
        viewModel.saveTransaction(
          accountId = accountId,
          type = TransactionType.EXPENSE,
          amount = amountSantim,
          categoryId = categoryId,
        )
      },
    )
  }

  if (showFullEditor) {
    TransactionEditorSheet(
      existing = editingTransaction,
      accounts = uiState.activeAccounts.ifEmpty { uiState.accounts },
      categories = uiState.categories,
      prefillAmountText = prefillAmount,
      prefillCategoryId = prefillCategoryId,
      onLookupLastCategory = viewModel::lookupLastCategoryForCounterparty,
      onDismiss = { showFullEditor = false },
      onDelete = viewModel::deleteTransaction,
      onSave = { id, accId, toAccId, type, amount, fee, catId, counterparty, note, occurredAt, ref ->
        viewModel.saveTransaction(
          id = id,
          accountId = accId,
          toAccountId = toAccId,
          type = type,
          amount = amount,
          fee = fee,
          categoryId = catId,
          counterparty = counterparty,
          note = note,
          occurredAt = occurredAt,
          reference = ref,
        )
      },
    )
  }
}
