package com.example.data.local.db

import com.example.data.local.entity.CategoryEntity
import com.example.domain.model.CategoryKind

/**
 * Default editable categories from the specification.
 * Expense: Food, Transport, Rent, Utilities, Airtime and Internet, Family, Health,
 *          Education, Shopping, Entertainment, Giving, Fees, Other.
 * Income:  Salary, Freelance, Gift, Other.
 */
object DefaultSeedData {
  val defaultCategories: List<CategoryEntity> =
    listOf(
      CategoryEntity(name = "Food", kind = CategoryKind.EXPENSE, icon = "restaurant", colorHex = 0xFFD97706L, sortOrder = 0),
      CategoryEntity(name = "Transport", kind = CategoryKind.EXPENSE, icon = "directions_bus", colorHex = 0xFF0284C7L, sortOrder = 1),
      CategoryEntity(name = "Rent", kind = CategoryKind.EXPENSE, icon = "home", colorHex = 0xFF7C3AEDL, sortOrder = 2),
      CategoryEntity(name = "Utilities", kind = CategoryKind.EXPENSE, icon = "bolt", colorHex = 0xFF0D9488L, sortOrder = 3),
      CategoryEntity(name = "Airtime and Internet", kind = CategoryKind.EXPENSE, icon = "wifi", colorHex = 0xFF2563EBL, sortOrder = 4),
      CategoryEntity(name = "Family", kind = CategoryKind.EXPENSE, icon = "family_restroom", colorHex = 0xFFDB2777L, sortOrder = 5),
      CategoryEntity(name = "Health", kind = CategoryKind.EXPENSE, icon = "medical_services", colorHex = 0xFFDC2626L, sortOrder = 6),
      CategoryEntity(name = "Education", kind = CategoryKind.EXPENSE, icon = "school", colorHex = 0xFF4F46E5L, sortOrder = 7),
      CategoryEntity(name = "Shopping", kind = CategoryKind.EXPENSE, icon = "shopping_bag", colorHex = 0xFF9333EAL, sortOrder = 8),
      CategoryEntity(name = "Entertainment", kind = CategoryKind.EXPENSE, icon = "movie", colorHex = 0xFFEA580CL, sortOrder = 9),
      CategoryEntity(name = "Giving", kind = CategoryKind.EXPENSE, icon = "volunteer_activism", colorHex = 0xFFE11D48L, sortOrder = 10),
      CategoryEntity(name = "Fees", kind = CategoryKind.EXPENSE, icon = "receipt_long", colorHex = 0xFF64748BL, isSystemFees = true, sortOrder = 11),
      CategoryEntity(name = "Other", kind = CategoryKind.EXPENSE, icon = "category", colorHex = 0xFF57534EL, sortOrder = 12),
      CategoryEntity(name = "Salary", kind = CategoryKind.INCOME, icon = "payments", colorHex = 0xFF0B6E4FL, sortOrder = 0),
      CategoryEntity(name = "Freelance", kind = CategoryKind.INCOME, icon = "work", colorHex = 0xFF0891B2L, sortOrder = 1),
      CategoryEntity(name = "Gift", kind = CategoryKind.INCOME, icon = "card_giftcard", colorHex = 0xFFC026D3L, sortOrder = 2),
      CategoryEntity(name = "Other", kind = CategoryKind.INCOME, icon = "add_circle", colorHex = 0xFF65A30DL, sortOrder = 3),
    )
}
