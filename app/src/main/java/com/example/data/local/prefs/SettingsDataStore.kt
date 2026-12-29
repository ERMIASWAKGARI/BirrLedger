package com.example.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppCurrency
import com.example.domain.model.AppLanguage
import com.example.domain.model.CalendarMode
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
  val customAccountTypes: List<String> = emptyList(),
  val calendarMode: CalendarMode = CalendarMode.GREGORIAN,
  val appLanguage: AppLanguage = AppLanguage.EN,
  val hideBalances: Boolean = false,
  val balanceVisibilityOverrides: Set<Long> = emptySet(),
  val primaryCurrency: AppCurrency = AppCurrency.ETB,
  val usdToEtbRateSantim: Long = DEFAULT_USD_TO_ETB_RATE_SANTIM,
) {
  /** Returns true when a specific account's balance should be masked. */
  fun isAccountBalanceHidden(accountId: Long): Boolean {
    val isOverridden = accountId in balanceVisibilityOverrides
    return if (hideBalances) !isOverridden else isOverridden
  }

  companion object {
    const val DEFAULT_USD_TO_ETB_RATE_SANTIM: Long = 12500L // 1 USD = 125.00 ETB (editable manual rate)
  }
}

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
    val CUSTOM_ACCOUNT_TYPES = stringPreferencesKey("custom_account_types")
    val CALENDAR_MODE = stringPreferencesKey("calendar_mode")
    val APP_LANGUAGE = stringPreferencesKey("app_language")
    val HIDE_BALANCES = booleanPreferencesKey("hide_balances")
    val BALANCE_VISIBILITY_OVERRIDES = stringPreferencesKey("balance_visibility_overrides")
    val PRIMARY_CURRENCY = stringPreferencesKey("primary_currency")
    val USD_TO_ETB_RATE_SANTIM = longPreferencesKey("usd_to_etb_rate_santim")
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
        customAccountTypes =
          prefs[Keys.CUSTOM_ACCOUNT_TYPES]
            ?.split('\n')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList(),
        calendarMode =
          prefs[Keys.CALENDAR_MODE]?.let { raw ->
            runCatching { CalendarMode.valueOf(raw) }.getOrNull()
          } ?: CalendarMode.GREGORIAN,
        appLanguage =
          prefs[Keys.APP_LANGUAGE]?.let { raw ->
            runCatching { AppLanguage.valueOf(raw) }.getOrNull()
          } ?: AppLanguage.EN,
        hideBalances = prefs[Keys.HIDE_BALANCES] ?: false,
        balanceVisibilityOverrides =
          prefs[Keys.BALANCE_VISIBILITY_OVERRIDES]
            ?.split(',')
            ?.mapNotNull { it.trim().toLongOrNull() }
            ?.toSet()
            ?: emptySet(),
        primaryCurrency = AppCurrency.fromCode(prefs[Keys.PRIMARY_CURRENCY]),
        usdToEtbRateSantim =
          (prefs[Keys.USD_TO_ETB_RATE_SANTIM] ?: AppSettings.DEFAULT_USD_TO_ETB_RATE_SANTIM)
            .coerceAtLeast(100L),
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

  suspend fun addCustomAccountType(label: String) {
    val clean = label.trim().replace(Regex("\\s+"), " ").take(32)
    if (clean.isEmpty()) return
    context.birrLedgerDataStore.edit { prefs ->
      val current =
        prefs[Keys.CUSTOM_ACCOUNT_TYPES]
          ?.split('\n')
          ?.map { it.trim() }
          ?.filter { it.isNotEmpty() }
          ?.toMutableList()
          ?: mutableListOf()
      if (current.none { it.equals(clean, ignoreCase = true) }) {
        current.add(clean)
        prefs[Keys.CUSTOM_ACCOUNT_TYPES] = current.joinToString("\n")
      }
    }
  }

  suspend fun removeCustomAccountType(label: String) {
    val target = label.trim()
    if (target.isEmpty()) return
    context.birrLedgerDataStore.edit { prefs ->
      val updated =
        prefs[Keys.CUSTOM_ACCOUNT_TYPES]
          ?.split('\n')
          ?.map { it.trim() }
          ?.filter { it.isNotEmpty() && !it.equals(target, ignoreCase = true) }
          ?: emptyList()
      prefs[Keys.CUSTOM_ACCOUNT_TYPES] = updated.joinToString("\n")
    }
  }

  suspend fun setCalendarMode(mode: CalendarMode) {
    context.birrLedgerDataStore.edit { it[Keys.CALENDAR_MODE] = mode.name }
  }

  suspend fun setAppLanguage(language: AppLanguage) {
    context.birrLedgerDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
  }

  suspend fun toggleAllBalances() {
    context.birrLedgerDataStore.edit { prefs ->
      val currentlyHidden = prefs[Keys.HIDE_BALANCES] ?: false
      prefs[Keys.HIDE_BALANCES] = !currentlyHidden
      prefs[Keys.BALANCE_VISIBILITY_OVERRIDES] = ""
    }
  }

  suspend fun toggleAccountBalanceVisibility(accountId: Long) {
    context.birrLedgerDataStore.edit { prefs ->
      val current =
        prefs[Keys.BALANCE_VISIBILITY_OVERRIDES]
          ?.split(',')
          ?.mapNotNull { it.trim().toLongOrNull() }
          ?.toMutableSet()
          ?: mutableSetOf()
      if (!current.add(accountId)) {
        current.remove(accountId)
      }
      prefs[Keys.BALANCE_VISIBILITY_OVERRIDES] = current.joinToString(",")
    }
  }

  suspend fun setPrimaryCurrency(currency: AppCurrency) {
    context.birrLedgerDataStore.edit { it[Keys.PRIMARY_CURRENCY] = currency.code }
  }

  suspend fun setUsdToEtbRateSantim(rateSantim: Long) {
    if (rateSantim <= 0L) return
    context.birrLedgerDataStore.edit { it[Keys.USD_TO_ETB_RATE_SANTIM] = rateSantim }
  }
}
