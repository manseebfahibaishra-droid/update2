package com.example.expensetracker.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/** An expense. Amount is stored in minor units (poisha); date as epoch day. Kept until the user deletes it. */
@Entity(tableName = "expenses", indices = [Index("dateEpochDay")])
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountMinor: Long,
    val note: String,
    val dateEpochDay: Long,
    val createdAtMillis: Long
)

fun ExpenseEntity.localDate(): LocalDate = LocalDate.ofEpochDay(dateEpochDay)
