package com.example.data.repository

import com.example.core.network.ApiErrorParser
import com.example.data.model.ActivityEvent
import com.example.data.model.AdminCreateUserRequest
import com.example.data.model.AdminDisableUserRequest
import com.example.data.model.AdminResetPasswordRequest
import com.example.data.model.AdminUpdateUserRequest
import com.example.data.model.AdminUserSummary
import com.example.data.model.AuditChainEntry
import com.example.data.model.ChainVerificationResult
import com.example.data.model.DeletedTransactionPage
import com.example.data.model.ExpenseArea
import com.example.data.model.ExpenseAreaUpsertRequest
import com.example.data.model.ExpenseAreaUpdateRequest
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseCategoryCreateRequest
import com.example.data.model.ExpenseCategoryUpdateRequest
import com.example.data.model.ExpenseReseller
import com.example.data.model.ExpenseResellerUpsertRequest
import com.example.data.model.ExpenseResellerUpdateRequest
import com.example.data.model.IctPerson
import com.example.data.model.IctPersonUpsertRequest
import com.example.data.model.IctPersonUpdateRequest
import com.example.data.model.InventoryProduct
import com.example.data.model.InventoryProductUpsertRequest
import com.example.data.model.InventoryProductUpdateRequest
import com.example.data.model.PurchaseCompany
import com.example.data.model.PurchaseCompanyUpsertRequest
import com.example.data.model.PurchaseCompanyUpdateRequest
import com.example.data.model.DepartmentRecord
import com.example.data.model.DepartmentUpdateRequest
import com.example.data.model.DepartmentUpsertRequest
import com.example.data.model.FundSource
import com.example.data.model.FundSourceCreateRequest
import com.example.data.model.FundSourceUpdateRequest
import com.example.data.model.HeadRenameRequest
import com.example.data.model.HeadUpsertRequest
import com.example.data.model.ImportCommitRequest
import com.example.data.model.ImportCommitResponse
import com.example.data.model.ImportPlan
import com.example.data.model.ImportValidateRequest
import com.example.data.model.ImportValidation
import com.example.data.model.LedgerHead
import com.example.data.model.LockPeriodRequest
import com.example.data.model.PeriodLock
import com.example.data.model.RestoreJsonRequest
import com.example.data.model.RestoreSqliteResponse
import com.example.data.model.SecurityEvent
import com.example.data.model.UnlockPeriodRequest
import com.example.data.model.WipeDatabaseRequest
import com.example.data.model.WipeDatabaseResponse
import com.example.data.remote.LedgerApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.OutputStream
import java.net.URLEncoder

data class AdminMasterDataSnapshot(
    val heads: List<LedgerHead> = emptyList(),
    val departments: List<DepartmentRecord> = emptyList(),
    val fundSources: List<FundSource> = emptyList(),
)

data class AdminExpenseSetupSnapshot(
    val categories: List<ExpenseCategory> = emptyList(),
    val areas: List<ExpenseArea> = emptyList(),
    val resellers: List<ExpenseReseller> = emptyList(),
    val ictPeople: List<IctPerson> = emptyList(),
    val companies: List<PurchaseCompany> = emptyList(),
    val products: List<InventoryProduct> = emptyList(),
)

data class AdminGovernanceSnapshot(
    val locks: List<PeriodLock> = emptyList(),
    val audit: List<AuditChainEntry> = emptyList(),
    val activity: List<ActivityEvent> = emptyList(),
    val securityEvents: List<SecurityEvent> = emptyList(),
)

