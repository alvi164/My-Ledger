package com.example.myledger.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "transactions",
    indices = [
        Index("dateTime"),
        Index("categoryId"),
        Index("accountId"),
        Index(value = ["recurrenceInstanceKey"], unique = true),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val amountMinor: Long,
    val currency: String,
    val categoryId: Long? = null,
    val categoryNameSnapshot: String = "",
    val accountId: Long? = null,
    val accountNameSnapshot: String = "",
    val dateTime: Long,
    val note: String = "",
    val tags: String = "",
    val receiptPhotoUris: String = "",
    val isRecurring: Boolean = false,
    val recurringTemplateId: Long? = null,
    val recurrenceInstanceKey: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)
