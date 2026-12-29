package com.example.domain.backup

import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.BillEntity
import com.example.data.local.entity.BudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.DebtRepaymentEntity
import com.example.data.local.entity.EqubEntity
import com.example.data.local.entity.EqubPaymentEntity
import com.example.data.local.entity.PendingSmsEntity
import com.example.data.local.entity.SavingsContributionEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.local.entity.SmsTemplateEntity
import com.example.data.local.entity.TransactionEntity
import com.example.domain.backup.MinimalJson.JsonArray
import com.example.domain.backup.MinimalJson.JsonBool
import com.example.domain.backup.MinimalJson.JsonLong
import com.example.domain.backup.MinimalJson.JsonNull
import com.example.domain.backup.MinimalJson.JsonObject
import com.example.domain.backup.MinimalJson.JsonString
import com.example.domain.backup.MinimalJson.JsonValue
import com.example.domain.model.AccountType
import com.example.domain.model.CategoryKind
import com.example.domain.model.DebtDirection
import com.example.domain.model.DebtStatus
import com.example.domain.model.EqubPaymentKind
import com.example.domain.model.FlowDirection
import com.example.domain.model.Frequency
import com.example.domain.model.PendingSmsSource
import com.example.domain.model.PendingSmsStatus
import com.example.domain.model.SmsDirection
import com.example.domain.model.ThemeMode
import com.example.domain.model.TransactionSource
import com.example.domain.model.TransactionType
import com.example.domain.schedule.RecurrenceCalculator

class BackupValidationException(message: String) : Exception(message)

data class BackupSettingsPayload(
  val paydayStartDay: Int = 1,
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val calendarMode: com.example.domain.model.CalendarMode = com.example.domain.model.CalendarMode.GREGORIAN,
  val appLanguage: com.example.domain.model.AppLanguage = com.example.domain.model.AppLanguage.EN,
)

data class BackupSnapshot(
  val exportedAt: Long,
  val settings: BackupSettingsPayload,
  val accounts: List<AccountEntity>,
  val categories: List<CategoryEntity>,
  val transactions: List<TransactionEntity>,
  val smsTemplates: List<SmsTemplateEntity>,
  val pendingSms: List<PendingSmsEntity>,
  val budgets: List<BudgetEntity>,
  val bills: List<BillEntity>,
  val savingsGoals: List<SavingsGoalEntity>,
  val savingsContributions: List<SavingsContributionEntity>,
  val equbs: List<EqubEntity>,
  val equbPayments: List<EqubPaymentEntity>,
  val debts: List<DebtEntity>,
  val debtRepayments: List<DebtRepaymentEntity>,
) {
  fun summary(): RestoreSummary =
    RestoreSummary(
      exportedAt = exportedAt,
      accountCount = accounts.size,
      categoryCount = categories.size,
      transactionCount = transactions.size,
      smsTemplateCount = smsTemplates.size,
      pendingSmsCount = pendingSms.size,
      budgetCount = budgets.size,
      billCount = bills.size,
      goalCount = savingsGoals.size,
      equbCount = equbs.size,
      debtCount = debts.size,
    )
}

data class RestoreSummary(
  val exportedAt: Long,
  val accountCount: Int,
  val categoryCount: Int,
  val transactionCount: Int,
  val smsTemplateCount: Int,
  val pendingSmsCount: Int,
  val budgetCount: Int,
  val billCount: Int,
  val goalCount: Int,
  val equbCount: Int,
  val debtCount: Int,
)

sealed interface BackupInspection {
  data class Ready(val snapshot: BackupSnapshot, val wasEncrypted: Boolean) : BackupInspection
  data class NeedsPassword(val rawEnvelope: JsonObject) : BackupInspection
  data class Invalid(val error: String) : BackupInspection
}

object BackupCodec {
  const val FORMAT_PLAIN = "birrledger-backup"
  const val SCHEMA_VERSION = 1L
  const val CURRENCY = "ETB"

  fun encodeToJson(snapshot: BackupSnapshot): String {
    val root =
      MinimalJson.obj {
        put("format", JsonString(FORMAT_PLAIN))
        put("schemaVersion", JsonLong(SCHEMA_VERSION))
        put("currency", JsonString(CURRENCY))
        put("exportedAt", JsonLong(snapshot.exportedAt))
        put(
          "settings",
          MinimalJson.obj {
            put("paydayStartDay", JsonLong(snapshot.settings.paydayStartDay.toLong()))
            put("themeMode", JsonString(snapshot.settings.themeMode.name))
            put("calendarMode", JsonString(snapshot.settings.calendarMode.name))
            put("appLanguage", JsonString(snapshot.settings.appLanguage.name))
          },
        )
        put("accounts", JsonArray(snapshot.accounts.map(::encodeAccount)))
        put("categories", JsonArray(snapshot.categories.map(::encodeCategory)))
        put("smsTemplates", JsonArray(snapshot.smsTemplates.map(::encodeSmsTemplate)))
        put("pendingSms", JsonArray(snapshot.pendingSms.map(::encodePendingSms)))
        put("transactions", JsonArray(snapshot.transactions.map(::encodeTransaction)))
        put("budgets", JsonArray(snapshot.budgets.map(::encodeBudget)))
        put("bills", JsonArray(snapshot.bills.map(::encodeBill)))
        put("savingsGoals", JsonArray(snapshot.savingsGoals.map(::encodeGoal)))
        put("savingsContributions", JsonArray(snapshot.savingsContributions.map(::encodeContribution)))
        put("equbs", JsonArray(snapshot.equbs.map(::encodeEqub)))
        put("equbPayments", JsonArray(snapshot.equbPayments.map(::encodeEqubPayment)))
        put("debts", JsonArray(snapshot.debts.map(::encodeDebt)))
        put("debtRepayments", JsonArray(snapshot.debtRepayments.map(::encodeDebtRepayment)))
      }
    return MinimalJson.stringify(root, pretty = true)
  }

