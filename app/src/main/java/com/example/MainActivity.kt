package com.example

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.ThemeMode
import com.example.platform.ai.configureAppCheck
import com.example.platform.notifications.NotificationHelper
import com.example.platform.security.AuthAvailability
import com.example.platform.security.BiometricAuthHelper
import com.example.ui.components.LockScreen
import com.example.ui.navigation.BirrLedgerAppShell
import com.example.ui.theme.BirrLedgerTheme
import com.example.ui.util.AppStrings
import com.example.ui.util.DateFormatHelper
import com.example.ui.util.LocalAppLanguage
import com.example.ui.viewmodel.LedgerViewModel

class MainActivity : FragmentActivity() {

  private val openInboxSignal = mutableIntStateOf(0)
  private val openTargetSignal = mutableStateOf<Pair<Int, String>?>(null)
  private var targetCounter = 0

  private val viewModel: LedgerViewModel by viewModels {
    val container = (application as BirrLedgerApp).container
    LedgerViewModel.Factory(
      app = application,
      repository = container.repository,
      plansRepository = container.plansRepository,
      backupRepository = container.backupRepository,
      settingsDataStore = container.settingsDataStore,
      lockManager = container.lockManager,
      aiSmsAssistant = container.aiSmsAssistant,
    )
  }

  private fun consumeNavigationExtras(intent: Intent?) {
    if (intent == null) return
    if (intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_INBOX, false)) {
      openInboxSignal.intValue += 1
    }
    intent.getStringExtra(NotificationHelper.EXTRA_OPEN_TARGET)?.let { target ->
      targetCounter += 1
      openTargetSignal.value = targetCounter to target
    }
  }

  private fun setSecureWindow(enabled: Boolean) {
    if (enabled) {
      window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    } else {
      window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // Must run before setContent, ViewModels, or any Firebase operation so debug token extras are saved.
    configureAppCheck(this, intent)
    // Protect recent-apps thumbnail and screenshots immediately until preferences resolve.
    setSecureWindow(true)
    enableEdgeToEdge()
    consumeNavigationExtras(intent)

    setContent {
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
      var lockError by remember { mutableStateOf<String?>(null) }
      val inboxSignal by openInboxSignal
      val targetSignal by openTargetSignal

      LaunchedEffect(uiState.isLoaded, uiState.settings.appLockEnabled, isLocked) {
        if (uiState.isLoaded) {
          setSecureWindow(uiState.settings.appLockEnabled || isLocked)
        }
      }

      val darkTheme =
        when (uiState.settings.themeMode) {
          ThemeMode.SYSTEM -> isSystemInDarkTheme()
          ThemeMode.LIGHT -> false
          ThemeMode.DARK -> true
        }

      fun triggerUnlock() {
        when (val status = BiometricAuthHelper.checkAvailability(this@MainActivity)) {
          is AuthAvailability.Available -> {
            lockError = null
            BiometricAuthHelper.promptAuthenticate(
              activity = this@MainActivity,
              title = AppStrings.lockTitle(uiState.settings.appLanguage),
              subtitle = AppStrings.lockSubtitle(uiState.settings.appLanguage),
              onSuccess = {
                lockError = null
                viewModel.lockManager.unlock()
              },
              onError = { err -> lockError = err },
            )
          }
          is AuthAvailability.Unavailable -> {
            lockError = status.reason
          }
        }
      }

      LaunchedEffect(uiState.isLoaded, isLocked, uiState.settings.appLockEnabled) {
        if (uiState.isLoaded && isLocked && uiState.settings.appLockEnabled) {
          triggerUnlock()
        }
      }

      DateFormatHelper.configure(uiState.settings.calendarMode, uiState.settings.appLanguage)
      CompositionLocalProvider(LocalAppLanguage provides uiState.settings.appLanguage) {
        BirrLedgerTheme(darkTheme = darkTheme) {
          Box(modifier = Modifier.fillMaxSize()) {
            when {
              !uiState.isLoaded -> {
                // Avoid flashing balances or transactions before app-lock preference finishes loading.
                Surface(
                  modifier = Modifier.fillMaxSize(),
                  color = MaterialTheme.colorScheme.background,
                ) {}
              }
              isLocked && uiState.settings.appLockEnabled -> {
                LockScreen(
                  errorMessage = lockError,
                  onUnlockClick = { triggerUnlock() },
                )
              }
              else -> {
                BirrLedgerAppShell(
                  viewModel = viewModel,
                  openInboxSignal = inboxSignal,
                  openTargetSignal = targetSignal,
                )
              }
            }
          }
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    consumeNavigationExtras(intent)
  }

  override fun onStart() {
    super.onStart()
    val container = (application as BirrLedgerApp).container
    val lockEnabled = viewModel.uiState.value.settings.appLockEnabled
    container.lockManager.onAppForegrounded(lockEnabled)
  }

  override fun onStop() {
    super.onStop()
    val container = (application as BirrLedgerApp).container
    container.lockManager.onAppBackgrounded()
  }
}
