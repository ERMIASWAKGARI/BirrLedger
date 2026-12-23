package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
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
import com.example.domain.model.CategoryKind
import com.example.domain.model.PendingSmsStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
  @Query("SELECT * FROM accounts ORDER BY archived ASC, sort_order ASC, name ASC")
  fun observeAll(): Flow<List<AccountEntity>>

  @Query("SELECT * FROM accounts WHERE archived = 0 ORDER BY sort_order ASC, name ASC")
  fun observeActive(): Flow<List<AccountEntity>>

  @Query("SELECT * FROM accounts WHERE archived = 0 ORDER BY sort_order ASC, name ASC")
  suspend fun getActiveOnce(): List<AccountEntity>

  @Query("SELECT * FROM accounts WHERE id = :id")
  suspend fun getById(id: Long): AccountEntity?

  @Query("SELECT COUNT(*) FROM transactions WHERE account_id = :accountId OR to_account_id = :accountId")
  suspend fun countTransactionsForAccount(accountId: Long): Int

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(account: AccountEntity): Long

  @Update
  suspend fun update(account: AccountEntity)

  @Delete
  suspend fun delete(account: AccountEntity)
}

@Dao
interface CategoryDao {
  @Query("SELECT * FROM categories ORDER BY kind ASC, archived ASC, sort_order ASC, name ASC")
  fun observeAll(): Flow<List<CategoryEntity>>

  @Query("SELECT * FROM categories WHERE kind = :kind AND archived = 0 ORDER BY sort_order ASC, name ASC")
  fun observeActiveByKind(kind: CategoryKind): Flow<List<CategoryEntity>>

  @Query("SELECT COUNT(*) FROM categories")
  suspend fun count(): Int

  @Query("SELECT * FROM categories WHERE id = :id")
  suspend fun getById(id: Long): CategoryEntity?

  @Query("SELECT * FROM categories WHERE is_system_fees = 1 LIMIT 1")
  suspend fun getFeesCategory(): CategoryEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertAllIgnore(categories: List<CategoryEntity>)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(category: CategoryEntity): Long

  @Update
  suspend fun update(category: CategoryEntity)

  @Delete
  suspend fun delete(category: CategoryEntity)
}

@Dao
interface TransactionDao {
  @Query("SELECT * FROM transactions ORDER BY occurred_at DESC, id DESC")
  fun observeAll(): Flow<List<TransactionEntity>>

  @Query("SELECT * FROM transactions ORDER BY occurred_at DESC, id DESC LIMIT :limit")
  fun observeRecent(limit: Int): Flow<List<TransactionEntity>>

  @Query("SELECT * FROM transactions WHERE id = :id")
  suspend fun getById(id: Long): TransactionEntity?

  @Query("SELECT * FROM transactions")
  suspend fun getAllOnce(): List<TransactionEntity>

  @Query("SELECT * FROM transactions WHERE occurred_at >= :startMillis AND occurred_at < :endMillisExclusive")
  suspend fun getInRangeOnce(startMillis: Long, endMillisExclusive: Long): List<TransactionEntity>

  @Query(
    """
    SELECT category_id FROM transactions
    WHERE counterparty_norm = :counterpartyNorm AND category_id IS NOT NULL
    ORDER BY occurred_at DESC, id DESC
    LIMIT 1
    """
  )
  suspend fun getLastCategoryForCounterparty(counterpartyNorm: String): Long?

  @Query(
    """
    SELECT COUNT(*) FROM transactions
    WHERE account_id = :accountId
      AND reference IS NOT NULL
      AND LOWER(reference) = LOWER(:reference)
      AND (:excludeId IS NULL OR id != :excludeId)
    """
  )
  suspend fun countByAccountAndReference(accountId: Long, reference: String, excludeId: Long?): Int

  @Query(
    """
    SELECT COUNT(*) FROM transactions
    WHERE account_id = :accountId AND source_sms_hash = :smsHash
    """
  )
  suspend fun countByAccountAndSmsHash(accountId: Long, smsHash: String): Int

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(transaction: TransactionEntity): Long

  @Update
  suspend fun update(transaction: TransactionEntity)

  @Query("DELETE FROM transactions WHERE id = :id")
  suspend fun deleteById(id: Long)
}

@Dao
interface SmsDao {
  @Query("SELECT COUNT(*) FROM pending_sms WHERE status IN ('PENDING', 'UNRECOGNISED')")
  fun observeInboxCount(): Flow<Int>

  @Query("SELECT * FROM pending_sms WHERE status IN ('PENDING', 'UNRECOGNISED') ORDER BY received_at DESC, id DESC")
  fun observeInboxItems(): Flow<List<PendingSmsEntity>>

  @Query("SELECT * FROM pending_sms WHERE status = :status ORDER BY received_at DESC")
  fun observePendingByStatus(status: PendingSmsStatus): Flow<List<PendingSmsEntity>>

  @Query("SELECT * FROM pending_sms WHERE id = :id")
  suspend fun getPendingById(id: Long): PendingSmsEntity?

  @Query("SELECT * FROM pending_sms WHERE body_hash = :bodyHash LIMIT 1")
  suspend fun getPendingByHash(bodyHash: String): PendingSmsEntity?

  @Query("SELECT * FROM sms_templates ORDER BY sender_id ASC, name ASC")
  fun observeTemplates(): Flow<List<SmsTemplateEntity>>