  /** Parses raw file text, detecting encrypted envelopes before full schema validation. */
  fun inspectBackup(rawText: String, password: String? = null): BackupInspection {
    val trimmed = rawText.trim()
    if (trimmed.isEmpty()) return BackupInspection.Invalid("The selected backup file is empty.")
    val rootObj =
      try {
        MinimalJson.parse(trimmed) as? JsonObject
          ?: return BackupInspection.Invalid("Backup file must be a JSON object.")
      } catch (e: Exception) {
        return BackupInspection.Invalid("Invalid JSON file: ${e.message ?: "could not parse"}.")
      }

    if (BackupCrypto.isEncryptedEnvelope(rootObj)) {
      if (password == null) return BackupInspection.NeedsPassword(rootObj)
      return try {
        val decrypted = BackupCrypto.decryptEnvelope(rootObj, password)
        val inner =
          MinimalJson.parse(decrypted) as? JsonObject
            ?: return BackupInspection.Invalid("Decrypted backup payload is not a valid JSON object.")
        val snapshot = parseAndValidateObject(inner)
        BackupInspection.Ready(snapshot, wasEncrypted = true)
      } catch (e: BackupValidationException) {
        BackupInspection.Invalid(e.message ?: "Decryption failed.")
      } catch (e: Exception) {
        BackupInspection.Invalid("Invalid decrypted backup: ${e.message ?: "corrupted payload"}.")
      }
    }

    return try {
      val snapshot = parseAndValidateObject(rootObj)
      BackupInspection.Ready(snapshot, wasEncrypted = false)
    } catch (e: BackupValidationException) {
      BackupInspection.Invalid(e.message ?: "Backup validation failed.")
    } catch (e: Exception) {
      BackupInspection.Invalid("Invalid backup data: ${e.message ?: "unexpected format"}.")
    }
  }

  fun parseAndValidate(plainJson: String): BackupSnapshot {
    val root =
      try {
        MinimalJson.parse(plainJson) as? JsonObject
          ?: throw BackupValidationException("Backup file must be a JSON object.")
      } catch (e: BackupValidationException) {
        throw e
      } catch (e: Exception) {
        throw BackupValidationException("Invalid JSON: ${e.message ?: "parse error"}.")
      }
    return parseAndValidateObject(root)
  }

  private fun parseAndValidateObject(root: JsonObject): BackupSnapshot {
    val format = root.reqString("format")
    if (format != FORMAT_PLAIN) {
      throw BackupValidationException("Unrecognised backup format '$format'.")
    }
    val version = root.reqLong("schemaVersion")
    if (version != SCHEMA_VERSION) {
      throw BackupValidationException("Unsupported backup schema version $version (expected $SCHEMA_VERSION).")
    }
    val currency = root.optString("currency") ?: CURRENCY
    if (currency != CURRENCY) {
      throw BackupValidationException("Unsupported currency '$currency' (expected $CURRENCY).")
    }
    val exportedAt = root.optLong("exportedAt") ?: System.currentTimeMillis()
    val settings =
      root.optObject("settings")?.let { s ->
        val day = (s.optLong("paydayStartDay") ?: 1L).toInt()
        if (day !in 1..31) throw BackupValidationException("Invalid paydayStartDay: $day.")
        val themeRaw = s.optString("themeMode") ?: ThemeMode.SYSTEM.name
        val theme = parseEnum<ThemeMode>(themeRaw, "settings.themeMode")
        val calRaw = s.optString("calendarMode") ?: com.example.domain.model.CalendarMode.GREGORIAN.name
        val calendarMode = parseEnum<com.example.domain.model.CalendarMode>(calRaw, "settings.calendarMode")
        val langRaw = s.optString("appLanguage") ?: com.example.domain.model.AppLanguage.EN.name
        val appLanguage = parseEnum<com.example.domain.model.AppLanguage>(langRaw, "settings.appLanguage")
        BackupSettingsPayload(
          paydayStartDay = day,
          themeMode = theme,
          calendarMode = calendarMode,
          appLanguage = appLanguage,
        )
      } ?: BackupSettingsPayload()

    val accounts = root.reqArray("accounts").mapIndexed { i, v -> decodeAccount(v, i) }
    val categories = root.reqArray("categories").mapIndexed { i, v -> decodeCategory(v, i) }
    val smsTemplates = root.optArray("smsTemplates").mapIndexed { i, v -> decodeSmsTemplate(v, i) }
    val pendingSms = root.optArray("pendingSms").mapIndexed { i, v -> decodePendingSms(v, i) }
    val transactions = root.reqArray("transactions").mapIndexed { i, v -> decodeTransaction(v, i) }
    val budgets = root.optArray("budgets").mapIndexed { i, v -> decodeBudget(v, i) }
    val bills = root.optArray("bills").mapIndexed { i, v -> decodeBill(v, i) }
    val goals = root.optArray("savingsGoals").mapIndexed { i, v -> decodeGoal(v, i) }
    val contribs = root.optArray("savingsContributions").mapIndexed { i, v -> decodeContribution(v, i) }
    val equbs = root.optArray("equbs").mapIndexed { i, v -> decodeEqub(v, i) }
    val equbPayments = root.optArray("equbPayments").mapIndexed { i, v -> decodeEqubPayment(v, i) }
    val debts = root.optArray("debts").mapIndexed { i, v -> decodeDebt(v, i) }
    val debtRepayments = root.optArray("debtRepayments").mapIndexed { i, v -> decodeDebtRepayment(v, i) }

    val snapshot =
      BackupSnapshot(
        exportedAt = exportedAt,
        settings = settings,
        accounts = accounts,
        categories = categories,
        transactions = transactions,
        smsTemplates = smsTemplates,
        pendingSms = pendingSms,
        budgets = budgets,
        bills = bills,
        savingsGoals = goals,
        savingsContributions = contribs,
        equbs = equbs,
        equbPayments = equbPayments,
        debts = debts,
        debtRepayments = debtRepayments,
      )
    validateIntegrity(snapshot)
    return snapshot
  }

