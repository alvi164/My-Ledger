package com.example.myledger.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "liabilities")
data class LiabilityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val principalAmountMinor: Long,
    val remainingAmountMinor: Long,
    val currency: String = "USD",
    val interestRatePercent: Double? = null,
    val dueDate: Long? = null,
    val note: String = "",
    val createdAt: Long,
    val updatedAt: Long,
)
