package com.example.expensetracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY dateEpochDay DESC, createdAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY dateEpochDay ASC, createdAtMillis ASC, id ASC")
    suspend fun getAll(): List<ExpenseEntity>

    @Query(
        "SELECT * FROM expenses WHERE dateEpochDay BETWEEN :startEpochDay AND :endEpochDay " +
            "ORDER BY dateEpochDay ASC, createdAtMillis ASC, id ASC"
    )
    suspend fun getBetween(startEpochDay: Long, endEpochDay: Long): List<ExpenseEntity>

    // REPLACE lets "Undo" restore a deleted row with its original id.
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(expense: ExpenseEntity): Long

    @Update
    suspend fun update(expense: ExpenseEntity)

    @Delete
    suspend fun delete(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE dateEpochDay BETWEEN :startEpochDay AND :endEpochDay")
    suspend fun deleteBetween(startEpochDay: Long, endEpochDay: Long): Int

    @Query("DELETE FROM expenses")
    suspend fun deleteAll(): Int
}
