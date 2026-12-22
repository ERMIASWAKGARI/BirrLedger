package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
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

@Dao
interface BackupDao {
  @Query("SELECT * FROM accounts ORDER BY id ASC")
  suspend fun getAllAccounts(): List<AccountEntity>

  @Query("SELECT * FROM categories ORDER BY id ASC")
  suspend fun getAllCategories(): List<CategoryEntity>

  @Query("SELECT * FROM sms_templates ORDER BY id ASC")
  suspend fun getAllSmsTemplates(): List<SmsTemplateEntity>

  @Query("SELECT * FROM pending_sms ORDER BY id ASC")
  suspend fun getAllPendingSms(): List<PendingSmsEntity>

  @Query("SELECT * FROM transactions ORDER BY id ASC")
  suspend fun getAllTransactions(): List<TransactionEntity>

  @Query("SELECT * FROM budgets ORDER BY id ASC")
  suspend fun getAllBudgets(): List<BudgetEntity>

  @Query("SELECT * FROM bills ORDER BY id ASC")
  suspend fun getAllBills(): List<BillEntity>

  @Query("SELECT * FROM savings_goals ORDER BY id ASC")
  suspend fun getAllSavingsGoals(): List<SavingsGoalEntity>

  @Query("SELECT * FROM savings_contributions ORDER BY id ASC")
  suspend fun getAllSavingsContributions(): List<SavingsContributionEntity>

  @Query("SELECT * FROM equbs ORDER BY id ASC")
  suspend fun getAllEqubs(): List<EqubEntity>

  @Query("SELECT * FROM equb_payments ORDER BY id ASC")
  suspend fun getAllEqubPayments(): List<EqubPaymentEntity>

  @Query("SELECT * FROM debts ORDER BY id ASC")
  suspend fun getAllDebts(): List<DebtEntity>

  @Query("SELECT * FROM debt_repayments ORDER BY id ASC")
  suspend fun getAllDebtRepayments(): List<DebtRepaymentEntity>

  // Delete in child-to-parent order
  @Query("DELETE FROM debt_repayments") suspend fun clearDebtRepayments()
  @Query("DELETE FROM debts") suspend fun clearDebts()
  @Query("DELETE FROM equb_payments") suspend fun clearEqubPayments()
  @Query("DELETE FROM equbs") suspend fun clearEqubs()
  @Query("DELETE FROM savings_contributions") suspend fun clearSavingsContributions()
  @Query("DELETE FROM savings_goals") suspend fun clearSavingsGoals()
  @Query("DELETE FROM bills") suspend fun clearBills()
  @Query("DELETE FROM budgets") suspend fun clearBudgets()
  @Query("DELETE FROM transactions") suspend fun clearTransactions()
  @Query("DELETE FROM pending_sms") suspend fun clearPendingSms()
  @Query("DELETE FROM sms_templates") suspend fun clearSmsTemplates()
  @Query("DELETE FROM categories") suspend fun clearCategories()
  @Query("DELETE FROM accounts") suspend fun clearAccounts()

  // Insert in parent-to-child order preserving exact primary keys
  @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertAccounts(rows: List<AccountEntity>)
  @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertCategories(rows: List<CategoryEntity>)
  @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertSmsTemplates(rows: List<SmsTemplateEntity>)
  @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertPendingSms(rows: List<PendingSmsEntity>)
  @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertTransactions(rows: List<TransactionEntity>)
  @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertBudgets(rows: List<BudgetEntity>)
  @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertBills(rows: List<BillEntity>)
  @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertSavingsGoals(rows: List<SavingsGoalEntity>)
  @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertSavingsContributions(rows: List<SavingsContributionEntity>)
  @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertEqubs(rows: List<EqubEntity>)
  @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertEqubPayments(rows: List<EqubPaymentEntity>)
  @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertDebts(rows: List<DebtEntity>)
  @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertDebtRepayments(rows: List<DebtRepaymentEntity>)
}
