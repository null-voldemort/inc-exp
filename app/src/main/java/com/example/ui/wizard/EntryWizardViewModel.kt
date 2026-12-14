package com.example.ui.wizard

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.media.MediaTarget
import com.example.core.media.ReceiptMediaHelper
import com.example.core.money.Money
import com.example.core.network.ApiErrorParser
import com.example.core.time.DhakaTime
import com.example.data.model.LedgerTransaction
import com.example.data.model.ExpenseReturnCandidate
import com.example.data.model.ExpenseWorkflowStep
import com.example.data.model.WorkflowEntryRequest
import com.example.data.model.ReceiptUpload
import com.example.data.model.EmployeePayrollSummary
import com.example.domain.wizard.WorkflowEntryMasterData
import com.example.domain.wizard.WorkflowEntryUiState
import com.example.domain.wizard.WorkflowEntryResolver
import com.example.domain.wizard.WorkflowLineAnswer
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.JsonPrimitive
import com.example.data.remote.LedgerApi
import com.example.domain.wizard.EntryWizardUiState
import com.example.domain.wizard.WizardMasterData
import com.example.domain.wizard.WizardStepId
import com.example.domain.wizard.WizardStepResolver
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.io.File

class EntryWizardViewModel(
    private val api: LedgerApi,
    private val todayProvider: () -> String = { DhakaTime.today() },
) : ViewModel() {

    private val _masterData = MutableStateFlow(WizardMasterData())
    val masterData: StateFlow<WizardMasterData> = _masterData.asStateFlow()

    private val _state = MutableStateFlow(EntryWizardUiState(txDate = todayProvider()))
    val state: StateFlow<EntryWizardUiState> = _state.asStateFlow()

    private val _loadingMasterData = MutableStateFlow(false)
    val loadingMasterData: StateFlow<Boolean> = _loadingMasterData.asStateFlow()

    private val _savedTransaction = MutableStateFlow<LedgerTransaction?>(null)
    val savedTransaction: StateFlow<LedgerTransaction?> = _savedTransaction.asStateFlow()

    private val _workflowMasterData = MutableStateFlow(WorkflowEntryMasterData())
    val workflowMasterData: StateFlow<WorkflowEntryMasterData> = _workflowMasterData.asStateFlow()

    private val _workflowState = MutableStateFlow(WorkflowEntryUiState(txDate = todayProvider()))
    val workflowState: StateFlow<WorkflowEntryUiState> = _workflowState.asStateFlow()

    private val _workflowLoading = MutableStateFlow(false)
    val workflowLoading: StateFlow<Boolean> = _workflowLoading.asStateFlow()

    private val _payrollSummary = MutableStateFlow<EmployeePayrollSummary?>(null)
    val payrollSummary: StateFlow<EmployeePayrollSummary?> = _payrollSummary.asStateFlow()

    private val _expenseReturnCandidates = MutableStateFlow<List<ExpenseReturnCandidate>>(emptyList())
    val expenseReturnCandidates: StateFlow<List<ExpenseReturnCandidate>> = _expenseReturnCandidates.asStateFlow()

    private val _selectedExpenseReturn = MutableStateFlow<ExpenseReturnCandidate?>(null)
    val selectedExpenseReturn: StateFlow<ExpenseReturnCandidate?> = _selectedExpenseReturn.asStateFlow()

    private val _expenseReturnSearch = MutableStateFlow("")
    val expenseReturnSearch: StateFlow<String> = _expenseReturnSearch.asStateFlow()

    private val _expenseReturnLoading = MutableStateFlow(false)
    val expenseReturnLoading: StateFlow<Boolean> = _expenseReturnLoading.asStateFlow()

    private var expenseReturnSearchJob: Job? = null

    fun applyInitialPreselection(initialKind: String?, initialHead: String?) {
        if (initialKind.isNullOrBlank()) return
        val cur = _state.value
        if (cur.kind.isNotBlank()) return
        _state.value = when (initialKind) {
            "income" -> cur.copy(
                kind = "income",
                channel = initialHead.orEmpty(),
                stepIndex = 1,
            )
            "expense" -> cur.copy(
                kind = "expense",
                department = initialHead.orEmpty(),
                stepIndex = if (!initialHead.isNullOrBlank()) 2 else 1,
            )
            else -> cur
        }
    }

    fun refreshMasterData() {
        viewModelScope.launch {
            _loadingMasterData.value = true
            try {
                coroutineScope {
                    val headsDef = async { api.getHeads() }
                    val deptsDef = async { api.getDepartments() }
                    val empsDef = async { api.getEmployees() }
                    val loansDef = async { runCatching { api.getLoans() }.getOrDefault(emptyList()) }
                    val rentsDef = async { api.getRentItems() }
                    val fundsDef = async { runCatching { api.getFundSources() }.getOrNull() }

                    val funds = fundsDef.await()
                    val available = funds?.sumOf { it.balancePaisa }
                    _masterData.value = WizardMasterData(
                        heads = headsDef.await(),
                        departments = deptsDef.await(),
                        employees = empsDef.await(),
                        loans = loansDef.await(),
                        rentItems = rentsDef.await(),
                        fundSources = funds.orEmpty(),
                        availablePaisa = available,
                    )
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                val err = ApiErrorParser.fromThrowable(t)
                _state.value = _state.value.copy(error = err.message)
            } finally {
                _loadingMasterData.value = false
            }
        }
    }

    /** Reload server-owned master data whenever the expense wizard opens or returns to foreground. */
    fun refreshWorkflowMasterData() {
        viewModelScope.launch {
            if (_workflowLoading.value) return@launch
            _workflowLoading.value = true
            try {
                coroutineScope {
                    val categories = async { api.getExpenseCategories() }
                    val departments = async { api.getDepartments() }
                    val employees = async { api.getEmployees() }
                    val areas = async { api.getExpenseAreas() }
                    val resellers = async { api.getExpenseResellers() }
                    val ictPeople = async { api.getIctPeople() }
                    val rentItems = async { api.getRentItems() }
                    val companies = async { api.getExpenseCompanies() }
                    val products = async { api.getInventoryProducts() }
                    val heads = async { api.getHeads() }
                    val funds = async { api.getFundSources() }
                    _workflowMasterData.value = WorkflowEntryMasterData(
                        categories = categories.await().filter { it.active }.sortedBy { it.sortOrder },
                        departments = departments.await(),
                        employees = employees.await(),
                        areas = areas.await(),
                        resellers = resellers.await(),
                        ictPeople = ictPeople.await(),
                        rentItems = rentItems.await(),
                        companies = companies.await(),
                        products = products.await(),
                        heads = heads.await(),
                        funds = funds.await(),
                    )
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                _workflowState.value = _workflowState.value.copy(error = ApiErrorParser.fromThrowable(t).message)
            } finally {
                _workflowLoading.value = false
            }
        }
    }

    fun selectWorkflowCategory(categoryId: String) {
        val category = _workflowMasterData.value.categories.firstOrNull { it.id == categoryId && it.active } ?: return
        _workflowState.value = WorkflowEntryUiState(
            selectedCategoryId = category.id,
            txDate = _workflowState.value.txDate.ifBlank { todayProvider() },
        )
        _payrollSummary.value = null
        _selectedExpenseReturn.value = null
        _expenseReturnCandidates.value = emptyList()
        _expenseReturnSearch.value = ""
        expenseReturnSearchJob?.cancel()
    }

    fun setWorkflowDate(date: String) {
        _workflowState.value = _workflowState.value.copy(txDate = date, error = "")
    }

    fun setWorkflowAnswer(key: String, value: String) {
        val current = _workflowState.value
        val category = _workflowMasterData.value.categories.firstOrNull { it.id == current.selectedCategoryId }
        val answers = current.answers.toMutableMap()
        answers[key] = value
        // When a parent lookup changes, invalidate all dependent child selections.
        category?.workflow?.steps?.filter { it.filterBy?.step == key }?.forEach { answers.remove(it.key) }
        val next = current.copy(answers = answers, error = "")
        _workflowState.value = next

        val employeeStep = category?.workflow?.steps?.firstOrNull { it.role == "employee" }
        val selectedEmployeeId = employeeStep?.let { answers[it.key] }.orEmpty()
        val monthStep = category?.workflow?.steps?.firstOrNull { it.role == "month" }
        val shouldReloadPayroll = employeeStep?.key == key || monthStep?.key == key
        if (shouldReloadPayroll && selectedEmployeeId.isNotBlank()) {
            val month = monthStep?.let { answers[it.key] }.orEmpty().ifBlank { current.txDate.take(7) }
            viewModelScope.launch {
                _payrollSummary.value = runCatching { api.getEmployeePayrollSummary(selectedEmployeeId, month) }.getOrNull()
            }
        } else if (selectedEmployeeId.isBlank()) {
            _payrollSummary.value = null
        }

        // Apply the built-in rent amount prefill after the selected rent type changes.
        val rentTypeStep = category?.workflow?.steps?.firstOrNull { it.role == "rentType" }
        if (rentTypeStep?.key == key) {
            val rentItemStep = category.workflow.steps.firstOrNull { it.role == "rentItem" }
            val rent = rentItemStep?.let { step -> _workflowMasterData.value.rentItems.firstOrNull { it.id == answers[step.key] } }
            val amountStep = category.workflow.steps.firstOrNull { it.kind == "amount" && it.prefill == "rentAmount" }
            if (rent != null && amountStep != null) {
                val paisa = if (value == "urgent") rent.urgentAmountPaisa else rent.monthlyAmountPaisa
                if (paisa > 0L) _workflowState.value = _workflowState.value.copy(answers = _workflowState.value.answers + (amountStep.key to Money.fromPaisa(paisa)))
            }
        }
    }

    fun setWorkflowLine(key: String, index: Int, line: WorkflowLineAnswer) {
        val current = _workflowState.value
        val rows = current.lineAnswers[key].orEmpty().toMutableList()
        if (rows.isEmpty() && index == 0) rows += WorkflowLineAnswer()
        if (index !in rows.indices) return
        rows[index] = line
        _workflowState.value = current.copy(lineAnswers = current.lineAnswers + (key to rows), error = "")
    }

    fun addWorkflowLine(key: String) {
        val current = _workflowState.value
        val rows = current.lineAnswers[key].orEmpty()
        if (rows.size >= 100) return
        _workflowState.value = current.copy(lineAnswers = current.lineAnswers + (key to (rows + WorkflowLineAnswer())))
    }

    fun removeWorkflowLine(key: String, index: Int) {
        val current = _workflowState.value
        val rows = current.lineAnswers[key].orEmpty().toMutableList()
        if (index !in rows.indices) return
        rows.removeAt(index)
        _workflowState.value = current.copy(lineAnswers = current.lineAnswers + (key to rows), error = "")
    }

    fun workflowSteps(): List<com.example.domain.wizard.ExpandedWorkflowStep> {
        val state = _workflowState.value
        val category = _workflowMasterData.value.categories.firstOrNull { it.id == state.selectedCategoryId } ?: return emptyList()
        return WorkflowEntryResolver.visibleSteps(category.workflow, state, _workflowMasterData.value)
    }

    fun workflowNext() {
        val current = _workflowState.value
        val category = _workflowMasterData.value.categories.firstOrNull { it.id == current.selectedCategoryId }
        if (category == null) {
            _workflowState.value = current.copy(error = "Choose an expense category.")
            return
        }
        val steps = WorkflowEntryResolver.visibleSteps(category.workflow, current, _workflowMasterData.value)
        if (current.stepIndex >= steps.size) return
        val error = WorkflowEntryResolver.validate(category.workflow, steps[current.stepIndex], current, _workflowMasterData.value)
        if (error != null) {
            _workflowState.value = current.copy(error = error)
            return
        }
        _workflowState.value = current.copy(stepIndex = current.stepIndex + 1, error = "")
    }

    fun workflowBack(): Boolean {
        val current = _workflowState.value
        if (current.stepIndex > 0) {
            _workflowState.value = current.copy(stepIndex = current.stepIndex - 1, error = "")
            return true
        }
        if (current.selectedCategoryId.isNotBlank()) {
            _workflowState.value = current.copy(selectedCategoryId = "", answers = emptyMap(), lineAnswers = emptyMap(), error = "")
            _payrollSummary.value = null
            return true
        }
        return false
    }

    fun submitWorkflowExpense(isOnline: Boolean) {
        val current = _workflowState.value
        if (current.busy) return
        if (!isOnline) {
            _workflowState.value = current.copy(error = "You are offline. Financial entries cannot be queued offline; reconnect to save.")
            return
        }
        val data = _workflowMasterData.value
        val category = data.categories.firstOrNull { it.id == current.selectedCategoryId && it.active }
        if (category == null) {
            _workflowState.value = current.copy(error = "This expense category is no longer active. Refresh and choose another category.")
            return
        }
        if (!DhakaTime.isValidIsoDate(current.txDate)) {
            _workflowState.value = current.copy(error = "Choose a valid transaction date (YYYY-MM-DD).")
            return
        }
        val steps = WorkflowEntryResolver.visibleSteps(category.workflow, current, data)
        for ((idx, expanded) in steps.withIndex()) {
            val issue = WorkflowEntryResolver.validate(category.workflow, expanded, current, data)
            if (issue != null) {
                _workflowState.value = current.copy(stepIndex = idx, error = issue)
                return
            }
        }
        val amountPaisa = WorkflowEntryResolver.amountPaisa(category.workflow, current, data)
        if (amountPaisa == null || amountPaisa <= 0L) {
            _workflowState.value = current.copy(error = "Enter a valid expense amount greater than ৳0.00.")
            return
        }
        val answers = WorkflowEntryResolver.normalizedAnswers(category.workflow, current, data)
        val fundStep = category.workflow.steps.firstOrNull { it.kind == "fund" }
        val fundSourceId = fundStep?.let { answers[it.key] }.orEmpty()
        if (data.funds.none { it.id == fundSourceId && it.active }) {
            _workflowState.value = current.copy(error = "Choose an active fund source.")
            return
        }
        val remarksStep = category.workflow.steps.firstOrNull { it.kind == "remarks" }
        val remarks = remarksStep?.let { answers[it.key] }.orEmpty()
        val answerJson = buildJsonObject {
            answers.forEach { (key, value) -> put(key, JsonPrimitive(value)) }
            category.workflow.steps.filter { it.kind == "lineItems" }.forEach { step ->
                val rows = current.lineAnswers[step.key].orEmpty()
                put(step.key, buildJsonArray {
                    rows.forEach { line ->
                        add(buildJsonObject {
                            put("productId", JsonPrimitive(line.productId))
                            put("quantity", JsonPrimitive(line.quantity))
                            put("unitPrice", JsonPrimitive(line.unitPrice))
                        })
                    }
                })
            }
        }
        val upload = current.receipt?.let { ReceiptUpload(name = it.name, data = it.dataUri) }
        val request = WorkflowEntryRequest(
            txDate = current.txDate,
            amount = Money.fromPaisa(amountPaisa),
            remarks = remarks,
            fundSourceId = fundSourceId,
            category = category.name,
            categoryId = category.id,
            answers = answerJson,
            receipt = upload,
        )
        viewModelScope.launch {
            _workflowState.value = current.copy(busy = true, error = "")
            try {
                val saved = api.createWorkflowExpenseEntry(request)
                _savedTransaction.value = saved
                _workflowState.value = WorkflowEntryUiState(txDate = todayProvider())
                _state.value = EntryWizardUiState(txDate = todayProvider())
                _payrollSummary.value = null
                refreshMasterData()
                refreshWorkflowMasterData()
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                _workflowState.value = _workflowState.value.copy(busy = false, error = ApiErrorParser.fromThrowable(t).message)
            }
        }
    }

    fun attachWorkflowFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            ReceiptMediaHelper.prepareFromUri(context, uri, MediaTarget.ENTRY_RECEIPT).fold(
                onSuccess = { prepared -> _workflowState.value = _workflowState.value.copy(receipt = prepared, error = "") },
                onFailure = { err -> _workflowState.value = _workflowState.value.copy(error = err.message ?: "Could not process receipt.") },
            )
        }
    }

    fun removeWorkflowReceipt() {
        _workflowState.value = _workflowState.value.copy(receipt = null, error = "")
    }

    fun selectKind(kind: String) {
        _state.value = WizardStepResolver.selectKind(_state.value, kind)
    }

    fun selectIncomeCategory(cat: String) {
        _state.value = WizardStepResolver.selectIncomeCategory(_state.value, cat)
        if (cat == "expense_return") {
            _expenseReturnSearch.value = ""
            _selectedExpenseReturn.value = null
            loadExpenseReturnCandidates("")
        } else {
            expenseReturnSearchJob?.cancel()
            _selectedExpenseReturn.value = null
            _expenseReturnCandidates.value = emptyList()
        }
    }

    fun setExpenseReturnSearch(query: String) {
        _expenseReturnSearch.value = query.take(120)
        loadExpenseReturnCandidates(_expenseReturnSearch.value, debounce = true)
    }

    fun refreshExpenseReturnCandidates() {
        loadExpenseReturnCandidates(_expenseReturnSearch.value)
    }

    private fun loadExpenseReturnCandidates(query: String, debounce: Boolean = false) {
        expenseReturnSearchJob?.cancel()
        expenseReturnSearchJob = viewModelScope.launch {
            if (debounce) delay(250)
            _expenseReturnLoading.value = true
            try {
                _expenseReturnCandidates.value = api.getExpenseReturnCandidates(query.trim().takeIf { it.isNotBlank() })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (t: Throwable) {
                _expenseReturnCandidates.value = emptyList()
                _state.value = _state.value.copy(error = ApiErrorParser.fromThrowable(t).message)
            } finally {
                _expenseReturnLoading.value = false
            }
        }
    }

    fun selectOriginalExpense(candidate: ExpenseReturnCandidate) {
        if (candidate.remainingPaisa <= 0L) return
        _selectedExpenseReturn.value = candidate
        _state.value = _state.value.copy(
            originalExpenseId = candidate.transaction.id,
            error = "",
            stepIndex = _state.value.stepIndex + 1,
        )
    }

    fun selectChannel(channel: String) {
        _state.value = WizardStepResolver.selectChannel(_state.value, channel)
    }

    fun selectBank(bank: String) {
        val cur = _state.value
        _state.value = cur.copy(bankName = bank, error = "", stepIndex = cur.stepIndex + 1)
    }

    fun selectBranch(branch: String) {
        val cur = _state.value
        _state.value = cur.copy(bankBranch = branch, error = "", stepIndex = cur.stepIndex + 1)
    }

    fun updateSource(source: String) {
        _state.value = _state.value.copy(source = source.take(120), error = "")
    }

    fun selectMethod(method: String) {
        val cur = _state.value
        _state.value = cur.copy(method = method, error = "", stepIndex = cur.stepIndex + 1)
    }

    fun selectPayVia(payVia: String) {
        val cur = _state.value
        val changed = payVia != cur.payVia
        _state.value = cur.copy(
            payVia = payVia,
            bankName = if (changed) "" else cur.bankName,
            method = if (changed) "" else cur.method,
            mobileProvider = if (changed) "" else cur.mobileProvider,
            error = "",
            stepIndex = cur.stepIndex + 1,
        )
    }

    fun selectMobileProvider(provider: String) {
        val cur = _state.value
        _state.value = cur.copy(mobileProvider = provider, error = "", stepIndex = cur.stepIndex + 1)
    }

    fun selectFundSource(name: String) {
        val cur = _state.value
        _state.value = cur.copy(fundSource = name, error = "", stepIndex = cur.stepIndex + 1)
    }

    fun selectDepartment(department: String) {
        _state.value = WizardStepResolver.selectDepartment(_state.value, department)
    }

    fun selectCategory(category: String) {
        _state.value = WizardStepResolver.selectExpenseCategory(_state.value, category)
    }

    fun selectPerson(person: String, autoAdvance: Boolean = true) {
        _state.value = WizardStepResolver.selectPerson(_state.value, person, autoAdvance)
    }

    fun selectLoan(loanId: String, autoAdvance: Boolean = true) {
        val cur = _state.value
        val nextIdx = if (autoAdvance) cur.stepIndex + 1 else cur.stepIndex
        _state.value = cur.copy(loanId = loanId, error = "", stepIndex = nextIdx)
    }

    fun updateRemarks(remarks: String) {
        _state.value = _state.value.copy(remarks = remarks.take(400), error = "")
    }

    fun updateAmount(raw: String) {
        val cleaned = Money.sanitizePositiveAmountInput(raw)
        _state.value = _state.value.copy(amount = cleaned, error = "")
    }

    fun updateTxDate(date: String) {
        _state.value = _state.value.copy(txDate = date, error = "")
    }

    fun updateMonthKey(monthKey: String) {
        _state.value = _state.value.copy(monthKey = monthKey, error = "")
    }

    fun goNext() {
        val cur = _state.value
        val data = _masterData.value
        val steps = WizardStepResolver.resolveSteps(cur, data)
        val step = WizardStepResolver.currentStep(cur, data)
        val problem = WizardStepResolver.validateStep(step, cur, data, _selectedExpenseReturn.value)
        if (problem != null) {
            _state.value = cur.copy(error = problem)
            return
        }
        _state.value = cur.copy(
            error = "",
            stepIndex = (cur.stepIndex + 1).coerceAtMost(steps.lastIndex),
        )
    }

    fun goBack(): Boolean {
        val cur = _state.value
        if (cur.stepIndex <= 0) return false
        _state.value = cur.copy(error = "", stepIndex = cur.stepIndex - 1)
        return true
    }

    fun jumpTo(stepId: WizardStepId) {
        val cur = _state.value
        val steps = WizardStepResolver.resolveSteps(cur, _masterData.value)
        val idx = steps.indexOf(stepId)
        if (idx >= 0) {
            _state.value = cur.copy(error = "", stepIndex = idx)
        }
    }

    fun attachFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _state.value = _state.value.copy(error = "")
            ReceiptMediaHelper.prepareFromUri(context, uri, MediaTarget.ENTRY_RECEIPT).fold(
                onSuccess = { prepared ->
                    _state.value = _state.value.copy(receipt = prepared, error = "")
                },
                onFailure = { err ->
                    _state.value = _state.value.copy(
                        error = err.message ?: "Could not attach selected file.",
                    )
                },
            )
        }
    }

    fun attachFromCameraFile(file: File) {
        viewModelScope.launch {
            _state.value = _state.value.copy(error = "")
            ReceiptMediaHelper.prepareFromFile(file, MediaTarget.ENTRY_RECEIPT).fold(
                onSuccess = { prepared ->
                    _state.value = _state.value.copy(receipt = prepared, error = "")
                },
                onFailure = { err ->
                    _state.value = _state.value.copy(
                        error = err.message ?: "Could not process captured photo.",
                    )
                },
            )
        }
    }

    fun removeReceipt() {
        _state.value = _state.value.copy(receipt = null, error = "")
    }

    fun submitEntry(isOnline: Boolean) {
        val cur = _state.value
        if (cur.busy) return
        if (!isOnline) {
            _state.value = cur.copy(
                error = "You are offline. Financial entries cannot be queued offline; reconnect to save.",
            )
            return
        }
        val data = _masterData.value
        val steps = WizardStepResolver.resolveSteps(cur, data)
        for (id in steps) {
            if (id == WizardStepId.REVIEW) continue
            val problem = WizardStepResolver.validateStep(id, cur, data, _selectedExpenseReturn.value)
            if (problem != null) {
                val targetIndex = steps.indexOf(id).coerceAtLeast(0)
                _state.value = cur.copy(error = problem, stepIndex = targetIndex)
                return
            }
        }
        if (!DhakaTime.isValidIsoDate(cur.txDate)) {
            _state.value = cur.copy(error = "Choose a valid transaction date (YYYY-MM-DD).")
            return
        }
        if (WizardStepResolver.showsMonthOnReview(cur) && !DhakaTime.isValidMonthKey(cur.effectiveMonth)) {
            _state.value = cur.copy(error = "Choose a valid month (YYYY-MM).")
            return
        }

        viewModelScope.launch {
            _state.value = cur.copy(busy = true, error = "")
            try {
                val payload = WizardStepResolver.buildEntryRequest(cur, data, _selectedExpenseReturn.value)
                val saved = api.createEntry(payload)
                _savedTransaction.value = saved
                _state.value = EntryWizardUiState(txDate = todayProvider())
                _selectedExpenseReturn.value = null
                _expenseReturnCandidates.value = emptyList()
                _expenseReturnSearch.value = ""
                refreshMasterData()
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                val apiErr = ApiErrorParser.fromThrowable(t)
                // Keep all wizard answers intact on error so user can adjust and retry
                _state.value = _state.value.copy(
                    busy = false,
                    error = apiErr.message,
                )
            }
        }
    }

    fun consumeSavedTransaction() {
        _savedTransaction.value = null
    }

    fun resetWizard() {
        _state.value = EntryWizardUiState(txDate = todayProvider())
        _workflowState.value = WorkflowEntryUiState(txDate = todayProvider())
        _payrollSummary.value = null
        expenseReturnSearchJob?.cancel()
        _expenseReturnCandidates.value = emptyList()
        _selectedExpenseReturn.value = null
        _expenseReturnSearch.value = ""
        _expenseReturnLoading.value = false
    }

    class Factory(private val api: LedgerApi) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return EntryWizardViewModel(api) as T
        }
    }
}
