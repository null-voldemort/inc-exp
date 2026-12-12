package com.example.ui.employees

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.Employee
import com.example.data.model.EmployeeAdvance
import com.example.data.model.EmployeeLoan
import com.example.data.model.SalaryPayment
import com.example.data.model.LedgerTransaction
import com.example.data.model.EmployeeDocument
import com.example.data.model.EmployeeDocumentUploadRequest
import com.example.data.model.EmployeeSpendStat
import com.example.data.model.EmployeeUpsertRequest
import com.example.data.repository.EmployeesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class EmployeeStatusFilter(val label: String) {
    ACTIVE("Active"),
    ALL("All"),
    INACTIVE("Inactive"),
}

data class EmployeesUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val employees: List<Employee> = emptyList(),
    val statsById: Map<String, EmployeeSpendStat> = emptyMap(),
    val activePeriodIds: Set<String> = emptySet(),
    val search: String = "",
    val statusFilter: EmployeeStatusFilter = EmployeeStatusFilter.ACTIVE,
    val branchFilter: String = "all",
    val savingEmployee: Boolean = false,
) {
    val branches: List<String>
        get() = employees.map { it.branch.trim() }.filter { it.isNotEmpty() }.distinct().sorted()

    val filteredEmployees: List<Employee>
        get() {
            val q = search.trim().lowercase()
            return employees.filter { emp ->
                when (statusFilter) {
                    EmployeeStatusFilter.ACTIVE -> if (!emp.active) return@filter false
                    EmployeeStatusFilter.INACTIVE -> if (emp.active) return@filter false
                    EmployeeStatusFilter.ALL -> Unit
                }
                if (branchFilter != "all" && !emp.branch.equals(branchFilter, ignoreCase = true)) {
                    return@filter false
                }
                if (q.isEmpty()) return@filter true
                listOf(emp.name, emp.code, emp.role, emp.department, emp.branch, emp.phone)
                    .any { it.contains(q, ignoreCase = true) }
            }
        }
}

data class EmployeeProfileUiState(
    val loading: Boolean = false,
    val employee: Employee? = null,
    val documents: List<EmployeeDocument> = emptyList(),
    val transactions: List<LedgerTransaction> = emptyList(),
    val transactionNextCursor: String? = null,
    val transactionHasMore: Boolean = false,
    val salaries: List<SalaryPayment> = emptyList(),
    val loans: List<EmployeeLoan> = emptyList(),
    val advances: List<EmployeeAdvance> = emptyList(),
    val activityLoading: Boolean = false,
    val docFilter: String = "all",
    val uploadingDoc: Boolean = false,
    val deletingDocId: String? = null,
    val openingDocId: String? = null,
    val savingEdit: Boolean = false,
    val error: String? = null,
    val message: String? = null,
)

