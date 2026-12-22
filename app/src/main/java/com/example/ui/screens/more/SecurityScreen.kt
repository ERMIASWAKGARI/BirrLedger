package com.example.ui.screens.more

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.ThemeMode
import com.example.platform.security.AuthAvailability
import com.example.platform.security.BiometricAuthHelper
import com.example.ui.components.LedgerListRow
import com.example.ui.viewmodel.LedgerUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityScreen(
  uiState: LedgerUiState,
  onBack: () -> Unit,
  onToggleLock: (Boolean) -> Unit,
  onLockNow: () -> Unit,
  onSetPaydayDay: (Int) -> Unit,
  onSetThemeMode: (ThemeMode) -> Unit,
) {
  BackHandler(onBack = onBack)
  val context = LocalContext.current
  var lockNotice by remember { mutableStateOf<String?>(null) }
  var paydaySlider by remember(uiState.settings.paydayStartDay) {
    mutableFloatStateOf(uiState.settings.paydayStartDay.toFloat())
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Security & Preferences") },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
      )
    }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 48.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("Fingerprint or PIN Lock", style = MaterialTheme.typography.titleMedium)
                Text(
                  "Locks on launch and after 1 minute in the background.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = uiState.settings.appLockEnabled,
                onCheckedChange = { enable ->
                  if (enable) {
                    when (val availability = BiometricAuthHelper.checkAvailability(context)) {
                      is AuthAvailability.Available -> {
                        lockNotice = null
                        onToggleLock(true)
                      }
                      is AuthAvailability.Unavailable -> {
                        lockNotice = availability.reason
                      }
                    }
                  } else {
                    lockNotice = null
                    onToggleLock(false)
                  }
                },
                modifier = Modifier.testTag("app_lock_switch"),
              )
            }
            if (lockNotice != null) {
              Spacer(Modifier.height(10.dp))
              Text(
                text = lockNotice!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
            if (uiState.settings.appLockEnabled) {
              Spacer(Modifier.height(12.dp))
              OutlinedButton(
                onClick = onLockNow,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("lock_now_button"),
              ) {
                Text("Lock App Now")
              }
            }
          }
        }
      }

      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
              Text(
                text = "Budget Month Start Day: ${paydaySlider.roundToInt()}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 10.dp),
              )
            }
            Text(
              text = "Default is day 1. Move to your payday if needed (clamped for shorter months).",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(top = 4.dp),
            )
            Slider(
              value = paydaySlider,
              onValueChange = { paydaySlider = it },
              valueRange = 1f..31f,
              steps = 29,
            )
            Button(
              onClick = { onSetPaydayDay(paydaySlider.roundToInt()) },
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Text("Save Start Day")
            }
          }
        }
      }

      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
              Text("Theme", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 10.dp))
            }
            Spacer(Modifier.height(10.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              ThemeMode.entries.forEachIndexed { idx, mode ->
                SegmentedButton(
                  selected = uiState.settings.themeMode == mode,
                  onClick = { onSetThemeMode(mode) },
                  shape = SegmentedButtonDefaults.itemShape(index = idx, count = ThemeMode.entries.size),
                  modifier = Modifier.heightIn(min = 48.dp),
                ) {
                  Text(mode.displayName)
                }
              }
            }
          }
        }
      }

      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
        ) {
          LedgerListRow(
            title = "Local-First Privacy",
            subtitle = "No cloud sync, no analytics, and Android Auto Backup is disabled. INTERNET is used only when you tap Parse / Draft Template on an Unrecognised SMS.",
            icon = Icons.Rounded.Shield,
            iconTint = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}
