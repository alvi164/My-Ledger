package com.example.myledger.di

import android.content.Context
import androidx.room.Room
import com.example.myledger.data.local.dao.AccountDao
import com.example.myledger.data.local.dao.BudgetDao
import com.example.myledger.data.local.dao.CategoryDao
import com.example.myledger.data.local.dao.LiabilityDao
import com.example.myledger.data.local.dao.LoanDao
import com.example.myledger.data.local.dao.RecurringTransactionDao
import com.example.myledger.data.local.dao.TransactionDao
import com.example.myledger.data.local.database.AppDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "my_ledger.db")
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .build()

    @Provides
    fun provideTransactionDao(database: AppDatabase): TransactionDao = database.transactionDao()

    @Provides
    fun provideCategoryDao(database: AppDatabase): CategoryDao = database.categoryDao()

    @Provides
    fun provideAccountDao(database: AppDatabase): AccountDao = database.accountDao()

    @Provides
    fun provideLiabilityDao(database: AppDatabase): LiabilityDao = database.liabilityDao()

    @Provides
    fun provideLoanDao(database: AppDatabase): LoanDao = database.loanDao()

    @Provides
    fun provideBudgetDao(database: AppDatabase): BudgetDao = database.budgetDao()

    @Provides
    fun provideRecurringTransactionDao(database: AppDatabase): RecurringTransactionDao = database.recurringTransactionDao()
}
