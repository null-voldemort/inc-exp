package com.example.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.time.DateRangeResult
import com.example.core.time.DhakaTime
import com.example.data.model.FundSource
import com.example.data.model.PeriodLock
import com.example.data.model.PeriodSummaryResponse
import com.example.data.repository.DashboardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class TimeframeMode(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly"),
    CUSTOM("Custom"),
}

data class DashboardUiState(
    val mode: TimeframeMode = TimeframeMode.MONTHLY,
    val anchorDate: String = DhakaTime.today(),
    val anchorMonth: String = DhakaTime.currentMonth(),
    val anchorYear: Int = DhakaTime.currentMonth().substring(0, 4).toIntOrNull() ?: 2026,
    val customFrom: String = DhakaTime.today(),
    val customTo: String = DhakaTime.today(),
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val summary: PeriodSummaryResponse? = null,
    val fundSources: List<FundSource> = emptyList(),
    val locks: List<PeriodLock> = emptyList(),
    val isFromCache: Boolean = false,
    val lastSyncedEpochMs: Long = 0L,
) {
    fun computedRange(): DateRangeResult = when (mode) {
        TimeframeMode.DAILY -> DateRangeResult(anchorDate, anchorDate, DhakaTime.formatShortDate(anchorDate))
        TimeframeMode.WEEKLY -> DhakaTime.weekRangeOf(anchorDate)
        TimeframeMode.MONTHLY -> DhakaTime.monthRangeOf(anchorMonth)
        TimeframeMode.YEARLY -> DhakaTime.yearRangeOf(anchorYear)
        TimeframeMode.CUSTOM -> {
            val from = customFrom.ifBlank { anchorDate }
            val to = if (customTo >= from) customTo else from
            DateRangeResult(from, to, "${DhakaTime.formatShortDate(from)} – ${DhakaTime.formatShortDate(to)}")
        }
    }

    val isCurrentRangeLocked: Boolean
        get() {
            val monthKey = computedRange().from.take(7)
            return locks.any { it.periodKey == monthKey }
        }
}

class DashboardViewModel(
    private val repository: DashboardRepository,
    private val onLastSyncUpdated: (Long) -> Unit = {},
) : ViewModel() {

    private val _state = MutableStateFlow(DashboardUiState())
    val state: StateFlow<DashboardUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun selectMode(mode: TimeframeMode) {
        if (_state.value.mode == mode) return
        _state.value = _state.value.copy(mode = mode)
        refresh()
    }

    fun stepPeriod(delta: Int) {
        val cur = _state.value
        val next = when (cur.mode) {
            TimeframeMode.DAILY -> cur.copy(anchorDate = DhakaTime.addDays(cur.anchorDate, delta.toLong()))
            TimeframeMode.WEEKLY -> cur.copy(anchorDate = DhakaTime.addDays(cur.anchorDate, delta * 7L))
            TimeframeMode.MONTHLY -> cur.copy(anchorMonth = DhakaTime.shiftMonthKey(cur.anchorMonth, delta.toLong()))
            TimeframeMode.YEARLY -> cur.copy(anchorYear = (cur.anchorYear + delta).coerceIn(2000, 2100))
            TimeframeMode.CUSTOM -> cur
        }
        _state.value = next
        refresh()
    }

    fun setCustomRange(from: String, to: String) {
        if (!DhakaTime.isValidIsoDate(from) || !DhakaTime.isValidIsoDate(to)) {
            _state.value = _state.value.copy(error = "Use valid YYYY-MM-DD dates.")
            return
        }
        val orderedTo = if (to >= from) to else from
        _state.value = _state.value.copy(
            mode = TimeframeMode.CUSTOM,
            customFrom = from,
            customTo = orderedTo,
            error = null,
        )
        refresh()
    }

    fun refresh(isPullToRefresh: Boolean = false) {
        val range = _state.value.computedRange()
        viewModelScope.launch {
            _state.value = _state.value.copy(
                loading = _state.value.summary == null && !isPullToRefresh,
                refreshing = isPullToRefresh,
                error = null,
            )
            repository.loadDashboard(range.from, range.to, range.label).fold(
                onSuccess = { bundle ->
                    val now = System.currentTimeMillis()
                    onLastSyncUpdated(now)
                    _state.value = _state.value.copy(
                        loading = false,
                        refreshing = false,
                        error = null,
                        summary = bundle.summary,
                        fundSources = bundle.fundSources,
                        locks = bundle.locks,
                        isFromCache = bundle.fromCache,
                        lastSyncedEpochMs = now,
                    )
                },
                onFailure = { t ->
                    _state.value = _state.value.copy(
                        loading = false,
                        refreshing = false,
                        error = t.message ?: "Could not load dashboard.",
                    )
                },
            )
        }
    }

    class Factory(
        private val repository: DashboardRepository,
        private val onLastSyncUpdated: (Long) -> Unit = {},
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(repository, onLastSyncUpdated) as T
        }
    }
}
