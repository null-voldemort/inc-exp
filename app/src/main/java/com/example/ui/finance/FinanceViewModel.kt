package com.example.ui.finance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.time.DhakaTime
import com.example.data.model.DepartmentRecord
import com.example.data.model.EmployeeAdvance
import com.example.data.model.EmployeeLoan
import com.example.data.model.PaymentSlip
import com.example.data.model.RentItem
import com.example.data.model.RentItemUpsertRequest
import com.example.data.model.RentPayment
import com.example.data.model.SalaryPayment
import com.example.data.repository.FinanceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FinanceTab(val label: String) {
    SALARY_ADVANCES("Payroll"),
    LOANS("Staff Loans"),
    RENT("Rent"),
}

enum class LoanStatusFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    SETTLED("Settled"),
}

enum class RentCategoryFilter(val label: String) {
    ALL("All Categories"),
    REGULAR("Regular Rent Only"),
    URGENT("Urgent Rent Only"),
}

enum class RentPaymentStatusFilter(val label: String) {
    ALL("All Statuses"),
    UNPAID("Unpaid / Partial"),
    PAID("Paid"),
}

data class FinanceUiState(
    val selectedTab: FinanceTab = FinanceTab.SALARY_ADVANCES,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val salaryMonthKey: String = DhakaTime.currentMonth(),
    val salaries: List<SalaryPayment> = emptyList(),
    val advances: List<EmployeeAdvance> = emptyList(),
    val loans: List<EmployeeLoan> = emptyList(),
    val loanFilter: LoanStatusFilter = LoanStatusFilter.ALL,
    val loanSearch: String = "",
    val rentMonthKey: String = DhakaTime.currentMonth(),
    val rentCategoryFilter: RentCategoryFilter = RentCategoryFilter.ALL,
    val rentStatusFilter: RentPaymentStatusFilter = RentPaymentStatusFilter.ALL,
    val rentSearch: String = "",
    val rentItems: List<RentItem> = emptyList(),
    val rentPayments: List<RentPayment> = emptyList(),
    val departments: List<DepartmentRecord> = emptyList(),
    val slipLoading: Boolean = false,
    val activeSlip: PaymentSlip? = null,
    val slipError: String? = null,
    val rentItemBusy: Boolean = false,
) {
    val filteredLoans: List<EmployeeLoan>
        get() {
            val q = loanSearch.trim().lowercase()
            return loans.filter { loan ->
                when (loanFilter) {
                    LoanStatusFilter.ACTIVE -> if (loan.status != "active") return@filter false
                    LoanStatusFilter.SETTLED -> if (loan.status != "settled") return@filter false
                    LoanStatusFilter.ALL -> Unit
                }
                if (q.isEmpty()) return@filter true
                listOfNotNull(loan.loanNo, loan.employeeName, loan.purpose, loan.head, loan.referenceNo, loan.linkedVoucherNo)
                    .any { it.contains(q, ignoreCase = true) }
            }
        }

    val filteredRentItems: List<RentItem>
        get() {
            val q = rentSearch.trim().lowercase()
            val paymentsByItem = rentPayments.filter { it.monthKey == rentMonthKey }.groupBy { it.rentItemId }
            return rentItems.filter { item ->
                val monthPayments = paymentsByItem[item.id].orEmpty()
                if (!item.active && monthPayments.isEmpty()) return@filter false
                when (rentCategoryFilter) {
                    RentCategoryFilter.REGULAR -> if (item.category != "regular") return@filter false
                    RentCategoryFilter.URGENT -> if (item.category != "urgent") return@filter false
                    RentCategoryFilter.ALL -> Unit
                }
                val paidPaisa = monthPayments.sumOf { it.amountPaisa }
                val scheduledPaisa = item.monthlyAmountPaisa + item.urgentAmountPaisa
                val isPaid = paidPaisa > 0L && (scheduledPaisa == 0L || paidPaisa >= scheduledPaisa)
                when (rentStatusFilter) {
                    RentPaymentStatusFilter.PAID -> if (!isPaid) return@filter false
                    RentPaymentStatusFilter.UNPAID -> if (isPaid) return@filter false
                    RentPaymentStatusFilter.ALL -> Unit
                }
                if (q.isEmpty()) return@filter true
                listOfNotNull(item.name, item.department, item.notes, item.sl.toString())
                    .any { it.contains(q, ignoreCase = true) }
            }
        }
}

