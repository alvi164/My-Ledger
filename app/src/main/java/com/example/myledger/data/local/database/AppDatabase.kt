package com.example.myledger.data.local.database

import androidx.room.Database
import androidx.room.migration.Migration
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.myledger.data.local.dao.AccountDao
import com.example.myledger.data.local.dao.BudgetDao
import com.example.myledger.data.local.dao.CategoryDao
import com.example.myledger.data.local.dao.LiabilityDao
import com.example.myledger.data.local.dao.LoanDao
import com.example.myledger.data.local.dao.RecurringTransactionDao
import com.example.myledger.data.local.dao.TransactionDao
import com.example.myledger.data.local.entity.AccountEntity
import com.example.myledger.data.local.entity.BudgetEntity
import com.example.myledger.data.local.entity.CategoryEntity
import com.example.myledger.data.local.entity.LiabilityEntity
import com.example.myledger.data.local.entity.LoanEntity
import com.example.myledger.data.local.entity.RecurringTransactionEntity
import com.example.myledger.data.local.entity.TransactionEntity

@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        AccountEntity::class,
        LiabilityEntity::class,
        LoanEntity::class,
        BudgetEntity::class,
        RecurringTransactionEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun accountDao(): AccountDao
    abstract fun liabilityDao(): LiabilityDao
    abstract fun loanDao(): LoanDao
    abstract fun budgetDao(): BudgetDao
    abstract fun recurringTransactionDao(): RecurringTransactionDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN receiptPhotoUris TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE liabilities ADD COLUMN currency TEXT NOT NULL DEFAULT 'USD'")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS loans (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        borrowerName TEXT NOT NULL,
                        amountMinor INTEGER NOT NULL,
                        currency TEXT NOT NULL,
                        lentAt INTEGER NOT NULL,
                        returnDate INTEGER NOT NULL,
                        note TEXT NOT NULL,
                        isReturned INTEGER NOT NULL,
                        returnedAt INTEGER,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_loans_returnDate ON loans(returnDate)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_loans_isReturned ON loans(isReturned)")
            }
        }
    }
}
