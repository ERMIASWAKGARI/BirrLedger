package com.example.data.local.db

import androidx.room.TypeConverter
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
import com.example.domain.model.TransactionSource
import com.example.domain.model.TransactionType

class Converters {
  @TypeConverter fun fromAccountType(v: AccountType): String = v.name
  @TypeConverter fun toAccountType(v: String): AccountType = AccountType.valueOf(v)

  @TypeConverter fun fromCategoryKind(v: CategoryKind): String = v.name
  @TypeConverter fun toCategoryKind(v: String): CategoryKind = CategoryKind.valueOf(v)

  @TypeConverter fun fromTransactionType(v: TransactionType): String = v.name
  @TypeConverter fun toTransactionType(v: String): TransactionType = TransactionType.valueOf(v)

  @TypeConverter fun fromTransactionSource(v: TransactionSource): String = v.name
  @TypeConverter fun toTransactionSource(v: String): TransactionSource = TransactionSource.valueOf(v)

  @TypeConverter fun fromSmsDirection(v: SmsDirection?): String? = v?.name
  @TypeConverter fun toSmsDirection(v: String?): SmsDirection? = v?.let { SmsDirection.valueOf(it) }

  @TypeConverter fun fromPendingSmsStatus(v: PendingSmsStatus): String = v.name
  @TypeConverter fun toPendingSmsStatus(v: String): PendingSmsStatus = PendingSmsStatus.valueOf(v)

  @TypeConverter fun fromPendingSmsSource(v: PendingSmsSource): String = v.name
  @TypeConverter fun toPendingSmsSource(v: String): PendingSmsSource = PendingSmsSource.valueOf(v)

  @TypeConverter fun fromFrequency(v: Frequency): String = v.name
  @TypeConverter fun toFrequency(v: String): Frequency = Frequency.valueOf(v)

  @TypeConverter fun fromEqubPaymentKind(v: EqubPaymentKind): String = v.name
  @TypeConverter fun toEqubPaymentKind(v: String): EqubPaymentKind = EqubPaymentKind.valueOf(v)

  @TypeConverter fun fromDebtDirection(v: DebtDirection): String = v.name
  @TypeConverter fun toDebtDirection(v: String): DebtDirection = DebtDirection.valueOf(v)

  @TypeConverter fun fromDebtStatus(v: DebtStatus): String = v.name
  @TypeConverter fun toDebtStatus(v: String): DebtStatus = DebtStatus.valueOf(v)

  @TypeConverter fun fromFlowDirection(v: FlowDirection?): String? = v?.name
  @TypeConverter fun toFlowDirection(v: String?): FlowDirection? = v?.let { FlowDirection.valueOf(it) }
}
