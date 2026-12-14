package com.example.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.network.ApiException
import com.example.data.model.ActivityEvent
import com.example.data.model.AdminCreateUserRequest
import com.example.data.model.AdminUpdateUserRequest
import com.example.data.model.AdminUserSummary
import com.example.data.model.AuditChainEntry
import com.example.data.model.ChainVerificationResult
import com.example.data.model.ExpenseAreaUpdateRequest
import com.example.data.model.ExpenseCategoryUpdateRequest
import com.example.data.model.ExpenseResellerUpdateRequest
import com.example.data.model.IctPersonUpdateRequest
import com.example.data.model.InventoryProductUpdateRequest
import com.example.data.model.PurchaseCompanyUpdateRequest
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseArea
import com.example.data.model.ExpenseReseller
import com.example.data.model.IctPerson
import com.example.data.model.PurchaseCompany
import com.example.data.model.InventoryProduct
import com.example.data.model.DepartmentRecord
import com.example.data.model.DepartmentUpdateRequest
import com.example.data.model.DepartmentUpsertRequest
import com.example.data.model.FundSource
import com.example.data.model.FundSourceUpdateRequest
import com.example.data.model.HeadRenameRequest
import com.example.data.model.HeadUpsertRequest
import com.example.data.model.ImportCommitResponse
import com.example.data.model.ImportPlan
import com.example.data.model.ImportValidation
import com.example.data.model.LedgerHead
import com.example.data.model.LedgerTransaction
import com.example.data.model.PeriodLock
import com.example.data.model.SecurityEvent
import com.example.data.repository.AdminRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.OutputStream

enum class AdminSection(val label: String) {
    HUB("Administration"),
    USERS("Users & Roles"),
    MASTER_DATA("Master Data"),
    EXPENSE_SETUP("Expense Setup"),
    LOCKS_AUDIT("Locks & Audit"),
    ACTIVITY_SECURITY("Activity & Security"),
    BIN("Voided Bin"),
    BACKUP_WIPE("Backup, Restore & Wipe"),
    IMPORT("Excel Import"),
    APPEARANCE("Web Login Appearance"),
}

data class AdminUiState(
    val section: AdminSection = AdminSection.HUB,
    val loading: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val rateLimitSecondsRemaining: Int = 0,
    val users: List<AdminUserSummary> = emptyList(),
    val heads: List<LedgerHead> = emptyList(),
    val departments: List<DepartmentRecord> = emptyList(),
    val fundSources: List<FundSource> = emptyList(),
    val expenseCategories: List<ExpenseCategory> = emptyList(),
    val expenseAreas: List<ExpenseArea> = emptyList(),
    val expenseResellers: List<ExpenseReseller> = emptyList(),
    val ictPeople: List<IctPerson> = emptyList(),
    val purchaseCompanies: List<PurchaseCompany> = emptyList(),
    val inventoryProducts: List<InventoryProduct> = emptyList(),
    val locks: List<PeriodLock> = emptyList(),
    val audit: List<AuditChainEntry> = emptyList(),
    val verification: ChainVerificationResult? = null,
    val activity: List<ActivityEvent> = emptyList(),
    val securityEvents: List<SecurityEvent> = emptyList(),
    val binItems: List<LedgerTransaction> = emptyList(),
    val binNextCursor: String? = null,
    val binHasMore: Boolean = false,
    val importValidation: ImportValidation? = null,
    val importPlan: ImportPlan? = null,
    val importCommitResult: ImportCommitResponse? = null,
)

