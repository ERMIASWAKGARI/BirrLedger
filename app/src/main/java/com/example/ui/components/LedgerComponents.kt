package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.money.MoneyMath
import com.example.ui.theme.LocalLedgerColors

/**
 * Reusable money input field for ETB amounts backed by whole santim validation.
 */
@Composable
fun MoneyField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  isError: Boolean = false,
  supportingText: String? = null,
  testTag: String = "money_field",
) {
  OutlinedTextField(
    value = value,
    onValueChange = { next ->
      val filtered = next.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' }
      if (filtered.count { it == '.' } <= 1 && filtered.count { it == '-' } <= 1) {
        onValueChange(filtered)
      }
    },
    label = { Text(label) },
    prefix = {
      Text(
        text = "${MoneyMath.CURRENCY_CODE} ",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    },
    placeholder = { Text("0.00") },
    singleLine = true,
    isError = isError,
    supportingText = supportingText?.let { { Text(it) } },
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    textStyle = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
    shape = RoundedCornerShape(14.dp),
    modifier = modifier.fillMaxWidth().testTag(testTag),
  )
}

/**
 * Reusable progress bar card honoring 80% warning and 100% alert thresholds.
 */
@Composable
fun LedgerProgressBar(
  label: String,
  currentSantim: Long,
  limitSantim: Long,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
) {
  val ledgerColors = LocalLedgerColors.current
  val ratio =
    if (limitSantim > 0L) (currentSantim.toFloat() / limitSantim.toFloat()).coerceAtLeast(0f)
    else 0f
  val barColor =
    when {
      ratio >= 1f -> ledgerColors.expense
      ratio >= 0.8f -> ledgerColors.warning
      else -> MaterialTheme.colorScheme.primary
    }

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.titleMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      Spacer(Modifier.width(8.dp))
      Text(
        text =
          if (limitSantim > 0L) {
            "${MoneyMath.formatEtb(currentSantim)} / ${MoneyMath.formatEtb(limitSantim)}"
          } else {
            MoneyMath.formatEtb(currentSantim)
          },
        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
        color = barColor,
        fontWeight = FontWeight.SemiBold,
      )
    }
    Spacer(Modifier.height(8.dp))
    LinearProgressIndicator(
      progress = { ratio.coerceIn(0f, 1f) },
      color = barColor,
      trackColor = MaterialTheme.colorScheme.surfaceVariant,
      strokeCap = StrokeCap.Round,
      modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
    )
    if (subtitle != null) {
      Spacer(Modifier.height(6.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/**
 * Reusable ledger list row used for accounts, transactions, categories, and settings items.
 */
@Composable
fun LedgerListRow(
  title: String,
  icon: ImageVector,
  iconTint: Color,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  trailingTitle: String? = null,
  trailingSubtitle: String? = null,
  trailingColor: Color = MaterialTheme.colorScheme.onSurface,
  iconContainerColor: Color = iconTint.copy(alpha = 0.14f),
  onClick: (() -> Unit)? = null,
  trailingContent: (@Composable () -> Unit)? = null,
) {
  val clickableModifier =
    if (onClick != null) modifier.clickable(onClick = onClick) else modifier

  Row(
    modifier =
      clickableModifier
        .fillMaxWidth()
        .heightIn(min = 60.dp)
        .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(iconContainerColor),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(22.dp),
      )
    }
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Spacer(Modifier.height(2.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (trailingContent != null) {
      Spacer(Modifier.width(8.dp))
      trailingContent()
    } else if (trailingTitle != null) {
      Spacer(Modifier.width(8.dp))
      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = trailingTitle,
          style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
          color = trailingColor,
          maxLines = 1,
        )
        if (!trailingSubtitle.isNullOrBlank()) {
          Spacer(Modifier.height(2.dp))
          Text(
            text = trailingSubtitle,
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
        }
      }
    }
  }
}

/**
 * Reusable empty state for lists, tabs, and first-launch setup.
 */
@Composable
fun EmptyStateView(
  icon: ImageVector,
  title: String,
  description: String,
  modifier: Modifier = Modifier,
  actionLabel: String? = null,
  actionTestTag: String = "empty_state_action",
  onAction: (() -> Unit)? = null,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 28.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Surface(
      shape = CircleShape,
      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
      modifier = Modifier.size(64.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(30.dp),
        )
      }
    }
    Spacer(Modifier.height(14.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(6.dp))
    Text(
      text = description,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    if (actionLabel != null && onAction != null) {
      Spacer(Modifier.height(18.dp))
      Button(
        onClick = onAction,
        modifier = Modifier.heightIn(min = 48.dp).testTag(actionTestTag),
      ) {
        Text(actionLabel)
      }
    }
  }
}
