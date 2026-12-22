package com.example.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.birrLedgerDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "birr_ledger_settings")

data class AppSettings(
  val appLockEnabled: Boolean = false,
  val paydayStartDay: Int = 1,
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val dailyCashReminderEnabled: Boolean = false,
  val dailyReminderHour: Int = 20,
  val dailyReminderMinute: Int = 0,
  val billsEqubRemindersEnabled: Boolean = false,
  val debtRemindersEnabled: Boolean = false,
  val budgetAlertsEnabled: Boolean = true,
  val reminderLeadDays: Int = 1,
  val lastBudgetAlertKeys: Set<String> = emptySet(),
)

class SettingsDataStore(private val context: Context) {
  private object Keys {
    val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
    val PAYDAY_START_DAY = intPreferencesKey("payday_start_day")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val DAILY_CASH_REMINDER_ENABLED = booleanPreferencesKey("daily_cash_reminder_enabled")
    val DAILY_REMINDER_HOUR = intPreferencesKey("daily_reminder_hour")
    val DAILY_REMINDER_MINUTE = intPreferencesKey("daily_reminder_minute")
    val BILLS_EQUB_REMINDERS_ENABLED = booleanPreferencesKey("bills_equb_reminders_enabled")
    val DEBT_REMINDERS_ENABLED = booleanPreferencesKey("debt_reminders_enabled")
    val BUDGET_ALERTS_ENABLED = booleanPreferencesKey("budget_alerts_enabled")
    val REMINDER_LEAD_DAYS = intPreferencesKey("reminder_lead_days")
    val LAST_BUDGET_ALERT_KEYS = stringPreferencesKey("last_budget_alert_keys")
  }

  val settings: Flow<AppSettings> =
    context.birrLedgerDataStore.data.map { prefs ->
      AppSettings(
        appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
        paydayStartDay = (prefs[Keys.PAYDAY_START_DAY] ?: 1).coerceIn(1, 31),
        themeMode =
          prefs[Keys.THEME_MODE]?.let { raw ->
            runCatching { ThemeMode.valueOf(raw) }.getOrNull()
          } ?: ThemeMode.SYSTEM,
        dailyCashReminderEnabled = prefs[Keys.DAILY_CASH_REMINDER_ENABLED] ?: false,
        dailyReminderHour = (prefs[Keys.DAILY_REMINDER_HOUR] ?: 20).coerceIn(0, 23),
        dailyReminderMinute = (prefs[Keys.DAILY_REMINDER_MINUTE] ?: 0).coerceIn(0, 59),
        billsEqubRemindersEnabled = prefs[Keys.BILLS_EQUB_REMINDERS_ENABLED] ?: false,
        debtRemindersEnabled = prefs[Keys.DEBT_REMINDERS_ENABLED] ?: false,
        budgetAlertsEnabled = prefs[Keys.BUDGET_ALERTS_ENABLED] ?: true,
        reminderLeadDays = (prefs[Keys.REMINDER_LEAD_DAYS] ?: 1).coerceIn(0, 7),
        lastBudgetAlertKeys =
          prefs[Keys.LAST_BUDGET_ALERT_KEYS]
            ?.split('|')
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet(),
      )
    }

  suspend fun setAppLockEnabled(enabled: Boolean) {
    context.birrLedgerDataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
  }

  suspend fun setPaydayStartDay(day: Int) {
    context.birrLedgerDataStore.edit { it[Keys.PAYDAY_START_DAY] = day.coerceIn(1, 31) }
  }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.birrLedgerDataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setDailyCashReminder(enabled: Boolean) {
    context.birrLedgerDataStore.edit { it[Keys.DAILY_CASH_REMINDER_ENABLED] = enabled }
  }

  suspend fun setDailyReminderTime(hour: Int, minute: Int) {
    context.birrLedgerDataStore.edit {
      it[Keys.DAILY_REMINDER_HOUR] = hour.coerceIn(0, 23)
      it[Keys.DAILY_REMINDER_MINUTE] = minute.coerceIn(0, 59)
    }
  }

  suspend fun setBillsEqubReminders(enabled: Boolean) {
    context.birrLedgerDataStore.edit { it[Keys.BILLS_EQUB_REMINDERS_ENABLED] = enabled }
  }

  suspend fun setDebtReminders(enabled: Boolean) {
    context.birrLedgerDataStore.edit { it[Keys.DEBT_REMINDERS_ENABLED] = enabled }
  }

  suspend fun setBudgetAlertsEnabled(enabled: Boolean) {
    context.birrLedgerDataStore.edit { it[Keys.BUDGET_ALERTS_ENABLED] = enabled }
  }

  suspend fun setReminderLeadDays(days: Int) {
    context.birrLedgerDataStore.edit { it[Keys.REMINDER_LEAD_DAYS] = days.coerceIn(0, 7) }
  }

  suspend fun recordBudgetAlertKeys(newKeys: Set<String>, periodPrefix: String) {
    context.birrLedgerDataStore.edit { prefs ->
      val current =
        prefs[Keys.LAST_BUDGET_ALERT_KEYS]
          ?.split('|')
          ?.filter { it.isNotBlank() && it.startsWith(periodPrefix) }
          ?.toSet()
          ?: emptySet()
      prefs[Keys.LAST_BUDGET_ALERT_KEYS] = (current + newKeys).joinToString("|")
    }
  }
}
