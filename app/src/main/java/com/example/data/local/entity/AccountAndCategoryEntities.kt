package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.AccountType
import com.example.domain.model.CategoryKind

@Entity(
  tableName = "accounts",
  indices = [Index(value = ["name"], unique = true)],
)
data class AccountEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
  val type: AccountType,
  @ColumnInfo(name = "opening_balance") val openingBalance: Long = 0L,
  /** Newline-separated normalized sender IDs configured by the user (never hardcoded). */
  @ColumnInfo(name = "sender_ids") val senderIds: String = "",
  val archived: Boolean = false,
  @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
  @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
  @ColumnInfo(name = "custom_type_label") val customTypeLabel: String? = null,
  @ColumnInfo(name = "icon_key") val iconKey: String? = null,
  @ColumnInfo(name = "color_hex") val colorHex: Long? = null,
  @ColumnInfo(name = "currency", defaultValue = "ETB") val currency: String = "ETB",
) {
  fun appCurrency(): com.example.domain.model.AppCurrency =
    com.example.domain.model.AppCurrency.fromCode(currency)

  fun typeDisplayName(): String = customTypeLabel?.takeIf { it.isNotBlank() } ?: type.displayName

  fun senderIdList(): List<String> =
    senderIds.split('\n', ',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
}

@Entity(
  tableName = "categories",
  indices = [Index(value = ["name", "kind"], unique = true)],
)
data class CategoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
  val kind: CategoryKind,
  val icon: String,
  @ColumnInfo(name = "color_hex") val colorHex: Long,
  @ColumnInfo(name = "is_system_fees") val isSystemFees: Boolean = false,
  val archived: Boolean = false,
  @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
)
