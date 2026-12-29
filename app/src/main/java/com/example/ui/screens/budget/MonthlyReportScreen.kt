package com.example.ui.screens.budget

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.LedgerResult
import com.example.domain.money.MoneyMath
import com.example.domain.report.RankedAmountItem
import com.example.domain.schedule.RecurrenceCalculator
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.util.AppStrings
import com.example.ui.util.DateFormatHelper
import com.example.ui.viewmodel.LedgerUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyReportScreen(
  uiState: LedgerUiState,
  onBack: () -> Unit,
  onGeneratePdf: suspend () -> LedgerResult<ByteArray>,
) {
  BackHandler(onBack = onBack)
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val ledgerColors = LocalLedgerColors.current
  val lang = uiState.settings.appLanguage
  val primaryCode = uiState.settings.primaryCurrency.code
  val report = uiState.monthlyReport

  var isExporting by remember { mutableStateOf(false) }
  var banner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

  val pdfLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
      if (uri == null) return@rememberLauncherForActivityResult
      isExporting = true
      banner = null
      scope.launch {
        when (val result = onGeneratePdf()) {
          is LedgerResult.Error -> banner = false to result.message
          is LedgerResult.Success -> {
            val writeError =
              withContext(Dispatchers.IO) {
                try {
                  context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(result.value)
                  } ?: return@withContext "Could not open the chosen file."
                  null
                } catch (e: Exception) {
                  e.message ?: "Failed to save PDF."
                }
              }
            banner =
              if (writeError == null) true to AppStrings.tr(lang, "Monthly statement PDF saved.", "ወርሃዊ ሪፖርት PDF ተቀምጧል።", "Gabaasni ji'aa PDF olkaa'ameera.")
              else false to writeError
          }
        }
        isExporting = false
      }
    }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(AppStrings.monthlyReport(lang)) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("report_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = AppStrings.back(lang))
          }
        },
      )
    }
  ) { innerPadding ->
    if (report == null) {
      Column(
        modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(AppStrings.tr(lang, "No data yet", "ገና ምንም መረጃ የለም", "Amma daataan hin jiru"), style = MaterialTheme.typography.titleMedium)
      }
      return@Scaffold
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 40.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      banner?.let { (ok, text) ->
        item {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (ok) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth().testTag("report_status_banner"),
          ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
              Icon(
                if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = if (ok) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (ok) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }
      }

      // Period header + export PDF CTA
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = DateFormatHelper.formatPeriodRange(report.currentPeriod),
              style = MaterialTheme.typography.titleLarge,
            )
            Text(
              text = AppStrings.tr(
                lang,
                "Compared with ${DateFormatHelper.formatPeriodRange(report.previousPeriod)}",
                "ከ${DateFormatHelper.formatPeriodRange(report.previousPeriod)} ጋር ሲነጻጸር",
                "${DateFormatHelper.formatPeriodRange(report.previousPeriod)} waliin madaalame",
              ),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val rate = report.savingsRatePercent
            Surface(
              shape = RoundedCornerShape(12.dp),
              color =
                if (report.currentNetSavings >= 0L) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(AppStrings.tr(lang, "Savings rate", "የቁጠባ መጠን", "Hamma qusannaa"), style = MaterialTheme.typography.labelLarge)
                Text(
                  text = if (rate != null) "$rate% (${MoneyMath.formatAmount(report.currentNetSavings, primaryCode)})" else MoneyMath.formatAmount(report.currentNetSavings, primaryCode),
                  style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
            Button(
              enabled = !isExporting,
              onClick = {
                val today = RecurrenceCalculator.todayIso()
                pdfLauncher.launch("birrledger-report-$today.pdf")
              },
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("export_report_pdf_button"),
            ) {
              Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text(
                if (isExporting) AppStrings.tr(lang, "Creating PDF...", "PDF በመፍጠር ላይ...", "PDF uumamaa jira...")
                else AppStrings.tr(lang, "Export Monthly PDF", "ወርሃዊ PDF ላክ", "PDF Ji'aa Baasi"),
              )
            }
          }
        }
      }

      // Month-over-month comparison card
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(AppStrings.tr(lang, "Month-over-Month", "ከወር ወደ ወር", "Ji'aa Ji'atti"), style = MaterialTheme.typography.titleMedium)
            ComparisonRow(
              label = AppStrings.income(lang),
              current = report.currentSummary.income,
              previous = report.previousSummary.income,
              deltaPercent = report.incomeDeltaPercent,
              positiveIsGood = true,
              currencyCode = primaryCode,
              incomeColor = ledgerColors.income,
              expenseColor = ledgerColors.expense,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ComparisonRow(
              label = AppStrings.spending(lang),
              current = report.currentSummary.spending,
              previous = report.previousSummary.spending,
              deltaPercent = report.spendingDeltaPercent,
              positiveIsGood = false,
              currencyCode = primaryCode,
              incomeColor = ledgerColors.income,
              expenseColor = ledgerColors.expense,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ComparisonRow(
              label = AppStrings.fees(lang),
              current = report.currentSummary.fees,
              previous = report.previousSummary.fees,
              deltaPercent = report.feesDeltaPercent,
              positiveIsGood = false,
              currencyCode = primaryCode,
              incomeColor = ledgerColors.income,
              expenseColor = ledgerColors.expense,
            )
          }
        }
      }

      // Top Categories
      item {
        RankedListCard(
          title = AppStrings.tr(lang, "Top Categories", "ዋና ምድቦች", "Gosa Gurguddoo"),
          emptyText = AppStrings.tr(lang, "No spending recorded this period.", "በዚህ ጊዜ ምንም ወጪ አልተመዘገበም።", "Yeroo kana baasiin hin galmaa'ne."),
          items = report.topCategories,
          currencyCode = primaryCode,
        )
      }

      // Top Merchants
      item {
        RankedListCard(
          title = AppStrings.tr(lang, "Top Merchants", "ዋና ነጋዴዎች", "Daldaltoota Gurguddoo"),
          emptyText = AppStrings.tr(lang, "No merchants recorded this period.", "በዚህ ጊዜ ምንም ነጋዴ አልተመዘገበም።", "Yeroo kana daldalaan hin galmaa'ne."),
          items = report.topMerchants,
          currencyCode = primaryCode,
        )
      }
    }
  }
}

