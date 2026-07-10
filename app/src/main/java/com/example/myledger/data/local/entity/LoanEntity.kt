package com.example.myledger.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "loans",
    indices = [Index("returnDate"), Index("isReturned")],
)
data class LoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val borrowerName: String,
    val amountMinor: Long,
    val currency: String,
    val lentAt: Long,
    val returnDate: Long,
    val note: String = "",
    val isReturned: Boolean = false,
    val returnedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)
