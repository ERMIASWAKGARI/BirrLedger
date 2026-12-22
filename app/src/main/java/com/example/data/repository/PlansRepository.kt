package com.example.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.example.data.local.db.dao.PlansDao
import com.example.data.local.db.dao.SmsDao
import com.example.data.local.db.dao.TransactionDao
import com.example.data.local.entity.BillEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.DebtRepaymentEntity
import com.example.data.local.entity.EqubEntity
import com.example.data.local.entity.EqubPaymentEntity
import com.example.data.local.entity.SavingsContributionEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.local.entity.TransactionEntity
import com.example.domain.model.DebtDirection
import com.example.domain.model.DebtStatus
import com.example.domain.model.EqubPaymentKind
import com.example.domain.model.FlowDirection
import com.example.domain.model.Frequency
import com.example.domain.model.PendingSmsSource
import com.example.domain.model.PendingSmsStatus
import com.example.domain.model.TransactionSource
import com.example.domain.model.TransactionType
import com.example.domain.money.MoneyMath
import com.example.domain.schedule.RecurrenceCalculator
import kotlinx.coroutines.flow.Flow

/**
 * Optional link attaching a confirmed SMS directly to a Bill, Savings Goal, Equb round/payout,
 * or Debt repayment so only ONE transaction row is ever created.
 */
sealed interface SmsPlanLink {
  data class Bill(val billId: Long) : SmsPlanLink
  data class SavingsGoal(val goalId: Long) : SmsPlanLink
  data class EqubRound(val equbId: Long, val roundNumber: Int, val kind: EqubPaymentKind) : SmsPlanLink
  data class DebtRepayment(val debtId: Long) : SmsPlanLink
}

