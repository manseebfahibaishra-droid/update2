package com.example.expensetracker.data

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

class ExpenseRepository(db: ExpenseDatabase) {
    private val dao = db.expenseDao()

    fun observeExpenses(): Flow<List<ExpenseEntity>> = dao.observeAll()

    suspend fun add(amountMinor: Long, note: String, date: LocalDate) {
        dao.insert(
            ExpenseEntity(
                amountMinor = amountMinor,
                note = note,
                dateEpochDay = date.toEpochDay(),
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun update(expense: ExpenseEntity) = dao.update(expense)
    suspend fun restore(expense: ExpenseEntity) { dao.insert(expense) }
    suspend fun delete(expense: ExpenseEntity) = dao.delete(expense)

    suspend fun getAll(): List<ExpenseEntity> = dao.getAll()

    suspend fun getMonth(month: YearMonth): List<ExpenseEntity> =
        dao.getBetween(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay())

    suspend fun deleteMonth(month: YearMonth): Int =
        dao.deleteBetween(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay())

    suspend fun deleteAll(): Int = dao.deleteAll()
}
