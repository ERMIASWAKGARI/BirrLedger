package com.example

import android.app.Application
import com.example.data.local.db.AppDatabase
import com.example.data.local.prefs.SettingsDataStore
import com.example.data.repository.BackupRepository
import com.example.data.repository.LedgerRepository
import com.example.data.repository.PlansRepository
import com.example.platform.ai.AiSmsAssistant
import com.example.platform.ai.FirebaseAiSmsAssistant
import com.example.platform.notifications.NotificationHelper
import com.example.platform.notifications.ReminderScheduler
import com.example.platform.security.AppLockManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
  val database: AppDatabase = AppDatabase.getInstance(application)
  val settingsDataStore: SettingsDataStore = SettingsDataStore(application)
  val repository: LedgerRepository =
    LedgerRepository(
      accountDao = database.accountDao(),
      categoryDao = database.categoryDao(),
      transactionDao = database.transactionDao(),
      smsDao = database.smsDao(),
      plansDao = database.plansDao(),
    )
  val plansRepository: PlansRepository =
    PlansRepository(
      plansDao = database.plansDao(),
      transactionDao = database.transactionDao(),
      smsDao = database.smsDao(),
    )
  val backupRepository: BackupRepository =
    BackupRepository(
      database = database,
      settingsDataStore = settingsDataStore,
    )
  val lockManager: AppLockManager = AppLockManager()
  val aiSmsAssistant: AiSmsAssistant by lazy { FirebaseAiSmsAssistant() }
}

class BirrLedgerApp : Application() {
  lateinit var container: AppContainer
    private set

  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
    NotificationHelper.ensureChannels(this)
    appScope.launch {
      container.repository.ensureDefaultCategories()
      val settings = container.settingsDataStore.settings.first()
      ReminderScheduler.syncAll(this@BirrLedgerApp, settings)
    }
  }
}
