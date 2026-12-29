package com.example.data.repository

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.example.data.local.db.AppDatabase
import com.example.data.local.db.DefaultSeedData
import com.example.data.local.db.dao.AccountDao
import com.example.data.local.db.dao.CategoryDao
import com.example.data.local.db.dao.PlansDao
import com.example.data.local.db.dao.SmsDao
import com.example.data.local.db.dao.TransactionDao
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.BillEntity
import com.example.data.local.entity.BudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.EqubEntity
import com.example.data.local.entity.PendingSmsEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.local.entity.SmsTemplateEntity
import com.example.data.local.entity.TransactionEntity
import com.example.domain.ledger.BalanceCalculator
import com.example.domain.ledger.BudgetCalculator
import com.example.domain.model.AccountSnapshot
import com.example.domain.model.AccountType
import com.example.domain.model.CategoryKind
import com.example.domain.model.FlowDirection
import com.example.domain.model.PendingSmsSource
import com.example.domain.model.PendingSmsStatus
import com.example.domain.model.SmsDirection
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionSource
import com.example.domain.model.TransactionType
import com.example.domain.money.MoneyMath
import com.example.domain.sms.SmsParseResult
import com.example.domain.sms.SmsParser
import com.example.domain.sms.SmsTemplateRule
import com.example.domain.sms.TemplateCompileResult
import kotlinx.coroutines.flow.Flow

sealed interface LedgerResult<out T> {
  data class Success<T>(val value: T) : LedgerResult<T>
  data class Error(val message: String) : LedgerResult<Nothing>
}

sealed interface SmsIngestOutcome {
  data class QueuedPending(val pendingId: Long) : SmsIngestOutcome
  data class QueuedUnrecognised(val pendingId: Long) : SmsIngestOutcome
  data object DiscardedUnknownSender : SmsIngestOutcome
  data object DuplicateSms : SmsIngestOutcome
}

