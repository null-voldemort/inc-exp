package com.example.ui.statement

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.PeriodLock
import com.example.data.model.PeriodSummaryResponse
import com.example.data.model.LockPeriodRequest
import com.example.data.model.UnlockPeriodRequest
import com.example.data.repository.LedgerFilterParams
import com.example.data.repository.TransactionsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth
import java.time.LocalDate
import java.io.OutputStream
import com.example.core.time.DateRangeResult
import com.example.core.time.DhakaTime

data class StatementUiState(
    val month: String = DhakaTime.currentMonth(),
    val from: String = DhakaTime.monthRangeOf(DhakaTime.currentMonth()).from,
    val to: String = DhakaTime.monthRangeOf(DhakaTime.currentMonth()).to,
    val rangeLabel: String = DhakaTime.monthRangeOf(DhakaTime.currentMonth()).label,
    val summary: PeriodSummaryResponse? = null,
    val locks: List<PeriodLock> = emptyList(),
    val loading: Boolean = false,
    val locking: Boolean = false,
    val unlocking: Boolean = false,
    val exporting: Boolean = false,
    val exportProgress: Int = 0,
    val error: String? = null,
    val message: String? = null,
)

class StatementViewModel(private val api: com.example.data.remote.LedgerApi, private val transactionsRepository: TransactionsRepository) : ViewModel() {
    private val _state = MutableStateFlow(StatementUiState())
    val state: StateFlow<StatementUiState> = _state.asStateFlow()
    private var refreshJob: Job? = null

    fun stepMonth(delta: Long) {
        if (_state.value.month.isBlank()) return
        val next = runCatching { YearMonth.parse(_state.value.month).plusMonths(delta).toString() }.getOrDefault(_state.value.month)
        val range = DhakaTime.monthRangeOf(next)
        _state.value = _state.value.copy(month = next, from = range.from, to = range.to, rangeLabel = range.label, summary = null)
        refresh()
    }