  private fun validateIntegrity(s: BackupSnapshot) {
    // Unique IDs & natural keys
    val accountIds = ensureUniqueIds(s.accounts.map { it.id }, "accounts")
    val seenAccNames = mutableSetOf<String>()
    s.accounts.forEach {
      val key = it.name.trim().lowercase()
      if (key.isEmpty()) throw BackupValidationException("Account name cannot be empty.")
      if (!seenAccNames.add(key)) throw BackupValidationException("Duplicate account name '${it.name}'.")
    }

    val categoryIds = ensureUniqueIds(s.categories.map { it.id }, "categories")
    val seenCatKeys = mutableSetOf<String>()
    s.categories.forEach {
      val key = "${it.name.trim().lowercase()}|${it.kind.name}"
      if (it.name.trim().isEmpty()) throw BackupValidationException("Category name cannot be empty.")
      if (!seenCatKeys.add(key)) throw BackupValidationException("Duplicate category '${it.name}' (${it.kind}).")
    }

    val templateIds = ensureUniqueIds(s.smsTemplates.map { it.id }, "smsTemplates")
    s.smsTemplates.forEach { t ->
      if (t.defaultAccountId != null && t.defaultAccountId !in accountIds) {
        throw BackupValidationException("SMS template '${t.name}' references missing account #${t.defaultAccountId}.")
      }
    }

    val pendingIds = ensureUniqueIds(s.pendingSms.map { it.id }, "pendingSms")
    val seenHashes = mutableSetOf<String>()
    s.pendingSms.forEach { p ->
      if (!seenHashes.add(p.bodyHash)) throw BackupValidationException("Duplicate pending SMS hash in backup.")
      if (p.templateId != null && p.templateId !in templateIds) {
        throw BackupValidationException("Pending SMS #${p.id} references missing template #${p.templateId}.")
      }
      if (p.suggestedAccountId != null && p.suggestedAccountId !in accountIds) {
        throw BackupValidationException("Pending SMS #${p.id} references missing account #${p.suggestedAccountId}.")
      }
    }

    val txIds = ensureUniqueIds(s.transactions.map { it.id }, "transactions")
    val seenAccountRef = mutableSetOf<String>()
    val seenAccountSms = mutableSetOf<String>()
    s.transactions.forEach { tx ->
      if (tx.accountId !in accountIds) {
        throw BackupValidationException("Transaction #${tx.id} references missing account #${tx.accountId}.")
      }
      if (tx.toAccountId != null && tx.toAccountId !in accountIds) {
        throw BackupValidationException("Transaction #${tx.id} references missing destination account #${tx.toAccountId}.")
      }
      if (tx.categoryId != null && tx.categoryId !in categoryIds) {
        throw BackupValidationException("Transaction #${tx.id} references missing category #${tx.categoryId}.")
      }
      if (tx.pendingSmsId != null && tx.pendingSmsId !in pendingIds) {
        throw BackupValidationException("Transaction #${tx.id} references missing pending SMS #${tx.pendingSmsId}.")
      }
      if (tx.amount <= 0L) throw BackupValidationException("Transaction #${tx.id} has non-positive amount.")
      if (tx.fee < 0L) throw BackupValidationException("Transaction #${tx.id} has negative fee.")
      if (!tx.reference.isNullOrBlank()) {
        val refKey = "${tx.accountId}|${tx.reference.trim().lowercase()}"
        if (!seenAccountRef.add(refKey)) {
          throw BackupValidationException("Duplicate reference '${tx.reference}' on account #${tx.accountId}.")
        }
      }
      if (!tx.sourceSmsHash.isNullOrBlank()) {
        val smsKey = "${tx.accountId}|${tx.sourceSmsHash}"
        if (!seenAccountSms.add(smsKey)) {
          throw BackupValidationException("Duplicate SMS hash on account #${tx.accountId}.")
        }
      }
    }

    ensureUniqueIds(s.budgets.map { it.id }, "budgets")
    val seenScope = mutableSetOf<String>()
    s.budgets.forEach { b ->
      if (!seenScope.add(b.scopeKey)) throw BackupValidationException("Duplicate budget scope '${b.scopeKey}'.")
      if (b.categoryId != null && b.categoryId !in categoryIds) {
        throw BackupValidationException("Budget '${b.scopeKey}' references missing category #${b.categoryId}.")
      }
      if (b.limitAmount <= 0L) throw BackupValidationException("Budget '${b.scopeKey}' must have a positive limit.")
    }

    ensureUniqueIds(s.bills.map { it.id }, "bills")
    s.bills.forEach { bill ->
      if (bill.amount <= 0L) throw BackupValidationException("Bill '${bill.name}' must have a positive amount.")
      if (RecurrenceCalculator.parseIso(bill.nextDueDate) == null) {
        throw BackupValidationException("Bill '${bill.name}' has invalid date '${bill.nextDueDate}'.")
      }
      if (bill.accountId != null && bill.accountId !in accountIds) {
        throw BackupValidationException("Bill '${bill.name}' references missing account #${bill.accountId}.")
      }
      if (bill.categoryId != null && bill.categoryId !in categoryIds) {
        throw BackupValidationException("Bill '${bill.name}' references missing category #${bill.categoryId}.")
      }
    }

    val goalIds = ensureUniqueIds(s.savingsGoals.map { it.id }, "savingsGoals")
    s.savingsGoals.forEach { g ->
      if (g.targetAmount <= 0L) throw BackupValidationException("Goal '${g.name}' must have a positive target.")
      if (g.targetDate != null && RecurrenceCalculator.parseIso(g.targetDate) == null) {
        throw BackupValidationException("Goal '${g.name}' has invalid target date '${g.targetDate}'.")
      }
    }
    ensureUniqueIds(s.savingsContributions.map { it.id }, "savingsContributions")
    s.savingsContributions.forEach { c ->
      if (c.goalId !in goalIds) throw BackupValidationException("Savings contribution references missing goal #${c.goalId}.")
      if (c.transactionId != null && c.transactionId !in txIds) {
        throw BackupValidationException("Savings contribution references missing transaction #${c.transactionId}.")
      }
      if (c.amount <= 0L) throw BackupValidationException("Savings contribution must be positive.")
    }

    val equbIds = ensureUniqueIds(s.equbs.map { it.id }, "equbs")
    s.equbs.forEach { e ->
      if (e.contributionAmount <= 0L) throw BackupValidationException("Equb '${e.name}' contribution must be positive.")
      if (e.members < 2) throw BackupValidationException("Equb '${e.name}' needs at least 2 members.")
      if (e.myPayoutRound !in 1..e.members) {
        throw BackupValidationException("Equb '${e.name}' has invalid payout round ${e.myPayoutRound}.")
      }
      if (RecurrenceCalculator.parseIso(e.startDate) == null) {
        throw BackupValidationException("Equb '${e.name}' has invalid start date '${e.startDate}'.")
      }
      if (e.defaultAccountId != null && e.defaultAccountId !in accountIds) {
        throw BackupValidationException("Equb '${e.name}' references missing account #${e.defaultAccountId}.")
      }
    }
    ensureUniqueIds(s.equbPayments.map { it.id }, "equbPayments")
    val seenEqubRounds = mutableSetOf<String>()
    s.equbPayments.forEach { p ->
      if (p.equbId !in equbIds) throw BackupValidationException("Equb payment references missing Equb #${p.equbId}.")
      if (p.transactionId != null && p.transactionId !in txIds) {
        throw BackupValidationException("Equb payment references missing transaction #${p.transactionId}.")
      }
      if (p.amount <= 0L) throw BackupValidationException("Equb payment amount must be positive.")
      val rk = "${p.equbId}|${p.roundNumber}|${p.kind.name}"
      if (!seenEqubRounds.add(rk)) {
        throw BackupValidationException("Duplicate Equb payment for round ${p.roundNumber} (${p.kind}).")
      }
    }

    val debtIds = ensureUniqueIds(s.debts.map { it.id }, "debts")
    s.debts.forEach { d ->
      if (d.principalAmount <= 0L) throw BackupValidationException("Debt '${d.person}' principal must be positive.")
      if (d.dueDate != null && RecurrenceCalculator.parseIso(d.dueDate) == null) {
        throw BackupValidationException("Debt '${d.person}' has invalid due date '${d.dueDate}'.")
      }
      if (d.initialTransactionId != null && d.initialTransactionId !in txIds) {
        throw BackupValidationException("Debt '${d.person}' references missing initial transaction #${d.initialTransactionId}.")
      }
    }
    ensureUniqueIds(s.debtRepayments.map { it.id }, "debtRepayments")
    s.debtRepayments.forEach { r ->
      if (r.debtId !in debtIds) throw BackupValidationException("Debt repayment references missing debt #${r.debtId}.")
      if (r.transactionId != null && r.transactionId !in txIds) {
        throw BackupValidationException("Debt repayment references missing transaction #${r.transactionId}.")
      }
      if (r.amount <= 0L) throw BackupValidationException("Debt repayment amount must be positive.")
    }
  }

