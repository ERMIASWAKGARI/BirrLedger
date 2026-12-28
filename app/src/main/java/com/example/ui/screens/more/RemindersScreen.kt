package com.example.ui.screens.more

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.platform.notifications.NotificationHelper
import com.example.ui.util.AppStrings
import com.example.ui.util.LocalAppLanguage
import com.example.ui.viewmodel.LedgerUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(
  uiState: LedgerUiState,
  onBack: () -> Unit,
  onSetDailyCashEnabled: (Boolean) -> Unit,
  onSetDailyCashTime: (Int, Int) -> Unit,
  onSetBillsEqubEnabled: (Boolean) -> Unit,
  onSetDebtEnabled: (Boolean) -> Unit,
  onSetBudgetAlertsEnabled: (Boolean) -> Unit,
  onSetLeadDays: (Int) -> Unit,
  onSendTestNotification: () -> Unit,
) {
  BackHandler(onBack = onBack)
  val lang = LocalAppLanguage.current
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var canNotify by remember { mutableStateOf(NotificationHelper.canPostNotifications(context)) }
  var permissionDeniedOnce by remember { mutableStateOf(false) }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        canNotify = NotificationHelper.canPostNotifications(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      canNotify = granted || NotificationHelper.canPostNotifications(context)
      if (!granted) permissionDeniedOnce = true
    }

  val settings = uiState.settings
  val hourOptions = remember { listOf(19, 20, 21, 22) }
  val leadOptions = listOf(
    0 to AppStrings.tr(lang, "Same day", "በዚያው ቀን", "Guyyaa sana"),
    1 to AppStrings.tr(lang, "1 day before", "1 ቀን በፊት", "Guyyaa 1 dura"),
    3 to AppStrings.tr(lang, "3 days before", "3 ቀን በፊት", "Guyyaa 3 dura"),
  )

  fun requestNotifyIfNeeded(afterGrant: () -> Unit) {
    if (canNotify || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
      afterGrant()
    } else {
      afterGrant()
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(AppStrings.tr(lang, "Reminders", "ማስታወሻዎች", "Yaadachiisa")) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("reminders_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = AppStrings.back(lang))
          }
        },
      )
    }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 40.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Android 13+ notification permission status card
      item {
        val containerColor =
          if (canNotify) MaterialTheme.colorScheme.secondaryContainer
          else MaterialTheme.colorScheme.errorContainer
        val contentColor =
          if (canNotify) MaterialTheme.colorScheme.onSecondaryContainer
          else MaterialTheme.colorScheme.onErrorContainer

        Surface(
          shape = RoundedCornerShape(20.dp),
          color = containerColor,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                if (canNotify) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                contentDescription = null,
                tint = contentColor,
              )
              Spacer(Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text =
                    if (canNotify) AppStrings.tr(lang, "Notifications enabled", "ማሳወቂያዎች በርተዋል", "Beeksisni banaadha")
                    else AppStrings.tr(lang, "Notification permission needed", "የማሳወቂያ ፈቃድ ያስፈልጋል", "Hayyamni beeksisaa barbaachisa"),
                  style = MaterialTheme.typography.titleMedium,
                  color = contentColor,
                )
                Text(
                  text =
                    if (canNotify) {
                      AppStrings.tr(lang, "You'll receive scheduled reminders.", "የተመደቡ ማስታወሻዎችን ይደርስዎታል።", "Yaadachiisa sagantaa qabu ni argatta.")
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                      AppStrings.tr(
                        lang,
                        "Android 13+ requires permission to display daily, bill, debt, and budget reminders.",
                        "Android 13+ የዕለት፣ የሂሳብ፣ የብድር እና የበጀት ማስታወሻዎችን ለማሳየት ፈቃድ ይፈልጋል።",
                        "Android 13+ yaadachiisa guyyaa, kaffaltii, liqii fi baajataa agarsiisuuf hayyama barbaada.",
                      )
                    } else {
                      AppStrings.tr(
                        lang,
                        "Notifications are currently disabled for BirrLedger in system settings.",
                        "ማሳወቂያዎች በስርዓት ቅንብሮች ውስጥ ለ BirrLedger ጠፍተዋል።",
                        "Beeksisni BirrLedger qindaa'ina sirnaa keessatti cufameera.",
                      )
                    },
                  style = MaterialTheme.typography.bodySmall,
                  color = contentColor.copy(alpha = 0.9f),
                )
              }
            }

            if (!canNotify) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissionDeniedOnce) {
                  Button(
                    onClick = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("reminders_allow_notifications_button"),
                  ) {
                    Text(AppStrings.tr(lang, "Allow Notifications", "ማሳወቂያዎችን ፍቀድ", "Beeksisa Hayyami"))
                  }
                }
                OutlinedButton(
                  onClick = {
                    val intent =
                      Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                          action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                          data = Uri.fromParts("package", context.packageName, null)
                        }
                      }
                    runCatching { context.startActivity(intent) }
                  },
                  modifier = Modifier.heightIn(min = 48.dp).testTag("reminders_open_settings_button"),
                ) {
                  Text(AppStrings.tr(lang, "Open Settings", "ቅንብሮችን ክፈት", "Qindaa'ina Bani"))
                }
              }
            }
          }
        }
      }

      // Daily cash entry reminder
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ToggleRow(
              title = AppStrings.tr(lang, "Daily Cash Entry", "ዕለታዊ ጥሬ ገንዘብ መዝገብ", "Galmee Maallaqa Guyyaa"),
              subtitle = AppStrings.tr(
                lang,
                "Remind me at ${formatHour(settings.dailyReminderHour, settings.dailyReminderMinute)} to log cash spending",
                "የጥሬ ገንዘብ ወጪን ለመመዝገብ በ${formatHour(settings.dailyReminderHour, settings.dailyReminderMinute)} አስታውሰኝ",
                "Baasii maallaqaa galmeessuuf ${formatHour(settings.dailyReminderHour, settings.dailyReminderMinute)} irratti na yaadachiisi",
              ),
              checked = settings.dailyCashReminderEnabled,
              testTag = "reminder_daily_cash_switch",
              onCheckedChange = { enabled ->
                if (enabled) requestNotifyIfNeeded { onSetDailyCashEnabled(true) }
                else onSetDailyCashEnabled(false)
              },
            )
            if (settings.dailyCashReminderEnabled) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                  AppStrings.tr(lang, "Time:", "ሰዓት:", "Sa'aatii:"),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                hourOptions.forEach { hour ->
                  FilterChip(
                    selected = settings.dailyReminderHour == hour,
                    onClick = { onSetDailyCashTime(hour, 0) },
                    label = { Text(formatHour(hour, 0)) },
                    modifier = Modifier.heightIn(min = 48.dp),
                  )
                }
              }
            }
          }
        }
      }

      // Due dates (Bills, Equb, Debts)
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ToggleRow(
              title = AppStrings.tr(lang, "Bills & Equb Due Dates", "የሂሳብ እና እቁብ መክፈያ ቀናት", "Guyyaa Kaffaltii fi Iqqubii"),
              subtitle = AppStrings.tr(lang, "Checked every morning at 9:00 AM", "በየጠዋቱ 3:00 (9:00 AM) ይፈተሻል", "Ganama hunda sa'aatii 9:00 AM ilaalama"),
              checked = settings.billsEqubRemindersEnabled,
              testTag = "reminder_bills_equb_switch",
              onCheckedChange = { enabled ->
                if (enabled) requestNotifyIfNeeded { onSetBillsEqubEnabled(true) }
                else onSetBillsEqubEnabled(false)
              },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ToggleRow(
              title = AppStrings.tr(lang, "Debt Due Dates", "የብድር መክፈያ ቀናት", "Guyyaa Kaffaltii Liqii"),
              subtitle = AppStrings.tr(lang, "Open money lent or borrowed with a due date", "የመክፈያ ቀን ያላቸው ክፍት ብድሮች", "Liqii banaa guyyaa kaffaltii qaban"),
              checked = settings.debtRemindersEnabled,
              testTag = "reminder_debts_switch",
              onCheckedChange = { enabled ->
                if (enabled) requestNotifyIfNeeded { onSetDebtEnabled(true) }
                else onSetDebtEnabled(false)
              },
            )
            if (settings.billsEqubRemindersEnabled || settings.debtRemindersEnabled) {
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
              Text(AppStrings.tr(lang, "Notify me:", "አሳውቀኝ:", "Na beeksisi:"), style = MaterialTheme.typography.labelLarge)
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                leadOptions.forEach { (days, label) ->
                  FilterChip(
                    selected = settings.reminderLeadDays == days,
                    onClick = { onSetLeadDays(days) },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp),
                  )
                }
              }
            }
          }
        }
      }

      // Budget warnings
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            ToggleRow(
              title = AppStrings.tr(lang, "Budget Alerts", "የበጀት ማንቂያዎች", "Akeekkachiisa Baajataa"),
              subtitle = AppStrings.tr(lang, "Warn when spending nears or reaches a limit", "ወጪ ወደ ገደቡ ሲቃረብ ወይም ሲደርስ ያስጠነቅቃል", "Baasiin yeroo daangatti dhiyaatu ykn gahu akeekkachiisa"),
              checked = settings.budgetAlertsEnabled,
              testTag = "reminder_budget_switch",
              onCheckedChange = { enabled ->
                if (enabled) requestNotifyIfNeeded { onSetBudgetAlertsEnabled(true) }
                else onSetBudgetAlertsEnabled(false)
              },
            )
          }
        }
      }

      // Test notification + reboot persistence note
      item {
        OutlinedButton(
          onClick = {
            if (!canNotify && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
              onSendTestNotification()
            }
          },
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("reminders_test_button"),
        ) {
          Text(AppStrings.tr(lang, "Send Test Reminder", "የሙከራ ማስታወሻ ላክ", "Yaadachiisa Yaalii Ergi"))
        }
      }
    }
  }
}

@Composable
private fun ToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleMedium)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}

private fun formatHour(hour: Int, minute: Int): String {
  val suffix = if (hour >= 12) "PM" else "AM"
  val h12 =
    when {
      hour == 0 -> 12
      hour > 12 -> hour - 12
      else -> hour
    }
  return if (minute == 0) "$h12 $suffix" else "$h12:${minute.toString().padStart(2, '0')} $suffix"
}
