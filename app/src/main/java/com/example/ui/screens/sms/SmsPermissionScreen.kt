package com.example.ui.screens.sms

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import com.example.platform.sms.SmsPermissionHelper
import com.example.ui.components.LedgerListRow
import com.example.ui.theme.LocalLedgerColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsPermissionScreen(
  onBack: () -> Unit,
  onOpenPasteSms: () -> Unit,
) {
  BackHandler(onBack = onBack)
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val ledgerColors = LocalLedgerColors.current

  var hasSmsPermission by remember { mutableStateOf(SmsPermissionHelper.hasReceiveSmsPermission(context)) }
  var hasNotifPermission by remember { mutableStateOf(SmsPermissionHelper.hasNotificationPermission(context)) }
  var smsDeniedOnce by remember { mutableStateOf(false) }

  // Refresh permission badges if user grants via Android Settings and returns.
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        hasSmsPermission = SmsPermissionHelper.hasReceiveSmsPermission(context)
        hasNotifPermission = SmsPermissionHelper.hasNotificationPermission(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val smsLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasSmsPermission = granted
      if (!granted) smsDeniedOnce = true
    }

  val notifLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasNotifPermission = granted
    }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("SMS Capture Permission") },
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
      contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 40.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = if (hasSmsPermission) Icons.Rounded.CheckCircle else Icons.Rounded.Sms,
                contentDescription = null,
                tint = if (hasSmsPermission) ledgerColors.income else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
              )
              Spacer(Modifier.width(12.dp))
              Column {
                Text(
                  text = if (hasSmsPermission) "New SMS detection is ON" else "Optional: Detect new SMS alerts",
                  style = MaterialTheme.typography.titleLarge,
                )
                Text(
                  text = if (hasSmsPermission) "Only senders you configure are checked." else "Manual entry and Paste SMS always work without this.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            if (!hasSmsPermission) {
              Spacer(Modifier.height(4.dp))
              Button(
                onClick = { smsLauncher.launch(Manifest.permission.RECEIVE_SMS) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("request_receive_sms_button"),
              ) {
                Text("Allow New SMS Alerts")
              }
              if (smsDeniedOnce) {
                OutlinedButton(
                  onClick = { SmsPermissionHelper.openAppSettings(context) },
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                  Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(8.dp))
                  Text("Open App Settings")
                }
              }
            }
          }
        }
      }

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        item {
          Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              LedgerListRow(
                title = if (hasNotifPermission) "Quiet notifications enabled" else "Quiet review notifications",
                subtitle = "Optional. Alerts you softly when a new transaction awaits review.",
                icon = Icons.Rounded.NotificationsActive,
                iconTint = if (hasNotifPermission) ledgerColors.income else MaterialTheme.colorScheme.secondary,
              )
              if (!hasNotifPermission) {
                OutlinedButton(
                  onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                  Text("Allow Notifications")
                }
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
          Column(modifier = Modifier.padding(vertical = 6.dp)) {
            LedgerListRow(
              title = "No old SMS history is read",
              subtitle = "Requests only RECEIVE_SMS, never READ_SMS. Past messages are never touched.",
              icon = Icons.Rounded.VisibilityOff,
              iconTint = MaterialTheme.colorScheme.primary,
            )
            LedgerListRow(
              title = "Unknown senders are discarded",
              subtitle = "Messages from senders you did not add are ignored immediately and never saved.",
              icon = Icons.Rounded.Sms,
              iconTint = MaterialTheme.colorScheme.secondary,
            )
            LedgerListRow(
              title = "Offline by default",
              subtitle = "Automatic SMS parsing runs on this phone only. Text is sent to Gemini only if you explicitly tap Parse / Draft Template.",
              icon = Icons.Rounded.OfflinePin,
              iconTint = ledgerColors.income,
            )
          }
        }
      }

      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Sideloaded app note (Android 13+)", style = MaterialTheme.typography.titleSmall)
            Text(
              text = "If Android disables the SMS toggle because the app was installed directly, open App Info → menu (⋮) → Allow restricted settings, then grant SMS permission.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
              onClick = onOpenPasteSms,
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
              Text("Use Paste SMS Instead")
            }
          }
        }
      }
    }
  }
}