  private fun ensureUniqueIds(ids: List<Long>, table: String): Set<Long> {
    val set = HashSet<Long>(ids.size)
    for (id in ids) {
      if (id <= 0L) throw BackupValidationException("Invalid ID ($id) in $table.")
      if (!set.add(id)) throw BackupValidationException("Duplicate ID ($id) in $table.")
    }
    return set
  }

  // --- Encoders ---

  private fun encodeAccount(a: AccountEntity) = MinimalJson.obj {
    put("id", JsonLong(a.id))
    put("name", JsonString(a.name))
    put("type", JsonString(a.type.name))
    put("openingBalance", JsonLong(a.openingBalance))
    put("senderIds", JsonString(a.senderIds))
    put("archived", JsonBool(a.archived))
    put("sortOrder", JsonLong(a.sortOrder.toLong()))
    put("createdAt", JsonLong(a.createdAt))
    a.customTypeLabel?.takeIf { it.isNotBlank() }?.let { put("customTypeLabel", JsonString(it)) }
    a.iconKey?.takeIf { it.isNotBlank() }?.let { put("iconKey", JsonString(it)) }
    a.colorHex?.let { put("colorHex", JsonLong(it)) }
    put("currency", JsonString(com.example.domain.model.AppCurrency.fromCode(a.currency).code))
  }

