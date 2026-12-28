package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.local.entity.AccountEntity
import com.example.domain.model.AccountType

object LedgerIcons {
  val categoryOptions: List<Pair<String, String>> =
    listOf(
      "restaurant" to "Food",
      "directions_bus" to "Transport",
      "home" to "Home",
      "bolt" to "Utilities",
      "wifi" to "Internet",
      "family_restroom" to "Family",
      "medical_services" to "Health",
      "school" to "Education",
      "shopping_bag" to "Shopping",
      "movie" to "Fun",
      "volunteer_activism" to "Giving",
      "receipt_long" to "Fees",
      "payments" to "Salary",
      "work" to "Work",
      "card_giftcard" to "Gift",
      "category" to "Other",
      "add_circle" to "Plus",
    )

  val accountIconOptions: List<Pair<String, String>> =
    listOf(
      "bank" to "Bank",
      "wallet" to "Wallet",
      "phone" to "Mobile",
      "card" to "Card",
      "savings" to "Savings",
      "cash" to "Cash",
      "store" to "Business",
      "work" to "Work",
      "home" to "Home",
    )

  val paletteColors: List<Long> =
    listOf(
      0xFF0B6E4FL,
      0xFFD97706L,
      0xFF0284C7L,
      0xFF7C3AEDL,
      0xFF0D9488L,
      0xFF2563EBL,
      0xFFDB2777L,
      0xFFDC2626L,
      0xFF4F46E5L,
      0xFFEA580CL,
      0xFF64748BL,
      0xFF65A30DL,
    )

  fun categoryIcon(key: String?): ImageVector =
    when (key) {
      "restaurant" -> Icons.Rounded.Restaurant
      "directions_bus" -> Icons.Rounded.DirectionsBus
      "home" -> Icons.Rounded.Home
      "bolt" -> Icons.Rounded.Bolt
      "wifi" -> Icons.Rounded.Wifi
      "family_restroom" -> Icons.Rounded.FamilyRestroom
      "medical_services" -> Icons.Rounded.MedicalServices
      "school" -> Icons.Rounded.School
      "shopping_bag" -> Icons.Rounded.ShoppingBag
      "movie" -> Icons.Rounded.Movie
      "volunteer_activism" -> Icons.Rounded.VolunteerActivism
      "receipt_long" -> Icons.Rounded.ReceiptLong
      "payments" -> Icons.Rounded.Payments
      "work" -> Icons.Rounded.Work
      "card_giftcard" -> Icons.Rounded.CardGiftcard
      "add_circle" -> Icons.Rounded.AddCircle
      "transfer" -> Icons.Rounded.SwapHoriz
      else -> Icons.Rounded.Category
    }

  fun accountIcon(type: AccountType): ImageVector =
    when (type) {
      AccountType.TELEBIRR -> Icons.Rounded.PhoneAndroid
      AccountType.CBE -> Icons.Rounded.AccountBalance
      AccountType.CBE_BIRR -> Icons.Rounded.PhoneAndroid
      AccountType.OTHER_BANK -> Icons.Rounded.AccountBalance
      AccountType.CASH -> Icons.Rounded.AccountBalanceWallet
    }

  fun accountIconByKey(key: String?, fallbackType: AccountType): ImageVector =
    when (key) {
      "bank" -> Icons.Rounded.AccountBalance
      "wallet" -> Icons.Rounded.AccountBalanceWallet
      "phone" -> Icons.Rounded.PhoneAndroid
      "card" -> Icons.Rounded.CreditCard
      "savings" -> Icons.Rounded.Savings
      "cash" -> Icons.Rounded.Payments
      "store" -> Icons.Rounded.Store
      "work" -> Icons.Rounded.Work
      "home" -> Icons.Rounded.Home
      else -> accountIcon(fallbackType)
    }

  fun accountIcon(account: AccountEntity): ImageVector =
    accountIconByKey(account.iconKey, account.type)
}
