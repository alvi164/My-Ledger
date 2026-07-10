package com.example.myledger.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "recurring_transactions",
    indices = [Index("nextDueAt")],
)
data class RecurringTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val amountMinor: Long,
    val currency: String,
    val categoryId: Long? = null,
    val categoryNameSnapshot: String = "",
    val accountId: Long? = null,
    val accountNameSnapshot: String = "",
    val note: String = "",
    val tags: String = "",
    val frequency: String,
    val startDate: Long,
    val nextDueAt: Long,
    val isActive: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
)