  private fun encodeCategory(c: CategoryEntity) = MinimalJson.obj {
    put("id", JsonLong(c.id))
    put("name", JsonString(c.name))
    put("kind", JsonString(c.kind.name))
    put("icon", JsonString(c.icon))
    put("colorHex", JsonLong(c.colorHex))
    put("isSystemFees", JsonBool(c.isSystemFees))
    put("archived", JsonBool(c.archived))
    put("sortOrder", JsonLong(c.sortOrder.toLong()))
  }

  private fun encodeSmsTemplate(t: SmsTemplateEntity) = MinimalJson.obj {
    put("id", JsonLong(t.id))
    put("senderId", JsonString(t.senderId))
    put("name", JsonString(t.name))
    put("pattern", JsonString(t.pattern))
    put("direction", JsonString(t.direction.name))
    put("sampleBody", JsonString(t.sampleBody))
    put("defaultAccountId", t.defaultAccountId.toJson())
    put("enabled", JsonBool(t.enabled))
    put("createdAt", JsonLong(t.createdAt))
  }

  private fun encodePendingSms(p: PendingSmsEntity) = MinimalJson.obj {
    put("id", JsonLong(p.id))
    put("senderId", JsonString(p.senderId))
    put("body", JsonString(p.body))
    put("bodyHash", JsonString(p.bodyHash))
    put("receivedAt", JsonLong(p.receivedAt))
    put("templateId", p.templateId.toJson())
    put("suggestedAccountId", p.suggestedAccountId.toJson())
    put("parsedDirection", p.parsedDirection?.name.toJson())
    put("parsedAmount", p.parsedAmount.toJson())
    put("parsedFee", p.parsedFee.toJson())
    put("parsedBalance", p.parsedBalance.toJson())
    put("parsedCounterparty", p.parsedCounterparty.toJson())
    put("parsedReference", p.parsedReference.toJson())
    put("source", JsonString(p.source.name))
    put("status", JsonString(p.status.name))
    put("linkedTransactionId", p.linkedTransactionId.toJson())
  }

  private fun encodeTransaction(tx: TransactionEntity) = MinimalJson.obj {
    put("id", JsonLong(tx.id))
    put("accountId", JsonLong(tx.accountId))
    put("toAccountId", tx.toAccountId.toJson())
    put("type", JsonString(tx.type.name))
    put("amount", JsonLong(tx.amount))
    put("fee", JsonLong(tx.fee))
    put("categoryId", tx.categoryId.toJson())
    put("direction", tx.direction?.name.toJson())
    put("counterparty", tx.counterparty.toJson())
    put("counterpartyNorm", tx.counterpartyNorm.toJson())
    put("note", tx.note.toJson())
    put("occurredAt", JsonLong(tx.occurredAt))
    put("reference", tx.reference.toJson())
    put("source", JsonString(tx.source.name))
    put("sourceSmsHash", tx.sourceSmsHash.toJson())
    put("pendingSmsId", tx.pendingSmsId.toJson())
    put("createdAt", JsonLong(tx.createdAt))
  }

