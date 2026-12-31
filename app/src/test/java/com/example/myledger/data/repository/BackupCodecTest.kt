package com.example.myledger.data.repository

import com.example.myledger.data.local.entity.AccountEntity
import com.example.myledger.data.local.entity.CategoryEntity
import com.example.myledger.data.local.entity.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupCodecTest {
    private fun sampleBackup() = LedgerBackup(
        exportedAt = 1_700_000_000_000L,
        transactions = listOf(
            TransactionEntity(
                id = 1L,
                type = "EXPENSE",
                amountMinor = 12_50L,
                currency = "USD",
                categoryId = 2L,
                categoryNameSnapshot = "Food",
                accountId = 3L,
                accountNameSnapshot = "Cash",
                dateTime = 1_700_000_000_000L,
                note = "Lunch, with \"quotes\" and ünïcode",
                createdAt = 1_700_000_000_000L,
                updatedAt = 1_700_000_000_000L,
            ),
        ),
        categories = listOf(
            CategoryEntity(
                id = 2L,
                name = "Food",
                type = "EXPENSE",
                sortOrder = 1,
                createdAt = 1L,
                updatedAt = 1L,
            ),
        ),
        accounts = listOf(
            AccountEntity(
                id = 3L,
                name = "Cash",
                type = "CASH",
                openingBalanceMinor = 100_00L,
                currency = "USD",
                createdAt = 1L,
                updatedAt = 1L,
            ),
        ),
        liabilities = emptyList(),
        loans = emptyList(),
        budgets = emptyList(),
        recurringTransactions = emptyList(),
    )

    @Test
    fun encodeDecodeRoundTripPreservesData() {
        val backup = sampleBackup()

        val decoded = BackupCodec.decode(BackupCodec.encode(backup))

        assertEquals(backup, decoded)
        assertEquals(LedgerBackup.CURRENT_SCHEMA_VERSION, decoded.schemaVersion)
    }

    @Test
    fun version1BackupWithoutLoansDecodes() {
        // Schema v1 exports predate the loans list.
        val payload = """
            {
              "schemaVersion": 1,
              "exportedAt": 1700000000000,
              "transactions": [],
              "categories": [],
              "accounts": [],
              "liabilities": [],
              "budgets": [],
              "recurringTransactions": []
            }
        """.trimIndent()

        val decoded = BackupCodec.decode(payload)

        assertEquals(1, decoded.schemaVersion)
        assertTrue(decoded.loans.isEmpty())
    }

    @Test
    fun unknownKeysAreIgnored() {
        val payload = BackupCodec.encode(sampleBackup())
            .replaceFirst("{", "{\n  \"futureField\": {\"nested\": true},")

        val decoded = BackupCodec.decode(payload)

        assertEquals(sampleBackup(), decoded)
    }

    @Test
    fun unsupportedSchemaVersionIsRejected() {
        val payload = BackupCodec.encode(sampleBackup().copy(schemaVersion = 99))

        try {
            BackupCodec.decode(payload)
            fail("expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("99"))
        }
    }

    @Test
    fun malformedPayloadIsRejected() {
        for (payload in listOf("", "not json", "[]", "{\"schemaVersion\":2}")) {
            try {
                BackupCodec.decode(payload)
                fail("expected IllegalArgumentException for: $payload")
            } catch (expected: IllegalArgumentException) {
                // expected: restore must fail before any data is cleared
            }
        }
    }
}
