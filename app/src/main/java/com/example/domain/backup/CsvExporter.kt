package com.example.domain.backup

import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.TransactionEntity
import com.example.domain.money.MoneyMath
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * RFC 4180 CSV exporter for transactions with spreadsheet formula-injection neutralization
 * on text cells and exact santim-formatted numeric ETB columns.
 */
object CsvExporter {
  private val HEADER =
    listOf(
      "Date",
      "Type",
      "Account",
      "To Account",
      "Category",
      "Amount (ETB)",
      "Fee (ETB)",
      "Direction",
      "Counterparty",
      "Reference",
      "Source",
      "Note",
    )

  fun exportTransactions(
    transactions: List<TransactionEntity>,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    timeZone: TimeZone = TimeZone.getDefault(),
  ): String {
    val accountNames = accounts.associate { it.id to it.name }
    val categoryNames = categories.associate { it.id to it.name }
    val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply { this.timeZone = timeZone }

    val sb = StringBuilder(HEADER.size * 16 + transactions.size * 96)
    sb.append(HEADER.joinToString(",") { escapeText(it) }).append("\r\n")

    transactions
      .sortedWith(compareByDescending<TransactionEntity> { it.occurredAt }.thenByDescending { it.id })
      .forEach { tx ->
        val row =
          listOf(
            escapeText(dateFormat.format(Date(tx.occurredAt))),
            escapeText(tx.type.displayName),
            escapeText(accountNames[tx.accountId].orEmpty()),
            escapeText(tx.toAccountId?.let { accountNames[it] }.orEmpty()),
            escapeText(tx.categoryId?.let { categoryNames[it] }.orEmpty()),
            formatSantimCsv(tx.amount),
            formatSantimCsv(tx.fee),
            escapeText(tx.direction?.name.orEmpty()),
            escapeText(tx.counterparty.orEmpty()),
            escapeText(tx.reference.orEmpty()),
            escapeText(tx.source.name),
            escapeText(tx.note.orEmpty()),
          )
        sb.append(row.joinToString(",")).append("\r\n")
      }
    return sb.toString()
  }

  private fun formatSantimCsv(santim: Long): String {
    val neg = santim < 0L
    val abs = kotlin.math.abs(santim)
    val birr = abs / MoneyMath.SANTIM_PER_BIRR
    val rem = abs % MoneyMath.SANTIM_PER_BIRR
    return "${if (neg) "-" else ""}$birr.${rem.toString().padStart(2, '0')}"
  }

  private fun escapeText(raw: String): String {
    val neutralized =
      if (raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
        "'$raw"
      } else {
        raw
      }
    val needsQuotes =
      neutralized.contains(',') ||
        neutralized.contains('"') ||
        neutralized.contains('\n') ||
        neutralized.contains('\r')
    return if (needsQuotes) {
      "\"${neutralized.replace("\"", "\"\"")}\""
    } else {
      neutralized
    }
  }
}
