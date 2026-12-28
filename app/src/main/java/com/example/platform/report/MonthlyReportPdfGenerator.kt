package com.example.platform.report

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.local.entity.AccountEntity
import com.example.domain.money.MoneyMath
import com.example.domain.report.MonthlyComparisonReport
import com.example.ui.util.DateFormatHelper
import java.io.ByteArrayOutputStream

/**
 * Generates a clean, printable A4 monthly financial statement PDF using Android's built-in PdfDocument.
 * Zero extra dependencies required.
 */
object MonthlyReportPdfGenerator {
  private const val PAGE_WIDTH = 595
  private const val PAGE_HEIGHT = 842
  private const val MARGIN = 44f
  private const val CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN

  fun generatePdfBytes(
    report: MonthlyComparisonReport,
    accounts: List<AccountEntity>,
    accountBalances: Map<Long, Long>,
    totalBalance: Long,
  ): ByteArray {
    val pdf = PdfDocument()
    var pageNumber = 1
    var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
    var canvas = page.canvas
    var y = 0f

    val titlePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 22f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val subtitlePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(218, 240, 232)
        textSize = 11f
      }
    val sectionPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(13, 84, 68)
        textSize = 13f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val bodyPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(33, 37, 41)
        textSize = 10.5f
      }
    val bodyBoldPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(33, 37, 41)
        textSize = 10.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val mutedPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(108, 117, 125)
        textSize = 9.5f
      }
    val headerBgPaint = Paint().apply { color = Color.rgb(13, 84, 68) }
    val rowAltPaint = Paint().apply { color = Color.rgb(245, 248, 247) }
    val dividerPaint =
      Paint().apply {
        color = Color.rgb(220, 226, 224)
        strokeWidth = 0.8f
      }

    fun finishAndStartNewPage() {
      pdf.finishPage(page)
      pageNumber += 1
      page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
      canvas = page.canvas
      y = MARGIN
    }

    fun ensureSpace(heightNeeded: Float) {
      if (y + heightNeeded > PAGE_HEIGHT - MARGIN) {
        finishAndStartNewPage()
      }
    }

    fun drawTextRight(c: Canvas, text: String, rightX: Float, baselineY: Float, paint: Paint) {
      c.drawText(text, rightX - paint.measureText(text), baselineY, paint)
    }

    // Header banner
    canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 96f, headerBgPaint)
    canvas.drawText("BirrLedger — Monthly Statement", MARGIN, 44f, titlePaint)
    val currentRange = DateFormatHelper.formatPeriodRange(report.currentPeriod)
    val prevRange = DateFormatHelper.formatPeriodRange(report.previousPeriod)
    canvas.drawText("Period: $currentRange  (vs. $prevRange)", MARGIN, 66f, subtitlePaint)
    canvas.drawText(
      "Generated ${DateFormatHelper.formatShortDate(System.currentTimeMillis())} · Currency: ETB",
      MARGIN,
      82f,
      subtitlePaint,
    )
    y = 124f

    // Comparison table
    canvas.drawText("Month-over-Month Summary", MARGIN, y, sectionPaint)
    y += 10f
    canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, dividerPaint)
    y += 18f

    val colPrevX = MARGIN + CONTENT_WIDTH * 0.50f
    val colCurrX = MARGIN + CONTENT_WIDTH * 0.77f
    val colDeltaX = PAGE_WIDTH - MARGIN
    canvas.drawText("Metric", MARGIN + 4f, y, bodyBoldPaint)
    drawTextRight(canvas, "Previous", colPrevX, y, bodyBoldPaint)
    drawTextRight(canvas, "Current", colCurrX, y, bodyBoldPaint)
    drawTextRight(canvas, "Change", colDeltaX - 4f, y, bodyBoldPaint)
    y += 8f
    canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, dividerPaint)
    y += 16f

    fun deltaLabel(pct: Int?): String =
      when {
        pct == null -> "—"
        pct > 0 -> "+$pct%"
        else -> "$pct%"
      }

    val summaryRows =
      listOf(
        Triple("Income", report.previousSummary.income, report.currentSummary.income) to deltaLabel(report.incomeDeltaPercent),
        Triple("Spending (incl. fees)", report.previousSummary.spending, report.currentSummary.spending) to deltaLabel(report.spendingDeltaPercent),
        Triple("Fees paid", report.previousSummary.fees, report.currentSummary.fees) to deltaLabel(report.feesDeltaPercent),
        Triple("Net savings", report.previousNetSavings, report.currentNetSavings) to (report.savingsRatePercent?.let { "$it% rate" } ?: "—"),
      )

    summaryRows.forEachIndexed { idx, (triple, delta) ->
      if (idx % 2 == 1) {
        canvas.drawRect(MARGIN, y - 13f, PAGE_WIDTH - MARGIN, y + 6f, rowAltPaint)
      }
      canvas.drawText(triple.first, MARGIN + 4f, y, if (idx == 3) bodyBoldPaint else bodyPaint)
      drawTextRight(canvas, MoneyMath.formatEtb(triple.second, includeCurrency = false), colPrevX, y, bodyPaint)
      drawTextRight(canvas, MoneyMath.formatEtb(triple.third, includeCurrency = false), colCurrX, y, if (idx == 3) bodyBoldPaint else bodyPaint)
      drawTextRight(canvas, delta, colDeltaX - 4f, y, mutedPaint)
      y += 22f
    }

    y += 12f
    // Top Categories
    ensureSpace(80f)
    canvas.drawText("Top Expense Categories", MARGIN, y, sectionPaint)
    y += 10f
    canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, dividerPaint)
    y += 18f

    if (report.topCategories.isEmpty()) {
      canvas.drawText("No expenses recorded in this period.", MARGIN + 4f, y, mutedPaint)
      y += 20f
    } else {
      report.topCategories.forEachIndexed { idx, item ->
        ensureSpace(22f)
        if (idx % 2 == 1) canvas.drawRect(MARGIN, y - 13f, PAGE_WIDTH - MARGIN, y + 6f, rowAltPaint)
        canvas.drawText("${idx + 1}. ${item.label.take(40)} (${item.count})", MARGIN + 4f, y, bodyPaint)
        drawTextRight(canvas, MoneyMath.formatEtb(item.amountSantim), PAGE_WIDTH - MARGIN - 4f, y, bodyPaint)
        y += 21f
      }
    }

    y += 14f
    // Top Merchants
    ensureSpace(80f)
    canvas.drawText("Top Merchants / Payees", MARGIN, y, sectionPaint)
    y += 10f
    canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, dividerPaint)
    y += 18f

    if (report.topMerchants.isEmpty()) {
      canvas.drawText("No merchants recorded in this period.", MARGIN + 4f, y, mutedPaint)
      y += 20f
    } else {
      report.topMerchants.forEachIndexed { idx, item ->
        ensureSpace(22f)
        if (idx % 2 == 1) canvas.drawRect(MARGIN, y - 13f, PAGE_WIDTH - MARGIN, y + 6f, rowAltPaint)
        canvas.drawText("${idx + 1}. ${item.label.take(40)} (${item.count})", MARGIN + 4f, y, bodyPaint)
        drawTextRight(canvas, MoneyMath.formatEtb(item.amountSantim), PAGE_WIDTH - MARGIN - 4f, y, bodyPaint)
        y += 21f
      }
    }

    y += 14f
    // Accounts Snapshot
    ensureSpace(90f)
    canvas.drawText("Account Balances Snapshot", MARGIN, y, sectionPaint)
    y += 10f
    canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, dividerPaint)
    y += 18f

    accounts.filterNot { it.archived }.forEachIndexed { idx, acc ->
      ensureSpace(22f)
      if (idx % 2 == 1) canvas.drawRect(MARGIN, y - 13f, PAGE_WIDTH - MARGIN, y + 6f, rowAltPaint)
      val bal = accountBalances[acc.id] ?: acc.openingBalance
      canvas.drawText("${acc.name.take(28)} · ${acc.typeDisplayName().take(20)}", MARGIN + 4f, y, bodyPaint)
      drawTextRight(canvas, MoneyMath.formatEtb(bal), PAGE_WIDTH - MARGIN - 4f, y, bodyPaint)
      y += 21f
    }

    ensureSpace(26f)
    canvas.drawLine(MARGIN, y - 8f, PAGE_WIDTH - MARGIN, y - 8f, dividerPaint)
    y += 8f
    canvas.drawText("Total Active Balance", MARGIN + 4f, y, bodyBoldPaint)
    drawTextRight(canvas, MoneyMath.formatEtb(totalBalance), PAGE_WIDTH - MARGIN - 4f, y, bodyBoldPaint)

    // Footer
    drawTextRight(canvas, "BirrLedger · Page $pageNumber", PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 22f, mutedPaint)
    canvas.drawText("Transfers, loans, repayments, and Equb payouts are excluded from income/spending.", MARGIN, PAGE_HEIGHT - 22f, mutedPaint)

    pdf.finishPage(page)
    return ByteArrayOutputStream().use { out ->
      pdf.writeTo(out)
      pdf.close()
      out.toByteArray()
    }
  }
}
