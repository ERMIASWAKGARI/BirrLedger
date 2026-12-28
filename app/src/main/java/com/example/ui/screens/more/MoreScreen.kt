package com.example.ui.screens.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.LedgerListRow
import com.example.ui.util.AppStrings
import com.example.ui.util.LocalAppLanguage
import com.example.ui.viewmodel.LedgerUiState

@Composable
fun MoreScreen(
  uiState: LedgerUiState,
  onOpenAccounts: () -> Unit,
  onOpenCategories: () -> Unit,
  onOpenReviewInbox: () -> Unit,
  onOpenSmsTemplates: () -> Unit,
  onOpenPasteSms: () -> Unit,
  onOpenSmsPermissions: () -> Unit,
  onOpenSecurity: () -> Unit,
  onOpenReminders: () -> Unit,
  onOpenExportRestore: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val lang = LocalAppLanguage.current
  val activeAccountCount = uiState.activeAccounts.size
  val activeCategoryCount = uiState.categories.count { !it.archived }
  val startDay = uiState.settings.paydayStartDay

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp, start = 16.dp, end = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Text(
        text = AppStrings.navMore(lang),
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.padding(horizontal = 4.dp),
      )
    }

    item {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column {
          LedgerListRow(
            title = AppStrings.accounts(lang),
            subtitle = AppStrings.tr(
              lang,
              "$activeAccountCount active account(s)",
              "$activeAccountCount ንቁ ሂሳቦች",
              "Herrega hojjetu $activeAccountCount",
            ),
            icon = Icons.Rounded.AccountBalanceWallet,
            iconTint = MaterialTheme.colorScheme.primary,
            onClick = onOpenAccounts,
            modifier = Modifier.testTag("more_accounts_row"),
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
          )
          HorizontalDivider(Modifier.padding(start = 70.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
          LedgerListRow(
            title = AppStrings.tr(lang, "Categories", "ምድቦች", "Gosoota"),
            subtitle = AppStrings.tr(
              lang,
              "$activeCategoryCount categories",
              "$activeCategoryCount ምድቦች",
              "Gosoota $activeCategoryCount",
            ),
            icon = Icons.Rounded.Category,
            iconTint = MaterialTheme.colorScheme.secondary,
            onClick = onOpenCategories,
            modifier = Modifier.testTag("more_categories_row"),
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
          )
          HorizontalDivider(Modifier.padding(start = 70.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
          LedgerListRow(
            title = AppStrings.tr(lang, "Security & Preferences", "ደህንነት እና ምርጫዎች", "Nageenyaa fi Filannoo"),
            subtitle =
              if (uiState.settings.appLockEnabled) {
                AppStrings.tr(lang, "Lock enabled · Day $startDay", "መቆለፊያ በርቷል · ቀን $startDay", "Cufaan banaadha · Guyyaa $startDay")
              } else {
                AppStrings.tr(lang, "Lock off · Day $startDay", "መቆለፊያ ጠፍቷል · ቀን $startDay", "Cufaan cufaadha · Guyyaa $startDay")
              },
            icon = Icons.Rounded.Security,
            iconTint = MaterialTheme.colorScheme.tertiary,
            onClick = onOpenSecurity,
            modifier = Modifier.testTag("more_security_row"),
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
          )
        }
      }
    }

    item {
      Text(
        text = AppStrings.tr(lang, "SMS Capture", "የኤስኤምኤስ መሰብሰብ", "Qabiinsa SMS"),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
      )
    }

    item {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column {
          LedgerListRow(
            title = AppStrings.tr(lang, "Review Inbox", "የገቡ መልዕክቶች ግምገማ", "Sanduuqa Sakatta'iinsaa"),
            subtitle =
              if (uiState.pendingSmsCount > 0) {
                AppStrings.tr(
                  lang,
                  "${uiState.pendingSmsCount} awaiting review",
                  "${uiState.pendingSmsCount} ግምገማ የሚጠብቁ",
                  "${uiState.pendingSmsCount} sakatta'iinsa eeggachaa jira",
                )
              } else {
                AppStrings.tr(
                  lang,
                  "Confirm, edit, or ignore detected SMS",
                  "የተገኙ ኤስኤምኤስ ያረጋግጡ፣ ያርትዑ ወይም ይተዉ",
                  "SMS argaman mirkaneessi, gulaali ykn dhiisi",
                )
              },
            icon = Icons.Rounded.Inbox,
            iconTint = MaterialTheme.colorScheme.primary,
            onClick = onOpenReviewInbox,
            modifier = Modifier.testTag("more_inbox_row"),
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
          )
          HorizontalDivider(Modifier.padding(start = 70.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
          LedgerListRow(
            title = AppStrings.tr(lang, "SMS Formats", "የኤስኤምኤስ ቅርጸቶች", "Bifa SMS"),
            subtitle = AppStrings.tr(
              lang,
              "${uiState.smsTemplates.size} template(s)",
              "${uiState.smsTemplates.size} ቅርጸት(ቶች)",
              "Qajeelfama ${uiState.smsTemplates.size}",
            ),
            icon = Icons.Rounded.Sms,
            iconTint = MaterialTheme.colorScheme.secondary,
            onClick = onOpenSmsTemplates,
            modifier = Modifier.testTag("more_sms_templates_row"),
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
          )
          HorizontalDivider(Modifier.padding(start = 70.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
          LedgerListRow(
            title = AppStrings.tr(lang, "Paste SMS", "ኤስኤምኤስ ለጥፍ", "SMS Maxxansi"),
            subtitle = AppStrings.tr(
              lang,
              "Parse copied bank or wallet messages",
              "የተቀዱ የባንክ ወይም የዋሌት መልዕክቶችን ያንብቡ",
              "Ergaalee baankii ykn borsaa garagalfaman dubbisi",
            ),
            icon = Icons.Rounded.ContentPaste,
            iconTint = MaterialTheme.colorScheme.tertiary,
            onClick = onOpenPasteSms,
            modifier = Modifier.testTag("more_paste_sms_row"),
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
          )
          HorizontalDivider(Modifier.padding(start = 70.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
          LedgerListRow(
            title = AppStrings.tr(lang, "SMS Permission", "የኤስኤምኤስ ፈቃድ", "Hayyama SMS"),
            subtitle = AppStrings.tr(
              lang,
              "Manage SMS alert access",
              "የኤስኤምኤስ ማሳወቂያ ፈቃድ ያስተዳድሩ",
              "Hayyama beeksisa SMS bulchi",
            ),
            icon = Icons.Rounded.Security,
            iconTint = MaterialTheme.colorScheme.primary,
            onClick = onOpenSmsPermissions,
            modifier = Modifier.testTag("more_sms_permission_row"),
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
          )
        }
      }
    }

    item {
      Text(
        text = AppStrings.tr(lang, "Reminders & Backup", "ማስታወሻዎች እና ምትኬ", "Yaadachiisaa fi Kuusaa"),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
      )
    }

    item {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column {
          LedgerListRow(
            title = AppStrings.tr(lang, "Reminders", "ማስታወሻዎች", "Yaadachiisa"),
            subtitle = run {
              val activeCount =
                listOf(
                  uiState.settings.dailyCashReminderEnabled,
                  uiState.settings.billsEqubRemindersEnabled,
                  uiState.settings.debtRemindersEnabled,
                  uiState.settings.budgetAlertsEnabled,
                ).count { it }
              if (activeCount == 0) {
                AppStrings.tr(lang, "All reminders off · Tap to configure", "ሁሉም ማስታወሻዎች ጠፍተዋል · ለማዋቀር ይንኩ", "Yaadachiisni hundi cufaadha · Qindaa'uuf tuqi")
              } else {
                AppStrings.tr(lang, "$activeCount reminder type(s) active", "$activeCount የማስታወሻ ዓይነቶች በርተዋል", "Gosa yaadachiisaa $activeCount banaadha")
              }
            },
            icon = Icons.Rounded.NotificationsActive,
            iconTint = MaterialTheme.colorScheme.primary,
            onClick = onOpenReminders,
            modifier = Modifier.testTag("more_reminders_row"),
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
          )
          HorizontalDivider(Modifier.padding(start = 70.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
          LedgerListRow(
            title = AppStrings.tr(lang, "Export & Restore", "ላክ እና መልስ", "Ergi fi Deebisi"),
            subtitle = AppStrings.tr(lang, "Back up or restore your data", "ውሂብዎን ምትኬ ያድርጉ ወይም ይመልሱ", "Daataa kee kuusi ykn deebisi"),
            icon = Icons.Rounded.Backup,
            iconTint = MaterialTheme.colorScheme.secondary,
            onClick = onOpenExportRestore,
            modifier = Modifier.testTag("more_export_restore_row"),
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
          )
        }
      }
    }
  }
}