class EmployeesViewModel(
    private val repository: EmployeesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(EmployeesUiState())
    val uiState: StateFlow<EmployeesUiState> = _uiState.asStateFlow()

    private val _profileState = MutableStateFlow(EmployeeProfileUiState())
    val profileState: StateFlow<EmployeeProfileUiState> = _profileState.asStateFlow()

    fun refresh(isPullToRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    loading = it.employees.isEmpty() && !isPullToRefresh,
                    refreshing = isPullToRefresh,
                    error = null,
                )
            }
            repository.loadDirectory().fold(
                onSuccess = { snap ->
                    _uiState.update {
                        it.copy(
                            loading = false,
                            refreshing = false,
                            employees = snap.employees,
                            statsById = snap.stats.associateBy { st -> st.employee.id },
                            activePeriodIds = snap.activePeriodEmployeeIds,
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(loading = false, refreshing = false, error = err.message)
                    }
                },
            )
        }
    }

    fun setSearch(query: String) {
        _uiState.update { it.copy(search = query) }
    }

    fun setStatusFilter(filter: EmployeeStatusFilter) {
        _uiState.update { it.copy(statusFilter = filter) }
    }

    fun setBranchFilter(branch: String) {
        _uiState.update { it.copy(branchFilter = branch) }
    }

    fun clearDirectoryMessages() {
        _uiState.update { it.copy(error = null, message = null) }
    }

    fun openEmployeeProfile(employeeId: String) {
        viewModelScope.launch {
            val cached = _uiState.value.employees.firstOrNull { it.id == employeeId }
            _profileState.value = EmployeeProfileUiState(
                loading = true,
                employee = cached,
                activityLoading = true,
            )
            repository.loadEmployeeDetail(employeeId).fold(
                onSuccess = { snap ->
                    _profileState.update {
                        it.copy(
                            loading = false,
                            employee = snap.employee,
                            documents = snap.documents,
                        )
                    }
                    repository.loadEmployeeActivity(employeeId).fold(
                        onSuccess = { activity -> _profileState.update { it.copy(
                            activityLoading = false,
                            transactions = activity.transactionPage.items,
                            transactionNextCursor = activity.transactionPage.nextCursor,
                            transactionHasMore = activity.transactionPage.hasMore,
                            salaries = activity.salaries,
                            loans = activity.loans,
                            advances = activity.advances,
                        ) } },
                        onFailure = { err -> _profileState.update { it.copy(activityLoading = false, error = it.error ?: err.message) } },
                    )
                },
                onFailure = { err ->
                    _profileState.update {
                        it.copy(loading = false, activityLoading = false, error = err.message ?: "Failed to load profile.")
                    }
                },
            )
        }
    }

    fun loadMoreEmployeeTransactions() {
        val current = _profileState.value
        val employeeId = current.employee?.id ?: return
        val cursor = current.transactionNextCursor ?: return
        if (!current.transactionHasMore || current.activityLoading) return
        viewModelScope.launch {
            _profileState.update { it.copy(activityLoading = true, error = null) }
            repository.loadMoreEmployeeTransactions(employeeId, cursor).fold(
                onSuccess = { page ->
                    _profileState.update { state -> state.copy(
                        activityLoading = false,
                        transactions = (state.transactions + page.items).distinctBy { it.id },
                        transactionNextCursor = page.nextCursor,
                        transactionHasMore = page.hasMore,
                    ) }
                },
                onFailure = { err -> _profileState.update { it.copy(activityLoading = false, error = err.message) } },
            )
        }
    }

    fun setDocFilter(category: String) {
        _profileState.update { it.copy(docFilter = category) }
    }

    fun saveEmployee(editingId: String?, req: EmployeeUpsertRequest, onDone: (Employee) -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(savingEmployee = true, error = null, message = null) }
            if (editingId != null) {
                _profileState.update { it.copy(savingEdit = true, error = null, message = null) }
            }
            val result = if (editingId == null) {
                repository.createEmployee(req)
            } else {
                repository.updateEmployee(editingId, req)
            }
            result.fold(
                onSuccess = { saved ->
                    val label = if (editingId == null) "Employee added." else "Employee updated."
                    _uiState.update { it.copy(savingEmployee = false, message = label) }
                    _profileState.update { state ->
                        state.copy(
                            savingEdit = false,
                            employee = if (state.employee?.id == saved.id) saved else state.employee,
                            message = if (editingId != null) label else state.message,
                        )
                    }
                    refresh(isPullToRefresh = false)
                    onDone(saved)
                },
                onFailure = { err ->
                    _uiState.update { it.copy(savingEmployee = false, error = err.message) }
                    _profileState.update { it.copy(savingEdit = false, error = err.message) }
                },
            )
        }
    }

    fun uploadDocument(
        employeeId: String,
        req: EmployeeDocumentUploadRequest,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _profileState.update { it.copy(uploadingDoc = true, error = null, message = null) }
            repository.uploadDocument(employeeId, req).fold(
                onSuccess = { doc ->
                    _profileState.update { state ->
                        state.copy(
                            uploadingDoc = false,
                            documents = listOf(doc) + state.documents,
                            message = "Document added to vault.",
                        )
                    }
                    refresh(isPullToRefresh = false)
                    onSuccess()
                },
                onFailure = { err ->
                    _profileState.update { it.copy(uploadingDoc = false, error = err.message) }
                },
            )
        }
    }

    fun deleteDocument(employeeId: String, docId: String) {
        viewModelScope.launch {
            _profileState.update { it.copy(deletingDocId = docId, error = null, message = null) }
            repository.deleteDocument(employeeId, docId).fold(
                onSuccess = {
                    _profileState.update { state ->
                        state.copy(
                            deletingDocId = null,
                            documents = state.documents.filterNot { it.id == docId },
                            message = "Document removed.",
                        )
                    }
                    refresh(isPullToRefresh = false)
                },
                onFailure = { err ->
                    _profileState.update { it.copy(deletingDocId = null, error = err.message) }
                },
            )
        }
    }

    suspend fun downloadDocument(employeeId: String, docId: String): Result<Pair<String, ByteArray>> {
        _profileState.update { it.copy(openingDocId = docId, error = null) }
        val res = repository.downloadDocumentBytes(employeeId, docId)
        _profileState.update { state ->
            state.copy(
                openingDocId = null,
                error = res.exceptionOrNull()?.message ?: state.error,
            )
        }
        return res
    }

    class Factory(private val repository: EmployeesRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return EmployeesViewModel(repository) as T
        }
    }
}
