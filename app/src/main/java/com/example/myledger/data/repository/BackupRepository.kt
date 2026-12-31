package com.example.myledger.data.repository

import androidx.room.withTransaction
import com.example.myledger.core.util.TimeUtils
import com.example.myledger.data.local.database.AppDatabase
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepository @Inject constructor(
    private val database: AppDatabase,
) {
    suspend fun exportJson(): String {
        val backup = LedgerBackup(
            exportedAt = TimeUtils.now(),
            transactions = database.transactionDao().getAll(),
            categories = database.categoryDao().getAll(),
            accounts = database.accountDao().getAll(),
            liabilities = database.liabilityDao().getAll(),
            loans = database.loanDao().getAll(),
            budgets = database.budgetDao().getAll(),
            recurringTransactions = database.recurringTransactionDao().getAll(),
        )
        return BackupCodec.encode(backup)
    }

    suspend fun importJson(payload: String) {
        // Decode and validate first: a bad file must never clear existing data.
        val backup = BackupCodec.decode(payload)
        database.withTransaction {
            database.transactionDao().clear()
            database.recurringTransactionDao().clear()
            database.budgetDao().clear()
            database.loanDao().clear()
            database.liabilityDao().clear()
            database.accountDao().clear()
            database.categoryDao().clear()

            database.categoryDao().insertAll(backup.categories)
            database.accountDao().insertAll(backup.accounts)
            database.liabilityDao().insertAll(backup.liabilities)
            database.loanDao().insertAll(backup.loans)
            database.budgetDao().insertAll(backup.budgets)
            database.recurringTransactionDao().insertAll(backup.recurringTransactions)
            database.transactionDao().insertAll(backup.transactions)
        }
    }

    suspend fun exportTransactionsCsv(): String {
        val header = listOf("id", "type", "amount_minor", "currency", "category", "account", "date_time", "note", "tags", "receipt_photo_count")
        val rows = database.transactionDao().getAll().map { transaction ->
            listOf(
                transaction.id.toString(),
                transaction.type,
                transaction.amountMinor.toString(),
                transaction.currency,
                transaction.categoryNameSnapshot,
                transaction.accountNameSnapshot,
                TimeUtils.formatDateTime(transaction.dateTime),
                transaction.note,
                transaction.tags,
                com.example.myledger.core.util.UriListUtils.fromStored(transaction.receiptPhotoUris).size.toString(),
            )
        }
        return (listOf(header) + rows).joinToString("\n") { row ->
            row.joinToString(",") { value -> csv(value) }
        }
    }

    private fun csv(value: String): String =
        "\"" + value.replace("\"", "\"\"") + "\""
}
