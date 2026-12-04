package com.example.expensetracker.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.expensetracker.data.ExpenseDatabase
import com.example.expensetracker.data.ExpenseEntity
import com.example.expensetracker.data.ExpenseRepository
import com.example.expensetracker.pdf.PdfExporter
import com.example.expensetracker.util.Fmt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

data class DayGroup(val date: LocalDate, val total: Long, val items: List<ExpenseEntity>)
data class MonthGroup(val month: YearMonth, val total: Long, val days: List<DayGroup>) {
    val count: Int get() = days.sumOf { it.items.size }
}

data class UiState(
    val today: LocalDate = LocalDate.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val amountText: String = "",
    val note: String = "",
    val amountError: String? = null,
    val dayExpenses: List<ExpenseEntity> = emptyList(),
    val dayTotal: Long = 0,
    val months: List<MonthGroup> = emptyList(),
    val totalAll: Long = 0,
    val expenseCount: Int = 0,
    val expandedMonths: Set<YearMonth> = emptySet(),
    val expandedDays: Set<LocalDate> = emptySet(),
    val exporting: Boolean = false,
    val savedPdf: Uri? = null
)

sealed interface UiEvent {
    data class Deleted(val expense: ExpenseEntity) : UiEvent
    data class Message(val text: String) : UiEvent
}

private data class Form(
    val today: LocalDate = LocalDate.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val amountText: String = "",
    val note: String = "",
    val amountError: String? = null,
    val expandedMonths: Set<YearMonth> = emptySet(),
    val expandedDays: Set<LocalDate> = emptySet(),
    val exporting: Boolean = false,
    val savedPdf: Uri? = null
)

class ExpenseViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = ExpenseRepository(ExpenseDatabase.get(app))
    private val form = MutableStateFlow(Form())
    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<UiState> = combine(repo.observeExpenses(), form) { expenses, f ->
        val dayEpoch = f.selectedDate.toEpochDay()
        val dayItems = expenses.filter { it.dateEpochDay == dayEpoch }
        val months = expenses
            .groupBy { YearMonth.from(LocalDate.ofEpochDay(it.dateEpochDay)) }
            .entries
            .sortedByDescending { it.key }
            .map { (month, list) ->
                MonthGroup(
                    month = month,
                    total = list.sumOf { it.amountMinor },
                    days = list.groupBy { it.dateEpochDay }
                        .entries
                        .sortedByDescending { it.key }
                        .map { (day, items) ->
                            DayGroup(LocalDate.ofEpochDay(day), items.sumOf { it.amountMinor }, items)
                        }
                )
            }
        UiState(
            today = f.today,
            selectedDate = f.selectedDate,
            amountText = f.amountText,
            note = f.note,
            amountError = f.amountError,
            dayExpenses = dayItems,
            dayTotal = dayItems.sumOf { it.amountMinor },
            months = months,
            totalAll = expenses.sumOf { it.amountMinor },
            expenseCount = expenses.size,
            expandedMonths = f.expandedMonths,
            expandedDays = f.expandedDays,
            exporting = f.exporting,
            savedPdf = f.savedPdf
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    init {
        // Keeps "today" correct if the app stays open past midnight.
        viewModelScope.launch {
            while (true) {
                refresh()
                delay(60_000)
            }
        }
    }

    fun refresh() {
        val now = LocalDate.now()
        form.update { f ->
            if (f.today == now) f else f.copy(
                today = now,
                selectedDate = if (f.selectedDate == f.today) now else f.selectedDate
            )
        }
    }

    // ---- form ----
    fun onAmountChange(text: String) {
        if (Fmt.isValidAmountInput(text)) form.update { it.copy(amountText = text, amountError = null) }
    }

    fun onNoteChange(text: String) = form.update { it.copy(note = text.take(100)) }

    fun onDateSelected(date: LocalDate) = form.update { it.copy(selectedDate = date) }

    fun goToToday() = form.update { it.copy(selectedDate = it.today) }

    fun addExpense() {
        val f = form.value
        if (f.amountText.isBlank()) {
            form.update { it.copy(amountError = "Enter an amount") }
            return
        }
        val minor = Fmt.parseAmountToMinor(f.amountText)
        if (minor == null) {
            form.update { it.copy(amountError = "Enter a number greater than 0") }
            return
        }
        viewModelScope.launch {
            repo.add(minor, f.note.trim(), f.selectedDate)
            form.update { it.copy(amountText = "", note = "", amountError = null) }
            _events.send(UiEvent.Message("Expense added"))
        }
    }

    fun updateExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repo.update(expense)
            _events.send(UiEvent.Message("Expense updated"))
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repo.delete(expense)
            _events.send(UiEvent.Deleted(expense))
        }
    }

    fun undoDelete(expense: ExpenseEntity) {
        viewModelScope.launch { repo.restore(expense) }
    }

    fun deleteMonth(month: YearMonth) {
        viewModelScope.launch {
            val n = repo.deleteMonth(month)
            _events.send(UiEvent.Message("Deleted $n expense(s) from ${month.format(Fmt.monthYear)}"))
        }
    }

    fun deleteAll() {
        viewModelScope.launch {
            val n = repo.deleteAll()
            _events.send(UiEvent.Message("Deleted all $n expense(s)"))
        }
    }

    // ---- drill-down ----
    fun toggleMonth(month: YearMonth) = form.update {
        it.copy(expandedMonths = it.expandedMonths.toggle(month))
    }

    fun toggleDay(day: LocalDate) = form.update {
        it.copy(expandedDays = it.expandedDays.toggle(day))
    }

    private fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item

    // ---- PDF ----
    fun exportMonth(month: YearMonth) = runExport(
        title = "Expense Report - ${month.format(Fmt.monthYear)}",
        fileName = "Expenses_$month.pdf"
    ) { repo.getMonth(month) }

    fun exportAll() = runExport(
        title = "All Expenses",
        fileName = "Expenses_All_${LocalDate.now()}.pdf"
    ) { repo.getAll() }

    private fun runExport(title: String, fileName: String, load: suspend () -> List<ExpenseEntity>) {
        if (form.value.exporting) return
        viewModelScope.launch {
            form.update { it.copy(exporting = true) }
            try {
                val rows = load()
                if (rows.isEmpty()) {
                    _events.send(UiEvent.Message("Nothing to export"))
                } else {
                    val uri = withContext(Dispatchers.IO) {
                        PdfExporter.export(getApplication(), title, fileName, rows)
                    }
                    form.update { it.copy(savedPdf = uri) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(UiEvent.Message("Could not create PDF: ${e.message}"))
            } finally {
                form.update { it.copy(exporting = false) }
            }
        }
    }

    fun dismissSavedPdf() = form.update { it.copy(savedPdf = null) }
}
