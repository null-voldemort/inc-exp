package com.example.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.time.DhakaTime
import com.example.data.model.LedgerTransaction
import com.example.data.model.TransactionUpsertRequest
import com.example.data.repository.LedgerFilterMetadata
import com.example.data.repository.LedgerFilterParams
import com.example.data.repository.TransactionsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.OutputStream

data class TransactionsUiState(
    val filter: LedgerFilterParams = LedgerFilterParams(),
    val metadata: LedgerFilterMetadata = LedgerFilterMetadata(),
    val items: List<LedgerTransaction> = emptyList(),
    val nextCursor: String? = null,
    val hasMore: Boolean = false,
    val totalCount: Long = 0L,
    val incomePaisa: Long = 0L,
    val expensePaisa: Long = 0L,
    val netPaisa: Long = 0L,
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val exporting: Boolean = false,
    val error: String? = null,
    val message: String? = null,
)

data class TransactionDetailUiState(
    val transaction: LedgerTransaction? = null,
    val loading: Boolean = false,
    val actionBusy: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val receiptMime: String? = null,
    val receiptBytes: ByteArray? = null,
    val receiptLoading: Boolean = false,
    val closedAfterVoid: Boolean = false,
)

class TransactionsViewModel(
    private val repository: TransactionsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(TransactionsUiState())
    val state: StateFlow<TransactionsUiState> = _state.asStateFlow()

    private val _detailState = MutableStateFlow(TransactionDetailUiState())
    val detailState: StateFlow<TransactionDetailUiState> = _detailState.asStateFlow()

    private var searchJob: Job? = null

    init {
        refreshMetadata()
        loadFirstPage()
    }

    fun refreshMetadata() {
        viewModelScope.launch {
            repository.loadFilterMetadata().onSuccess { meta ->
                _state.value = _state.value.copy(metadata = meta)
            }
        }
    }

    fun loadFirstPage() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            repository.loadPage(_state.value.filter, cursor = null).fold(
                onSuccess = { page ->
                    _state.value = _state.value.copy(
                        items = page.items,
                        nextCursor = page.nextCursor,
                        hasMore = page.hasMore,
                        totalCount = page.totalCount,
                        incomePaisa = page.incomePaisa,
                        expensePaisa = page.expensePaisa,
                        netPaisa = page.netPaisa,
                        loading = false,
                        error = null,
                    )
                },
                onFailure = { t ->
                    _state.value = _state.value.copy(
                        loading = false,
                        error = t.message ?: "Could not load transactions.",
                    )
                },
            )
        }
    }

    fun loadNextPage() {
        val cur = _state.value
        val cursor = cur.nextCursor ?: return
        if (!cur.hasMore || cur.loadingMore || cur.loading) return
        viewModelScope.launch {
            _state.value = _state.value.copy(loadingMore = true)
            repository.loadPage(cur.filter, cursor = cursor).fold(
                onSuccess = { page ->
                    val merged = (cur.items + page.items).distinctBy { it.id }
                    _state.value = _state.value.copy(
                        items = merged,
                        nextCursor = page.nextCursor,
                        hasMore = page.hasMore,
                        totalCount = page.totalCount,
                        incomePaisa = page.incomePaisa,
                        expensePaisa = page.expensePaisa,
                        netPaisa = page.netPaisa,
                        loadingMore = false,
                    )
                },
                onFailure = { t ->
                    _state.value = _state.value.copy(
                        loadingMore = false,
                        error = t.message ?: "Could not load next page.",
                    )
                },
            )
        }
    }

    fun updateSearch(query: String) {
        _state.value = _state.value.copy(filter = _state.value.filter.copy(search = query))
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(320)
            loadFirstPage()
        }
    }

    fun applyFilter(update: (LedgerFilterParams) -> LedgerFilterParams) {
        _state.value = _state.value.copy(filter = update(_state.value.filter))
        loadFirstPage()
    }

    fun clearFilters() {
        _state.value = _state.value.copy(filter = LedgerFilterParams())
        loadFirstPage()
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null, error = null)
        _detailState.value = _detailState.value.copy(message = null, error = null)
    }

    fun export(
        format: String,
        label: String?,
        out: OutputStream,
    ) {
        viewModelScope.launch {
            _state.value = _state.value.copy(exporting = true, error = null, message = null)
            repository.exportToStream(_state.value.filter, format, label, out).fold(
                onSuccess = {
                    _state.value = _state.value.copy(
                        exporting = false,
                        message = "Export saved successfully.",
                    )
                },
                onFailure = { t ->
                    _state.value = _state.value.copy(
                        exporting = false,
                        error = t.message ?: "Export failed.",
                    )
                },
            )
        }
    }

    // --- Detail Screen ---

    fun openTransaction(txId: String, initialTx: LedgerTransaction? = null) {
        _detailState.value = TransactionDetailUiState(
            transaction = initialTx,
            loading = true,
            closedAfterVoid = false,
        )
        viewModelScope.launch {
            repository.getTransaction(txId).fold(
                onSuccess = { tx ->
                    _detailState.value = _detailState.value.copy(transaction = tx, loading = false, error = null)
                    if (!tx.receiptSha.isNullOrBlank()) {
                        loadReceipt(tx.receiptSha)
                    }
                },
                onFailure = { t ->
                    _detailState.value = _detailState.value.copy(
                        loading = false,
                        error = t.message ?: "Could not load transaction details.",
                    )
                },
            )
        }
    }

    fun loadReceipt(sha: String) {
        viewModelScope.launch {
            _detailState.value = _detailState.value.copy(receiptLoading = true)
            repository.downloadReceiptBytes(sha).fold(
                onSuccess = { (mime, bytes) ->
                    _detailState.value = _detailState.value.copy(
                        receiptMime = mime,
                        receiptBytes = bytes,
                        receiptLoading = false,
                    )
                },
                onFailure = {
                    _detailState.value = _detailState.value.copy(receiptLoading = false)
                },
            )
        }
    }

    fun editTransaction(id: String, request: TransactionUpsertRequest) {
        val reasonLen = request.reason?.trim()?.length ?: 0
        if (reasonLen < 3 || reasonLen > 300) {
            _detailState.value = _detailState.value.copy(
                error = "Enter an edit reason between 3 and 300 characters.",
            )
            return
        }
        if (!DhakaTime.isValidIsoDate(request.txDate)) {
            _detailState.value = _detailState.value.copy(error = "Enter a valid YYYY-MM-DD date.")
            return
        }
        viewModelScope.launch {
            _detailState.value = _detailState.value.copy(actionBusy = true, error = null, message = null)
            repository.editTransaction(id, request).fold(
                onSuccess = { updated ->
                    _detailState.value = _detailState.value.copy(
                        transaction = updated,
                        actionBusy = false,
                        message = "${updated.voucherNo} updated.",
                    )
                    loadFirstPage()
                },
                onFailure = { t ->
                    _detailState.value = _detailState.value.copy(
                        actionBusy = false,
                        error = t.message ?: "Could not save edit.",
                    )
                },
            )
        }
    }

    fun verifyOrFlag(id: String, status: String, note: String) {
        viewModelScope.launch {
            _detailState.value = _detailState.value.copy(actionBusy = true, error = null, message = null)
            repository.verifyOrFlag(id, status, note.trim()).fold(
                onSuccess = { updated ->
                    _detailState.value = _detailState.value.copy(
                        transaction = updated,
                        actionBusy = false,
                        message = if (status == "verified") "Marked verified." else "Flagged for verification.",
                    )
                    loadFirstPage()
                },
                onFailure = { t ->
                    _detailState.value = _detailState.value.copy(
                        actionBusy = false,
                        error = t.message ?: "Could not update status.",
                    )
                },
            )
        }
    }

    fun voidTransaction(id: String, reason: String) {
        if (reason.trim().length < 4) {
            _detailState.value = _detailState.value.copy(
                error = "Enter a reason of at least 4 characters to void this entry.",
            )
            return
        }
        viewModelScope.launch {
            _detailState.value = _detailState.value.copy(actionBusy = true, error = null)
            repository.voidTransaction(id, reason.trim()).fold(
                onSuccess = {
                    _detailState.value = _detailState.value.copy(
                        actionBusy = false,
                        closedAfterVoid = true,
                        message = "Moved to Voided Bin.",
                    )
                    loadFirstPage()
                },
                onFailure = { t ->
                    _detailState.value = _detailState.value.copy(
                        actionBusy = false,
                        error = t.message ?: "Could not void entry.",
                    )
                },
            )
        }
    }

    fun restoreTransaction(id: String) {
        viewModelScope.launch {
            _detailState.value = _detailState.value.copy(actionBusy = true, error = null)
            repository.restoreTransaction(id).fold(
                onSuccess = {
                    openTransaction(id, _detailState.value.transaction)
                    _detailState.value = _detailState.value.copy(
                        actionBusy = false,
                        message = "Transaction restored.",
                    )
                    loadFirstPage()
                },
                onFailure = { t ->
                    _detailState.value = _detailState.value.copy(
                        actionBusy = false,
                        error = t.message ?: "Could not restore transaction.",
                    )
                },
            )
        }
    }

    class Factory(private val repository: TransactionsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TransactionsViewModel(repository) as T
        }
    }
}
