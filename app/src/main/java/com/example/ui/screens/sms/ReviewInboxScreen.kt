package com.example.ui.screens.sms

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.PendingSmsEntity
import com.example.data.repository.LedgerResult
import com.example.data.repository.SmsPlanLink
import com.example.domain.ledger.BalanceCalculator
import com.example.domain.model.DebtStatus
import com.example.domain.model.PendingSmsStatus
import com.example.domain.model.SmsDirection
import com.example.domain.model.TransactionType
import com.example.domain.money.MoneyMath
import com.example.domain.sms.AiParsedSmsDraft
import com.example.domain.sms.AiTemplateDraft
import com.example.platform.sms.SmsPermissionHelper
import com.example.ui.components.EmptyStateView
import com.example.ui.components.TransactionEditorSheet
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.util.AppStrings
import com.example.ui.util.DateFormatHelper
import com.example.ui.util.LocalAppLanguage
import com.example.ui.viewmodel.AiSmsUiState
import com.example.ui.viewmodel.LedgerUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReviewInboxScreen(
  uiState: LedgerUiState,
  aiSmsState: AiSmsUiState = AiSmsUiState.Idle,
  onBack: () -> Unit,
  onOpenPermissionScreen: () -> Unit,
  onOpenPasteSms: () -> Unit,
  onCreateTemplateFromSms: (sender: String, body: String) -> Unit,
  onOpenDraftedTemplate: (sender: String, body: String, draft: AiTemplateDraft) -> Unit,
  onAiParseSms: (PendingSmsEntity, (AiParsedSmsDraft) -> Unit) -> Unit,
  onAiDraftTemplate: (PendingSmsEntity, (AiTemplateDraft) -> Unit) -> Unit,
  onClearAiState: () -> Unit,
  onLookupLastCategory: suspend (String?) -> Long?,
  onConfirmPending: suspend (
    pendingId: Long,
    accountId: Long,
    toAccountId: Long?,
    type: TransactionType,
    amount: Long,
    fee: Long,
    categoryId: Long?,
    counterparty: String?,
    note: String?,
    occurredAt: Long,
    reference: String?,
    adjustToReportedBalance: Long?,
  ) -> LedgerResult<Long>,
  onConfirmWithPlanLink: suspend (
    pendingId: Long,
    link: SmsPlanLink,
    accountId: Long,
    amountSantim: Long,
    feeSantim: Long,
    occurredAt: Long,
    reference: String?,
    note: String?,
  ) -> LedgerResult<Long>,
  onIgnorePending: (Long) -> Unit,
) {
  BackHandler(onBack = onBack)
  val lang = LocalAppLanguage.current
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val ledgerColors = LocalLedgerColors.current
  val hasPermission = remember { SmsPermissionHelper.hasReceiveSmsPermission(context) }

  val pendingItems = remember(uiState.pendingSmsItems) {
    uiState.pendingSmsItems.filter { it.status == PendingSmsStatus.PENDING }
  }
  val unrecognisedItems = remember(uiState.pendingSmsItems) {
    uiState.pendingSmsItems.filter { it.status == PendingSmsStatus.UNRECOGNISED }
  }

  var selectedTab by remember { mutableIntStateOf(if (pendingItems.isNotEmpty() || unrecognisedItems.isEmpty()) 0 else 1) }
  var activeReviewItem by remember { mutableStateOf<PendingSmsEntity?>(null) }
  var activeAiDraft by remember { mutableStateOf<AiParsedSmsDraft?>(null) }
  var activeReviewAutoAdjust by remember { mutableStateOf(false) }
  var activeAiAssistItem by remember { mutableStateOf<PendingSmsEntity?>(null) }
  var activeLinkPlanItem by remember { mutableStateOf<PendingSmsEntity?>(null) }
  var suggestedCategoryId by remember { mutableStateOf<Long?>(null) }
  val hasLinkablePlans =
    remember(uiState.activeBills, uiState.activeGoals, uiState.activeEqubs, uiState.debts) {
      uiState.activeBills.isNotEmpty() ||
        uiState.activeGoals.isNotEmpty() ||
        uiState.activeEqubs.isNotEmpty() ||
        uiState.debts.any { it.status == DebtStatus.OPEN }
    }

  fun openReview(
    item: PendingSmsEntity,
    aiDraft: AiParsedSmsDraft? = null,
    autoAdjustToSms: Boolean = false,
  ) {
    activeReviewItem = item
    activeAiDraft = aiDraft
    activeReviewAutoAdjust = autoAdjustToSms
    suggestedCategoryId = null
    val cp = aiDraft?.counterparty ?: item.parsedCounterparty
    scope.launch {
      suggestedCategoryId = onLookupLastCategory(cp)
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(AppStrings.tr(lang, "Review Inbox", "የገቡ መልዕክቶች ግምገማ", "Sanduuqa Sakatta'iinsaa")) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = AppStrings.back(lang))
          }
        },
        actions = {
          IconButton(onClick = onOpenPasteSms, modifier = Modifier.testTag("inbox_paste_sms_button")) {
            Icon(Icons.Rounded.ContentPaste, contentDescription = AppStrings.tr(lang, "Paste SMS", "ኤስኤምኤስ ለጥፍ", "SMS Maxxansi"))
          }
        },
      )
    }
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      if (!hasPermission) {
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
          shape = RoundedCornerShape(14.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(Icons.Rounded.Sms, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(
              text = AppStrings.tr(
                lang,
                "Automatic SMS capture is off. Paste SMS still works.",
                "ራስ-ሰር ኤስኤምኤስ መሰብሰብ ጠፍቷል። ኤስኤምኤስ መለጠፍ ግን ይሰራል።",
                "Qabiinsi SMS ofiin cufaadha. SMS maxxansuun garuu ni hojjeta.",
              ),
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
            )
            TextButton(onClick = onOpenPermissionScreen, modifier = Modifier.heightIn(min = 48.dp)) {
              Text(AppStrings.enable(lang))
            }
          }
        }
      }

      PrimaryTabRow(selectedTabIndex = selectedTab) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          text = {
            Text(
              text = "${AppStrings.tr(lang, "Pending", "በመጠባበቅ ላይ", "Kan Eegu")} (${pendingItems.size})",
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          },
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          text = {
            Text(
              text = "${AppStrings.tr(lang, "Unrecognised", "ያልታወቀ", "Kan Hin Beekamne")} (${unrecognisedItems.size})",
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          },
        )
      }

      val activeList = if (selectedTab == 0) pendingItems else unrecognisedItems
      if (activeList.isEmpty()) {
        EmptyStateView(
          icon = Icons.Rounded.Inbox,
          title =
            if (selectedTab == 0) AppStrings.tr(lang, "Nothing pending review", "ግምገማ የሚጠብቅ የለም", "Wanti sakatta'iinsa eegu hin jiru")
            else AppStrings.tr(lang, "No unrecognised messages", "ያልታወቁ መልዕክቶች የሉም", "Ergaan hin beekamne hin jiru"),
          description = AppStrings.tr(
            lang,
            "New alerts from configured senders or pasted SMS messages will appear here.",
            "ከተዋቀሩ ላኪዎች የሚመጡ አዲስ ማሳወቂያዎች ወይም የተለጠፉ ኤስኤምኤስ እዚህ ይታያሉ።",
            "Beeksisni haaraan ykn SMS maxxanfame asitti mul'ata.",
          ),
          actionLabel = AppStrings.tr(lang, "Paste SMS", "ኤስኤምኤስ ለጥፍ", "SMS Maxxansi"),
          onAction = onOpenPasteSms,
          modifier = Modifier.padding(top = 40.dp),
        )
      } else {
        LazyColumn(
          contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 40.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          items(activeList, key = { it.id }) { item ->
            val suggestedAccount = uiState.accounts.firstOrNull { it.id == item.suggestedAccountId }
            val currentBal = item.suggestedAccountId?.let { uiState.accountBalances[it] }
            val discrepancy =
              if (
                item.parsedBalance != null &&
                item.parsedAmount != null &&
                currentBal != null &&
                item.suggestedAccountId != null
              ) {
                val txDelta =
                  BalanceCalculator.projectedDeltaForPendingSms(
                    direction = item.parsedDirection ?: SmsDirection.OUT,
                    amountSantim = item.parsedAmount,
                    feeSantim = item.parsedFee ?: 0L,
                  )
                BalanceCalculator.checkPendingSmsDiscrepancy(
                  accountId = item.suggestedAccountId,
                  currentBalance = currentBal,
                  txDeltaOnSourceAccount = txDelta,
                  reportedBalance = item.parsedBalance,
                )
              } else null

            Card(
              shape = RoundedCornerShape(18.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = item.senderId,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                  )
                  Text(
                    text = DateFormatHelper.formatShortDate(item.receivedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                  )
                }

                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = item.body,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp),
                  )
                }

                if (item.status == PendingSmsStatus.PENDING && item.parsedAmount != null) {
                  Text(
                    text = buildString {
                      append("${AppStrings.smsDirection(item.parsedDirection ?: SmsDirection.OUT, lang)} · ${MoneyMath.formatEtb(item.parsedAmount)}")
                      if ((item.parsedFee ?: 0L) > 0L) append(" · ${AppStrings.tr(lang, "Fee", "ክፍያ", "Kaffaltii")} ${MoneyMath.formatEtb(item.parsedFee!!, includeCurrency = false)}")
                      suggestedAccount?.let { append(" · ${it.name}") }
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary,
                  )
                  item.parsedCounterparty?.let {
                    Text(AppStrings.tr(lang, "Counterparty: $it", "ተቃዋሚ/ነጋዴ: $it", "Daldalaa: $it"), style = MaterialTheme.typography.bodySmall)
                  }
                  item.parsedReference?.let {
                    Text(AppStrings.tr(lang, "Ref: $it", "ማጣቀሻ: $it", "Wabii: $it"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  if (discrepancy != null && currentBal != null) {
                    if (!discrepancy.hasDiscrepancy) {
                      Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth().testTag("inbox_balance_match_${item.id}"),
                      ) {
                        Row(
                          modifier = Modifier.padding(10.dp),
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ledgerColors.income)
                          Text(
                            text = " ${AppStrings.tr(lang, "Balance will match SMS after confirming (${MoneyMath.formatEtb(discrepancy.reportedBalance)})", "ከማረጋገጥ በኋላ ቀሪ ከኤስኤምኤስ ጋር ይዛመዳል (${MoneyMath.formatEtb(discrepancy.reportedBalance)})", "Erga mirkaneeffamee hafteen SMS waliin walsima (${MoneyMath.formatEtb(discrepancy.reportedBalance)})")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                          )
                        }
                      }
                    } else {
                      Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth().testTag("inbox_balance_gap_${item.id}"),
                      ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                          Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ledgerColors.warning)
                            Text(
                              text = " ${AppStrings.tr(lang, "Prior balance gap: ${MoneyMath.formatEtb(discrepancy.difference, showPlusSign = true)}", "የቀድሞ ቀሪ ልዩነት: ${MoneyMath.formatEtb(discrepancy.difference, showPlusSign = true)}", "Garaagarummaa haftee duraa: ${MoneyMath.formatEtb(discrepancy.difference, showPlusSign = true)}")}",
                              style = MaterialTheme.typography.labelLarge,
                            )
                          }
                          Text(
                            text = AppStrings.tr(
                              lang,
                              "Now: ${MoneyMath.formatEtb(currentBal)} · After SMS: ${MoneyMath.formatEtb(discrepancy.calculatedBalance)} · SMS says: ${MoneyMath.formatEtb(discrepancy.reportedBalance)}",
                              "አሁን: ${MoneyMath.formatEtb(currentBal)} · ከኤስኤምኤስ በኋላ: ${MoneyMath.formatEtb(discrepancy.calculatedBalance)} · ኤስኤምኤስ: ${MoneyMath.formatEtb(discrepancy.reportedBalance)}",
                              "Amma: ${MoneyMath.formatEtb(currentBal)} · SMS booda: ${MoneyMath.formatEtb(discrepancy.calculatedBalance)} · SMS: ${MoneyMath.formatEtb(discrepancy.reportedBalance)}",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                          )
                          TextButton(
                            onClick = { openReview(item, autoAdjustToSms = true) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("inbox_review_fix_gap_${item.id}"),
                          ) {
                            Text(AppStrings.tr(lang, "Confirm & fix gap together", "አረጋግጥ እና ልዩነቱን አስተካክል", "Mirkaneessi & garaagarummaa sirreessi"))
                          }
                        }
                      }
                    }
                  }

                  val fontScale = LocalDensity.current.fontScale
                  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val stack = maxWidth < 300.dp || fontScale > 1.25f
                    if (stack) {
                      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                          onClick = { openReview(item) },
                          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("inbox_confirm_${item.id}"),
                        ) {
                          Text(AppStrings.tr(lang, "Confirm / Edit", "አረጋግጥ / አርትዕ", "Mirkaneessi / Gulaali"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                          onClick = { onIgnorePending(item.id) },
                          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                          Text(AppStrings.ignore(lang), maxLines = 1, softWrap = false)
                        }
                      }
                    } else {
                      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                          onClick = { openReview(item) },
                          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("inbox_confirm_${item.id}"),
                        ) {
                          Text(AppStrings.tr(lang, "Confirm / Edit", "አረጋግጥ / አርትዕ", "Mirkaneessi / Gulaali"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                          onClick = { onIgnorePending(item.id) },
                          modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                          Text(AppStrings.ignore(lang), maxLines = 1, softWrap = false)
                        }
                      }
                    }
                  }
                  if (hasLinkablePlans) {
                    TextButton(
                      onClick = { activeLinkPlanItem = item },
                      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("inbox_link_plan_${item.id}"),
                    ) {
                      Icon(Icons.Rounded.Link, contentDescription = null)
                      Spacer(Modifier.width(6.dp))
                      Text(AppStrings.tr(lang, "Link to Plan (Bill, Goal, Equb, Debt)", "ከዕቅድ ጋር አገናኝ (ሂሳብ፣ ግብ፣ እቁብ፣ ብድር)", "Karoora waliin walqabsiisi"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                  }
                } else {
                  val fontScale = LocalDensity.current.fontScale
                  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val stack = maxWidth < 290.dp || fontScale > 1.25f
                    if (stack) {
                      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                          onClick = { openReview(item) },
                          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                          Text(AppStrings.tr(lang, "Enter", "መዝግብ", "Galchi"), maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                          onClick = { onCreateTemplateFromSms(item.senderId, item.body) },
                          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                          Text(AppStrings.tr(lang, "Template", "ቅርጸት", "Qajeelfama"), maxLines = 1, softWrap = false)
                        }
                      }
                    } else {
                      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                          onClick = { openReview(item) },
                          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                          Text(AppStrings.tr(lang, "Enter", "መዝግብ", "Galchi"), maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                          onClick = { onCreateTemplateFromSms(item.senderId, item.body) },
                          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                          Text(AppStrings.tr(lang, "Template", "ቅርጸት", "Qajeelfama"), maxLines = 1, softWrap = false)
                        }
                      }
                    }
                  }
                  OutlinedButton(
                    onClick = {
                      onClearAiState()
                      activeAiAssistItem = item
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("inbox_ai_assist_${item.id}"),
                  ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(AppStrings.tr(lang, "Parse / Draft Template", "ተንትን / ቅርጸት ፍጠር", "Dubbisi / Qajeelfama Qopheessi"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                  FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    if (hasLinkablePlans) {
                      TextButton(
                        onClick = { activeLinkPlanItem = item },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("inbox_link_plan_${item.id}"),
                      ) {
                        Icon(Icons.Rounded.Link, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(AppStrings.tr(lang, "Link to Plan", "ከዕቅድ ጋር አገናኝ", "Karoora waliin walqabsiisi"), maxLines = 1, softWrap = false)
                      }
                    } else {
                      Spacer(Modifier.width(1.dp))
                    }
                    TextButton(
                      onClick = { onIgnorePending(item.id) },
                      modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                      Text(AppStrings.ignore(lang), maxLines = 1, softWrap = false)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  activeReviewItem?.let { item ->
    val draft = activeAiDraft
    val effectiveDirection = draft?.direction ?: item.parsedDirection
    val prefillType =
      when (effectiveDirection) {
        SmsDirection.IN -> TransactionType.INCOME
        SmsDirection.TRANSFER -> TransactionType.TRANSFER
        SmsDirection.OUT, null -> TransactionType.EXPENSE
      }
    val effectiveAmount = draft?.amountSantim ?: item.parsedAmount
    val effectiveFee = draft?.feeSantim ?: item.parsedFee
    val effectiveCounterparty = draft?.counterparty ?: item.parsedCounterparty.orEmpty()
    val effectiveReference = draft?.reference ?: item.parsedReference.orEmpty()
    val effectiveNote =
      if (draft?.note != null) "${draft.note} (${item.senderId})"
      else "From ${item.senderId}"

    TransactionEditorSheet(
      existing = null,
      accounts = uiState.activeAccounts.ifEmpty { uiState.accounts },
      categories = uiState.categories,
      titleOverride =
        if (draft != null) AppStrings.tr(lang, "Confirm AI-Parsed Entry", "በAI የተነበበ መዝገብ አረጋግጥ", "Galmee AI dubbifame mirkaneessi")
        else AppStrings.tr(lang, "Confirm SMS Entry", "የኤስኤምኤስ መዝገብ አረጋግጥ", "Galmee SMS mirkaneessi"),
      saveLabelOverride = AppStrings.tr(lang, "Confirm & Save", "አረጋግጥ እና አስቀምጥ", "Mirkaneessi & Olkaa'i"),
      prefillType = prefillType,
      prefillAmountText = effectiveAmount?.let { MoneyMath.santimToInputString(it) }.orEmpty(),
      prefillFeeText = effectiveFee?.takeIf { it > 0L }?.let { MoneyMath.santimToInputString(it) }.orEmpty(),
      prefillAccountId = item.suggestedAccountId,
      prefillCategoryId = suggestedCategoryId,
      prefillCounterparty = effectiveCounterparty,
      prefillReference = effectiveReference,
      prefillNote = effectiveNote,
      prefillOccurredAt = item.receivedAt,
      accountBalances = uiState.accountBalances,
      reportedBalanceSantim = draft?.balanceSantim ?: item.parsedBalance,
      initialAutoAdjustToReportedBalance = activeReviewAutoAdjust,
      onLookupLastCategory = onLookupLastCategory,
      onDismiss = {
        activeReviewItem = null
        activeAiDraft = null
        activeReviewAutoAdjust = false
      },
      onSaveWithReconciliation = { _, accId, toAccId, type, amount, fee, catId, counterparty, note, occurredAt, ref, adjustTo ->
        onConfirmPending(item.id, accId, toAccId, type, amount, fee, catId, counterparty, note, occurredAt, ref, adjustTo)
      },
      onSave = { _, accId, toAccId, type, amount, fee, catId, counterparty, note, occurredAt, ref ->
        onConfirmPending(item.id, accId, toAccId, type, amount, fee, catId, counterparty, note, occurredAt, ref, null)
      },
    )
  }

  activeAiAssistItem?.let { item ->
    AiSmsAssistDialog(
      pendingSms = item,
      aiState = aiSmsState,
      onParseSms = {
        onAiParseSms(item) { parsed ->
          activeAiAssistItem = null
          openReview(item, aiDraft = parsed)
        }
      },
      onDraftTemplate = {
        onAiDraftTemplate(item) { drafted ->
          activeAiAssistItem = null
          onOpenDraftedTemplate(item.senderId, item.body, drafted)
        }
      },
      onDismiss = {
        onClearAiState()
        activeAiAssistItem = null
      },
    )
  }

  activeLinkPlanItem?.let { item ->
    LinkSmsToPlanDialog(
      pendingSms = item,
      uiState = uiState,
      onConfirm = onConfirmWithPlanLink,
      onDismiss = { activeLinkPlanItem = null },
    )
  }
}
