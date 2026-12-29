package com.example.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.db.dao.AccountDao
import com.example.data.local.db.dao.BackupDao
import com.example.data.local.db.dao.CategoryDao
import com.example.data.local.db.dao.PlansDao
import com.example.data.local.db.dao.SmsDao
import com.example.data.local.db.dao.TransactionDao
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
  entities = [
    AccountEntity::class,
    CategoryEntity::class,
    TransactionEntity::class,
    SmsTemplateEntity::class,
    PendingSmsEntity::class,
    BudgetEntity::class,
    BillEntity::class,
    SavingsGoalEntity::class,
    SavingsContributionEntity::class,
    EqubEntity::class,
    EqubPaymentEntity::class,
    DebtEntity::class,
    DebtRepaymentEntity::class,
  ],
  version = 4,
  exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
  abstract fun accountDao(): AccountDao
  abstract fun categoryDao(): CategoryDao
  abstract fun transactionDao(): TransactionDao
  abstract fun smsDao(): SmsDao
  abstract fun plansDao(): PlansDao
  abstract fun backupDao(): BackupDao

  companion object {
    const val DB_NAME = "birr_ledger.db"

    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE accounts ADD COLUMN custom_type_label TEXT DEFAULT NULL")
        }
      }

    val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE budgets ADD COLUMN rollover_enabled INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE accounts ADD COLUMN icon_key TEXT DEFAULT NULL")
          db.execSQL("ALTER TABLE accounts ADD COLUMN color_hex INTEGER DEFAULT NULL")
        }
      }

    val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE accounts ADD COLUMN currency TEXT NOT NULL DEFAULT 'ETB'")
        }
      }

    @Volatile private var INSTANCE: AppDatabase? = null

    fun getInstance(context: Context): AppDatabase =
      INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
        }

    private fun buildDatabase(appContext: Context): AppDatabase {
      lateinit var db: AppDatabase
      db =
        Room.databaseBuilder(appContext, AppDatabase::class.java, DB_NAME)
          .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
          .addCallback(
            object : Callback() {
              override fun onCreate(sqliteDb: SupportSQLiteDatabase) {
                super.onCreate(sqliteDb)
                CoroutineScope(Dispatchers.IO).launch {
                  db.categoryDao().insertAllIgnore(DefaultSeedData.defaultCategories)
                }
              }
            }
          )
          .build()
      return db
    }
  }
}