@Composable
private fun ComparisonRow(
  label: String,
  current: Long,
  previous: Long,
  deltaPercent: Int?,
  positiveIsGood: Boolean,
  currencyCode: String,
  incomeColor: androidx.compose.ui.graphics.Color,
  expenseColor: androidx.compose.ui.graphics.Color,
) {
  val lang = com.example.ui.util.LocalAppLanguage.current
  val deltaText =
    when {
      deltaPercent == null -> AppStrings.tr(lang, "No prior data", "የቀድሞ መረጃ የለም", "Daataan duraa hin jiru")
      deltaPercent > 0 -> "+$deltaPercent%"
      else -> "$deltaPercent%"
    }
  val deltaColor =
    when {
      deltaPercent == null || deltaPercent == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
      (deltaPercent > 0) == positiveIsGood -> incomeColor
      else -> expenseColor
    }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
      Text(label, style = MaterialTheme.typography.titleSmall)
      Text(
        text = AppStrings.tr(lang, "Last period: ${MoneyMath.formatAmount(previous, currencyCode)}", "ያለፈው ጊዜ: ${MoneyMath.formatAmount(previous, currencyCode)}", "Yeroo darbe: ${MoneyMath.formatAmount(previous, currencyCode)}"),
        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Column(horizontalAlignment = Alignment.End) {
      Text(
        text = MoneyMath.formatAmount(current, currencyCode),
        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = deltaText,
        style = MaterialTheme.typography.labelSmall,
        color = deltaColor,
      )
    }
  }
}

@Composable
private fun RankedListCard(
  title: String,
  emptyText: String,
  items: List<RankedAmountItem>,
  currencyCode: String,
) {
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(title, style = MaterialTheme.typography.titleMedium)
      if (items.isEmpty()) {
        Text(emptyText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      } else {
        items.forEachIndexed { idx, item ->
          if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
              Text(
                text = "${idx + 1}. ${item.label}",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val lang = com.example.ui.util.LocalAppLanguage.current
              Text(
                text = AppStrings.tr(lang, "${item.count} transaction${if (item.count == 1) "" else "s"}", "${item.count} ግብይት(ቶች)", "Daldala ${item.count}"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = MoneyMath.formatAmount(item.amountSantim, currencyCode),
              style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}