  private fun encodeBudget(b: BudgetEntity) = MinimalJson.obj {
    put("id", JsonLong(b.id))
    put("scopeKey", JsonString(b.scopeKey))
    put("categoryId", b.categoryId.toJson())
    put("limitAmount", JsonLong(b.limitAmount))
    put("rolloverEnabled", JsonBool(b.rolloverEnabled))
  }

  private fun encodeBill(b: BillEntity) = MinimalJson.obj {
    put("id", JsonLong(b.id))
    put("name", JsonString(b.name))
    put("amount", JsonLong(b.amount))
    put("frequency", JsonString(b.frequency.name))
    put("nextDueDate", JsonString(b.nextDueDate))
    put("accountId", b.accountId.toJson())
    put("categoryId", b.categoryId.toJson())
    put("active", JsonBool(b.active))
  }

  private fun encodeGoal(g: SavingsGoalEntity) = MinimalJson.obj {
    put("id", JsonLong(g.id))
    put("name", JsonString(g.name))
    put("targetAmount", JsonLong(g.targetAmount))
    put("targetDate", g.targetDate.toJson())
    put("archived", JsonBool(g.archived))
    put("createdAt", JsonLong(g.createdAt))
  }

  private fun encodeContribution(c: SavingsContributionEntity) = MinimalJson.obj {
    put("id", JsonLong(c.id))
    put("goalId", JsonLong(c.goalId))
    put("amount", JsonLong(c.amount))
    put("occurredAt", JsonLong(c.occurredAt))
    put("note", c.note.toJson())
    put("transactionId", c.transactionId.toJson())
  }

  private fun encodeEqub(e: EqubEntity) = MinimalJson.obj {
    put("id", JsonLong(e.id))
    put("name", JsonString(e.name))
    put("contributionAmount", JsonLong(e.contributionAmount))
    put("frequency", JsonString(e.frequency.name))
    put("members", JsonLong(e.members.toLong()))
    put("startDate", JsonString(e.startDate))
    put("myPayoutRound", JsonLong(e.myPayoutRound.toLong()))
    put("defaultAccountId", e.defaultAccountId.toJson())
    put("active", JsonBool(e.active))
  }

  private fun encodeEqubPayment(p: EqubPaymentEntity) = MinimalJson.obj {
    put("id", JsonLong(p.id))
    put("equbId", JsonLong(p.equbId))
    put("roundNumber", JsonLong(p.roundNumber.toLong()))
    put("kind", JsonString(p.kind.name))
    put("amount", JsonLong(p.amount))
    put("occurredAt", JsonLong(p.occurredAt))
    put("transactionId", p.transactionId.toJson())
  }

  private fun encodeDebt(d: DebtEntity) = MinimalJson.obj {
    put("id", JsonLong(d.id))
    put("person", JsonString(d.person))
    put("direction", JsonString(d.direction.name))
    put("principalAmount", JsonLong(d.principalAmount))
    put("dueDate", d.dueDate.toJson())
    put("status", JsonString(d.status.name))
    put("initialTransactionId", d.initialTransactionId.toJson())
    put("note", d.note.toJson())
    put("createdAt", JsonLong(d.createdAt))
  }

  private fun encodeDebtRepayment(r: DebtRepaymentEntity) = MinimalJson.obj {
    put("id", JsonLong(r.id))
    put("debtId", JsonLong(r.debtId))
    put("amount", JsonLong(r.amount))
    put("occurredAt", JsonLong(r.occurredAt))
    put("note", r.note.toJson())
    put("transactionId", r.transactionId.toJson())
  }

  // --- Decoders ---

  private fun decodeAccount(v: JsonValue, i: Int): AccountEntity {
    val o = v.asObj("accounts[$i]")
    return AccountEntity(
      id = o.reqLong("id"),
      name = o.reqString("name"),
      type = parseEnum(o.reqString("type"), "accounts[$i].type"),
      openingBalance = o.reqLong("openingBalance"),
      senderIds = o.optString("senderIds").orEmpty(),
      archived = o.optBool("archived") ?: false,
      sortOrder = (o.optLong("sortOrder") ?: 0L).toInt(),
      createdAt = o.optLong("createdAt") ?: 0L,
      customTypeLabel =
        o.optString("customTypeLabel")?.trim()?.replace(Regex("\\s+"), " ")?.takeIf { it.isNotEmpty() }?.take(32),
      iconKey = o.optString("iconKey")?.trim()?.takeIf { it.isNotEmpty() }?.take(32),
      colorHex = o.optLong("colorHex"),
      currency = com.example.domain.model.AppCurrency.fromCode(o.optString("currency")).code,
    )
  }