class AdminViewModel(
    private val repository: AdminRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminUiState())
    private var importValidationJob: Job? = null
    val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()

    fun openSection(section: AdminSection) {
        _uiState.update { it.copy(section = section, error = null, message = null) }
        when (section) {
            AdminSection.HUB -> Unit
            AdminSection.USERS -> refreshUsers()
            AdminSection.MASTER_DATA -> refreshMasterData()
            AdminSection.EXPENSE_SETUP -> refreshExpenseSetup()
            AdminSection.LOCKS_AUDIT, AdminSection.ACTIVITY_SECURITY -> refreshGovernance()
            AdminSection.BIN -> refreshBin()
            AdminSection.BACKUP_WIPE, AdminSection.IMPORT, AdminSection.APPEARANCE -> Unit
        }
    }

    // --- Users ---

    fun refreshUsers() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            repository.loadUsers().fold(
                onSuccess = { list -> _uiState.update { it.copy(loading = false, users = list) } },
                onFailure = { err -> handleError(err) },
            )
        }
    }

    fun createUser(req: AdminCreateUserRequest, onDone: () -> Unit = {}) {
        runAdminWrite("Account created.") {
            repository.createUser(req).onSuccess {
                refreshUsers()
                onDone()
            }
        }
    }

    fun updateUser(userId: String, req: AdminUpdateUserRequest, onDone: () -> Unit = {}) {
        runAdminWrite("Account updated.") {
            repository.updateUser(userId, req).onSuccess {
                refreshUsers()
                onDone()
            }
        }
    }

    fun setUserDisabled(userId: String, disabled: Boolean) {
        runAdminWrite(if (disabled) "User disabled." else "User enabled.") {
            repository.setUserDisabled(userId, disabled).onSuccess { refreshUsers() }
        }
    }

    fun resetUserPassword(userId: String, password: String, onDone: () -> Unit = {}) {
        runAdminWrite("Password reset.") {
            repository.resetUserPassword(userId, password).onSuccess { onDone() }
        }
    }

    // --- Master Data ---

    fun refreshMasterData() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            repository.loadMasterData().fold(
                onSuccess = { snap ->
                    _uiState.update {
                        it.copy(
                            loading = false,
                            heads = snap.heads,
                            departments = snap.departments,
                            fundSources = snap.fundSources,
                        )
                    }
                },
                onFailure = { err -> handleError(err) },
            )
        }
    }

    fun upsertHead(req: HeadUpsertRequest, onDone: () -> Unit = {}) {
        runAdminWrite("Saved ${req.name}.") {
            repository.upsertHead(req).onSuccess {
                refreshMasterData()
                onDone()
            }
        }
    }

    fun renameHead(id: String, req: HeadRenameRequest, onDone: () -> Unit = {}) {
        runAdminWrite("Head updated.") {
            repository.renameHead(id, req).onSuccess {
                refreshMasterData()
                onDone()
            }
        }
    }

    fun deleteHead(id: String) {
        runAdminWrite("Head removed.") {
            repository.deleteHead(id).onSuccess { refreshMasterData() }
        }
    }

    fun upsertDepartment(req: DepartmentUpsertRequest, onDone: () -> Unit = {}) {
        runAdminWrite("Department saved.") {
            repository.upsertDepartment(req).onSuccess {
                refreshMasterData()
                onDone()
            }
        }
    }

    fun updateDepartment(id: String, req: DepartmentUpdateRequest, onDone: () -> Unit = {}) {
        runAdminWrite("Department updated.") {
            repository.updateDepartment(id, req).onSuccess {
                refreshMasterData()
                onDone()
            }
        }
    }

    fun deleteDepartment(id: String) {
        runAdminWrite("Department removed.") {
            repository.deleteDepartment(id).onSuccess { refreshMasterData() }
        }
    }

    fun createFundSource(name: String, onDone: () -> Unit = {}) {
        runAdminWrite("Fund source created.") {
            repository.createFundSource(name).onSuccess {
                refreshMasterData()
                onDone()
            }
        }
    }

    fun updateFundSource(id: String, req: FundSourceUpdateRequest, onDone: () -> Unit = {}) {
        runAdminWrite("Fund source updated.") {
            repository.updateFundSource(id, req).onSuccess {
                refreshMasterData()
                onDone()
            }
        }
    }

    // --- Expense workflow setup ---

    fun refreshExpenseSetup() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            repository.loadExpenseSetup().fold(
                onSuccess = { snap ->
                    _uiState.update {
                        it.copy(
                            loading = false,
                            expenseCategories = snap.categories,
                            expenseAreas = snap.areas,
                            expenseResellers = snap.resellers,
                            ictPeople = snap.ictPeople,
                            purchaseCompanies = snap.companies,
                            inventoryProducts = snap.products,
                        )
                    }
                },
                onFailure = { err -> handleError(err) },
            )
        }
    }

    fun createExpenseCategory(name: String, onDone: () -> Unit = {}) = expenseWrite("Expense category created.", onDone) {
        repository.createExpenseCategory(name)
    }

    fun updateExpenseCategory(id: String, req: ExpenseCategoryUpdateRequest, onDone: () -> Unit = {}) = expenseWrite("Expense category updated.", onDone) {
        repository.updateExpenseCategory(id, req)
    }

    fun createExpenseArea(name: String, onDone: () -> Unit = {}) = expenseWrite("Area created.", onDone) {
        repository.createExpenseArea(name)
    }

    fun updateExpenseArea(id: String, req: ExpenseAreaUpdateRequest, onDone: () -> Unit = {}) = expenseWrite("Area updated.", onDone) {
        repository.updateExpenseArea(id, req)
    }

    fun createExpenseReseller(areaId: String, name: String, onDone: () -> Unit = {}) = expenseWrite("Reseller created.", onDone) {
        repository.createExpenseReseller(areaId, name)
    }

    fun updateExpenseReseller(id: String, req: ExpenseResellerUpdateRequest, onDone: () -> Unit = {}) = expenseWrite("Reseller updated.", onDone) {
        repository.updateExpenseReseller(id, req)
    }

    fun createIctPerson(department: String, name: String, onDone: () -> Unit = {}) = expenseWrite("ICT person created.", onDone) {
        repository.createIctPerson(department, name)
    }

    fun updateIctPerson(id: String, req: IctPersonUpdateRequest, onDone: () -> Unit = {}) = expenseWrite("ICT person updated.", onDone) {
        repository.updateIctPerson(id, req)
    }

    fun createPurchaseCompany(name: String, onDone: () -> Unit = {}) = expenseWrite("Supplier company created.", onDone) {
        repository.createPurchaseCompany(name)
    }

    fun updatePurchaseCompany(id: String, req: PurchaseCompanyUpdateRequest, onDone: () -> Unit = {}) = expenseWrite("Supplier company updated.", onDone) {
        repository.updatePurchaseCompany(id, req)
    }

    fun createInventoryProduct(name: String, unit: String, onDone: () -> Unit = {}) = expenseWrite("Inventory product created.", onDone) {
        repository.createInventoryProduct(name, unit)
    }

    fun updateInventoryProduct(id: String, req: InventoryProductUpdateRequest, onDone: () -> Unit = {}) = expenseWrite("Inventory product updated.", onDone) {
        repository.updateInventoryProduct(id, req)
    }

    private fun expenseWrite(successMsg: String, onDone: () -> Unit, block: suspend () -> Result<*>) {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null, message = null) }
            block().fold(
                onSuccess = {
                    _uiState.update { it.copy(busy = false, message = successMsg) }
                    refreshExpenseSetup()
                    onDone()
                },
                onFailure = { err -> handleError(err) },
            )
        }
    }

    // --- Governance: Locks, Audit, Activity, Security ---

    fun refreshGovernance() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            repository.loadGovernance().fold(
                onSuccess = { snap ->
                    _uiState.update {
                        it.copy(
                            loading = false,
                            locks = snap.locks,
                            audit = snap.audit,
                            activity = snap.activity,
                            securityEvents = snap.securityEvents,
                        )
                    }
                },
                onFailure = { err -> handleError(err) },
            )
        }
    }

    fun verifyAuditChain() {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            repository.verifyAuditChain().fold(
                onSuccess = { result ->
                    _uiState.update {
                        it.copy(
                            busy = false,
                            verification = result,
                            message = if (result.ok) {
                                "Audit chain verified (${result.totalEntries} entries)."
                            } else {
                                "Integrity issues detected!"
                            },
                        )
                    }
                },
                onFailure = { err -> handleError(err) },
            )
        }
    }

    fun lockPeriod(periodKey: String, note: String, onDone: () -> Unit = {}) {
        runAdminWrite("Period $periodKey locked.") {
            repository.lockPeriod(periodKey, note).onSuccess {
                refreshGovernance()
                onDone()
            }
        }
    }

    fun unlockPeriod(periodKey: String, reason: String, password: String, onDone: () -> Unit = {}) {
        runAdminWrite("Period $periodKey unlocked.") {
            repository.unlockPeriod(periodKey, reason, password).onSuccess {
                refreshGovernance()
                onDone()
            }
        }
    }

    // --- Bin ---

    fun refreshBin() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            repository.loadBinPage(cursor = null).fold(
                onSuccess = { page ->
                    _uiState.update {
                        it.copy(
                            loading = false,
                            binItems = page.items,
                            binNextCursor = page.nextCursor,
                            binHasMore = page.hasMore,
                        )
                    }
                },
                onFailure = { err -> handleError(err) },
            )
        }
    }

    fun loadMoreBin() {
        val cursor = _uiState.value.binNextCursor ?: return
        if (!_uiState.value.binHasMore || _uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true) }
            repository.loadBinPage(cursor = cursor).fold(
                onSuccess = { page ->
                    _uiState.update {
                        it.copy(
                            busy = false,
                            binItems = it.binItems + page.items,
                            binNextCursor = page.nextCursor,
                            binHasMore = page.hasMore,
                        )
                    }
                },
                onFailure = { err -> handleError(err) },
            )
        }
    }

    fun restoreFromBin(txId: String) {
        runAdminWrite("Transaction restored from bin.") {
            repository.restoreFromBin(txId).onSuccess { refreshBin() }
        }
    }

    // --- Backup, Restore & Wipe ---

    fun exportBackup(sqlite: Boolean, out: OutputStream) {
        runAdminWrite(if (sqlite) "SQLite backup exported." else "JSON backup exported.") {
            if (sqlite) repository.exportSqliteBackup(out) else repository.exportJsonBackup(out)
        }
    }

    fun restoreJsonBackup(password: String, rawJson: String, onDone: () -> Unit = {}) {
        runAdminWrite("Database restored from JSON backup.") {
            repository.restoreJsonBackup(password, rawJson).onSuccess { onDone() }
        }
    }

    fun restoreSqliteBackup(password: String, bytes: ByteArray, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null, message = null) }
            repository.restoreSqliteBytes(password, bytes).fold(
                onSuccess = { res ->
                    _uiState.update {
                        it.copy(
                            busy = false,
                            message = "SQLite backup restored (${res.transactionCount} transactions).",
                        )
                    }
                    onDone()
                },
                onFailure = { err -> handleError(err) },
            )
        }
    }

    fun wipeDatabase(
        password: String,
        confirmText: String,
        includeUsers: Boolean,
        onCompleted: (factoryReset: Boolean) -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null, message = null) }
            repository.wipeDatabase(password, confirmText, includeUsers).fold(
                onSuccess = { res ->
                    _uiState.update {
                        it.copy(
                            busy = false,
                            message = if (res.factoryReset) {
                                "Database and accounts wiped."
                            } else {
                                "Database wiped successfully."
                            },
                        )
                    }
                    onCompleted(res.factoryReset)
                },
                onFailure = { err -> handleError(err) },
            )
        }
    }

    // --- Excel Import ---

    fun previewImport(fileName: String, workbookBytes: ByteArray) {
        importValidationJob?.cancel()
        importValidationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    busy = true,
                    error = null,
                    message = null,
                    importCommitResult = null,
                )
            }
            repository.previewImport(fileName, workbookBytes).fold(
                onSuccess = { validation ->
                    _uiState.update {
                        it.copy(
                            busy = false,
                            importValidation = validation,
                            importPlan = validation.plan,
                        )
                    }
                },
                onFailure = { err ->
                    if (err !is kotlinx.coroutines.CancellationException) handleError(err)
                },
            )
        }
    }

    fun updateImportPlan(transform: (ImportPlan) -> ImportPlan) {
        val current = _uiState.value.importPlan ?: return
        val updated = transform(current)
        _uiState.update { it.copy(importPlan = updated, error = null, busy = false) }
        // Edits can arrive in quick succession (switches, bulk fund-source changes,
        // and save operations). Cancel the previous validation so an older response
        // cannot overwrite the user's latest plan.
        importValidationJob?.cancel()
        importValidationJob = viewModelScope.launch {
            delay(250)
            repository.validateImport(updated).fold(
                onSuccess = { validation ->
                    if (_uiState.value.importPlan?.fileHash == updated.fileHash && _uiState.value.importPlan == updated) {
                        _uiState.update { it.copy(importValidation = validation, importPlan = validation.plan) }
                    }
                },
                onFailure = { err ->
                    if (err !is kotlinx.coroutines.CancellationException && _uiState.value.importPlan == updated) {
                        handleError(err)
                    }
                },
            )
        }
    }

    fun revalidateImport() {
        val plan = _uiState.value.importPlan ?: return
        importValidationJob?.cancel()
        importValidationJob = viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            repository.validateImport(plan).fold(
                onSuccess = { v ->
                    if (_uiState.value.importPlan == plan) {
                        _uiState.update { it.copy(busy = false, importValidation = v, importPlan = v.plan) }
                    }
                },
                onFailure = { err ->
                    if (err !is kotlinx.coroutines.CancellationException && _uiState.value.importPlan == plan) {
                        handleError(err)
                    }
                },
            )
        }
    }

    fun commitImport(password: String, onDone: () -> Unit = {}) {
        val plan = _uiState.value.importPlan ?: return
        importValidationJob?.cancel()
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null, message = null) }
            repository.commitImport(plan, password).fold(
                onSuccess = { res ->
                    _uiState.update {
                        it.copy(
                            busy = false,
                            importCommitResult = res,
                            importValidation = null,
                            importPlan = null,
                            message = "Excel workbook imported cleanly.",
                        )
                    }
                    onDone()
                },
                onFailure = { err -> handleError(err) },
            )
        }
    }

    fun clearImportWizard() {
        importValidationJob?.cancel()
        importValidationJob = null
        _uiState.update {
            it.copy(importValidation = null, importPlan = null, importCommitResult = null, error = null, busy = false)
        }
    }

    private fun runAdminWrite(successMsg: String, block: suspend () -> Result<*>) {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null, message = null) }
            block().fold(
                onSuccess = { _uiState.update { it.copy(busy = false, message = successMsg) } },
                onFailure = { err -> handleError(err) },
            )
        }
    }

    private fun handleError(err: Throwable) {
        val apiErr = err as? ApiException
        _uiState.update {
            it.copy(
                loading = false,
                busy = false,
                error = err.message ?: "Request failed.",
            )
        }
        val retryAfter = apiErr?.retryAfterSeconds
        if (apiErr?.isRateLimited == true && retryAfter != null && retryAfter > 0) {
            startRateLimitCountdown(retryAfter)
        }
    }

    private fun startRateLimitCountdown(seconds: Int) {
        viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                _uiState.update { it.copy(rateLimitSecondsRemaining = remaining) }
                delay(1_000L)
                remaining--
            }
            _uiState.update { it.copy(rateLimitSecondsRemaining = 0) }
        }
    }

    class Factory(private val repository: AdminRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AdminViewModel(repository) as T
        }
    }
}