class FinanceViewModel(
    private val repository: FinanceRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FinanceUiState())
    val uiState: StateFlow<FinanceUiState> = _uiState.asStateFlow()

    fun selectTab(tab: FinanceTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun refresh(isPullToRefresh: Boolean = false) {
        viewModelScope.launch {
            val state = _uiState.value
            _uiState.update {
                it.copy(
                    loading = !isPullToRefresh && it.salaries.isEmpty() && it.loans.isEmpty() && it.rentItems.isEmpty(),
                    refreshing = isPullToRefresh,
                    error = null,
                )
            }
            repository.loadSnapshot(state.salaryMonthKey, state.rentMonthKey).fold(
                onSuccess = { snap ->
                    _uiState.update {
                        it.copy(
                            loading = false,
                            refreshing = false,
                            salaries = snap.salaries,
                            advances = snap.advances,
                            loans = snap.loans,
                            rentItems = snap.rentItems,
                            rentPayments = snap.rentPayments,
                            departments = snap.departments,
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(loading = false, refreshing = false, error = err.message) }
                },
            )
        }
    }

    fun stepSalaryMonth(deltaMonths: Int) {
        val next = DhakaTime.shiftMonthKey(_uiState.value.salaryMonthKey, deltaMonths.toLong())
        _uiState.update { it.copy(salaryMonthKey = next, loading = true, error = null) }
        viewModelScope.launch {
            repository.loadSalariesForMonth(next).fold(
                onSuccess = { list ->
                    _uiState.update { it.copy(loading = false, salaries = list) }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(loading = false, error = err.message) }
                },
            )
        }
    }

    fun stepRentMonth(deltaMonths: Int) {
        val next = DhakaTime.shiftMonthKey(_uiState.value.rentMonthKey, deltaMonths.toLong())
        _uiState.update { it.copy(rentMonthKey = next, loading = true, error = null) }
        viewModelScope.launch {
            repository.loadRentPaymentsForMonth(next).fold(
                onSuccess = { list ->
                    _uiState.update { it.copy(loading = false, rentPayments = list) }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(loading = false, error = err.message) }
                },
            )
        }
    }

    fun setLoanFilter(filter: LoanStatusFilter) {
        _uiState.update { it.copy(loanFilter = filter) }
    }

    fun setLoanSearch(query: String) {
        _uiState.update { it.copy(loanSearch = query) }
    }

    fun setRentCategoryFilter(filter: RentCategoryFilter) {
        _uiState.update { it.copy(rentCategoryFilter = filter) }
    }

    fun setRentStatusFilter(filter: RentPaymentStatusFilter) {
        _uiState.update { it.copy(rentStatusFilter = filter) }
    }

    fun setRentSearch(query: String) {
        _uiState.update { it.copy(rentSearch = query) }
    }

    fun openPaymentSlip(salaryId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(slipLoading = true, activeSlip = null, slipError = null) }
            repository.getPaymentSlip(salaryId).fold(
                onSuccess = { slip ->
                    _uiState.update { it.copy(slipLoading = false, activeSlip = slip) }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(slipLoading = false, slipError = err.message) }
                },
            )
        }
    }

    fun dismissPaymentSlip() {
        _uiState.update { it.copy(slipLoading = false, activeSlip = null, slipError = null) }
    }

    fun saveRentItem(
        editingId: String?,
        req: RentItemUpsertRequest,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(rentItemBusy = true, error = null, message = null) }
            val res = if (editingId == null) {
                repository.createRentItem(req)
            } else {
                repository.updateRentItem(editingId, req)
            }
            res.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            rentItemBusy = false,
                            message = if (editingId == null) "Rent item added." else "Rent item updated.",
                        )
                    }
                    refresh(isPullToRefresh = false)
                    onDone()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(rentItemBusy = false, error = err.message) }
                },
            )
        }
    }

    fun deleteRentItem(id: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(rentItemBusy = true, error = null, message = null) }
            repository.deleteRentItem(id).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(rentItemBusy = false, message = "Rent item deleted.")
                    }
                    refresh(isPullToRefresh = false)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(rentItemBusy = false, error = err.message) }
                },
            )
        }
    }

    class Factory(private val repository: FinanceRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FinanceViewModel(repository) as T
        }
    }
}