class PlansRepository(
  private val plansDao: PlansDao,
  private val transactionDao: TransactionDao,
  private val smsDao: SmsDao,
) {
  val activeBills: Flow<List<BillEntity>> = plansDao.observeActiveBills()
  val activeGoals: Flow<List<SavingsGoalEntity>> = plansDao.observeActiveGoals()
  val allContributions: Flow<List<SavingsContributionEntity>> = plansDao.observeAllContributions()
  val activeEqubs: Flow<List<EqubEntity>> = plansDao.observeActiveEqubs()
  val allEqubPayments: Flow<List<EqubPaymentEntity>> = plansDao.observeAllEqubPayments()
  val debts: Flow<List<DebtEntity>> = plansDao.observeDebts()
  val allDebtRepayments: Flow<List<DebtRepaymentEntity>> = plansDao.observeAllDebtRepayments()

  // --- Bills ---

  suspend fun saveBill(
    id: Long = 0L,
    name: String,
    amountSantim: Long,
    frequency: Frequency,
    nextDueDate: String,
    accountId: Long?,
    categoryId: Long?,
  ): LedgerResult<Long> {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return LedgerResult.Error("Bill name is required.")
    if (amountSantim <= 0L) return LedgerResult.Error("Amount must be greater than ETB 0.00.")
    if (RecurrenceCalculator.parseIso(nextDueDate) == null) {
      return LedgerResult.Error("Enter due date as YYYY-MM-DD.")
    }
    val entity =
      BillEntity(
        id = id,
        name = cleanName,
        amount = amountSantim,
        frequency = frequency,
        nextDueDate = nextDueDate.trim(),
        accountId = accountId,
        categoryId = categoryId,
        active = true,
      )
    return if (id == 0L) {
      LedgerResult.Success(plansDao.insertBill(entity))
    } else {
      plansDao.updateBill(entity)
      LedgerResult.Success(id)
    }
  }

  suspend fun deleteBill(bill: BillEntity) = plansDao.deleteBill(bill)

  /** Marks a bill paid, creates ONE linked EXPENSE transaction, and advances nextDueDate. */
  suspend fun markBillPaid(
    billId: Long,
    accountId: Long,
    amountSantim: Long,
    feeSantim: Long = 0L,
    reference: String? = null,
    occurredAt: Long = System.currentTimeMillis(),
  ): LedgerResult<Long> {
    val bill = plansDao.getBillById(billId) ?: return LedgerResult.Error("Bill not found.")
    if (amountSantim <= 0L) return LedgerResult.Error("Amount must be greater than ETB 0.00.")
    val normalizedRef = MoneyMath.normalizeReference(reference)
    if (normalizedRef != null && transactionDao.countByAccountAndReference(accountId, normalizedRef, null) > 0) {
      return LedgerResult.Error("Reference \"$normalizedRef\" is already recorded for this account.")
    }

    val txId =
      transactionDao.insert(
        TransactionEntity(
          accountId = accountId,
          type = TransactionType.EXPENSE,
          amount = amountSantim,
          fee = feeSantim,
          categoryId = bill.categoryId,
          counterparty = bill.name,
          counterpartyNorm = MoneyMath.normalizeCounterparty(bill.name),
          note = "Bill payment (${bill.frequency.displayName})",
          occurredAt = occurredAt,
          reference = normalizedRef,
          source = TransactionSource.MANUAL,
        )
      )
    val nextDue = RecurrenceCalculator.advanceDate(bill.nextDueDate, bill.frequency)
    plansDao.updateBill(bill.copy(nextDueDate = nextDue, accountId = accountId))
    return LedgerResult.Success(txId)
  }

  // --- Savings Goals ---

  suspend fun saveGoal(
    id: Long = 0L,
    name: String,
    targetSantim: Long,
    targetDate: String?,
  ): LedgerResult<Long> {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return LedgerResult.Error("Goal name is required.")
    if (targetSantim <= 0L) return LedgerResult.Error("Target amount must be greater than ETB 0.00.")
    val cleanDate = targetDate?.trim()?.ifEmpty { null }
    if (cleanDate != null && RecurrenceCalculator.parseIso(cleanDate) == null) {
      return LedgerResult.Error("Target date must be YYYY-MM-DD.")
    }
    return if (id == 0L) {
      LedgerResult.Success(plansDao.insertGoal(SavingsGoalEntity(name = cleanName, targetAmount = targetSantim, targetDate = cleanDate)))
    } else {
      val existing = plansDao.getGoalById(id) ?: return LedgerResult.Error("Goal not found.")
      plansDao.updateGoal(existing.copy(name = cleanName, targetAmount = targetSantim, targetDate = cleanDate))
      LedgerResult.Success(id)
    }
  }

  suspend fun deleteGoal(goal: SavingsGoalEntity) = plansDao.deleteGoal(goal)

  /**
   * Adds a contribution to a savings goal. If [fromAccountId] and [toAccountId] are supplied,
   * creates a single linked TRANSFER transaction; otherwise records a virtual allocation.
   */
  suspend fun addGoalContribution(
    goalId: Long,
    amountSantim: Long,
    note: String? = null,
    fromAccountId: Long? = null,
    toAccountId: Long? = null,
    feeSantim: Long = 0L,
    occurredAt: Long = System.currentTimeMillis(),
  ): LedgerResult<Long> {
    val goal = plansDao.getGoalById(goalId) ?: return LedgerResult.Error("Goal not found.")
    if (amountSantim <= 0L) return LedgerResult.Error("Contribution must be greater than ETB 0.00.")
    var txId: Long? = null
    if (fromAccountId != null && toAccountId != null) {
      if (fromAccountId == toAccountId) {
        return LedgerResult.Error("Choose different source and destination accounts.")
      }
      txId =
        transactionDao.insert(
          TransactionEntity(
            accountId = fromAccountId,
            toAccountId = toAccountId,
            type = TransactionType.TRANSFER,
            amount = amountSantim,
            fee = feeSantim,
            note = note?.trim()?.ifEmpty { null } ?: "Savings goal: ${goal.name}",
            occurredAt = occurredAt,
            source = TransactionSource.MANUAL,
          )
        )
    }
    plansDao.insertContribution(
      SavingsContributionEntity(
        goalId = goalId,
        amount = amountSantim,
        occurredAt = occurredAt,
        note = note?.trim()?.ifEmpty { null },
        transactionId = txId,
      )
    )
    return LedgerResult.Success(txId ?: 0L)
  }

  // --- Equb ---

  suspend fun saveEqub(
    id: Long = 0L,
    name: String,
    contributionSantim: Long,
    frequency: Frequency,
    members: Int,
    startDate: String,
    myPayoutRound: Int,
    defaultAccountId: Long?,
  ): LedgerResult<Long> {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return LedgerResult.Error("Equb name is required.")
    if (contributionSantim <= 0L) return LedgerResult.Error("Contribution must be greater than ETB 0.00.")
    if (members < 2) return LedgerResult.Error("Equb needs at least 2 members.")
    if (myPayoutRound !in 1..members) return LedgerResult.Error("Payout round must be between 1 and $members.")
    if (RecurrenceCalculator.parseIso(startDate) == null) return LedgerResult.Error("Start date must be YYYY-MM-DD.")
    val entity =
      EqubEntity(
        id = id,
        name = cleanName,
        contributionAmount = contributionSantim,
        frequency = frequency,
        members = members,
        startDate = startDate.trim(),
        myPayoutRound = myPayoutRound,
        defaultAccountId = defaultAccountId,
        active = true,
      )
    return if (id == 0L) {
      LedgerResult.Success(plansDao.insertEqub(entity))
    } else {
      plansDao.updateEqub(entity)
      LedgerResult.Success(id)
    }
  }

  suspend fun deleteEqub(equb: EqubEntity) = plansDao.deleteEqub(equb)

  /** Records a single Equb contribution (savings, not spending) or payout (not income). */
  suspend fun recordEqubPayment(
    equbId: Long,
    roundNumber: Int,
    kind: EqubPaymentKind,
    accountId: Long,
    amountSantim: Long,
    feeSantim: Long = 0L,
    reference: String? = null,
    occurredAt: Long = System.currentTimeMillis(),
  ): LedgerResult<Long> {
    val equb = plansDao.getEqubById(equbId) ?: return LedgerResult.Error("Equb not found.")
    if (plansDao.countEqubPayment(equbId, roundNumber, kind) > 0) {
      return LedgerResult.Error("Round $roundNumber ${kind.name.lowercase()} is already recorded.")
    }
    if (amountSantim <= 0L) return LedgerResult.Error("Amount must be greater than ETB 0.00.")
    val normalizedRef = MoneyMath.normalizeReference(reference)
    if (normalizedRef != null && transactionDao.countByAccountAndReference(accountId, normalizedRef, null) > 0) {
      return LedgerResult.Error("Reference \"$normalizedRef\" is already recorded for this account.")
    }

    val txType =
      if (kind == EqubPaymentKind.CONTRIBUTION) TransactionType.EQUB_CONTRIBUTION
      else TransactionType.EQUB_PAYOUT

    val txId =
      transactionDao.insert(
        TransactionEntity(
          accountId = accountId,
          type = txType,
          amount = amountSantim,
          fee = feeSantim,
          counterparty = equb.name,
          counterpartyNorm = MoneyMath.normalizeCounterparty(equb.name),
          note = "Equb round $roundNumber ${kind.name.lowercase()}",
          occurredAt = occurredAt,
          reference = normalizedRef,
          source = TransactionSource.MANUAL,
        )
      )
    plansDao.insertEqubPayment(
      EqubPaymentEntity(
        equbId = equbId,
        roundNumber = roundNumber,
        kind = kind,
        amount = amountSantim,
        occurredAt = occurredAt,
        transactionId = txId,
      )
    )
    return LedgerResult.Success(txId)
  }

  // --- Debts ---

  suspend fun saveDebt(
    id: Long = 0L,
    person: String,
    direction: DebtDirection,
    principalSantim: Long,
    dueDate: String?,
    note: String?,
    initialAccountId: Long? = null,
    createInitialTransaction: Boolean = false,
  ): LedgerResult<Long> {
    val cleanPerson = person.trim()
    if (cleanPerson.isEmpty()) return LedgerResult.Error("Person name is required.")
    if (principalSantim <= 0L) return LedgerResult.Error("Principal must be greater than ETB 0.00.")
    val cleanDue = dueDate?.trim()?.ifEmpty { null }
    if (cleanDue != null && RecurrenceCalculator.parseIso(cleanDue) == null) {
      return LedgerResult.Error("Due date must be YYYY-MM-DD.")
    }
    return if (id == 0L) {
      var initialTxId: Long? = null
      if (createInitialTransaction && initialAccountId != null) {
        val txType = if (direction == DebtDirection.LENT) TransactionType.LEND else TransactionType.BORROW
        initialTxId =
          transactionDao.insert(
            TransactionEntity(
              accountId = initialAccountId,
              type = txType,
              amount = principalSantim,
              counterparty = cleanPerson,
              counterpartyNorm = MoneyMath.normalizeCounterparty(cleanPerson),
              note = note?.trim()?.ifEmpty { null } ?: if (direction == DebtDirection.LENT) "Lent to $cleanPerson" else "Borrowed from $cleanPerson",
              occurredAt = System.currentTimeMillis(),
              source = TransactionSource.MANUAL,
            )
          )
      }
      val newId =
        plansDao.insertDebt(
          DebtEntity(
            person = cleanPerson,
            direction = direction,
            principalAmount = principalSantim,
            dueDate = cleanDue,
            status = DebtStatus.OPEN,
            initialTransactionId = initialTxId,
            note = note?.trim()?.ifEmpty { null },
          )
        )
      LedgerResult.Success(newId)
    } else {
      val existing = plansDao.getDebtById(id) ?: return LedgerResult.Error("Debt not found.")
      plansDao.updateDebt(
        existing.copy(
          person = cleanPerson,
          dueDate = cleanDue,
          note = note?.trim()?.ifEmpty { null },
        )
      )
      LedgerResult.Success(id)
    }
  }

  suspend fun deleteDebt(debt: DebtEntity) = plansDao.deleteDebt(debt)

  /** Records a full or partial repayment with correct FlowDirection and auto-settles when paid off. */
  suspend fun recordDebtRepayment(
    debtId: Long,
    accountId: Long,
    amountSantim: Long,
    feeSantim: Long = 0L,
    note: String? = null,
    reference: String? = null,
    occurredAt: Long = System.currentTimeMillis(),
  ): LedgerResult<Long> {
    val debt = plansDao.getDebtById(debtId) ?: return LedgerResult.Error("Debt not found.")
    if (amountSantim <= 0L) return LedgerResult.Error("Repayment must be greater than ETB 0.00.")
    val normalizedRef = MoneyMath.normalizeReference(reference)
    if (normalizedRef != null && transactionDao.countByAccountAndReference(accountId, normalizedRef, null) > 0) {
      return LedgerResult.Error("Reference \"$normalizedRef\" is already recorded for this account.")
    }

    val flowDir = if (debt.direction == DebtDirection.LENT) FlowDirection.IN else FlowDirection.OUT
    val txId =
      transactionDao.insert(
        TransactionEntity(
          accountId = accountId,
          type = TransactionType.REPAYMENT,
          amount = amountSantim,
          fee = feeSantim,
          direction = flowDir,
          counterparty = debt.person,
          counterpartyNorm = MoneyMath.normalizeCounterparty(debt.person),
          note = note?.trim()?.ifEmpty { null } ?: "Repayment (${debt.person})",
          occurredAt = occurredAt,
          reference = normalizedRef,
          source = TransactionSource.MANUAL,
        )
      )
    plansDao.insertDebtRepayment(
      DebtRepaymentEntity(
        debtId = debtId,
        amount = amountSantim,
        occurredAt = occurredAt,
        note = note?.trim()?.ifEmpty { null },
        transactionId = txId,
      )
    )
    val totalRepaid = plansDao.sumRepaymentsForDebt(debtId)
    if (totalRepaid >= debt.principalAmount) {
      plansDao.updateDebt(debt.copy(status = DebtStatus.SETTLED))
    }
    return LedgerResult.Success(txId)
  }

  /**
   * Confirms a pending/unrecognised SMS and links it directly to a Bill, Goal, Equb round/payout,
   * or Debt repayment while creating only ONE transaction row.
   */
  suspend fun confirmSmsWithPlanLink(
    pendingId: Long,
    link: SmsPlanLink,
    accountId: Long,
    amountSantim: Long,
    feeSantim: Long,
    occurredAt: Long,
    reference: String?,
    note: String?,
  ): LedgerResult<Long> {
    val pending = smsDao.getPendingById(pendingId) ?: return LedgerResult.Error("Pending SMS not found.")
    if (transactionDao.countByAccountAndSmsHash(accountId, pending.bodyHash) > 0) {
      return LedgerResult.Error("This SMS is already recorded for the selected account.")
    }
    if (amountSantim <= 0L) return LedgerResult.Error("Amount must be greater than ETB 0.00.")
    val normalizedRef = MoneyMath.normalizeReference(reference)
    if (normalizedRef != null && transactionDao.countByAccountAndReference(accountId, normalizedRef, null) > 0) {
      return LedgerResult.Error("Reference \"$normalizedRef\" is already recorded for this account.")
    }

    val txSource =
      if (pending.source == PendingSmsSource.PASTE) TransactionSource.PASTE
      else TransactionSource.SMS

    val (txType, flowDir, counterparty, categoryId, defaultNote) =
      when (link) {
        is SmsPlanLink.Bill -> {
          val bill = plansDao.getBillById(link.billId) ?: return LedgerResult.Error("Bill not found.")
          LinkTxSpec(TransactionType.EXPENSE, null, bill.name, bill.categoryId, "Linked bill: ${bill.name}")
        }
        is SmsPlanLink.SavingsGoal -> {
          val goal = plansDao.getGoalById(link.goalId) ?: return LedgerResult.Error("Goal not found.")
          LinkTxSpec(TransactionType.TRANSFER, null, goal.name, null, "Linked goal: ${goal.name}")
        }
        is SmsPlanLink.EqubRound -> {
          val equb = plansDao.getEqubById(link.equbId) ?: return LedgerResult.Error("Equb not found.")
          if (plansDao.countEqubPayment(link.equbId, link.roundNumber, link.kind) > 0) {
            return LedgerResult.Error("Round ${link.roundNumber} ${link.kind.name.lowercase()} is already recorded.")
          }
          val type =
            if (link.kind == EqubPaymentKind.CONTRIBUTION) TransactionType.EQUB_CONTRIBUTION
            else TransactionType.EQUB_PAYOUT
          LinkTxSpec(type, null, equb.name, null, "Equb round ${link.roundNumber} ${link.kind.name.lowercase()}")
        }
        is SmsPlanLink.DebtRepayment -> {
          val debt = plansDao.getDebtById(link.debtId) ?: return LedgerResult.Error("Debt not found.")
          val dir = if (debt.direction == DebtDirection.LENT) FlowDirection.IN else FlowDirection.OUT
          LinkTxSpec(TransactionType.REPAYMENT, dir, debt.person, null, "Repayment: ${debt.person}")
        }
      }

    return try {
      val txId =
        transactionDao.insert(
          TransactionEntity(
            accountId = accountId,
            type = txType,
            amount = amountSantim,
            fee = feeSantim,
            categoryId = categoryId,
            direction = flowDir,
            counterparty = counterparty,
            counterpartyNorm = MoneyMath.normalizeCounterparty(counterparty),
            note = note?.trim()?.ifEmpty { null } ?: defaultNote,
            occurredAt = occurredAt,
            reference = normalizedRef,
            source = txSource,
            sourceSmsHash = pending.bodyHash,
            pendingSmsId = pending.id,
          )
        )

      when (link) {
        is SmsPlanLink.Bill -> {
          val bill = plansDao.getBillById(link.billId)
          if (bill != null) {
            plansDao.updateBill(bill.copy(nextDueDate = RecurrenceCalculator.advanceDate(bill.nextDueDate, bill.frequency)))
          }
        }
        is SmsPlanLink.SavingsGoal -> {
          plansDao.insertContribution(
            SavingsContributionEntity(goalId = link.goalId, amount = amountSantim, occurredAt = occurredAt, note = note, transactionId = txId)
          )
        }
        is SmsPlanLink.EqubRound -> {
          plansDao.insertEqubPayment(
            EqubPaymentEntity(
              equbId = link.equbId,
              roundNumber = link.roundNumber,
              kind = link.kind,
              amount = amountSantim,
              occurredAt = occurredAt,
              transactionId = txId,
            )
          )
        }
        is SmsPlanLink.DebtRepayment -> {
          plansDao.insertDebtRepayment(
            DebtRepaymentEntity(debtId = link.debtId, amount = amountSantim, occurredAt = occurredAt, note = note, transactionId = txId)
          )
          val debt = plansDao.getDebtById(link.debtId)
          if (debt != null && plansDao.sumRepaymentsForDebt(link.debtId) >= debt.principalAmount) {
            plansDao.updateDebt(debt.copy(status = DebtStatus.SETTLED))
          }
        }
      }

      smsDao.updatePending(pending.copy(status = PendingSmsStatus.CONFIRMED, linkedTransactionId = txId))
      LedgerResult.Success(txId)
    } catch (_: SQLiteConstraintException) {
      LedgerResult.Error("This SMS or reference number is already recorded for that account.")
    }
  }

  private data class LinkTxSpec(
    val type: TransactionType,
    val direction: FlowDirection?,
    val counterparty: String,
    val categoryId: Long?,
    val defaultNote: String,
  )
}
