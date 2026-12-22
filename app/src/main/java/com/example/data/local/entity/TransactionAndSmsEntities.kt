package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.FlowDirection
import com.example.domain.model.PendingSmsSource
import com.example.domain.model.PendingSmsStatus
import com.example.domain.model.SmsDirection
import com.example.domain.model.TransactionSource
import com.example.domain.model.TransactionType

@Entity(
  tableName = "sms_templates",
  foreignKeys = [
    ForeignKey(
      entity = AccountEntity::class,
      parentColumns = ["id"],
      childColumns = ["default_account_id"],
      onDelete = ForeignKey.SET_NULL,
    )
  ],
  indices = [
    Index(value = ["sender_id", "enabled"]),
    Index(value = ["default_account_id"]),
  ],
)
data class SmsTemplateEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "sender_id") val senderId: String,
  val name: String,
  val pattern: String,
  val direction: SmsDirection,
  @ColumnInfo(name = "sample_body") val sampleBody: String = "",
  @ColumnInfo(name = "default_account_id") val defaultAccountId: Long? = null,
  val enabled: Boolean = true,
  @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "pending_sms",
  foreignKeys = [
    ForeignKey(
      entity = SmsTemplateEntity::class,
      parentColumns = ["id"],
      childColumns = ["template_id"],
      onDelete = ForeignKey.SET_NULL,
    ),
    ForeignKey(
      entity = AccountEntity::class,
      parentColumns = ["id"],
      childColumns = ["suggested_account_id"],
      onDelete = ForeignKey.SET_NULL,
    ),
  ],
  indices = [
    Index(value = ["body_hash"], unique = true),
    Index(value = ["status", "received_at"]),
    Index(value = ["template_id"]),
    Index(value = ["suggested_account_id"]),
  ],
)
data class PendingSmsEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "sender_id") val senderId: String,
  val body: String,
  @ColumnInfo(name = "body_hash") val bodyHash: String,
  @ColumnInfo(name = "received_at") val receivedAt: Long,
  @ColumnInfo(name = "template_id") val templateId: Long? = null,
  @ColumnInfo(name = "suggested_account_id") val suggestedAccountId: Long? = null,
  @ColumnInfo(name = "parsed_direction") val parsedDirection: SmsDirection? = null,
  @ColumnInfo(name = "parsed_amount") val parsedAmount: Long? = null,
  @ColumnInfo(name = "parsed_fee") val parsedFee: Long? = null,
  @ColumnInfo(name = "parsed_balance") val parsedBalance: Long? = null,
  @ColumnInfo(name = "parsed_counterparty") val parsedCounterparty: String? = null,
  @ColumnInfo(name = "parsed_reference") val parsedReference: String? = null,
  val source: PendingSmsSource = PendingSmsSource.BROADCAST,
  val status: PendingSmsStatus = PendingSmsStatus.PENDING,
  @ColumnInfo(name = "linked_transaction_id") val linkedTransactionId: Long? = null,
)

@Entity(
  tableName = "transactions",
  foreignKeys = [
    ForeignKey(
      entity = AccountEntity::class,
      parentColumns = ["id"],
      childColumns = ["account_id"],
      onDelete = ForeignKey.RESTRICT,
    ),
    ForeignKey(
      entity = AccountEntity::class,
      parentColumns = ["id"],
      childColumns = ["to_account_id"],
      onDelete = ForeignKey.RESTRICT,
    ),
    ForeignKey(
      entity = CategoryEntity::class,
      parentColumns = ["id"],
      childColumns = ["category_id"],
      onDelete = ForeignKey.SET_NULL,
    ),
    ForeignKey(
      entity = PendingSmsEntity::class,
      parentColumns = ["id"],
      childColumns = ["pending_sms_id"],
      onDelete = ForeignKey.SET_NULL,
    ),
  ],
  indices = [
    Index(value = ["occurred_at"]),
    Index(value = ["account_id"]),
    Index(value = ["to_account_id"]),
    Index(value = ["category_id"]),
    Index(value = ["counterparty_norm"]),
    Index(value = ["pending_sms_id"]),
    Index(value = ["account_id", "reference"], unique = true),
    Index(value = ["account_id", "source_sms_hash"], unique = true),
  ],
)
data class TransactionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "account_id") val accountId: Long,
  @ColumnInfo(name = "to_account_id") val toAccountId: Long? = null,
  val type: TransactionType,
  /** Positive santim magnitude; use [direction] for REPAYMENT and ADJUSTMENT sign. */
  val amount: Long,
  /** Non-negative santim fee/tax; always counts as spending under Fees. */
  val fee: Long = 0L,
  @ColumnInfo(name = "category_id") val categoryId: Long? = null,
  val direction: FlowDirection? = null,
  val counterparty: String? = null,
  @ColumnInfo(name = "counterparty_norm") val counterpartyNorm: String? = null,
  val note: String? = null,
  @ColumnInfo(name = "occurred_at") val occurredAt: Long,
  /** Normalized so blank values are stored as NULL for unique indexing. */
  val reference: String? = null,
  val source: TransactionSource = TransactionSource.MANUAL,
  @ColumnInfo(name = "source_sms_hash") val sourceSmsHash: String? = null,
  @ColumnInfo(name = "pending_sms_id") val pendingSmsId: Long? = null,
  @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
)
