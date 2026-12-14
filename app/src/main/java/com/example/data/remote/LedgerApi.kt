package com.example.data.remote

import com.example.data.model.ActivityEvent
import com.example.data.model.AdminCreateUserRequest
import com.example.data.model.AdminDisableUserRequest
import com.example.data.model.AdminResetPasswordRequest
import com.example.data.model.AdminUpdateUserRequest
import com.example.data.model.AdminUserSummary
import com.example.data.model.AdminUserUpdateEnvelope
import com.example.data.model.AuditChainEntry
import com.example.data.model.AuthOkResponse
import com.example.data.model.ChainVerificationResult
import com.example.data.model.ChangePasswordRequest
import com.example.data.model.DeletedTransactionPage
import com.example.data.model.DepartmentRecord
import com.example.data.model.DepartmentUpdateRequest
import com.example.data.model.DepartmentUpsertRequest
import com.example.data.model.Employee
import com.example.data.model.EmployeeAdvance
import com.example.data.model.EmployeeDocument
import com.example.data.model.EmployeeDocumentUploadRequest
import com.example.data.model.EmployeeLoan
import com.example.data.model.EmployeeSpendStat
import com.example.data.model.EmployeeUpsertRequest
import com.example.data.model.EntryRequest
import com.example.data.model.FundSource
import com.example.data.model.FundSourceCreateRequest
import com.example.data.model.FundSourceUpdateRequest
import com.example.data.model.HeadRenameRequest
import com.example.data.model.HeadUpsertRequest
import com.example.data.model.ImportCommitRequest
import com.example.data.model.ImportCommitResponse
import com.example.data.model.ImportValidateRequest
import com.example.data.model.ImportValidationEnvelope
import com.example.data.model.LedgerHead
import com.example.data.model.LedgerTransaction
import com.example.data.model.LockPeriodRequest
import com.example.data.model.LoginRequest
import com.example.data.model.AdvanceCreateRequest
import com.example.data.model.EmployeePayrollSummary
import com.example.data.model.ExpenseArea
import com.example.data.model.ExpenseAreaUpdateRequest
import com.example.data.model.ExpenseAreaUpsertRequest
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseCategoryCreateRequest
import com.example.data.model.ExpenseCategoryUpdateRequest
import com.example.data.model.ExpenseReseller
import com.example.data.model.ExpenseResellerUpdateRequest
import com.example.data.model.ExpenseResellerUpsertRequest
import com.example.data.model.ExpenseReturnCandidate
import com.example.data.model.IctPerson
import com.example.data.model.IctPersonUpdateRequest
import com.example.data.model.IctPersonUpsertRequest
import com.example.data.model.InventoryProduct
import com.example.data.model.InventoryProductUpdateRequest
import com.example.data.model.InventoryProductUpsertRequest
import com.example.data.model.LoginThemeResponse
import com.example.data.model.LoginThemeUpdateRequest
import com.example.data.model.LoanIssueRequest
import com.example.data.model.LoanRepayRequest
import com.example.data.model.PurchaseCompany
import com.example.data.model.PurchaseCompanyUpdateRequest
import com.example.data.model.PurchaseCompanyUpsertRequest
import com.example.data.model.RentPaymentCreateRequest
import com.example.data.model.SalaryPayRequest
import com.example.data.model.WorkflowEntryRequest
import com.example.data.model.OkResponse
import com.example.data.model.PaymentSlip
import com.example.data.model.PeriodLock
import com.example.data.model.PeriodSummaryResponse
import com.example.data.model.ReasonRequest
import com.example.data.model.RentItem
import com.example.data.model.RentItemUpsertRequest
import com.example.data.model.RentPayment
import com.example.data.model.RestoreJsonRequest
import com.example.data.model.RestoreSqliteResponse
import com.example.data.model.SalaryPayment
import com.example.data.model.SecurityEvent
import com.example.data.model.ServerStatusResponse
import com.example.data.model.SetupRequest
import com.example.data.model.SetupStatusResponse
import com.example.data.model.TransactionFacets
import com.example.data.model.TransactionPage
import com.example.data.model.TransactionUpsertRequest
import com.example.data.model.UnlockPeriodRequest
import com.example.data.model.UpdatePreferencesRequest
import com.example.data.model.UpdateProfileRequest
import com.example.data.model.UserEnvelope
import com.example.data.model.VerifyRequest
import com.example.data.model.WipeDatabaseRequest
import com.example.data.model.WipeDatabaseResponse
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

