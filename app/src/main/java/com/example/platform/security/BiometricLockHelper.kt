package com.example.platform.security

import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks app-lock state across launches and background transitions using monotonic elapsed time
 * so wall-clock changes cannot bypass the 1-minute timeout.
 */
class AppLockManager {
  private val _isLocked = MutableStateFlow(false)
  val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

  private var initializedFromPrefs = false
  private var backgroundedAtElapsedMs: Long? = null

  fun onSettingsLoaded(lockEnabled: Boolean) {
    if (!initializedFromPrefs) {
      initializedFromPrefs = true
      _isLocked.value = lockEnabled
    } else if (!lockEnabled) {
      _isLocked.value = false
    }
  }

  fun onAppBackgrounded() {
    backgroundedAtElapsedMs = SystemClock.elapsedRealtime()
  }

  fun onAppForegrounded(lockEnabled: Boolean) {
    if (!lockEnabled) {
      _isLocked.value = false
      backgroundedAtElapsedMs = null
      return
    }
    val pausedAt = backgroundedAtElapsedMs
    backgroundedAtElapsedMs = null
    if (pausedAt != null && SystemClock.elapsedRealtime() - pausedAt >= BACKGROUND_TIMEOUT_MS) {
      _isLocked.value = true
    }
  }

  fun lockNow() {
    _isLocked.value = true
  }

  fun unlock() {
    _isLocked.value = false
    backgroundedAtElapsedMs = null
  }

  companion object {
    const val BACKGROUND_TIMEOUT_MS: Long = 60_000L
  }
}

sealed interface AuthAvailability {
  data object Available : AuthAvailability
  data class Unavailable(val reason: String) : AuthAvailability
}

object BiometricAuthHelper {
  fun checkAvailability(context: Context): AuthAvailability {
    val manager = BiometricManager.from(context)
    val result =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        manager.canAuthenticate(
          BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
      } else {
        @Suppress("DEPRECATION")
        manager.canAuthenticate(
          BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
      }

    return when (result) {
      BiometricManager.BIOMETRIC_SUCCESS -> AuthAvailability.Available
      BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
        AuthAvailability.Unavailable(
          "Set up a fingerprint, face unlock, or screen lock PIN in Android Settings first."
        )
      BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
        AuthAvailability.Unavailable("This device has no biometric or credential lock hardware.")
      BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
        AuthAvailability.Unavailable("Biometric hardware is temporarily unavailable.")
      else ->
        AuthAvailability.Unavailable("Device authentication is not available right now.")
    }
  }

  fun promptAuthenticate(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
  ) {
    val executor = ContextCompat.getMainExecutor(activity)
    val callback =
      object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
          onSuccess()
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
          if (
            errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
              errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
          ) {
            onError(errString.toString())
          }
        }

        override fun onAuthenticationFailed() {
          // Handled inline by the system prompt; user can retry.
        }
      }

    val prompt = BiometricPrompt(activity, executor, callback)
    val builder = BiometricPrompt.PromptInfo.Builder().setTitle(title).setSubtitle(subtitle)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      builder.setAllowedAuthenticators(
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
          BiometricManager.Authenticators.BIOMETRIC_WEAK or
          BiometricManager.Authenticators.DEVICE_CREDENTIAL
      )
    } else {
      @Suppress("DEPRECATION")
      builder.setDeviceCredentialAllowed(true)
    }

    prompt.authenticate(builder.build())
  }
}