    fun refresh() {
        val month = _state.value.month
        val from = _state.value.from
        val to = _state.value.to
        val label = _state.value.rangeLabel
        if (!DhakaTime.isValidIsoDate(from) || !DhakaTime.isValidIsoDate(to) || from > to) {
            _state.value = _state.value.copy(error = "Enter a valid date range. Start date must be on or before end date.", loading = false)
            return
        }
        // Cancel any in-flight load so a slower, older response cannot overwrite the newer range.
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            try {
                val summary = api.getPeriodSummary(from, to, label)
                _state.value = _state.value.copy(summary = summary, loading = false)
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                _state.value = _state.value.copy(loading = false, error = t.message ?: "Could not load statement.")
            }
            try {
                val locks = api.getLocks()
                _state.value = _state.value.copy(locks = locks)
            } catch (c: CancellationException) {
                throw c
            } catch (_: Throwable) {
            }
        }
    }


    fun editRange(from: String, to: String) {
        refreshJob?.cancel()
        // Do not leave the previous range's summary visible while the user is editing a new one.
        _state.value = _state.value.copy(
            from = from,
            to = to,
            month = "",
            rangeLabel = "Custom range",
            summary = null,
            loading = false,
            error = null,
            message = null,
        )
    }

    fun setRange(from: String, to: String, label: String = "Custom range") {
        val monthKey = runCatching { YearMonth.parse(from.take(7)) }.getOrNull()
        val fullMonth = monthKey?.let { DhakaTime.monthRangeOf(it.toString()) }
        val isMonth = fullMonth != null && fullMonth.from == from && fullMonth.to == to
        _state.value = _state.value.copy(
            from = from, to = to, rangeLabel = if (isMonth) fullMonth!!.label else label,
            month = if (isMonth) monthKey.toString() else "",
            summary = null, error = null, message = null,
        )
        refresh()
    }

    fun applyPreset(preset: String) {
        val today = LocalDate.parse(DhakaTime.today())
        val range = when (preset) {
            "today" -> DateRangeResult(today.toString(), today.toString(), "Today")
            "yesterday" -> { val d = today.minusDays(1).toString(); DateRangeResult(d, d, "Yesterday") }
            "week" -> DhakaTime.weekRangeOf(today.toString())
            "month" -> DhakaTime.monthRangeOf(YearMonth.from(today).toString())
            "last" -> DhakaTime.monthRangeOf(YearMonth.from(today).minusMonths(1).toString())
            "year" -> DhakaTime.yearRangeOf(today.year)
            else -> return
        }
        setRange(range.from, range.to, range.label)
    }

    fun export(format: String, label: String, output: OutputStream) {
        val current = _state.value
        viewModelScope.launch {
            _state.value = _state.value.copy(exporting = true, error = null, message = null)
            if (format == "pdf") {
                val summary = current.summary
                if (summary == null) {
                    _state.value = _state.value.copy(exporting = false, error = "Load the statement before exporting PDF.")
                } else {
                    runCatching {
                        val params = LedgerFilterParams(from = current.from, to = current.to, sort = "oldest")
                        val firstPage = transactionsRepository.loadPage(params, limit = 100).getOrThrow()
                        val totalCount = firstPage.totalCount
                        require(totalCount <= 5_000L) {
                            "This period contains $totalCount transactions. PDF is limited to 5,000 rows to protect device memory; use the streamed Excel or CSV export for this large period."
                        }
                        val expected = totalCount.toInt()
                        check(expected == summary.periodTransactionCount) {
                            "The statement changed while the export was starting. Refresh the statement and try again."
                        }
                        val rows = ArrayList<com.example.data.model.LedgerTransaction>(expected.coerceAtLeast(firstPage.items.size))
                        rows.addAll(firstPage.items)
                        _state.value = _state.value.copy(exportProgress = rows.size)
                        var cursor = firstPage.nextCursor
                        var hasMore = firstPage.hasMore
                        var guard = 0
                        while (hasMore) {
                            check(!cursor.isNullOrBlank()) { "The server did not return the next transaction cursor." }
                            val next = transactionsRepository.loadPage(params, cursor = cursor, limit = 100).getOrThrow()
                            rows.addAll(next.items)
                            _state.value = _state.value.copy(exportProgress = rows.size)
                            cursor = next.nextCursor
                            hasMore = next.hasMore
                            guard++
                            check(guard <= 50) { "PDF export exceeded its safe page limit. Use Excel or CSV for this period." }
                        }
                        check(rows.size == expected) { "The PDF export loaded ${rows.size} of $expected transactions. Please retry or use Excel/CSV." }
                        // The summary and paginated ledger are separate API reads. Validate both
                        // count and paisa totals so an edit during export cannot create a false PDF.
                        StatementPdfExporter.validate(summary, rows)
                        withContext(Dispatchers.IO) {
                            StatementPdfExporter.write(summary, current.locks.firstOrNull { it.periodKey == current.month && current.month.isNotBlank() }, rows, output)
                        }
                    }.onSuccess { _state.value = _state.value.copy(exporting = false, exportProgress = 0, message = "PDF statement saved with ${current.summary?.periodTransactionCount ?: 0} itemized transactions.") }
                        .onFailure { t -> _state.value = _state.value.copy(exporting = false, exportProgress = 0, error = t.message ?: "PDF export failed.") }
                }
                runCatching { output.close() }
                return@launch
            }
            val exportFormat = if (format == "csv") "csv" else "statement_xlsx"
            transactionsRepository.exportToStream(
                LedgerFilterParams(from = current.from, to = current.to, sort = "oldest"),
                exportFormat, label, output,
            ).fold(
                onSuccess = { _state.value = _state.value.copy(exporting = false, message = "Statement export saved.") },
                onFailure = { t -> _state.value = _state.value.copy(exporting = false, error = t.message ?: "Statement export failed.") },
            )
            runCatching { output.close() }
        }
    }

    fun lockMonth() {
        val month = _state.value.month
        if (month.isBlank()) return
        val summary = _state.value.summary ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(locking = true, error = null, message = null)
            runCatching { api.lockPeriod(LockPeriodRequest(month, "Signed off monthly statement for ${summary.label}")) }
                .onSuccess { lock ->
                    val updatedLocks = _state.value.locks.filterNot { it.periodKey == month }.toMutableList()
                    updatedLocks.add(lock)
                    _state.value = _state.value.copy(
                        locking = false,
                        message = "${lock.label.ifBlank { summary.label }} locked.",
                        locks = updatedLocks,
                    )
                }
                .onFailure { t -> _state.value = _state.value.copy(locking = false, error = t.message ?: "Could not lock period.") }
        }
    }


    fun unlockMonth(reason: String, password: String) {
        val month = _state.value.month
        if (month.isBlank() || reason.isBlank() || password.isBlank()) return
        viewModelScope.launch {
            _state.value = _state.value.copy(unlocking = true, error = null, message = null)
            runCatching { api.unlockPeriod(month, UnlockPeriodRequest(reason.trim(), password)) }
                .onSuccess {
                    _state.value = _state.value.copy(
                        unlocking = false,
                        locks = _state.value.locks.filterNot { it.periodKey == month },
                        message = "${month} unlocked. The action was recorded in the audit history.",
                    )
                }
                .onFailure { t -> _state.value = _state.value.copy(unlocking = false, error = t.message ?: "Could not unlock period.") }
        }
    }

    class Factory(private val api: com.example.data.remote.LedgerApi, private val transactionsRepository: TransactionsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = StatementViewModel(api, transactionsRepository) as T
    }
}
