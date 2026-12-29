package com.example.ui.screens.more

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AccountEntity
import com.example.data.repository.LedgerResult
import com.example.domain.model.AccountType
import com.example.domain.money.MoneyMath
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LedgerIcons
import com.example.ui.components.LedgerListRow
import com.example.ui.components.MoneyField
import com.example.ui.util.AppStrings
import com.example.ui.util.LocalAppLanguage
import com.example.ui.viewmodel.LedgerUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
  uiState: LedgerUiState,
  onBack: () -> Unit,
  onSaveAccount: suspend (
    id: Long,
    name: String,
    type: AccountType,
    openingBalance: Long,
    senderIdsRaw: String,
    archived: Boolean,
    customTypeLabel: String?,
    iconKey: String?,
    colorHex: Long?,
    currency: String,
  ) -> LedgerResult<Long>,
  onAddCustomAccountType: suspend (String) -> LedgerResult<String>,
  onRemoveCustomAccountType: suspend (String) -> LedgerResult<Unit>,
  onToggleArchive: (AccountEntity) -> Unit,
  onDeleteIfEmpty: (Long) -> Unit,
  onToggleAllBalances: () -> Unit = {},
  onToggleAccountBalance: (Long) -> Unit = {},
) {
  BackHandler(onBack = onBack)

  val lang = LocalAppLanguage.current
  var editingAccount by remember { mutableStateOf<AccountEntity?>(null) }
  var showEditor by remember { mutableStateOf(false) }
  var showManageTypes by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(AppStrings.accounts(lang)) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = AppStrings.back(lang))
          }
        },
        actions = {
          val allHidden = uiState.settings.hideBalances
          IconButton(
            onClick = onToggleAllBalances,
            modifier = Modifier.testTag("accounts_toggle_all_balances"),
          ) {
            Icon(
              imageVector = if (allHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
              contentDescription =
                if (allHidden) AppStrings.showAllBalances(lang)
                else AppStrings.hideAllBalances(lang),
            )
          }
          if (uiState.customAccountTypes.isNotEmpty()) {
            TextButton(
              onClick = { showManageTypes = true },
              modifier = Modifier.heightIn(min = 48.dp).testTag("manage_account_types_button"),
            ) {
              Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text(AppStrings.tr(lang, "Types", "ዓይነቶች", "Gosoota"))
            }
          }
        },
      )
    },
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editingAccount = null
          showEditor = true
        },
        modifier = Modifier.testTag("add_account_fab"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = AppStrings.tr(lang, "Add account", "ሂሳብ ጨምር", "Herrega dabali"))
      }
    },
  ) { innerPadding ->
    if (uiState.accounts.isEmpty()) {
      EmptyStateView(
        icon = Icons.Rounded.AccountBalanceWallet,
        title = AppStrings.tr(lang, "No accounts yet", "ገና ምንም ሂሳቦች የሉም", "Ammaaf herregni hin jiru"),
        description = AppStrings.tr(
          lang,
          "Add Telebirr, CBE, CBE Birr, other banks, or Cash with each opening balance.",
          "ቴሌብር፣ ንግድ ባንክ፣ ሲቢኢ ብር፣ ሌሎች ባንኮች ወይም ጥሬ ገንዘብ ከመጀመሪያ ቀሪ ጋር ይጨምሩ።",
          "Telebirr, CBE, CBE Birr, baankota biroo ykn maallaqa harkaa haftee jalqabaa waliin dabali.",
        ),
        actionLabel = AppStrings.tr(lang, "Add first account", "የመጀመሪያ ሂሳብ ጨምር", "Herrega jalqabaa dabali"),
        actionTestTag = "add_first_account_button",
        onAction = {
          editingAccount = null
          showEditor = true
        },
        modifier = Modifier.padding(innerPadding).padding(top = 48.dp),
      )
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 100.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(uiState.accounts, key = { it.id }) { acc ->
          val currentBal = uiState.accountBalances[acc.id] ?: acc.openingBalance
          val isHidden = uiState.settings.isAccountBalanceHidden(acc.id)
          Card(
            shape = RoundedCornerShape(18.dp),
            colors =
              CardDefaults.cardColors(
                containerColor =
                  if (acc.archived) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                  else MaterialTheme.colorScheme.surface
              ),
          ) {
            LedgerListRow(
              title = if (acc.archived) "${acc.name} (${AppStrings.tr(lang, "Archived", "የተቀመጠ", "Kan Kuufame")})" else acc.name,
              subtitle =
                buildString {
                  append(AppStrings.accountTypeDisplay(acc, lang))
                  append(" · ${acc.currency}")
                  append(" · ${AppStrings.tr(lang, "Opening", "መጀመሪያ", "Jalqaba")} ")
                  append(if (isHidden) "••••••" else MoneyMath.formatAmount(acc.openingBalance, acc.currency, includeCurrency = false))
                  if (acc.senderIdList().isNotEmpty()) {
                    append(" · SMS: ${acc.senderIdList().joinToString(", ")}")
                  }
                },
              icon = LedgerIcons.accountIcon(acc),
              iconTint =
                if (acc.archived) MaterialTheme.colorScheme.onSurfaceVariant
                else acc.colorHex?.let { Color(it) } ?: MaterialTheme.colorScheme.primary,
              onClick = {
                editingAccount = acc
                showEditor = true
              },
              trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Column(horizontalAlignment = Alignment.End) {
                    Text(
                      text = if (isHidden) "${acc.currency} ••••••" else MoneyMath.formatAmount(currentBal, acc.currency),
                      style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      softWrap = false,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                      text = AppStrings.tr(lang, "Current", "አሁን", "Amma"),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      softWrap = false,
                    )
                  }
                  IconButton(
                    onClick = { onToggleAccountBalance(acc.id) },
                    modifier = Modifier.testTag("account_toggle_balance_${acc.id}"),
                  ) {
                    Icon(
                      imageVector = if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                      contentDescription =
                        if (isHidden) AppStrings.showBalance(lang)
                        else AppStrings.hideBalance(lang),
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              },
            )
          }
        }
      }
    }
  }

  if (showEditor) {
    AccountEditorSheet(
      existing = editingAccount,
      customTypes = uiState.customAccountTypes,
      onDismiss = { showEditor = false },
      onToggleArchive = {
        onToggleArchive(it)
        showEditor = false
      },
      onDelete = {
        onDeleteIfEmpty(it.id)
        showEditor = false
      },
      onAddCustomAccountType = onAddCustomAccountType,
      onOpenManageTypes = { showManageTypes = true },
      onSave = onSaveAccount,
    )
  }

  if (showManageTypes) {
    ManageCustomTypesDialog(
      customTypes = uiState.customAccountTypes,
      accounts = uiState.accounts,
      onRemoveType = onRemoveCustomAccountType,
      onDismiss = { showManageTypes = false },
    )
  }
}

