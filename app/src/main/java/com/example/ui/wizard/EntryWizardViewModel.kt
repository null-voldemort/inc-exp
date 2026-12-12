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
                val err = ApiErrorParser.fromThrowable(t)
                _state.value = _state.value.copy(error = err.message)
            } finally {
                _loadingMasterData.value = false
            }
        }
    }

    fun selectKind(kind: String) {
        _state.value = WizardStepResolver.selectKind(_state.value, kind)
    }

    fun selectIncomeCategory(cat: String) {
        _state.value = WizardStepResolver.selectIncomeCategory(_state.value, cat)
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
        val problem = WizardStepResolver.validateStep(step, cur, data)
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
            val problem = WizardStepResolver.validateStep(id, cur, data)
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
                val payload = WizardStepResolver.buildEntryRequest(cur, data)
                val saved = api.createEntry(payload)
                _savedTransaction.value = saved
                _state.value = EntryWizardUiState(txDate = todayProvider())
                refreshMasterData()
            } catch (t: Throwable) {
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
    }

    class Factory(private val api: LedgerApi) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return EntryWizardViewModel(api) as T
        }
    }
}
