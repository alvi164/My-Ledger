package com.example.myledger.data.repository

import com.example.myledger.data.local.entity.AccountEntity
import com.example.myledger.data.local.entity.BudgetEntity
import com.example.myledger.data.local.entity.CategoryEntity
import com.example.myledger.data.local.entity.LiabilityEntity
import com.example.myledger.data.local.entity.LoanEntity
import com.example.myledger.data.local.entity.RecurringTransactionEntity
import com.example.myledger.data.local.entity.TransactionEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * On-disk JSON backup format. [schemaVersion] 1 backups have no `loans`
 * list (it defaults to empty); version 2 is what current exports write.
 * Unknown keys are ignored so newer exports stay readable where possible,
 * but an unknown *schema version* is rejected before anything is restored.
 */
@Serializable
data class LedgerBackup(
    val schemaVersion: Int = 2, // CURRENT_SCHEMA_VERSION below
    val exportedAt: Long,
    val transactions: List<TransactionEntity>,
    val categories: List<CategoryEntity>,
    val accounts: List<AccountEntity>,
    val liabilities: List<LiabilityEntity>,
    val loans: List<LoanEntity> = emptyList(),
    val budgets: List<BudgetEntity>,
    val recurringTransactions: List<RecurringTransactionEntity>,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
        const val MIN_SUPPORTED_SCHEMA_VERSION = 1
    }
}

/** Pure encode/decode for [LedgerBackup], separated from Room for unit tests. */
object BackupCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(backup: LedgerBackup): String = json.encodeToString(backup)

    /**
     * Parses and validates a backup payload.
     *
     * @throws IllegalArgumentException if the payload is not a supported backup.
     * Callers must decode (and let this throw) *before* clearing any data.
     */
    fun decode(payload: String): LedgerBackup {
        val backup = try {
            json.decodeFromString<LedgerBackup>(payload)
        } catch (error: Exception) {
            throw IllegalArgumentException("Not a valid My Ledger backup file", error)
        }
        require(
            backup.schemaVersion in
                LedgerBackup.MIN_SUPPORTED_SCHEMA_VERSION..LedgerBackup.CURRENT_SCHEMA_VERSION,
        ) {
            "Unsupported backup schema version ${backup.schemaVersion}; " +
                "this app supports " +
                "${LedgerBackup.MIN_SUPPORTED_SCHEMA_VERSION}.." +
                "${LedgerBackup.CURRENT_SCHEMA_VERSION}"
        }
        return backup
    }
}