/**
 * Authoritative Retrofit contract matching `server/api.ts` and `server.ts`.
 * Mirrors the supported server API contract. One server-only authentication route is intentionally not represented here.
 */
interface LedgerApi {

    // --- System ---

    @GET("status")
    suspend fun getStatus(): ServerStatusResponse

    // --- Auth & Profile ---

    @GET("auth/setup-status")
    suspend fun getSetupStatus(): SetupStatusResponse

    @POST("auth/setup")
    suspend fun setupFirstAdmin(@Body body: SetupRequest): UserEnvelope

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): UserEnvelope

    @GET("auth/me")
    suspend fun getMe(): UserEnvelope

    @PUT("auth/preferences")
    suspend fun updatePreferences(@Body body: UpdatePreferencesRequest): AuthOkResponse

    @PUT("auth/profile")
    suspend fun updateProfile(@Body body: UpdateProfileRequest): AuthOkResponse

    @POST("auth/logout")
    suspend fun logout(): OkResponse

    @POST("auth/logout-all")
    suspend fun logoutAll(): OkResponse

    @POST("auth/change-password")
    suspend fun changePassword(@Body body: ChangePasswordRequest): OkResponse

    @GET("auth/avatars")
    suspend fun getUserAvatars(): Map<String, String>

    // --- Master Data ---

    @GET("heads")
    suspend fun getHeads(): List<LedgerHead>

    @POST("heads")
    suspend fun upsertHead(@Body body: HeadUpsertRequest): LedgerHead

    @PATCH("heads/{id}")
    suspend fun renameHead(
        @Path("id") id: String,
        @Body body: HeadRenameRequest,
    ): LedgerHead

    @DELETE("heads/{id}")
    suspend fun deleteHead(@Path("id") id: String): OkResponse

    @GET("departments")
    suspend fun getDepartments(): List<DepartmentRecord>

    @POST("departments")
    suspend fun upsertDepartment(@Body body: DepartmentUpsertRequest): DepartmentRecord

    @PATCH("departments/{id}")
    suspend fun updateDepartment(
        @Path("id") id: String,
        @Body body: DepartmentUpdateRequest,
    ): DepartmentRecord

    @DELETE("departments/{id}")
    suspend fun deleteDepartment(@Path("id") id: String): OkResponse

    @GET("fund-sources")
    suspend fun getFundSources(): List<FundSource>

    @POST("fund-sources")
    suspend fun createFundSource(@Body body: FundSourceCreateRequest): FundSource

    @PATCH("fund-sources/{id}")
    suspend fun updateFundSource(
        @Path("id") id: String,
        @Body body: FundSourceUpdateRequest,
    ): FundSource

    // --- Transactions & Entries ---

    @GET("transactions")
    suspend fun getTransactions(
        @Query("limit") limit: Int = 50,
        @Query("cursor") cursor: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("kind") kind: String? = null,
        @Query("head") head: String? = null,
        @Query("department") department: String? = null,
        @Query("paymentMethod") paymentMethod: String? = null,
        @Query("employeeId") employeeId: String? = null,
        @Query("fundSourceId") fundSourceId: String? = null,
        @Query("auditFilter") auditFilter: String? = null,
        @Query("search") search: String? = null,
        @Query("sort") sort: String? = null,
    ): TransactionPage

    @GET("transactions/summary")
    suspend fun getPeriodSummary(
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("label") label: String? = null,
    ): PeriodSummaryResponse

    @GET("transactions/employee-stats")
    suspend fun getEmployeeSpendStats(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
    ): List<EmployeeSpendStat>

    @GET("transactions/facets")
    suspend fun getTransactionFacets(): TransactionFacets

    @GET("transactions/employee-activity")
    suspend fun getEmployeeActivityIds(
        @Query("from") from: String,
        @Query("to") to: String,
    ): List<String>

    @Streaming
    @GET("transactions/export.csv")
    suspend fun exportTransactionsCsv(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("kind") kind: String? = null,
        @Query("head") head: String? = null,
        @Query("department") department: String? = null,
        @Query("paymentMethod") paymentMethod: String? = null,
        @Query("employeeId") employeeId: String? = null,
        @Query("fundSourceId") fundSourceId: String? = null,
        @Query("auditFilter") auditFilter: String? = null,
        @Query("search") search: String? = null,
        @Query("sort") sort: String? = null,
        @Query("label") label: String? = null,
    ): ResponseBody

    @Streaming
    @GET("transactions/export.xlsx")
    suspend fun exportTransactionsXlsx(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("kind") kind: String? = null,
        @Query("head") head: String? = null,
        @Query("department") department: String? = null,
        @Query("paymentMethod") paymentMethod: String? = null,
        @Query("employeeId") employeeId: String? = null,
        @Query("fundSourceId") fundSourceId: String? = null,
        @Query("auditFilter") auditFilter: String? = null,
        @Query("search") search: String? = null,
        @Query("sort") sort: String? = null,
        @Query("label") label: String? = null,
        @Query("report") report: String? = null,
    ): ResponseBody

    @GET("transactions/{id}")
    suspend fun getTransaction(@Path("id") id: String): LedgerTransaction

    @POST("transactions")
    suspend fun createTransaction(@Body body: TransactionUpsertRequest): LedgerTransaction

    @POST("entries")
    suspend fun createEntry(@Body body: EntryRequest): LedgerTransaction

    @PATCH("transactions/{id}")
    suspend fun editTransaction(
        @Path("id") id: String,
        @Body body: TransactionUpsertRequest,
    ): LedgerTransaction

    @POST("transactions/{id}/verify")
    suspend fun verifyTransaction(
        @Path("id") id: String,
        @Body body: VerifyRequest,
    ): LedgerTransaction

    @POST("transactions/{id}/void")
    suspend fun voidTransaction(
        @Path("id") id: String,
        @Body body: ReasonRequest,
    ): OkResponse

    @POST("transactions/{id}/restore")
    suspend fun restoreTransaction(@Path("id") id: String): OkResponse

    @Streaming
    @GET("receipts/{sha}")
    suspend fun downloadReceipt(@Path("sha") sha: String): ResponseBody

    // --- Employees & Vault ---

    @GET("employees")
    suspend fun getEmployees(): List<Employee>

    @GET("employees/{id}")
    suspend fun getEmployee(@Path("id") id: String): Employee

    @POST("employees")
    suspend fun createEmployee(@Body body: EmployeeUpsertRequest): Employee

    @PATCH("employees/{id}")
    suspend fun updateEmployee(
        @Path("id") id: String,
        @Body body: EmployeeUpsertRequest,
    ): Employee

    @GET("employees/{id}/documents")
    suspend fun getEmployeeDocuments(@Path("id") id: String): List<EmployeeDocument>

    @POST("employees/{id}/documents")
    suspend fun uploadEmployeeDocument(
        @Path("id") id: String,
        @Body body: EmployeeDocumentUploadRequest,
    ): EmployeeDocument

    @DELETE("employees/{id}/documents/{docId}")
    suspend fun deleteEmployeeDocument(
        @Path("id") id: String,
        @Path("docId") docId: String,
    ): OkResponse

    @Streaming
    @GET("employees/{id}/documents/{docId}/file")
    suspend fun downloadEmployeeDocumentFile(
        @Path("id") id: String,
        @Path("docId") docId: String,
    ): ResponseBody

    // --- Finance (Read-Only except RentItem CRUD) ---

    @GET("advances")
    suspend fun getAdvances(): List<EmployeeAdvance>

    @GET("salaries")
    suspend fun getSalaries(@Query("monthKey") monthKey: String? = null): List<SalaryPayment>

    @GET("salaries/{id}/slip")
    suspend fun getPaymentSlip(@Path("id") salaryId: String): PaymentSlip

    @GET("loans")
    suspend fun getLoans(): List<EmployeeLoan>

    @GET("rent-items")
    suspend fun getRentItems(): List<RentItem>

    @POST("rent-items")
    suspend fun createRentItem(@Body body: RentItemUpsertRequest): RentItem

    @PATCH("rent-items/{id}")
    suspend fun updateRentItem(
        @Path("id") id: String,
        @Body body: RentItemUpsertRequest,
    ): RentItem

    @DELETE("rent-items/{id}")
    suspend fun deleteRentItem(@Path("id") id: String): OkResponse

    @GET("rent-payments")
    suspend fun getRentPayments(@Query("monthKey") monthKey: String? = null): List<RentPayment>

    // --- Locks, Audit, Activity, Admin ---

    @GET("locks")
    suspend fun getLocks(): List<PeriodLock>

    @POST("locks")
    suspend fun lockPeriod(@Body body: LockPeriodRequest): PeriodLock

    @POST("locks/{periodKey}/unlock")
    suspend fun unlockPeriod(
        @Path("periodKey") periodKey: String,
        @Body body: UnlockPeriodRequest,
    ): OkResponse

    @GET("audit")
    suspend fun getAuditChain(): List<AuditChainEntry>

    @GET("audit/verify")
    suspend fun verifyAuditChain(): ChainVerificationResult

    @GET("activity")
    suspend fun getActivity(): List<ActivityEvent>

    @GET("admin/users")
    suspend fun getAdminUsers(): List<AdminUserSummary>

    @POST("admin/users")
    suspend fun createAdminUser(@Body body: AdminCreateUserRequest): AdminUserSummary

    @PATCH("admin/users/{id}")
    suspend fun updateAdminUser(
        @Path("id") id: String,
        @Body body: AdminUpdateUserRequest,
    ): AdminUserUpdateEnvelope

    @PATCH("admin/users/{id}/disabled")
    suspend fun setUserDisabled(
        @Path("id") id: String,
        @Body body: AdminDisableUserRequest,
    ): OkResponse

    @POST("admin/users/{id}/reset-password")
    suspend fun resetUserPassword(
        @Path("id") id: String,
        @Body body: AdminResetPasswordRequest,
    ): OkResponse

    @GET("admin/bin")
    suspend fun getAdminBin(
        @Query("limit") limit: Int = 50,
        @Query("cursor") cursor: String? = null,
    ): DeletedTransactionPage

    @GET("admin/security-events")
    suspend fun getSecurityEvents(): List<SecurityEvent>

    @Streaming
    @GET("admin/backup")
    suspend fun downloadJsonBackup(): ResponseBody

    @Streaming
    @GET("admin/backup/sqlite")
    suspend fun downloadSqliteBackup(): ResponseBody

    @POST("admin/import/preview")
    suspend fun previewImport(
        @Header("X-File-Name") encodedFileName: String,
        @Body rawWorkbook: RequestBody,
    ): ImportValidationEnvelope

    @POST("admin/import/validate")
    suspend fun validateImport(@Body body: ImportValidateRequest): ImportValidationEnvelope

    @POST("admin/import/commit")
    suspend fun commitImport(@Body body: ImportCommitRequest): ImportCommitResponse

    @POST("admin/restore-sqlite")
    suspend fun restoreSqlite(
        @Header("X-Admin-Password") adminPassword: String,
        @Body rawSqlite: RequestBody,
    ): RestoreSqliteResponse

    @POST("admin/restore")
    suspend fun restoreJsonBackup(@Body body: RestoreJsonRequest): OkResponse

    @POST("admin/wipe")
    suspend fun wipeDatabase(@Body body: WipeDatabaseRequest): WipeDatabaseResponse


    // --- Web login theme (global web sign-in screen appearance) ---

    @GET("auth/login-theme")
    suspend fun getLoginTheme(): LoginThemeResponse

    @PUT("admin/login-theme")
    suspend fun updateLoginTheme(@Body body: LoginThemeUpdateRequest): LoginThemeResponse

    // --- Current workflow-driven expense system ---

    @GET("entries/expense-return-candidates")
    suspend fun getExpenseReturnCandidates(@Query("search") search: String? = null): List<ExpenseReturnCandidate>

    /** New expense forms must submit categoryId + answers from the latest server workflow. */
    @POST("entries")
    suspend fun createWorkflowExpenseEntry(@Body body: WorkflowEntryRequest): LedgerTransaction

    @GET("expense-categories")
    suspend fun getExpenseCategories(): List<ExpenseCategory>

    @POST("expense-categories")
    suspend fun createExpenseCategory(@Body body: ExpenseCategoryCreateRequest): ExpenseCategory

    @PATCH("expense-categories/{id}")
    suspend fun updateExpenseCategory(
        @Path("id") id: String,
        @Body body: ExpenseCategoryUpdateRequest,
    ): ExpenseCategory

    @GET("expense-areas")
    suspend fun getExpenseAreas(): List<ExpenseArea>

    @POST("expense-areas")
    suspend fun createExpenseArea(@Body body: ExpenseAreaUpsertRequest): ExpenseArea

    @PATCH("expense-areas/{id}")
    suspend fun updateExpenseArea(@Path("id") id: String, @Body body: ExpenseAreaUpdateRequest): ExpenseArea

    @GET("expense-resellers")
    suspend fun getExpenseResellers(): List<ExpenseReseller>

    @POST("expense-resellers")
    suspend fun createExpenseReseller(@Body body: ExpenseResellerUpsertRequest): ExpenseReseller

    @PATCH("expense-resellers/{id}")
    suspend fun updateExpenseReseller(@Path("id") id: String, @Body body: ExpenseResellerUpdateRequest): ExpenseReseller

    @GET("ict-people")
    suspend fun getIctPeople(): List<IctPerson>

    @POST("ict-people")
    suspend fun createIctPerson(@Body body: IctPersonUpsertRequest): IctPerson

    @PATCH("ict-people/{id}")
    suspend fun updateIctPerson(@Path("id") id: String, @Body body: IctPersonUpdateRequest): IctPerson

    @GET("expense-companies")
    suspend fun getExpenseCompanies(): List<PurchaseCompany>

    @POST("expense-companies")
    suspend fun createExpenseCompany(@Body body: PurchaseCompanyUpsertRequest): PurchaseCompany

    @PATCH("expense-companies/{id}")
    suspend fun updateExpenseCompany(@Path("id") id: String, @Body body: PurchaseCompanyUpdateRequest): PurchaseCompany

    @GET("inventory-products")
    suspend fun getInventoryProducts(): List<InventoryProduct>

    @POST("inventory-products")
    suspend fun createInventoryProduct(@Body body: InventoryProductUpsertRequest): InventoryProduct

    @PATCH("inventory-products/{id}")
    suspend fun updateInventoryProduct(@Path("id") id: String, @Body body: InventoryProductUpdateRequest): InventoryProduct

    @GET("employees/{id}/payroll-summary")
    suspend fun getEmployeePayrollSummary(
        @Path("id") employeeId: String,
        @Query("monthKey") monthKey: String,
    ): EmployeePayrollSummary

    // --- Finance writes retained by the server contract ---
    // The current web UI normally initiates these effects through POST /entries workflows.

    @POST("advances")
    suspend fun createAdvance(@Body body: AdvanceCreateRequest): EmployeeAdvance

    @DELETE("advances/{id}")
    suspend fun deleteAdvance(@Path("id") id: String): OkResponse

    @POST("salaries/pay")
    suspend fun createSalaryPayment(@Body body: SalaryPayRequest): SalaryPayment

    @DELETE("salaries/{id}")
    suspend fun deleteSalaryPayment(@Path("id") id: String): OkResponse

    @POST("loans")
    suspend fun issueLoan(@Body body: LoanIssueRequest): EmployeeLoan

    @DELETE("loans/{id}")
    suspend fun deleteLoan(@Path("id") id: String): OkResponse

    @POST("loans/{id}/repay")
    suspend fun repayLoan(@Path("id") id: String, @Body body: LoanRepayRequest): EmployeeLoan

    @DELETE("loans/{id}/repayments/{repaymentId}")
    suspend fun deleteLoanRepayment(
        @Path("id") id: String,
        @Path("repaymentId") repaymentId: String,
    ): OkResponse

    @POST("rent-payments")
    suspend fun createRentPayment(@Body body: RentPaymentCreateRequest): RentPayment

    @DELETE("rent-payments/{id}")
    suspend fun deleteRentPayment(@Path("id") id: String): OkResponse
}
