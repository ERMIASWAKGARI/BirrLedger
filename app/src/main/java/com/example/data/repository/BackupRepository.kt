package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.db.AppDatabase
import com.example.data.local.prefs.SettingsDataStore
import com.example.domain.backup.BackupCodec
import com.example.domain.backup.BackupCrypto
import com.example.domain.backup.BackupSettingsPayload
import com.example.domain.backup.BackupSnapshot
import com.example.domain.backup.CsvExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class BackupRepository(
  private val database: AppDatabase,
  private val settingsDataStore: SettingsDataStore,
) {
  private val dao = database.backupDao()

  suspend fun buildSnapshot(): BackupSnapshot =
    withContext(Dispatchers.IO) {
      val settings = settingsDataStore.settings.first()
      database.withTransaction {
        BackupSnapshot(
          exportedAt = System.currentTimeMillis(),
          settings =
            BackupSettingsPayload(
              paydayStartDay = settings.paydayStartDay,
              themeMode = settings.themeMode,
              calendarMode = settings.calendarMode,
              appLanguage = settings.appLanguage,
            ),
          accounts = dao.getAllAccounts(),
          categories = dao.getAllCategories(),
          transactions = dao.getAllTransactions(),
          smsTemplates = dao.getAllSmsTemplates(),
          pendingSms = dao.getAllPendingSms(),
          budgets = dao.getAllBudgets(),
          bills = dao.getAllBills(),
          savingsGoals = dao.getAllSavingsGoals(),
          savingsContributions = dao.getAllSavingsContributions(),
          equbs = dao.getAllEqubs(),
          equbPayments = dao.getAllEqubPayments(),
          debts = dao.getAllDebts(),
          debtRepayments = dao.getAllDebtRepayments(),
        )
      }
    }

  suspend fun exportJson(password: String?): LedgerResult<String> =
    withContext(Dispatchers.Default) {
      try {
        val snapshot = buildSnapshot()
        val plain = BackupCodec.encodeToJson(snapshot)
        val output =
          if (!password.isNullOrEmpty()) {
            BackupCrypto.encryptJson(plain, password)
          } else {
            plain
          }
        LedgerResult.Success(output)
      } catch (e: Exception) {
        LedgerResult.Error(e.message ?: "Failed to generate JSON backup.")
      }
    }

  suspend fun exportCsv(): LedgerResult<String> =
    withContext(Dispatchers.IO) {
      try {
        val accounts = dao.getAllAccounts()
        val categories = dao.getAllCategories()
        val transactions = dao.getAllTransactions()
        LedgerResult.Success(CsvExporter.exportTransactions(transactions, accounts, categories))
      } catch (e: Exception) {
        LedgerResult.Error(e.message ?: "Failed to generate CSV export.")
      }
    }

  /** Atomically replaces all 13 tables in a single SQLite transaction. Rolls back on any error. */
  suspend fun restoreSnapshot(snapshot: BackupSnapshot): LedgerResult<Unit> =
    withContext(Dispatchers.IO) {
      try {
        database.withTransaction {
          dao.clearDebtRepayments()
          dao.clearDebts()
          dao.clearEqubPayments()
          dao.clearEqubs()
          dao.clearSavingsContributions()
          dao.clearSavingsGoals()
          dao.clearBills()
          dao.clearBudgets()
          dao.clearTransactions()
          dao.clearPendingSms()
          dao.clearSmsTemplates()
          dao.clearCategories()
          dao.clearAccounts()

          dao.insertAccounts(snapshot.accounts)
          dao.insertCategories(snapshot.categories)
          dao.insertSmsTemplates(snapshot.smsTemplates)
          dao.insertPendingSms(snapshot.pendingSms)
          dao.insertTransactions(snapshot.transactions)
          dao.insertBudgets(snapshot.budgets)
          dao.insertBills(snapshot.bills)
          dao.insertSavingsGoals(snapshot.savingsGoals)
          dao.insertSavingsContributions(snapshot.savingsContributions)
          dao.insertEqubs(snapshot.equbs)
          dao.insertEqubPayments(snapshot.equbPayments)
          dao.insertDebts(snapshot.debts)
          dao.insertDebtRepayments(snapshot.debtRepayments)
        }
        settingsDataStore.setPaydayStartDay(snapshot.settings.paydayStartDay)
        settingsDataStore.setThemeMode(snapshot.settings.themeMode)
        settingsDataStore.setCalendarMode(snapshot.settings.calendarMode)
        settingsDataStore.setAppLanguage(snapshot.settings.appLanguage)
        LedgerResult.Success(Unit)
      } catch (e: Exception) {
        LedgerResult.Error("Restore rolled back safely: ${e.message ?: "database constraint error"}.")
      }
    }
}
