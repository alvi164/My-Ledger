package com.example.myledger.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val openingBalanceMinor: Long,
    val manualBalanceMinor: Long? = null,
    val currency: String,
    val note: String = "",
    val createdAt: Long,
    val updatedAt: Long,
)