  @Query("SELECT * FROM sms_templates WHERE enabled = 1 ORDER BY id ASC")
  suspend fun getEnabledTemplatesOnce(): List<SmsTemplateEntity>

  @Query("SELECT * FROM sms_templates WHERE id = :id")
  suspend fun getTemplateById(id: Long): SmsTemplateEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertPending(sms: PendingSmsEntity): Long

  @Update
  suspend fun updatePending(sms: PendingSmsEntity)

  @Query("DELETE FROM pending_sms WHERE id = :id")
  suspend fun deletePendingById(id: Long)

  @Query("DELETE FROM pending_sms WHERE status = 'IGNORED' AND received_at < :olderThanMillis")
  suspend fun pruneOldIgnoredSms(olderThanMillis: Long): Int

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertTemplate(template: SmsTemplateEntity): Long

  @Update
  suspend fun updateTemplate(template: SmsTemplateEntity)

  @Delete
  suspend fun deleteTemplate(template: SmsTemplateEntity)
}

@Dao
interface PlansDao {
  @Query("SELECT * FROM budgets ORDER BY scope_key ASC")
  fun observeBudgets(): Flow<List<BudgetEntity>>

  @Query("SELECT * FROM budgets WHERE scope_key = :scopeKey LIMIT 1")
  suspend fun getBudgetByScopeKey(scopeKey: String): BudgetEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBudget(budget: BudgetEntity): Long

  @Query("DELETE FROM budgets WHERE scope_key = :scopeKey")
  suspend fun deleteBudgetByScopeKey(scopeKey: String)

  // Bills
  @Query("SELECT * FROM bills WHERE active = 1 ORDER BY next_due_date ASC")
  fun observeActiveBills(): Flow<List<BillEntity>>

  @Query("SELECT * FROM bills WHERE id = :id")
  suspend fun getBillById(id: Long): BillEntity?

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertBill(bill: BillEntity): Long

  @Update
  suspend fun updateBill(bill: BillEntity)

  @Delete
  suspend fun deleteBill(bill: BillEntity)

  // Savings Goals
  @Query("SELECT * FROM savings_goals WHERE archived = 0 ORDER BY created_at DESC")
  fun observeActiveGoals(): Flow<List<SavingsGoalEntity>>

  @Query("SELECT * FROM savings_contributions ORDER BY occurred_at DESC")
  fun observeAllContributions(): Flow<List<SavingsContributionEntity>>

  @Query("SELECT * FROM savings_contributions WHERE goal_id = :goalId ORDER BY occurred_at DESC")
  fun observeContributionsForGoal(goalId: Long): Flow<List<SavingsContributionEntity>>

  @Query("SELECT * FROM savings_goals WHERE id = :id")
  suspend fun getGoalById(id: Long): SavingsGoalEntity?

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertGoal(goal: SavingsGoalEntity): Long

  @Update
  suspend fun updateGoal(goal: SavingsGoalEntity)

  @Delete
  suspend fun deleteGoal(goal: SavingsGoalEntity)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertContribution(contribution: SavingsContributionEntity): Long

  // Equb
  @Query("SELECT * FROM equbs WHERE active = 1 ORDER BY start_date ASC")
  fun observeActiveEqubs(): Flow<List<EqubEntity>>

  @Query("SELECT * FROM equb_payments ORDER BY equb_id ASC, round_number ASC")
  fun observeAllEqubPayments(): Flow<List<EqubPaymentEntity>>

  @Query("SELECT * FROM equb_payments WHERE equb_id = :equbId ORDER BY round_number ASC")
  fun observeEqubPayments(equbId: Long): Flow<List<EqubPaymentEntity>>

  @Query("SELECT * FROM equbs WHERE id = :id")
  suspend fun getEqubById(id: Long): EqubEntity?

  @Query(
    "SELECT COUNT(*) FROM equb_payments WHERE equb_id = :equbId AND round_number = :roundNumber AND kind = :kind"
  )
  suspend fun countEqubPayment(
    equbId: Long,
    roundNumber: Int,
    kind: com.example.domain.model.EqubPaymentKind,
  ): Int

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertEqub(equb: EqubEntity): Long

  @Update
  suspend fun updateEqub(equb: EqubEntity)

  @Delete
  suspend fun deleteEqub(equb: EqubEntity)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertEqubPayment(payment: EqubPaymentEntity): Long

  // Debts
  @Query("SELECT * FROM debts ORDER BY status ASC, due_date ASC")
  fun observeDebts(): Flow<List<DebtEntity>>

  @Query("SELECT * FROM debt_repayments ORDER BY occurred_at DESC")
  fun observeAllDebtRepayments(): Flow<List<DebtRepaymentEntity>>

  @Query("SELECT * FROM debt_repayments WHERE debt_id = :debtId ORDER BY occurred_at DESC")
  fun observeDebtRepayments(debtId: Long): Flow<List<DebtRepaymentEntity>>

  @Query("SELECT * FROM debts WHERE id = :id")
  suspend fun getDebtById(id: Long): DebtEntity?

  @Query("SELECT COALESCE(SUM(amount), 0) FROM debt_repayments WHERE debt_id = :debtId")
  suspend fun sumRepaymentsForDebt(debtId: Long): Long

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertDebt(debt: DebtEntity): Long

  @Update
  suspend fun updateDebt(debt: DebtEntity)

  @Delete
  suspend fun deleteDebt(debt: DebtEntity)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertDebtRepayment(repayment: DebtRepaymentEntity): Long
}