  private fun decodeCategory(v: JsonValue, i: Int): CategoryEntity {
    val o = v.asObj("categories[$i]")
    return CategoryEntity(
      id = o.reqLong("id"),
      name = o.reqString("name"),
      kind = parseEnum(o.reqString("kind"), "categories[$i].kind"),
      icon = o.reqString("icon"),
      colorHex = o.reqLong("colorHex"),
      isSystemFees = o.optBool("isSystemFees") ?: false,
      archived = o.optBool("archived") ?: false,
      sortOrder = (o.optLong("sortOrder") ?: 0L).toInt(),
    )
  }

  private fun decodeSmsTemplate(v: JsonValue, i: Int): SmsTemplateEntity {
    val o = v.asObj("smsTemplates[$i]")
    return SmsTemplateEntity(
      id = o.reqLong("id"),
      senderId = o.reqString("senderId"),
      name = o.reqString("name"),
      pattern = o.reqString("pattern"),
      direction = parseEnum(o.reqString("direction"), "smsTemplates[$i].direction"),
      sampleBody = o.optString("sampleBody").orEmpty(),
      defaultAccountId = o.optLong("defaultAccountId"),
      enabled = o.optBool("enabled") ?: true,
      createdAt = o.optLong("createdAt") ?: 0L,
    )
  }

  private fun decodePendingSms(v: JsonValue, i: Int): PendingSmsEntity {
    val o = v.asObj("pendingSms[$i]")
    return PendingSmsEntity(
      id = o.reqLong("id"),
      senderId = o.reqString("senderId"),
      body = o.reqString("body"),
      bodyHash = o.reqString("bodyHash"),
      receivedAt = o.reqLong("receivedAt"),
      templateId = o.optLong("templateId"),
      suggestedAccountId = o.optLong("suggestedAccountId"),
      parsedDirection = o.optString("parsedDirection")?.let { parseEnum<SmsDirection>(it, "pendingSms[$i].parsedDirection") },
      parsedAmount = o.optLong("parsedAmount"),
      parsedFee = o.optLong("parsedFee"),
      parsedBalance = o.optLong("parsedBalance"),
      parsedCounterparty = o.optString("parsedCounterparty"),
      parsedReference = o.optString("parsedReference"),
      source = parseEnum(o.optString("source") ?: PendingSmsSource.BROADCAST.name, "pendingSms[$i].source"),
      status = parseEnum(o.optString("status") ?: PendingSmsStatus.PENDING.name, "pendingSms[$i].status"),
      linkedTransactionId = o.optLong("linkedTransactionId"),
    )
  }

  private fun decodeTransaction(v: JsonValue, i: Int): TransactionEntity {
    val o = v.asObj("transactions[$i]")
    return TransactionEntity(
      id = o.reqLong("id"),
      accountId = o.reqLong("accountId"),
      toAccountId = o.optLong("toAccountId"),
      type = parseEnum(o.reqString("type"), "transactions[$i].type"),
      amount = o.reqLong("amount"),
      fee = o.optLong("fee") ?: 0L,
      categoryId = o.optLong("categoryId"),
      direction = o.optString("direction")?.let { parseEnum<FlowDirection>(it, "transactions[$i].direction") },
      counterparty = o.optString("counterparty"),
      counterpartyNorm = o.optString("counterpartyNorm"),
      note = o.optString("note"),
      occurredAt = o.reqLong("occurredAt"),
      reference = o.optString("reference"),
      source = parseEnum(o.optString("source") ?: TransactionSource.MANUAL.name, "transactions[$i].source"),
      sourceSmsHash = o.optString("sourceSmsHash"),
      pendingSmsId = o.optLong("pendingSmsId"),
      createdAt = o.optLong("createdAt") ?: 0L,
    )
  }

  private fun decodeBudget(v: JsonValue, i: Int): BudgetEntity {
    val o = v.asObj("budgets[$i]")
    return BudgetEntity(
      id = o.reqLong("id"),
      scopeKey = o.reqString("scopeKey"),
      categoryId = o.optLong("categoryId"),
      limitAmount = o.reqLong("limitAmount"),
      rolloverEnabled = o.optBool("rolloverEnabled") ?: false,
    )
  }

  private fun decodeBill(v: JsonValue, i: Int): BillEntity {
    val o = v.asObj("bills[$i]")
    return BillEntity(
      id = o.reqLong("id"),
      name = o.reqString("name"),
      amount = o.reqLong("amount"),
      frequency = parseEnum(o.reqString("frequency"), "bills[$i].frequency"),
      nextDueDate = o.reqString("nextDueDate"),
      accountId = o.optLong("accountId"),
      categoryId = o.optLong("categoryId"),
      active = o.optBool("active") ?: true,
    )
  }

  private fun decodeGoal(v: JsonValue, i: Int): SavingsGoalEntity {
    val o = v.asObj("savingsGoals[$i]")
    return SavingsGoalEntity(
      id = o.reqLong("id"),
      name = o.reqString("name"),
      targetAmount = o.reqLong("targetAmount"),
      targetDate = o.optString("targetDate"),
      archived = o.optBool("archived") ?: false,
      createdAt = o.optLong("createdAt") ?: 0L,
    )
  }

