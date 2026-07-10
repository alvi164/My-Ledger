package com.example.myledger.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.myledger.data.local.entity.RecurringTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringTransactionDao {
    @Query("SELECT * FROM recurring_transactions ORDER BY nextDueAt ASC")
    fun observeAll(): Flow<List<RecurringTransactionEntity>>

    @Query("SELECT * FROM recurring_transactions WHERE isActive = 1 ORDER BY nextDueAt ASC")
    suspend fun getActive(): List<RecurringTransactionEntity>

    @Query("SELECT * FROM recurring_transactions ORDER BY nextDueAt ASC")
    suspend fun getAll(): List<RecurringTransactionEntity>

    @Insert
    suspend fun insert(template: RecurringTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(templates: List<RecurringTransactionEntity>)

    @Update
    suspend fun update(template: RecurringTransactionEntity)

    @Delete
    suspend fun delete(template: RecurringTransactionEntity)

    @Query("DELETE FROM recurring_transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recurring_transactions")
    suspend fun clear()
}
