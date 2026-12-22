package com.example.ui.screens.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp, start = 16.dp, end = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Text(
        text = "More",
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
            title = "Accounts",
            subtitle = "${uiState.activeAccounts.size} active account(s)",
            icon = Icons.Rounded.AccountBalanceWallet,
            iconTint = MaterialTheme.colorScheme.primary,
            onClick = onOpenAccounts,
            modifier = Modifier.testTag("more_accounts_row"),
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
          )
          HorizontalDivider(Modifier.padding(start = 70.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
          LedgerListRow(
            title = "Categories",
            subtitle = "${uiState.categories.count { !it.archived }} active expense & income categories",
            icon = Icons.Rounded.Category,
            iconTint = MaterialTheme.colorScheme.secondary,
            onClick = onOpenCategories,
            modifier = Modifier.testTag("more_categories_row"),
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
          )
          HorizontalDivider(Modifier.padding(start = 70.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
          LedgerListRow(
            title = "Security & Preferences",
            subtitle = if (uiState.settings.appLockEnabled) "Lock enabled · Day ${uiState.settings.paydayStartDay}" else "Lock off · Day ${uiState.settings.paydayStartDay}",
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
        text = "SMS Capture",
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
            title = "Review Inbox",
            subtitle = if (uiState.pendingSmsCount > 0) "${uiState.pendingSmsCount} awaiting review" else "Confirm, edit, or ignore detected SMS",
            icon = Icons.Rounded.Inbox,
            iconTint = MaterialTheme.colorScheme.primary,
            onClick = onOpenReviewInbox,
            modifier = Modifier.testTag("more_inbox_row"),
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
          )
          HorizontalDivider(Modifier.padding(start = 70.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
          LedgerListRow(
            title = "SMS Formats",
            subtitle = "${uiState.smsTemplates.size} user-editable template(s)",
            icon = Icons.Rounded.Sms,
            iconTint = MaterialTheme.colorScheme.secondary,
            onClick = onOpenSmsTemplates,
            modifier = Modifier.testTag("more_sms_templates_row"),
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
          )
          HorizontalDivider(Modifier.padding(start = 70.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
          LedgerListRow(
            title = "Paste SMS",
            subtitle = "Parse copied bank or wallet messages",
            icon = Icons.Rounded.ContentPaste,
            iconTint = MaterialTheme.colorScheme.tertiary,
            onClick = onOpenPasteSms,
            modifier = Modifier.testTag("more_paste_sms_row"),
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
          )
          HorizontalDivider(Modifier.padding(start = 70.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
          LedgerListRow(
            title = "SMS Permission",
            subtitle = "Plain explanation & RECEIVE_SMS settings",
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
        text = "Reminders & Backup",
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
            title = "Reminders",
            subtitle =
              buildString {
                val activeCount =
                  listOf(
                    uiState.settings.dailyCashReminderEnabled,
                    uiState.settings.billsEqubRemindersEnabled,
                    uiState.settings.debtRemindersEnabled,
                    uiState.settings.budgetAlertsEnabled,
                  ).count { it }
                if (activeCount == 0) append("All reminders off · Tap to configure")
                else append("$activeCount reminder type(s) on · Survives reboot")
              },
            icon = Icons.Rounded.NotificationsActive,
            iconTint = MaterialTheme.colorScheme.primary,
            onClick = onOpenReminders,
            modifier = Modifier.testTag("more_reminders_row"),
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
          )
          HorizontalDivider(Modifier.padding(start = 70.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
          LedgerListRow(
            title = "Export & Restore",
            subtitle = "Encrypted JSON backup, CSV export, validated restore",
            icon = Icons.Rounded.Backup,
            iconTint = MaterialTheme.colorScheme.secondary,
            onClick = onOpenExportRestore,
            modifier = Modifier.testTag("more_export_restore_row"),
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
          )
        }
      }
    }

    item {
      Text(
        text = "BirrLedger · Local-first · RECEIVE_SMS only · AI runs only when tapped",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
      )
    }
  }
}
