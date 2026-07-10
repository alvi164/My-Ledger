package com.example.myledger.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "budgets",
    indices = [Index(value = ["categoryId", "month", "year"], unique = true)],
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val categoryNameSnapshot: String,
    val amountMinor: Long,
    val month: Int,
    val year: Int,
    val alertThresholdPercent: Int,
    val createdAt: Long,
    val updatedAt: Long,
)