@Composable
private fun ManageCustomTypesDialog(
  customTypes: List<String>,
  accounts: List<AccountEntity>,
  onRemoveType: suspend (String) -> LedgerResult<Unit>,
  onDismiss: () -> Unit,
) {
  val lang = LocalAppLanguage.current
  val scope = rememberCoroutineScope()
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(AppStrings.tr(lang, "Custom Account Types", "ብጁ የሂሳብ ዓይነቶች", "Gosa Herrega Dhuunfaa")) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (customTypes.isEmpty()) {
          Text(
            text = AppStrings.tr(lang, "No custom types yet.", "ገና ምንም ብጁ ዓይነቶች የሉም።", "Ammaaf gosti dhuunfaa hin jiru."),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          Text(
            text = AppStrings.tr(lang, "Unused custom types can be removed.", "ጥቅም ላይ ያልዋሉ ብጁ ዓይነቶችን ማስወገድ ይቻላል።", "Gosti hin fayyadamamne kaafamuu danda'a."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          customTypes.forEachIndexed { idx, label ->
            val usedCount = accounts.count { it.customTypeLabel.equals(label, ignoreCase = true) }
            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(label, style = MaterialTheme.typography.bodyLarge)
                Text(
                  text =
                    if (usedCount == 0) AppStrings.tr(lang, "Unused", "ያልተጠቀመ", "Kan hin fayyadamamne")
                    else AppStrings.tr(
                      lang,
                      "Used by $usedCount account${if (usedCount == 1) "" else "s"}",
                      "በ$usedCount ሂሳብ(ቦች) ጥቅም ላይ",
                      "Herrega $usedCount keessatti fayyadamame",
                    ),
                  style = MaterialTheme.typography.bodySmall,
                  color =
                    if (usedCount == 0) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              IconButton(
                enabled = usedCount == 0,
                onClick = {
                  errorText = null
                  scope.launch {
                    val res = onRemoveType(label)
                    if (res is LedgerResult.Error) errorText = res.message
                  }
                },
                modifier = Modifier.testTag("delete_custom_type_$idx"),
              ) {
                Icon(
                  Icons.Rounded.DeleteOutline,
                  contentDescription = "${AppStrings.remove(lang)} $label",
                  tint =
                    if (usedCount == 0) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                )
              }
            }
          }
        }
        errorText?.let { msg ->
          Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text(AppStrings.done(lang)) }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AccountEditorSheet(
  existing: AccountEntity?,
  customTypes: List<String>,
  onDismiss: () -> Unit,
  onToggleArchive: (AccountEntity) -> Unit,
  onDelete: (AccountEntity) -> Unit,
  onAddCustomAccountType: suspend (String) -> LedgerResult<String>,
  onOpenManageTypes: () -> Unit,
  onSave: suspend (
    id: Long,
    name: String,
    type: AccountType,
    openingBalance: Long,
    senderIdsRaw: String,
    archived: Boolean,
    customTypeLabel: String?,
    iconKey: String?,
    colorHex: Long?,
    currency: String,
  ) -> LedgerResult<Long>,
) {
  val lang = LocalAppLanguage.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()

  var name by remember { mutableStateOf(existing?.name.orEmpty()) }
  var selectedCurrency by remember { mutableStateOf(existing?.appCurrency() ?: com.example.domain.model.AppCurrency.ETB) }
  var selectedType by remember { mutableStateOf(existing?.type ?: AccountType.TELEBIRR) }
  var selectedCustomType by remember { mutableStateOf(existing?.customTypeLabel?.takeIf { it.isNotBlank() }) }
  var selectedIconKey by remember { mutableStateOf(existing?.iconKey) }
  var selectedColorHex by remember { mutableStateOf(existing?.colorHex) }
  var showNewTypeForm by remember { mutableStateOf(false) }
  var newTypeName by remember { mutableStateOf("") }
  var newTypeError by remember { mutableStateOf<String?>(null) }
  var isAddingType by remember { mutableStateOf(false) }
  var openingText by remember {
    mutableStateOf(
      existing?.openingBalance?.takeIf { it != 0L }?.let { MoneyMath.santimToInputString(it) } ?: ""
    )
  }
  var senderIds by remember { mutableStateOf(existing?.senderIds.orEmpty()) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var isSaving by remember { mutableStateOf(false) }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
    ) {
      Text(
        text =
          if (existing == null) AppStrings.tr(lang, "Add Account", "ሂሳብ ጨምር", "Herrega Dabali")
          else AppStrings.tr(lang, "Edit Account", "ሂሳብ አርትዕ", "Herrega Gulaali"),
        style = MaterialTheme.typography.titleLarge,
      )
      Spacer(Modifier.height(14.dp))

      OutlinedTextField(
        value = name,
        onValueChange = {
          name = it
          errorText = null
        },
        label = {
          Text(
            AppStrings.tr(
              lang,
              "Account Name (e.g., Cash, Telebirr, Main Bank)",
              "የሂሳብ ስም (ለምሳሌ: ጥሬ ገንዘብ፣ ቴሌብር)",
              "Maqaa Herregaa (fkn. Maallaqa, Telebirr)",
            )
          )
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("account_name_input"),
      )

      Spacer(Modifier.height(12.dp))
      Text(
        AppStrings.tr(lang, "Currency", "ምንዛሬ", "Maallaqa"),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(6.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        com.example.domain.model.AppCurrency.entries.forEach { curr ->
          FilterChip(
            selected = selectedCurrency == curr,
            onClick = { selectedCurrency = curr },
            label = { Text("${curr.code} · ${curr.displayName}") },
            modifier = Modifier.heightIn(min = 48.dp).testTag("account_currency_${curr.code.lowercase()}"),
          )
        }
      }

      Spacer(Modifier.height(12.dp))
      Text(AppStrings.type(lang), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Spacer(Modifier.height(6.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AccountType.entries.forEach { type ->
          FilterChip(
            selected = selectedCustomType == null && selectedType == type,
            onClick = {
              selectedType = type
              selectedCustomType = null
              if (name.isBlank() && existing == null) name = type.displayName
            },
            label = { Text(AppStrings.accountType(type, lang)) },
            modifier = Modifier.heightIn(min = 48.dp),
          )
        }
        customTypes.forEach { label ->
          FilterChip(
            selected = selectedCustomType.equals(label, ignoreCase = true),
            onClick = {
              selectedType = AccountType.OTHER_BANK
              selectedCustomType = label
              if (name.isBlank() && existing == null) name = label
            },
            label = { Text(label) },
            modifier = Modifier.heightIn(min = 48.dp),
          )
        }
        AssistChip(
          onClick = {
            newTypeError = null
            showNewTypeForm = !showNewTypeForm
          },
          leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
          label = { Text(AppStrings.tr(lang, "New type", "አዲስ ዓይነት", "Gosa haaraa")) },
          modifier = Modifier.heightIn(min = 48.dp).testTag("account_new_type_chip"),
        )
        if (customTypes.isNotEmpty()) {
          AssistChip(
            onClick = onOpenManageTypes,
            leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp)) },
            label = { Text(AppStrings.manage(lang)) },
            modifier = Modifier.heightIn(min = 48.dp).testTag("account_manage_types_chip"),
          )
        }
      }

      if (showNewTypeForm) {
        Spacer(Modifier.height(8.dp))
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = newTypeName,
              onValueChange = {
                newTypeName = it
                newTypeError = null
              },
              label = { Text(AppStrings.tr(lang, "Type name (e.g., Awash Bank)", "የዓይነት ስም (ለምሳሌ: አዋሽ ባንክ)", "Maqaa gosa (fkn. Baankii Awaash)")) },
              singleLine = true,
              isError = newTypeError != null,
              supportingText = newTypeError?.let { msg -> { Text(msg) } },
              modifier = Modifier.fillMaxWidth().testTag("account_new_type_input"),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              TextButton(
                onClick = {
                  showNewTypeForm = false
                  newTypeName = ""
                  newTypeError = null
                },
                modifier = Modifier.heightIn(min = 48.dp),
              ) {
                Text(AppStrings.cancel(lang))
              }
              Spacer(Modifier.width(8.dp))
              Button(
                enabled = !isAddingType,
                onClick = {
                  isAddingType = true
                  scope.launch {
                    when (val res = onAddCustomAccountType(newTypeName)) {
                      is LedgerResult.Success -> {
                        val builtIn = AccountType.entries.firstOrNull { it.displayName.equals(res.value, ignoreCase = true) }
                        if (builtIn != null) {
                          selectedType = builtIn
                          selectedCustomType = null
                        } else {
                          selectedType = AccountType.OTHER_BANK
                          selectedCustomType = res.value
                        }
                        if (name.isBlank() && existing == null) name = res.value
                        newTypeName = ""
                        newTypeError = null
                        showNewTypeForm = false
                      }
                      is LedgerResult.Error -> newTypeError = res.message
                    }
                    isAddingType = false
                  }
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("account_add_type_button"),
              ) {
                Text(
                  if (isAddingType) AppStrings.tr(lang, "Adding...", "በመጨመር ላይ...", "Dabalaa jira...")
                  else AppStrings.tr(lang, "Add Type", "ዓይነት ጨምር", "Gosa Dabali")
                )
              }
            }
          }
        }
      }

      Spacer(Modifier.height(12.dp))
      Text(AppStrings.tr(lang, "Icon (optional)", "አዶ (አማራጭ)", "Mallattoo (filannoo)"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Spacer(Modifier.height(6.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(
          selected = selectedIconKey == null,
          onClick = { selectedIconKey = null },
          label = { Text(AppStrings.defaultLabel(lang)) },
          modifier = Modifier.heightIn(min = 48.dp),
        )
        LedgerIcons.accountIconOptions.forEach { (key, label) ->
          FilterChip(
            selected = selectedIconKey == key,
            onClick = { selectedIconKey = key },
            leadingIcon = {
              Icon(
                LedgerIcons.accountIconByKey(key, selectedType),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            },
            label = { Text(AppStrings.accountIconLabel(key, label, lang)) },
            modifier = Modifier.heightIn(min = 48.dp),
          )
        }
      }

      Spacer(Modifier.height(12.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(AppStrings.tr(lang, "Color (optional)", "ቀለም (አማራጭ)", "Halluu (filannoo)"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (selectedColorHex != null) {
          TextButton(
            onClick = { selectedColorHex = null },
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text(AppStrings.tr(lang, "Use default", "ነባሪ ተጠቀም", "Durtoo fayyadami"))
          }
        }
      }
      Spacer(Modifier.height(6.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        LedgerIcons.paletteColors.forEach { hex ->
          val isSelected = selectedColorHex == hex
          Box(
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .size(30.dp)
                .clip(CircleShape)
                .background(Color(hex))
                .border(
                  width = if (isSelected) 3.dp else 0.dp,
                  color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                  shape = CircleShape,
                )
                .clickable { selectedColorHex = if (isSelected) null else hex },
          )
        }
      }

      Spacer(Modifier.height(12.dp))
      MoneyField(
        value = openingText,
        onValueChange = {
          openingText = it
          errorText = null
        },
        label = AppStrings.tr(lang, "Opening Balance (optional)", "መጀመሪያ ቀሪ (አማራጭ)", "Haftee Jalqabaa (filannoo)"),
        testTag = "account_opening_balance_input",
        currencyCode = selectedCurrency.code,
      )

      Spacer(Modifier.height(12.dp))
      OutlinedTextField(
        value = senderIds,
        onValueChange = { senderIds = it },
        label = { Text(AppStrings.tr(lang, "SMS Sender IDs", "የኤስኤምኤስ ላኪ መለያዎች", "ID Ergaa SMS")) },
        supportingText = { Text(AppStrings.tr(lang, "Optional. Used to match incoming SMS alerts.", "አማራጭ። የሚመጡ ኤስኤምኤስ ማሳወቂያዎችን ለማዛመድ ይጠቅማል።", "Filannoo. Beeksisa SMS dhufu walsimsiisuuf oola.")) },
        maxLines = 3,
        modifier = Modifier.fillMaxWidth().testTag("account_senders_input"),
      )

      if (errorText != null) {
        Spacer(Modifier.height(10.dp))
        Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
      }

      Spacer(Modifier.height(18.dp))
      Button(
        onClick = {
          val openingSantim =
            if (openingText.isBlank()) 0L
            else MoneyMath.parseEtbToSantim(openingText, allowNegative = true)
          if (openingSantim == null) {
            errorText = AppStrings.tr(lang, "Enter a valid opening balance.", "ትክክለኛ መጀመሪያ ቀሪ ያስገቡ።", "Haftee jalqabaa sirrii galchi.")
          } else {
            isSaving = true
            scope.launch {
              val res =
                onSave(
                  existing?.id ?: 0L,
                  name,
                  selectedType,
                  openingSantim,
                  senderIds,
                  existing?.archived ?: false,
                  selectedCustomType,
                  selectedIconKey,
                  selectedColorHex,
                  selectedCurrency.code,
                )
              isSaving = false
              if (res is LedgerResult.Success) onDismiss()
              else if (res is LedgerResult.Error) errorText = res.message
            }
          }
        },
        enabled = !isSaving,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("save_account_button"),
      ) {
        Text(
          when {
            isSaving -> AppStrings.saving(lang)
            existing == null -> AppStrings.tr(lang, "Create Account", "ሂሳብ ፍጠር", "Herrega Uumi")
            else -> AppStrings.tr(lang, "Save Changes", "ለውጦችን አስቀምጥ", "Jijjiirama Olkaa'i")
          }
        )
      }

      if (existing != null) {
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedButton(
            onClick = { onToggleArchive(existing) },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          ) {
            Icon(
              if (existing.archived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
              contentDescription = null,
            )
            Spacer(Modifier.padding(start = 6.dp))
            Text(if (existing.archived) AppStrings.restore(lang) else AppStrings.archive(lang))
          }
          OutlinedButton(
            onClick = { onDelete(existing) },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          ) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
            Spacer(Modifier.padding(start = 6.dp))
            Text(AppStrings.delete(lang))
          }
        }
      }
    }
  }
}