class AdminRepository(
    private val api: LedgerApi,
) {
    private val json = Json { ignoreUnknownKeys = true }

    // --- Users & Roles ---

    suspend fun loadUsers(): Result<List<AdminUserSummary>> = try {
        Result.success(api.getAdminUsers())
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun createUser(req: AdminCreateUserRequest): Result<AdminUserSummary> = try {
        Result.success(api.createAdminUser(req))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun updateUser(userId: String, req: AdminUpdateUserRequest): Result<AdminUserSummary> = try {
        Result.success(api.updateAdminUser(userId, req).user)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun setUserDisabled(userId: String, disabled: Boolean): Result<Unit> = try {
        api.setUserDisabled(userId, AdminDisableUserRequest(disabled))
        Result.success(Unit)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun resetUserPassword(userId: String, newPassword: String): Result<Unit> = try {
        api.resetUserPassword(userId, AdminResetPasswordRequest(newPassword))
        Result.success(Unit)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    // --- Master Data ---

    suspend fun loadMasterData(): Result<AdminMasterDataSnapshot> = try {
        coroutineScope {
            val heads = async { api.getHeads() }
            val depts = async { api.getDepartments() }
            val funds = async { api.getFundSources() }
            Result.success(AdminMasterDataSnapshot(heads.await(), depts.await(), funds.await()))
        }
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun upsertHead(req: HeadUpsertRequest): Result<LedgerHead> = try {
        Result.success(api.upsertHead(req))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun renameHead(id: String, req: HeadRenameRequest): Result<LedgerHead> = try {
        Result.success(api.renameHead(id, req))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun deleteHead(id: String): Result<Unit> = try {
        api.deleteHead(id)
        Result.success(Unit)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun upsertDepartment(req: DepartmentUpsertRequest): Result<DepartmentRecord> = try {
        Result.success(api.upsertDepartment(req))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun updateDepartment(id: String, req: DepartmentUpdateRequest): Result<DepartmentRecord> = try {
        Result.success(api.updateDepartment(id, req))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun deleteDepartment(id: String): Result<Unit> = try {
        api.deleteDepartment(id)
        Result.success(Unit)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun createFundSource(name: String): Result<FundSource> = try {
        Result.success(api.createFundSource(FundSourceCreateRequest(name)))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun updateFundSource(id: String, req: FundSourceUpdateRequest): Result<FundSource> = try {
        Result.success(api.updateFundSource(id, req))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    // --- Expense workflow setup and inventory master data ---

    suspend fun loadExpenseSetup(): Result<AdminExpenseSetupSnapshot> = try {
        coroutineScope {
            val categories = async { api.getExpenseCategories() }
            val areas = async { api.getExpenseAreas() }
            val resellers = async { api.getExpenseResellers() }
            val ictPeople = async { api.getIctPeople() }
            val companies = async { api.getExpenseCompanies() }
            val products = async { api.getInventoryProducts() }
            Result.success(
                AdminExpenseSetupSnapshot(
                    categories = categories.await(),
                    areas = areas.await(),
                    resellers = resellers.await(),
                    ictPeople = ictPeople.await(),
                    companies = companies.await(),
                    products = products.await(),
                ),
            )
        }
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun createExpenseCategory(name: String): Result<ExpenseCategory> = try {
        Result.success(api.createExpenseCategory(ExpenseCategoryCreateRequest(name)))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun updateExpenseCategory(id: String, req: ExpenseCategoryUpdateRequest): Result<ExpenseCategory> = try {
        Result.success(api.updateExpenseCategory(id, req))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun createExpenseArea(name: String): Result<ExpenseArea> = try {
        Result.success(api.createExpenseArea(ExpenseAreaUpsertRequest(name = name)))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun updateExpenseArea(id: String, req: ExpenseAreaUpdateRequest): Result<ExpenseArea> = try {
        Result.success(api.updateExpenseArea(id, req))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun createExpenseReseller(areaId: String, name: String): Result<ExpenseReseller> = try {
        Result.success(api.createExpenseReseller(ExpenseResellerUpsertRequest(areaId = areaId, name = name)))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun updateExpenseReseller(id: String, req: ExpenseResellerUpdateRequest): Result<ExpenseReseller> = try {
        Result.success(api.updateExpenseReseller(id, req))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun createIctPerson(department: String, name: String): Result<IctPerson> = try {
        Result.success(api.createIctPerson(IctPersonUpsertRequest(department = department, name = name)))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun updateIctPerson(id: String, req: IctPersonUpdateRequest): Result<IctPerson> = try {
        Result.success(api.updateIctPerson(id, req))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun createPurchaseCompany(name: String): Result<PurchaseCompany> = try {
        Result.success(api.createExpenseCompany(PurchaseCompanyUpsertRequest(name)))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun updatePurchaseCompany(id: String, req: PurchaseCompanyUpdateRequest): Result<PurchaseCompany> = try {
        Result.success(api.updateExpenseCompany(id, req))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun createInventoryProduct(name: String, unit: String): Result<InventoryProduct> = try {
        Result.success(api.createInventoryProduct(InventoryProductUpsertRequest(name = name, unit = unit)))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun updateInventoryProduct(id: String, req: InventoryProductUpdateRequest): Result<InventoryProduct> = try {
        Result.success(api.updateInventoryProduct(id, req))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    // --- Locks, Audit, Activity, Security, Bin ---

    suspend fun loadGovernance(): Result<AdminGovernanceSnapshot> = try {
        coroutineScope {
            val locks = async { api.getLocks() }
            val audit = async { api.getAuditChain() }
            val activity = async { api.getActivity() }
            val security = async { api.getSecurityEvents() }
            Result.success(
                AdminGovernanceSnapshot(
                    locks = locks.await(),
                    audit = audit.await(),
                    activity = activity.await(),
                    securityEvents = security.await(),
                ),
            )
        }
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun lockPeriod(periodKey: String, note: String): Result<PeriodLock> = try {
        Result.success(api.lockPeriod(LockPeriodRequest(periodKey, note)))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun unlockPeriod(periodKey: String, reason: String, password: String): Result<Unit> = try {
        api.unlockPeriod(periodKey, UnlockPeriodRequest(reason, password))
        Result.success(Unit)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun verifyAuditChain(): Result<ChainVerificationResult> = try {
        Result.success(api.verifyAuditChain())
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun loadBinPage(cursor: String? = null, limit: Int = 50): Result<DeletedTransactionPage> = try {
        Result.success(api.getAdminBin(limit = limit, cursor = cursor))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun restoreFromBin(txId: String): Result<Unit> = try {
        api.restoreTransaction(txId)
        Result.success(Unit)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    // --- Backup, Restore, Wipe ---

    suspend fun exportJsonBackup(out: OutputStream): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            api.downloadJsonBackup().use { resp ->
                resp.byteStream().use { input -> input.copyTo(out) }
            }
            out.flush()
            Result.success(Unit)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(ApiErrorParser.fromThrowable(t))
        }
    }

    suspend fun exportSqliteBackup(out: OutputStream): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            api.downloadSqliteBackup().use { resp ->
                resp.byteStream().use { input -> input.copyTo(out) }
            }
            out.flush()
            Result.success(Unit)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(ApiErrorParser.fromThrowable(t))
        }
    }

    suspend fun restoreJsonBackup(password: String, rawJson: String): Result<Unit> = try {
        val parsed = json.parseToJsonElement(rawJson)
        api.restoreJsonBackup(RestoreJsonRequest(password = password, backup = parsed))
        Result.success(Unit)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun restoreSqliteBytes(password: String, sqliteBytes: ByteArray): Result<RestoreSqliteResponse> = try {
        val body = sqliteBytes.toRequestBody("application/octet-stream".toMediaType())
        Result.success(api.restoreSqlite(adminPassword = password, rawSqlite = body))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun wipeDatabase(
        password: String,
        confirmText: String,
        includeUsers: Boolean,
    ): Result<WipeDatabaseResponse> = try {
        Result.success(api.wipeDatabase(WipeDatabaseRequest(password, confirmText, includeUsers)))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    // --- Excel Import ---

    suspend fun previewImport(fileName: String, workbookBytes: ByteArray): Result<ImportValidation> = try {
        val encodedName = URLEncoder.encode(fileName, "UTF-8")
        val body = workbookBytes.toRequestBody(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet".toMediaType(),
        )
        Result.success(api.previewImport(encodedName, body).validation)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun validateImport(plan: ImportPlan): Result<ImportValidation> = try {
        Result.success(api.validateImport(ImportValidateRequest(plan)).validation)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun commitImport(plan: ImportPlan, password: String): Result<ImportCommitResponse> = try {
        Result.success(api.commitImport(ImportCommitRequest(plan, password)))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }
}