class LedgerRepository(
  private val database: AppDatabase,
  private val accountDao: AccountDao,
  private val categoryDao: CategoryDao,
  private val transactionDao: TransactionDao,
  private val smsDao: SmsDao,
  private val plansDao: PlansDao,
) {
  val accounts: Flow<List<AccountEntity>> = accountDao.observeAll()
  val activeAccounts: Flow<List<AccountEntity>> = accountDao.observeActive()
  val categories: Flow<List<CategoryEntity>> = categoryDao.observeAll()
  val transactions: Flow<List<TransactionEntity>> = transactionDao.observeAll()
  val pendingSmsCount: Flow<Int> = smsDao.observeInboxCount()
  val pendingSmsItems: Flow<List<PendingSmsEntity>> = smsDao.observeInboxItems()
  val smsTemplates: Flow<List<SmsTemplateEntity>> = smsDao.observeTemplates()
  val budgets: Flow<List<BudgetEntity>> = plansDao.observeBudgets()
  val activeBills: Flow<List<BillEntity>> = plansDao.observeActiveBills()
  val activeGoals: Flow<List<SavingsGoalEntity>> = plansDao.observeActiveGoals()
  val activeEqubs: Flow<List<EqubEntity>> = plansDao.observeActiveEqubs()
  val debts: Flow<List<DebtEntity>> = plansDao.observeDebts()

  suspend fun ensureDefaultCategories() {
    if (categoryDao.count() == 0) {
      categoryDao.insertAllIgnore(DefaultSeedData.defaultCategories)
    }
  }

  suspend fun pruneOldIgnoredSms(retentionDays: Long = IGNORED_SMS_RETENTION_DAYS): Int {
    val cutoff = System.currentTimeMillis() - retentionDays * 24L * 60L * 60L * 1000L
    return smsDao.pruneOldIgnoredSms(cutoff)
  }

  suspend fun saveAccount(
    id: Long = 0L,
    name: String,
    type: AccountType,
    openingBalance: Long,
    senderIdsRaw: String,
    archived: Boolean = false,
    customTypeLabel: String? = null,
    iconKey: String? = null,
    colorHex: Long? = null,
    currency: String = "ETB",
  ): LedgerResult<Long> {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return LedgerResult.Error("Account name is required.")
    val cleanCustomType =
      customTypeLabel?.trim()?.replace(Regex("\\s+"), " ")?.takeIf { it.isNotEmpty() }?.take(32)
    val cleanIconKey = iconKey?.trim()?.takeIf { it.isNotEmpty() }?.take(32)
    val cleanCurrency = com.example.domain.model.AppCurrency.fromCode(currency).code

    val cleanSenders =
      senderIdsRaw
        .split('\n', ',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .joinToString("\n")

    return try {
      if (id == 0L) {
        val insertedId =
          accountDao.insert(
            AccountEntity(
              name = cleanName,
              type = type,
              openingBalance = openingBalance,
              senderIds = cleanSenders,
              archived = archived,
              customTypeLabel = cleanCustomType,
              iconKey = cleanIconKey,
              colorHex = colorHex,
              currency = cleanCurrency,
            )
          )
        LedgerResult.Success(insertedId)
      } else {
        val existing = accountDao.getById(id) ?: return LedgerResult.Error("Account not found.")
        accountDao.update(
          existing.copy(
            name = cleanName,
            type = type,
            openingBalance = openingBalance,
            senderIds = cleanSenders,
            archived = archived,
            customTypeLabel = cleanCustomType,
            iconKey = cleanIconKey,
            colorHex = colorHex,
            currency = cleanCurrency,
          )
        )
        LedgerResult.Success(id)
      }
    } catch (_: SQLiteConstraintException) {
      LedgerResult.Error("An account named \"$cleanName\" already exists.")
    }
  }

  suspend fun setAccountArchived(accountId: Long, archived: Boolean): LedgerResult<Unit> {
    val existing = accountDao.getById(accountId) ?: return LedgerResult.Error("Account not found.")
    accountDao.update(existing.copy(archived = archived))
    return LedgerResult.Success(Unit)
  }

  suspend fun deleteAccountIfEmpty(accountId: Long): LedgerResult<Unit> {
    val existing = accountDao.getById(accountId) ?: return LedgerResult.Error("Account not found.")
    val txCount = accountDao.countTransactionsForAccount(accountId)
    if (txCount > 0) {
      return LedgerResult.Error(
        "This account has $txCount transaction(s). Archive it instead of deleting."
      )
    }
    accountDao.delete(existing)
    return LedgerResult.Success(Unit)
  }

  suspend fun saveCategory(
    id: Long = 0L,
    name: String,
    kind: CategoryKind,
    icon: String,
    colorHex: Long,
    archived: Boolean = false,
  ): LedgerResult<Long> {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return LedgerResult.Error("Category name is required.")
    return try {
      if (id == 0L) {
        val newId =
          categoryDao.insert(
            CategoryEntity(
              name = cleanName,
              kind = kind,
              icon = icon,
              colorHex = colorHex,
              archived = archived,
            )
          )
        LedgerResult.Success(newId)
      } else {
        val existing = categoryDao.getById(id) ?: return LedgerResult.Error("Category not found.")
        categoryDao.update(
          existing.copy(
            name = cleanName,
            kind = if (existing.isSystemFees) existing.kind else kind,
            icon = icon,
            colorHex = colorHex,
            archived = if (existing.isSystemFees) false else archived,
          )
        )
        LedgerResult.Success(id)
      }
    } catch (_: SQLiteConstraintException) {
      LedgerResult.Error("A ${kind.displayName.lowercase()} category named \"$cleanName\" already exists.")
    }
  }

  suspend fun saveTransaction(
    id: Long = 0L,
    accountId: Long,
    toAccountId: Long? = null,
    type: TransactionType,
    amount: Long,
    fee: Long = 0L,
    categoryId: Long? = null,
    direction: FlowDirection? = null,
    counterparty: String? = null,
    note: String? = null,
    occurredAt: Long,
    reference: String? = null,
    source: TransactionSource = TransactionSource.MANUAL,
  ): LedgerResult<Long> {
    if (amount <= 0L) return LedgerResult.Error("Amount must be greater than 0.00.")
    if (fee < 0L) return LedgerResult.Error("Fee cannot be negative.")
    if (type == TransactionType.TRANSFER) {
      if (toAccountId == null) {
        return LedgerResult.Error("Select a destination account for the transfer.")
      }
      if (toAccountId == accountId) {
        return LedgerResult.Error("Source and destination accounts must be different.")
      }
      val fromCurrency = accountDao.getById(accountId)?.appCurrency()
      val toCurrency = accountDao.getById(toAccountId)?.appCurrency()
      if (fromCurrency != null && toCurrency != null && fromCurrency != toCurrency) {
        return LedgerResult.Error(
          "Cannot transfer directly between ${fromCurrency.code} and ${toCurrency.code} accounts. Record separate entries instead."
        )
      }
    }

    val normalizedRef = MoneyMath.normalizeReference(reference)
    if (normalizedRef != null) {
      val duplicates =
        transactionDao.countByAccountAndReference(
          accountId = accountId,
          reference = normalizedRef,
          excludeId = id.takeIf { it != 0L },
        )
      if (duplicates > 0) {
        return LedgerResult.Error(
          "Reference \"$normalizedRef\" is already recorded for this account."
        )
      }
    }

    val normalizedCounterparty = MoneyMath.normalizeCounterparty(counterparty)
    val entity =
      TransactionEntity(
        id = id,
        accountId = accountId,
        toAccountId = if (type == TransactionType.TRANSFER) toAccountId else null,
        type = type,
        amount = amount,
        fee = fee,
        categoryId = if (type == TransactionType.TRANSFER) null else categoryId,
        direction = direction,
        counterparty = counterparty?.trim()?.ifEmpty { null },
        counterpartyNorm = normalizedCounterparty,
        note = note?.trim()?.ifEmpty { null },
        occurredAt = occurredAt,
        reference = normalizedRef,
        source = source,
      )

    return try {
      if (id == 0L) {
        LedgerResult.Success(transactionDao.insert(entity))
      } else {
        val existing =
          transactionDao.getById(id) ?: return LedgerResult.Error("Transaction not found.")
        transactionDao.update(
          entity.copy(
            source = existing.source,
            sourceSmsHash = existing.sourceSmsHash,
            pendingSmsId = existing.pendingSmsId,
            createdAt = existing.createdAt,
          )
        )
        LedgerResult.Success(id)
      }
    } catch (_: SQLiteConstraintException) {
      LedgerResult.Error("This reference number or SMS is already recorded for that account.")
    }
  }

  suspend fun deleteTransaction(id: Long) {
    transactionDao.deleteById(id)
  }

  suspend fun lastCategoryForCounterparty(counterparty: String?): Long? {
    val norm = MoneyMath.normalizeCounterparty(counterparty) ?: return null
    return transactionDao.getLastCategoryForCounterparty(norm)
  }

  suspend fun saveSmsTemplate(
    id: Long = 0L,
    senderId: String,
    name: String,
    pattern: String,
    direction: SmsDirection,
    sampleBody: String,
    defaultAccountId: Long?,
    enabled: Boolean,
  ): LedgerResult<Long> {
    val cleanSender = senderId.trim()
    val cleanName = name.trim()
    if (cleanSender.isEmpty()) return LedgerResult.Error("Sender ID is required.")
    if (cleanName.isEmpty()) return LedgerResult.Error("Template name is required.")
    val compileRes = SmsParser.compileTemplate(pattern)
    if (compileRes is TemplateCompileResult.Error) return LedgerResult.Error(compileRes.message)

    val entity =
      SmsTemplateEntity(
        id = id,
        senderId = cleanSender,
        name = cleanName,
        pattern = pattern.trim(),
        direction = direction,
        sampleBody = sampleBody.trim(),
        defaultAccountId = defaultAccountId,
        enabled = enabled,
      )
    return if (id == 0L) {
      LedgerResult.Success(smsDao.insertTemplate(entity))
    } else {
      val existing = smsDao.getTemplateById(id) ?: return LedgerResult.Error("Template not found.")
      smsDao.updateTemplate(entity.copy(createdAt = existing.createdAt))
      LedgerResult.Success(id)
    }
  }

  suspend fun deleteSmsTemplate(template: SmsTemplateEntity) {
    smsDao.deleteTemplate(template)
  }

  suspend fun setSmsTemplateEnabled(template: SmsTemplateEntity, enabled: Boolean) {
    smsDao.updateTemplate(template.copy(enabled = enabled))
  }

  suspend fun ingestSms(
    sender: String,
    body: String,
    receivedAt: Long = System.currentTimeMillis(),
    source: PendingSmsSource,
  ): SmsIngestOutcome {
    val cleanSender = sender.trim().take(SmsParser.MAX_SENDER_LENGTH)
    val cleanBody = body.trim().take(SmsParser.MAX_SMS_BODY_LENGTH)
    if (cleanSender.isEmpty() || cleanBody.isEmpty()) return SmsIngestOutcome.DiscardedUnknownSender

    val accounts = accountDao.getActiveOnce()
    val templates = smsDao.getEnabledTemplatesOnce()
    val rules = templates.map { it.toRule() }

    val knownSenders = buildSet {
      accounts.forEach { acc -> addAll(acc.senderIdList()) }
    }

    val parseResult = SmsParser.parse(cleanSender, cleanBody, knownSenders, rules)
    if (parseResult is SmsParseResult.UnknownSender) {
      return SmsIngestOutcome.DiscardedUnknownSender
    }

    val bodyHash = SmsParser.computeBodyHash(cleanSender, cleanBody)
    if (smsDao.getPendingByHash(bodyHash) != null) {
      return SmsIngestOutcome.DuplicateSms
    }

    val normSender = SmsParser.normalizeSender(cleanSender)
    val matchingAccount =
      accounts.firstOrNull { acc ->
        acc.senderIdList().any { SmsParser.normalizeSender(it) == normSender }
      }

    val entity =
      when (parseResult) {
        is SmsParseResult.Matched ->
          PendingSmsEntity(
            senderId = cleanSender,
            body = cleanBody,
            bodyHash = bodyHash,
            receivedAt = receivedAt,
            templateId = parseResult.template.id.takeIf { it > 0L },
            suggestedAccountId = parseResult.template.defaultAccountId ?: matchingAccount?.id,
            parsedDirection = parseResult.fields.direction,
            parsedAmount = parseResult.fields.amountSantim,
            parsedFee = parseResult.fields.feeSantim,
            parsedBalance = parseResult.fields.balanceSantim,
            parsedCounterparty = parseResult.fields.counterparty,
            parsedReference = parseResult.fields.reference,
            source = source,
            status = PendingSmsStatus.PENDING,
          )
        is SmsParseResult.Unrecognised ->
          PendingSmsEntity(
            senderId = cleanSender,
            body = cleanBody,
            bodyHash = bodyHash,
            receivedAt = receivedAt,
            suggestedAccountId = matchingAccount?.id,
            source = source,
            status = PendingSmsStatus.UNRECOGNISED,
          )
        is SmsParseResult.UnknownSender -> return SmsIngestOutcome.DiscardedUnknownSender
      }

    val insertedId = smsDao.insertPending(entity)
    if (insertedId == -1L) return SmsIngestOutcome.DuplicateSms
    return when (entity.status) {
      PendingSmsStatus.PENDING -> SmsIngestOutcome.QueuedPending(insertedId)
      else -> SmsIngestOutcome.QueuedUnrecognised(insertedId)
    }
  }

  suspend fun previewPasteSms(sender: String, body: String): SmsParseResult {
    val accounts = accountDao.getActiveOnce()
    val rules = smsDao.getEnabledTemplatesOnce().map { it.toRule() }
    val knownSenders = buildSet { accounts.forEach { addAll(it.senderIdList()) } }
    return SmsParser.parse(sender, body, knownSenders, rules)
  }

  suspend fun isSmsAlreadyCaptured(sender: String, body: String): Boolean {
    val hash = SmsParser.computeBodyHash(sender, body)
    return smsDao.getPendingByHash(hash) != null
  }

  suspend fun confirmPendingSms(
    pendingId: Long,
    accountId: Long,
    toAccountId: Long?,
    type: TransactionType,
    amount: Long,
    fee: Long,
    categoryId: Long?,
    counterparty: String?,
    note: String?,
    occurredAt: Long,
    reference: String?,
    adjustToReportedBalance: Long? = null,
  ): LedgerResult<Long> {
    if (amount <= 0L) return LedgerResult.Error("Amount must be greater than ETB 0.00.")
    if (fee < 0L) return LedgerResult.Error("Fee cannot be negative.")
    if (type == TransactionType.TRANSFER && (toAccountId == null || toAccountId == accountId)) {
      return LedgerResult.Error("Pick a different destination account for the transfer.")
    }

    val normalizedRef = MoneyMath.normalizeReference(reference)

    return try {
      database.withTransaction {
        val pending = smsDao.getPendingById(pendingId)
          ?: return@withTransaction LedgerResult.Error("Pending SMS not found.")
        if (pending.status == PendingSmsStatus.CONFIRMED) {
          return@withTransaction LedgerResult.Error("This SMS has already been confirmed.")
        }
        if (transactionDao.countByAccountAndSmsHash(accountId, pending.bodyHash) > 0) {
          return@withTransaction LedgerResult.Error("This SMS has already been recorded for the selected account.")
        }
        if (normalizedRef != null && transactionDao.countByAccountAndReference(accountId, normalizedRef, null) > 0) {
          return@withTransaction LedgerResult.Error("Reference \"$normalizedRef\" is already recorded for this account.")
        }

        val txSource =
          if (pending.source == PendingSmsSource.PASTE) TransactionSource.PASTE
          else TransactionSource.SMS

        val txEntity =
          TransactionEntity(
            accountId = accountId,
            toAccountId = if (type == TransactionType.TRANSFER) toAccountId else null,
            type = type,
            amount = amount,
            fee = fee,
            categoryId = if (type == TransactionType.TRANSFER) null else categoryId,
            counterparty = counterparty?.trim()?.ifEmpty { null },
            counterpartyNorm = MoneyMath.normalizeCounterparty(counterparty),
            note = note?.trim()?.ifEmpty { null },
            occurredAt = occurredAt,
            reference = normalizedRef,
            source = txSource,
            sourceSmsHash = pending.bodyHash,
            pendingSmsId = pending.id,
          )

        val txId = transactionDao.insert(txEntity)
        smsDao.updatePending(
          pending.copy(
            status = PendingSmsStatus.CONFIRMED,
            linkedTransactionId = txId,
          )
        )

        if (adjustToReportedBalance != null) {
          val account = accountDao.getById(accountId)
          if (account != null) {
            val allRecords = transactionDao.getAllOnce().map { it.toRecord() }
            val actualAfterTx =
              BalanceCalculator.calculateAccountBalance(account.toSnapshot(), allRecords).currentBalance
            val remainingGap = adjustToReportedBalance - actualAfterTx
            if (remainingGap != 0L) {
              // Keep reference null so reconciliation adjustments never collide with real SMS references.
              transactionDao.insert(
                TransactionEntity(
                  accountId = accountId,
                  type = TransactionType.ADJUSTMENT,
                  amount = kotlin.math.abs(remainingGap),
                  fee = 0L,
                  direction = if (remainingGap > 0L) FlowDirection.IN else FlowDirection.OUT,
                  note = "Prior balance gap before SMS (${pending.senderId})",
                  occurredAt = occurredAt - 1L,
                  reference = null,
                  source = TransactionSource.ADJUSTMENT,
                )
              )
            }
          }
        }

        LedgerResult.Success(txId)
      }
    } catch (_: SQLiteConstraintException) {
      LedgerResult.Error("This SMS or reference number is already recorded for that account.")
    }
  }

  suspend fun ignorePendingSms(pendingId: Long) {
    val pending = smsDao.getPendingById(pendingId) ?: return
    smsDao.updatePending(pending.copy(status = PendingSmsStatus.IGNORED))
  }

  suspend fun saveBalanceAdjustment(
    accountId: Long,
    differenceSantim: Long,
    note: String,
    reference: String? = null,
  ): LedgerResult<Long> {
    if (differenceSantim == 0L) return LedgerResult.Error("No balance difference to adjust.")
    val direction = if (differenceSantim > 0L) FlowDirection.IN else FlowDirection.OUT
    return saveTransaction(
      accountId = accountId,
      type = TransactionType.ADJUSTMENT,
      amount = kotlin.math.abs(differenceSantim),
      fee = 0L,
      direction = direction,
      note = note,
      occurredAt = System.currentTimeMillis(),
      reference = reference,
      source = TransactionSource.ADJUSTMENT,
    )
  }

  suspend fun saveBudget(
    categoryId: Long?,
    limitSantim: Long,
    rolloverEnabled: Boolean = false,
  ): LedgerResult<Long> {
    if (limitSantim <= 0L) return LedgerResult.Error("Budget limit must be greater than ETB 0.00.")
    val scopeKey = BudgetCalculator.scopeKeyForCategory(categoryId)
    val existing = plansDao.getBudgetByScopeKey(scopeKey)
    val entity =
      BudgetEntity(
        id = existing?.id ?: 0L,
        scopeKey = scopeKey,
        categoryId = categoryId,
        limitAmount = limitSantim,
        rolloverEnabled = rolloverEnabled,
      )
    return LedgerResult.Success(plansDao.upsertBudget(entity))
  }

  suspend fun deleteBudget(categoryId: Long?) {
    plansDao.deleteBudgetByScopeKey(BudgetCalculator.scopeKeyForCategory(categoryId))
  }

  companion object {
    const val IGNORED_SMS_RETENTION_DAYS = 90L

    fun SmsTemplateEntity.toRule(): SmsTemplateRule =
      SmsTemplateRule(
        id = id,
        senderId = senderId,
        name = name,
        pattern = pattern,
        direction = direction,
        defaultAccountId = defaultAccountId,
        enabled = enabled,
      )

    fun AccountEntity.toSnapshot(): AccountSnapshot =
      AccountSnapshot(id = id, openingBalance = openingBalance, archived = archived)

    fun TransactionEntity.toRecord(): TransactionRecord =
      TransactionRecord(
        id = id,
        accountId = accountId,
        toAccountId = toAccountId,
        type = type,
        amount = amount,
        fee = fee,
        categoryId = categoryId,
        direction = direction,
        reference = reference,
        occurredAt = occurredAt,
      )
  }
}
