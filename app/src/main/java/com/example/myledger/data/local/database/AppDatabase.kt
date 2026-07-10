package com.example.myledger.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.myledger.data.local.dao.AccountDao
import com.example.myledger.data.local.dao.BudgetDao
import com.example.myledger.data.local.dao.CategoryDao
import com.example.myledger.data.local.dao.LiabilityDao
import com.example.myledger.data.local.dao.RecurringTransactionDao
import com.example.myledger.data.local.dao.TransactionDao
import com.example.myledger.data.local.entity.AccountEntity
import com.example.myledger.data.local.entity.BudgetEntity
import com.example.myledger.data.local.entity.CategoryEntity
import com.example.myledger.data.local.entity.LiabilityEntity
import com.example.myledger.data.local.entity.RecurringTransactionEntity
import com.example.myledger.data.local.entity.TransactionEntity

@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        AccountEntity::class,
        LiabilityEntity::class,
        BudgetEntity::class,
        RecurringTransactionEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun accountDao(): AccountDao
    abstract fun liabilityDao(): LiabilityDao
    abstract fun budgetDao(): BudgetDao
    abstract fun recurringTransactionDao(): RecurringTransactionDao
}