  private fun decodeContribution(v: JsonValue, i: Int): SavingsContributionEntity {
    val o = v.asObj("savingsContributions[$i]")
    return SavingsContributionEntity(
      id = o.reqLong("id"),
      goalId = o.reqLong("goalId"),
      amount = o.reqLong("amount"),
      occurredAt = o.reqLong("occurredAt"),
      note = o.optString("note"),
      transactionId = o.optLong("transactionId"),
    )
  }

  private fun decodeEqub(v: JsonValue, i: Int): EqubEntity {
    val o = v.asObj("equbs[$i]")
    return EqubEntity(
      id = o.reqLong("id"),
      name = o.reqString("name"),
      contributionAmount = o.reqLong("contributionAmount"),
      frequency = parseEnum(o.reqString("frequency"), "equbs[$i].frequency"),
      members = o.reqLong("members").toInt(),
      startDate = o.reqString("startDate"),
      myPayoutRound = o.reqLong("myPayoutRound").toInt(),
      defaultAccountId = o.optLong("defaultAccountId"),
      active = o.optBool("active") ?: true,
    )
  }

  private fun decodeEqubPayment(v: JsonValue, i: Int): EqubPaymentEntity {
    val o = v.asObj("equbPayments[$i]")
    return EqubPaymentEntity(
      id = o.reqLong("id"),
      equbId = o.reqLong("equbId"),
      roundNumber = o.reqLong("roundNumber").toInt(),
      kind = parseEnum(o.reqString("kind"), "equbPayments[$i].kind"),
      amount = o.reqLong("amount"),
      occurredAt = o.reqLong("occurredAt"),
      transactionId = o.optLong("transactionId"),
    )
  }

  private fun decodeDebt(v: JsonValue, i: Int): DebtEntity {
    val o = v.asObj("debts[$i]")
    return DebtEntity(
      id = o.reqLong("id"),
      person = o.reqString("person"),
      direction = parseEnum(o.reqString("direction"), "debts[$i].direction"),
      principalAmount = o.reqLong("principalAmount"),
      dueDate = o.optString("dueDate"),
      status = parseEnum(o.optString("status") ?: DebtStatus.OPEN.name, "debts[$i].status"),
      initialTransactionId = o.optLong("initialTransactionId"),
      note = o.optString("note"),
      createdAt = o.optLong("createdAt") ?: 0L,
    )
  }

  private fun decodeDebtRepayment(v: JsonValue, i: Int): DebtRepaymentEntity {
    val o = v.asObj("debtRepayments[$i]")
    return DebtRepaymentEntity(
      id = o.reqLong("id"),
      debtId = o.reqLong("debtId"),
      amount = o.reqLong("amount"),
      occurredAt = o.reqLong("occurredAt"),
      note = o.optString("note"),
      transactionId = o.optLong("transactionId"),
    )
  }

  // --- Helpers ---

  private fun Long?.toJson(): JsonValue = this?.let { JsonLong(it) } ?: JsonNull
  private fun String?.toJson(): JsonValue = this?.let { JsonString(it) } ?: JsonNull

  private fun JsonValue.asObj(ctx: String): JsonObject =
    this as? JsonObject ?: throw BackupValidationException("Expected object at $ctx.")

  private fun JsonObject.reqString(key: String): String =
    (fields[key] as? JsonString)?.value ?: throw BackupValidationException("Missing or invalid string '$key'.")

  private fun JsonObject.optString(key: String): String? =
    when (val v = fields[key]) {
      null, JsonNull -> null
      is JsonString -> v.value
      else -> throw BackupValidationException("Field '$key' must be a string or null.")
    }

  private fun JsonObject.reqLong(key: String): Long =
    (fields[key] as? JsonLong)?.value ?: throw BackupValidationException("Missing or invalid integer '$key'.")

  private fun JsonObject.optLong(key: String): Long? =
    when (val v = fields[key]) {
      null, JsonNull -> null
      is JsonLong -> v.value
      else -> throw BackupValidationException("Field '$key' must be an integer or null.")
    }

  private fun JsonObject.optBool(key: String): Boolean? =
    when (val v = fields[key]) {
      null, JsonNull -> null
      is JsonBool -> v.value
      else -> throw BackupValidationException("Field '$key' must be a boolean or null.")
    }

  private fun JsonObject.optObject(key: String): JsonObject? =
    when (val v = fields[key]) {
      null, JsonNull -> null
      is JsonObject -> v
      else -> throw BackupValidationException("Field '$key' must be an object or null.")
    }

  private fun JsonObject.reqArray(key: String): List<JsonValue> =
    (fields[key] as? JsonArray)?.items ?: throw BackupValidationException("Missing or invalid array '$key'.")

  private fun JsonObject.optArray(key: String): List<JsonValue> =
    when (val v = fields[key]) {
      null, JsonNull -> emptyList()
      is JsonArray -> v.items
      else -> throw BackupValidationException("Field '$key' must be an array.")
    }

  private inline fun <reified T : Enum<T>> parseEnum(raw: String, field: String): T =
    try {
      enumValueOf<T>(raw)
    } catch (_: IllegalArgumentException) {
      throw BackupValidationException("Invalid value '$raw' for $field.")
    }
}
