package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.ledger.MonthlyCashFlowPoint
import com.example.domain.money.MoneyMath
import com.example.ui.theme.LocalLedgerColors

data class CategorySlice(
  val name: String,
  val amountSantim: Long,
  val color: Color,
)

/**
 * Donut chart drawn with Compose Canvas displaying current-period spending by category
 * alongside a clean tabular legend.
 */
@Composable
fun CategoryDonutChart(
  slices: List<CategorySlice>,
  totalSantim: Long,
  modifier: Modifier = Modifier,
) {
  val trackColor = MaterialTheme.colorScheme.surfaceVariant
  val safeTotal = totalSantim.coerceAtLeast(1L)

  Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(188.dp)) {
      Canvas(modifier = Modifier.size(188.dp)) {
        val strokeWidth = 26.dp.toPx()
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        drawArc(
          color = trackColor,
          startAngle = 0f,
          sweepAngle = 360f,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = strokeWidth),
        )

        var startAngle = -90f
        val gap = if (slices.size > 1) 2.5f else 0f
        for (slice in slices) {
          val sweep = (slice.amountSantim.toFloat() / safeTotal.toFloat()) * 360f
          val visibleSweep = (sweep - gap).coerceAtLeast(1f)
          drawArc(
            color = slice.color,
            startAngle = startAngle,
            sweepAngle = visibleSweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
          )
          startAngle += sweep
        }
      }

      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = "Spent",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = MoneyMath.formatEtb(totalSantim, includeCurrency = false),
          style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
          fontWeight = FontWeight.Bold,
          maxLines = 1,
        )
        Text(
          text = MoneyMath.CURRENCY_CODE,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Spacer(Modifier.height(16.dp))
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      slices.forEach { slice ->
        val pct = ((slice.amountSantim * 100L) / safeTotal).toInt()
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(slice.color))
          Spacer(Modifier.width(10.dp))
          Text(
            text = slice.name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Text(
            text = "${pct}%",
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.width(10.dp))
          Text(
            text = MoneyMath.formatEtb(slice.amountSantim, includeCurrency = false),
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}

/**
 * Six-month grouped Income vs Spending bar chart drawn in Compose Canvas.
 */
@Composable
fun SixMonthIncomeExpenseChart(
  points: List<MonthlyCashFlowPoint>,
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  val gridColor = MaterialTheme.colorScheme.outlineVariant
  val maxValue =
    points.maxOfOrNull { maxOf(it.incomeSantim, it.spendingSantim) }?.coerceAtLeast(1L) ?: 1L

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendDot(color = ledgerColors.income, label = "Income")
        LegendDot(color = ledgerColors.expense, label = "Spending")
      }
      Text(
        text = "Peak ${MoneyMath.formatEtb(maxValue, includeCurrency = false)}",
        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Spacer(Modifier.height(14.dp))
    Canvas(modifier = Modifier.fillMaxWidth().height(168.dp)) {
      val bottomPadding = 6.dp.toPx()
      val chartHeight = size.height - bottomPadding
      val slotWidth = if (points.isNotEmpty()) size.width / points.size else size.width

      // Horizontal guide lines (0%, 50%, 100%)
      for (step in listOf(0f, 0.5f, 1f)) {
        val y = chartHeight * (1f - step)
        drawLine(
          color = gridColor,
          start = Offset(0f, y),
          end = Offset(size.width, y),
          strokeWidth = 1.dp.toPx(),
        )
      }

      val barWidth = (slotWidth * 0.28f).coerceAtMost(18.dp.toPx())
      val innerGap = 3.dp.toPx()
      val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())

      points.forEachIndexed { idx, pt ->
        val centerX = slotWidth * idx + slotWidth / 2f
        val incomeHeight = ((pt.incomeSantim.toFloat() / maxValue.toFloat()) * chartHeight).coerceAtLeast(if (pt.incomeSantim > 0) 4.dp.toPx() else 0f)
        val spendHeight = ((pt.spendingSantim.toFloat() / maxValue.toFloat()) * chartHeight).coerceAtLeast(if (pt.spendingSantim > 0) 4.dp.toPx() else 0f)

        if (incomeHeight > 0f) {
          drawRoundRect(
            color = ledgerColors.income,
            topLeft = Offset(centerX - barWidth - innerGap / 2f, chartHeight - incomeHeight),
            size = Size(barWidth, incomeHeight),
            cornerRadius = radius,
          )
        }
        if (spendHeight > 0f) {
          drawRoundRect(
            color = ledgerColors.expense,
            topLeft = Offset(centerX + innerGap / 2f, chartHeight - spendHeight),
            size = Size(barWidth, spendHeight),
            cornerRadius = radius,
          )
        }
      }
    }

    Spacer(Modifier.height(6.dp))
    Row(modifier = Modifier.fillMaxWidth()) {
      points.forEach { pt ->
        Text(
          text = pt.period.shortLabel,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.weight(1f),
          textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun LegendDot(color: Color, label: String) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
    Spacer(Modifier.width(6.dp))
    Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}
