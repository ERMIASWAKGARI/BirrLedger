package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.DebtDirection
import com.example.domain.model.DebtStatus
import com.example.domain.model.EqubPaymentKind
import com.example.domain.model.Frequency

@Entity(
  tableName = "budgets",
  foreignKeys = [
    ForeignKey(
      entity = CategoryEntity::class,
      parentColumns = ["id"],
      childColumns = ["category_id"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [
    Index(value = ["scope_key"], unique = true),
    Index(value = ["category_id"]),
  ],
)
data class BudgetEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  /** "OVERALL" for the global monthly limit, or "CAT:<categoryId>" for category budgets. */
  @ColumnInfo(name = "scope_key") val scopeKey: String,
  @ColumnInfo(name = "category_id") val categoryId: Long? = null,
  @ColumnInfo(name = "limit_amount") val limitAmount: Long,
  @ColumnInfo(name = "rollover_enabled") val rolloverEnabled: Boolean = false,
)

@Entity(
  tableName = "bills",
  foreignKeys = [
    ForeignKey(
      entity = AccountEntity::class,
      parentColumns = ["id"],
      childColumns = ["account_id"],
      onDelete = ForeignKey.SET_NULL,
    ),
    ForeignKey(
      entity = CategoryEntity::class,
      parentColumns = ["id"],
      childColumns = ["category_id"],
      onDelete = ForeignKey.SET_NULL,
    ),
  ],
  indices = [
    Index(value = ["active", "next_due_date"]),
    Index(value = ["account_id"]),
    Index(value = ["category_id"]),
  ],
)
data class BillEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val amount: Long,
  val frequency: Frequency,
  /** ISO-8601 date string (yyyy-MM-dd). */
  @ColumnInfo(name = "next_due_date") val nextDueDate: String,
  @ColumnInfo(name = "account_id") val accountId: Long? = null,
  @ColumnInfo(name = "category_id") val categoryId: Long? = null,
  val active: Boolean = true,
)

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  @ColumnInfo(name = "target_amount") val targetAmount: Long,
  /** Optional ISO-8601 date string (yyyy-MM-dd). */
  @ColumnInfo(name = "target_date") val targetDate: String? = null,
  val archived: Boolean = false,
  @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "savings_contributions",
  foreignKeys = [
    ForeignKey(
      entity = SavingsGoalEntity::class,
      parentColumns = ["id"],
      childColumns = ["goal_id"],
      onDelete = ForeignKey.CASCADE,
    ),
    ForeignKey(
      entity = TransactionEntity::class,
      parentColumns = ["id"],
      childColumns = ["transaction_id"],
      onDelete = ForeignKey.SET_NULL,
    ),
  ],
  indices = [
    Index(value = ["goal_id"]),
    Index(value = ["transaction_id"]),
  ],
)
data class SavingsContributionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "goal_id") val goalId: Long,
  val amount: Long,
  @ColumnInfo(name = "occurred_at") val occurredAt: Long,
  val note: String? = null,
  @ColumnInfo(name = "transaction_id") val transactionId: Long? = null,
)

@Entity(
  tableName = "equbs",
  foreignKeys = [
    ForeignKey(
      entity = AccountEntity::class,
      parentColumns = ["id"],
      childColumns = ["default_account_id"],
      onDelete = ForeignKey.SET_NULL,
    )
  ],
  indices = [Index(value = ["default_account_id"])],
)
data class EqubEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  @ColumnInfo(name = "contribution_amount") val contributionAmount: Long,
  val frequency: Frequency,
  val members: Int,
  /** ISO-8601 date string (yyyy-MM-dd). */
  @ColumnInfo(name = "start_date") val startDate: String,
  @ColumnInfo(name = "my_payout_round") val myPayoutRound: Int,
  @ColumnInfo(name = "default_account_id") val defaultAccountId: Long? = null,
  val active: Boolean = true,
)

@Entity(
  tableName = "equb_payments",
  foreignKeys = [
    ForeignKey(
      entity = EqubEntity::class,
      parentColumns = ["id"],
      childColumns = ["equb_id"],
      onDelete = ForeignKey.CASCADE,
    ),
    ForeignKey(
      entity = TransactionEntity::class,
      parentColumns = ["id"],
      childColumns = ["transaction_id"],
      onDelete = ForeignKey.SET_NULL,
    ),
  ],
  indices = [
    Index(value = ["equb_id", "round_number", "kind"], unique = true),
    Index(value = ["transaction_id"]),
  ],
)
data class EqubPaymentEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "equb_id") val equbId: Long,
  @ColumnInfo(name = "round_number") val roundNumber: Int,
  val kind: EqubPaymentKind,
  val amount: Long,
  @ColumnInfo(name = "occurred_at") val occurredAt: Long,
  @ColumnInfo(name = "transaction_id") val transactionId: Long? = null,
)

@Entity(
  tableName = "debts",
  foreignKeys = [
    ForeignKey(
      entity = TransactionEntity::class,
      parentColumns = ["id"],
      childColumns = ["initial_transaction_id"],
      onDelete = ForeignKey.SET_NULL,
    )
  ],
  indices = [
    Index(value = ["status", "due_date"]),
    Index(value = ["initial_transaction_id"]),
  ],
)
data class DebtEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val person: String,
  val direction: DebtDirection,
  @ColumnInfo(name = "principal_amount") val principalAmount: Long,
  /** Optional ISO-8601 date string (yyyy-MM-dd). */
  @ColumnInfo(name = "due_date") val dueDate: String? = null,
  val status: DebtStatus = DebtStatus.OPEN,
  @ColumnInfo(name = "initial_transaction_id") val initialTransactionId: Long? = null,
  val note: String? = null,
  @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "debt_repayments",
  foreignKeys = [
    ForeignKey(
      entity = DebtEntity::class,
      parentColumns = ["id"],
      childColumns = ["debt_id"],
      onDelete = ForeignKey.CASCADE,
    ),
    ForeignKey(
      entity = TransactionEntity::class,
      parentColumns = ["id"],
      childColumns = ["transaction_id"],
      onDelete = ForeignKey.SET_NULL,
    ),
  ],
  indices = [
    Index(value = ["debt_id"]),
    Index(value = ["transaction_id"]),
  ],
)
data class DebtRepaymentEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "debt_id") val debtId: Long,
  val amount: Long,
  @ColumnInfo(name = "occurred_at") val occurredAt: Long,
  val note: String? = null,
  @ColumnInfo(name = "transaction_id") val transactionId: Long? = null,
)
