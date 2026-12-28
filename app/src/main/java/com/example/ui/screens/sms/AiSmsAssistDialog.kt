package com.example.ui.screens.sms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.PendingSmsEntity
import com.example.ui.util.AppStrings
import com.example.ui.util.LocalAppLanguage
import com.example.ui.viewmodel.AiSmsMode
import com.example.ui.viewmodel.AiSmsUiState

/**
 * Opt-in confirmation dialog before sending a single Unrecognised SMS to Gemini.
 * Clearly discloses what text is sent, shows loading/error states, and lets the user
 * choose between extracting fields for confirmation or drafting a reusable template.
 */
@Composable
fun AiSmsAssistDialog(
  pendingSms: PendingSmsEntity,
  aiState: AiSmsUiState,
  onParseSms: () -> Unit,
  onDraftTemplate: () -> Unit,
  onDismiss: () -> Unit,
) {
  val lang = LocalAppLanguage.current
  val isLoading = aiState is AiSmsUiState.Loading && aiState.smsId == pendingSms.id
  val errorMessage = (aiState as? AiSmsUiState.Error)?.takeIf { it.smsId == pendingSms.id }?.message
  val loadingLabel =
    when ((aiState as? AiSmsUiState.Loading)?.mode) {
      AiSmsMode.PARSE -> AppStrings.tr(lang, "Extracting fields...", "መረጃ በማውጣት ላይ...", "Odeeffannoo baasaa jira...")
      AiSmsMode.DRAFT_TEMPLATE -> AppStrings.tr(lang, "Drafting template...", "ቅርጸት በመረቀቅ ላይ...", "Qajeelfama qopheessaa jira...")
      null -> ""
    }

  AlertDialog(
    onDismissRequest = { if (!isLoading) onDismiss() },
    icon = {
      Icon(
        imageVector = Icons.Rounded.AutoAwesome,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = AppStrings.tr(lang, "Parse / Draft Template", "ተንትን / ቅርጸት ፍጠር", "Dubbisi / Qajeelfama Qopheessi"),
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Rounded.PrivacyTip,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.size(18.dp).padding(top = 2.dp),
            )
            Text(
              text = AppStrings.tr(
                lang,
                "Sends only this SMS text to Gemini to extract fields or draft a template. Nothing is uploaded automatically. Do not send OTPs.",
                "መረጃ ለማውጣት ወይም ቅርጸት ለመረቀቅ ይህን ኤስኤምኤስ ጽሑፍ ብቻ ወደ Gemini ይልካል። ምንም ነገር በራስ-ሰር አይጫንም። OTP አይላኩ።",
                "Odeeffannoo baasuu ykn qajeelfama qopheessuuf barruu SMS kana qofa gara Gemini erga. Homtuu ofiin hin olkaa'amu. OTP hin ergin.",
              ),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }

        Text(
          text = AppStrings.tr(lang, "Sender: ${pendingSms.senderId}", "ላኪ: ${pendingSms.senderId}", "Ergaa: ${pendingSms.senderId}"),
          style = MaterialTheme.typography.labelLarge,
        )

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = pendingSms.body,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(10.dp),
          )
        }

        if (isLoading) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            Text(loadingLabel, style = MaterialTheme.typography.bodyMedium)
          }
        }

        if (errorMessage != null) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth().testTag("ai_assist_error"),
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.Top,
            ) {
              Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = onParseSms,
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ai_parse_sms_button"),
          ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(AppStrings.tr(lang, "Parse This SMS", "ይህን ኤስኤምኤስ ተንትን", "SMS Kana Dubbisi"))
          }
          OutlinedButton(
            onClick = onDraftTemplate,
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ai_draft_template_button"),
          ) {
            Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(AppStrings.tr(lang, "Draft Reusable Template", "ዳግም የሚጠቅም ቅርጸት ፍጠር", "Qajeelfama Irra-deebii Qopheessi"))
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        enabled = !isLoading,
        modifier = Modifier.heightIn(min = 48.dp).testTag("ai_assist_cancel_button"),
      ) {
        Text(AppStrings.cancel(lang))
      }
    },
  )
}
