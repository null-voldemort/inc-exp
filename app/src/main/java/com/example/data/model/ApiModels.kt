package com.example.data.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

// --- System & Maintenance ---

@Serializable
data class MaintenanceInfo(
    val on: Boolean = false,
    val reason: String = "",
    val since: Long? = null,
)

@Serializable
data class ServerStatusResponse(
    val maintenance: MaintenanceInfo = MaintenanceInfo(),
)

@Serializable
data class SseEventPayload(
    val type: String = "",
    val payload: JsonElement? = null,
    val timestamp: String? = null,
)

// --- Auth & User ---

@Serializable
data class AppUser(
    val id: String = "",
    val username: String = "",
    val displayName: String = "",
    val role: String = "user",
    val theme: String? = null,
    val phoneNumber: String? = null,
    val email: String? = null,
    val photoUrl: String? = null,
    val disabled: Boolean? = null,
    val createdAt: String? = null,
)

@Serializable
data class AdminUserSummary(
    val id: String = "",
    val username: String = "",
    val displayName: String = "",
    val role: String = "user",
    val theme: String? = null,
    val phoneNumber: String? = null,
    val email: String? = null,
    val photoUrl: String? = null,
    val disabled: Boolean = false,
    val createdAt: String = "",
    val txCount: Int? = null,
)

@Serializable
data class LoginDeviceInfo(
    val screen: String? = null,
    val tz: String? = null,
    val lang: String? = null,
)

@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
    val device: LoginDeviceInfo? = null,
)

@Serializable
data class SetupRequest(
    val username: String,
    val displayName: String,
    val password: String,
    val device: LoginDeviceInfo? = null,
)

@Serializable
data class SetupStatusResponse(
    val needsSetup: Boolean = false,
)

@Serializable
data class UserEnvelope(
    val user: AppUser,
)

@Serializable
data class AuthOkResponse(
    val ok: Boolean = true,
    val user: AppUser,
)

@Serializable
data class OkResponse(
    val ok: Boolean = true,
)

@Serializable
data class UpdatePreferencesRequest(
    val theme: String,
)

@Serializable
data class UpdateProfileRequest(
    val username: String? = null,
    val currentPassword: String? = null,
    val displayName: String? = null,
    val phoneNumber: String? = null,
    val email: String? = null,
    val photoUrl: String? = null,
)

@Serializable
data class ChangePasswordRequest(
    val currentPassword: String,
    val password: String,
)

// --- Master Data ---

@Serializable
data class LedgerHead(
    val id: String = "",
    val kind: String = "",
    val name: String = "",
    val description: String? = null,
    val active: Boolean = true,
    val sortOrder: Int = 0,
)

@Serializable
data class HeadUpsertRequest(
    val kind: String,
    val name: String,
    val description: String? = null,
    val active: Boolean? = null,
)

@Serializable
data class HeadRenameRequest(
    val name: String? = null,
    val description: String? = null,
)

@Serializable
data class DepartmentRecord(
    val id: String = "",
    val name: String = "",
    val description: String? = null,
    val active: Boolean = true,
    val sortOrder: Int = 0,
    val division: String? = "general",
)

@Serializable
data class DepartmentUpsertRequest(
    val name: String,
    val description: String? = null,
    val active: Boolean? = null,
    val division: String? = null,
)

@Serializable
data class DepartmentUpdateRequest(
    val name: String? = null,
    val description: String? = null,
    val active: Boolean? = null,
    val division: String? = null,
)

@Serializable
data class FundSource(
    val id: String = "",
    val name: String = "",
    val active: Boolean = true,
    val incomePaisa: Long = 0L,
    val spentPaisa: Long = 0L,
    val balancePaisa: Long = 0L,
    val transactionCount: Int = 0,
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class FundSourceCreateRequest(val name: String)

@Serializable
data class FundSourceUpdateRequest(
    val name: String? = null,
    val active: Boolean? = null,
)

// --- Transactions & Entries ---

@Serializable
data class FieldDiff(
    val field: String = "",
    val from: String = "",
    val to: String = "",
)

@Serializable
data class TxEditEntry(
    val at: String = "",
    val byId: String = "",
    val byName: String = "",
    val byRole: String = "user",
    val reason: String = "",
    val amountDeltaPaisa: Long? = null,
    val changes: List<FieldDiff> = emptyList(),
)

@Serializable
data class LedgerTransaction(
    val id: String = "",
    val voucherNo: String = "",
    val kind: String = "expense",
    val txDate: String = "",
    val amountPaisa: Long = 0L,
    val department: String = "",
    val departmentReview: Boolean? = null,
    val head: String = "",
    val subCategory: String = "",
    val paymentMethod: String = "",
    val referenceNo: String = "",
    val counterparty: String = "",
    val counterpartyPhone: String? = null,
    val purpose: String = "",
    val notes: String? = null,
    val fundedByTxId: String? = null,
    val employeeId: String? = null,
    val employeeName: String? = null,
    val categoryGroup: String? = null,
    val fundSourceId: String = "",
    val fundSourceName: String? = null,
    val receiptSha: String? = null,
    val receiptName: String? = null,
    val receiptType: String? = null,
    val status: String = "verified",
    val verifiedByName: String? = null,
    val verifiedAt: String? = null,
    val flagNote: String? = null,
    val editCount: Int = 0,
    val amountChanged: Boolean = false,
    val lastEditedAt: String? = null,
    val lastEditedBy: String? = null,
    val lastEditReason: String? = null,
    val editHistory: List<TxEditEntry> = emptyList(),
    val createdAt: String = "",
    val relatedTxId: String? = null,
    val expenseDetails: ExpenseEntryDetails? = null,
    val createdById: String = "",
    val createdByName: String = "",
    val updatedAt: String = "",
    val deletedAt: String? = null,
    val deletedBy: String? = null,
    val deleteReason: String? = null,
)

@Serializable
data class TransactionPage(
    val items: List<LedgerTransaction> = emptyList(),
    val nextCursor: String? = null,
    val hasMore: Boolean = false,
    val limit: Int = 50,
    val totalCount: Long = 0L,
    val incomePaisa: Long = 0L,
    val expensePaisa: Long = 0L,
    val netPaisa: Long = 0L,
)

@Serializable
data class DeletedTransactionPage(
    val items: List<LedgerTransaction> = emptyList(),
    val nextCursor: String? = null,
    val hasMore: Boolean = false,
    val limit: Int = 50,
    val totalCount: Long = 0L,
)

@Serializable
data class HeadTotal(
    val head: String = "",
    val totalPaisa: Long = 0L,
    val count: Int = 0,
    val editedCount: Int = 0,
)

@Serializable
data class PeriodSummaryResponse(
    val from: String = "",
    val to: String = "",
    val label: String = "",
    val openingBalancePaisa: Long = 0L,
    val cashInHandPaisa: Long? = null,
    val periodIncomePaisa: Long = 0L,
    val totalAvailablePaisa: Long = 0L,
    val periodExpensePaisa: Long = 0L,
    val closingBalancePaisa: Long = 0L,
    val incomeByHead: List<HeadTotal> = emptyList(),
    val expenseByHead: List<HeadTotal> = emptyList(),
    val periodTransactions: List<LedgerTransaction> = emptyList(),
    val periodTransactionCount: Int = 0,
    val periodExpenseCount: Int = 0,
    val incomeCount: Int = 0,
    val expenseCount: Int = 0,
)

@Serializable
data class TransactionFacets(
    val departments: List<String> = emptyList(),
    val paymentMethods: List<String> = emptyList(),
)

@Serializable
data class ReceiptUpload(
    val data: String,
    val name: String,
)

@Serializable
data class EntryRequest(
    val kind: String,
    val txDate: String,
    val amountPaisa: Long,
    val remarks: String = "",
    val channel: String? = null,
    val incomeCategory: String? = null,
    val bankName: String? = null,
    val bankBranch: String? = null,
    val method: String? = null,
    val categoryGroup: String? = null,
    val loanId: String? = null,
    val originalExpenseId: String? = null,
    val department: String? = null,
    val category: String? = null,
    val employeeId: String? = null,
    val personName: String? = null,
    val rentItemId: String? = null,
    val payVia: String? = null,
    val mobileBanking: String? = null,
    val monthKey: String? = null,
    /** Fund source the money goes into (income) or is paid from (expense). Required by the server. */
    val fundSourceId: String = "",
    val receipt: ReceiptUpload? = null,
)

@Serializable
data class TransactionUpsertRequest(
    val kind: String,
    val txDate: String,
    val amountPaisa: Long,
    val department: String? = null,
    val head: String? = null,
    val subCategory: String,
    val paymentMethod: String,
    val counterparty: String,
    val fundSourceId: String,
    val referenceNo: String? = null,
    val counterpartyPhone: String? = null,
    val purpose: String? = null,
    val notes: String? = null,
    val fundedByTxId: String? = null,
    val employeeId: String? = null,
    val employeeName: String? = null,
    val categoryGroup: String? = null,
    val reason: String? = null,
    val receipt: ReceiptUpload? = null,
)

@Serializable
data class ReasonRequest(val reason: String)

@Serializable
data class VerifyRequest(
    val status: String = "verified",
    val note: String = "",
)

// --- Employees & Vault ---

@Serializable
data class Employee(
    val id: String = "",
    val code: String = "",
    val name: String = "",
    val role: String = "",
    val department: String = "",
    val branch: String = "",
    val phone: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val monthlySalaryPaisa: Long = 0L,
    val loanLimitPaisa: Long = 0L,
    val joinedDate: String = "",
    val active: Boolean = true,
    val notes: String? = null,
    val nidNumber: String? = null,
    val passportNumber: String? = null,
    val tinNumber: String? = null,
    val dateOfBirth: String? = null,
    val bloodGroup: String? = null,
    val fatherName: String? = null,
    val motherName: String? = null,
    val presentAddress: String? = null,
    val permanentAddress: String? = null,
    val emergencyContactName: String? = null,
    val emergencyContactPhone: String? = null,
    val emergencyContactRelation: String? = null,
    val bankName: String? = null,
    val bankAccountNo: String? = null,
    val bkashNagadNo: String? = null,
    val documentCount: Int? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class EmployeeUpsertRequest(
    val name: String? = null,
    val role: String? = null,
    val department: String? = null,
    val branch: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val joinedDate: String? = null,
    val notes: String? = null,
    val code: String? = null,
    val monthlySalaryPaisa: Long? = null,
    val loanLimitPaisa: Long? = null,
    val active: Boolean? = null,
    val photoUrl: String? = null,
    val nidNumber: String? = null,
    val passportNumber: String? = null,
    val tinNumber: String? = null,
    val dateOfBirth: String? = null,
    val bloodGroup: String? = null,
    val fatherName: String? = null,
    val motherName: String? = null,
    val presentAddress: String? = null,
    val permanentAddress: String? = null,
    val emergencyContactName: String? = null,
    val emergencyContactPhone: String? = null,
    val emergencyContactRelation: String? = null,
    val bankName: String? = null,
    val bankAccountNo: String? = null,
    val bkashNagadNo: String? = null,
)

@Serializable
data class EmployeeDocument(
    val id: String = "",
    val employeeId: String = "",
    val category: String = "other",
    val title: String = "",
    val fileSha: String = "",
    val fileName: String = "",
    val mimeType: String = "",
    val size: Long = 0L,
    val notes: String = "",
    val uploadedById: String = "",
    val uploadedByName: String = "",
    val createdAt: String = "",
)

@Serializable
data class EmployeeDocumentUploadRequest(
    val category: String,
    val title: String,
    val fileData: String,
    val fileName: String? = null,
    val notes: String = "",
)

@Serializable
data class EmployeeSpendStat(
    val employee: Employee,
    val salaryPaisa: Long = 0L,
    val operationalTakenPaisa: Long = 0L,
    val loanIssuedPaisa: Long = 0L,
    val activeLoanPaisa: Long = 0L,
    val totalTakenPaisa: Long = 0L,
    val txCount: Int = 0,
    val avgOperationalPaisa: Long = 0L,
    val spendLevel: String = "normal",
)

// --- Salary, Advances, Loans & Rent ---

@Serializable
data class SalaryPayment(
    val id: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val monthKey: String = "",
    val paidDate: String = "",
    val baseSalaryPaisa: Long = 0L,
    val bonusPaisa: Long = 0L,
    val loanDeductionPaisa: Long = 0L,
    val advanceDeductionPaisa: Long = 0L,
    val otherDeductionPaisa: Long = 0L,
    val netPaidPaisa: Long = 0L,
    val paymentMethod: String = "",
    val referenceNo: String = "",
    val department: String = "",
    val head: String = "",
    val fundSourceId: String = "",
    val notes: String? = null,
    val receiptSha: String? = null,
    val receiptName: String? = null,
    val receiptType: String? = null,
    val linkedTxId: String? = null,
    val linkedVoucherNo: String? = null,
    val paidById: String = "",
    val paidByName: String = "",
    val createdAt: String = "",
    val slipNo: String? = null,
)

@Serializable
data class PaymentSlipEmployee(
    val id: String = "",
    val code: String = "",
    val name: String = "",
    val role: String = "",
    val department: String = "",
    val branch: String = "",
    val phone: String = "",
    val joinedDate: String = "",
)

@Serializable
data class PaymentSlipData(
    val employee: PaymentSlipEmployee = PaymentSlipEmployee(),
    val monthKey: String = "",
    val paidDate: String = "",
    val paymentMethod: String = "",
    val referenceNo: String = "",
    val voucherNo: String = "",
    val head: String = "",
    val department: String = "",
    val fundSourceName: String = "",
    val notes: String = "",
    val baseSalaryPaisa: Long = 0L,
    val bonusPaisa: Long = 0L,
    val loanDeductionPaisa: Long = 0L,
    val advanceDeductionPaisa: Long = 0L,
    val otherDeductionPaisa: Long = 0L,
    val netPaidPaisa: Long = 0L,
    val installmentNo: Int = 1,
    val monthPaidToDatePaisa: Long = 0L,
    val balanceAfterPaisa: Long = 0L,
    val paidByName: String = "",
)

@Serializable
data class PaymentSlip(
    val id: String = "",
    val salaryPaymentId: String = "",
    val slipNo: String = "",
    val employeeId: String = "",
    val monthKey: String = "",
    val status: String = "issued",
    val revision: Int = 1,
    val contentSha: String = "",
    val issuedByName: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    val voidedAt: String = "",
    val voidReason: String = "",
    val data: PaymentSlipData = PaymentSlipData(),
)

@Serializable
data class EmployeeAdvanceRepayment(
    val id: String = "",
    val advanceId: String = "",
    val salaryPaymentId: String = "",
    val paidDate: String = "",
    val amountPaisa: Long = 0L,
    val createdAt: String = "",
)

@Serializable
data class EmployeeAdvance(
    val id: String = "",
    val advanceNo: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val monthKey: String = "",
    val issuedDate: String = "",
    val principalPaisa: Long = 0L,
    val remainingPaisa: Long = 0L,
    val department: String = "",
    val purpose: String = "",
    val fundSourceId: String = "",
    val fundSourceName: String = "",
    val linkedTxId: String = "",
    val linkedVoucherNo: String = "",
    val status: String = "active",
    val createdAt: String = "",
    val repayments: List<EmployeeAdvanceRepayment> = emptyList(),
)

@Serializable
data class LoanRepayment(
    val id: String = "",
    val loanId: String = "",
    val paidDate: String = "",
    val amountPaisa: Long = 0L,
    val source: String = "cash",
    val fundSourceId: String? = null,
    val fundSourceName: String? = null,
    val department: String? = null,
    val paymentMethod: String = "",
    val referenceNo: String? = null,
    val note: String? = null,
    val salaryPaymentId: String? = null,
    val receiptSha: String? = null,
    val receiptName: String? = null,
    val receiptType: String? = null,
    val linkedTxId: String? = null,
    val linkedVoucherNo: String? = null,
    val recordedById: String = "",
    val recordedByName: String = "",
    val createdAt: String = "",
)

@Serializable
data class EmployeeLoan(
    val id: String = "",
    val loanNo: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val issuedDate: String = "",
    val principalPaisa: Long = 0L,
    val remainingPaisa: Long = 0L,
    val monthlyInstallmentPaisa: Long = 0L,
    val paymentMethod: String = "",
    val referenceNo: String? = null,
    val department: String = "",
    val head: String = "",
    val fundSourceId: String = "",
    val purpose: String = "",
    val status: String = "active",
    val receiptSha: String? = null,
    val receiptName: String? = null,
    val receiptType: String? = null,
    val linkedTxId: String? = null,
    val linkedVoucherNo: String? = null,
    val issuedById: String = "",
    val issuedByName: String = "",
    val createdAt: String = "",
    val settledAt: String? = null,
    val repayments: List<LoanRepayment> = emptyList(),
)

@Serializable
data class RentItem(
    val id: String = "",
    val sl: Int = 0,
    val name: String = "",
    val category: String = "regular",
    val monthlyAmountPaisa: Long = 0L,
    val urgentAmountPaisa: Long = 0L,
    val department: String = "",
    val notes: String? = null,
    val active: Boolean = true,
    val sortOrder: Int = 0,
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class RentItemUpsertRequest(
    val name: String? = null,
    val category: String? = null,
    val monthlyAmountPaisa: Long? = null,
    val urgentAmountPaisa: Long? = null,
    val department: String? = null,
    val notes: String? = null,
    val sl: Int? = null,
    val active: Boolean? = null,
)

@Serializable
data class RentPayment(
    val id: String = "",
    val rentItemId: String = "",
    val rentItemName: String = "",
    val monthKey: String = "",
    val paidDate: String = "",
    val amountPaisa: Long = 0L,
    val department: String = "",
    val fundSourceId: String = "",
    val fundSourceName: String? = null,
    val paymentMethod: String = "",
    val referenceNo: String? = null,
    val notes: String? = null,
    val receiptSha: String? = null,
    val receiptName: String? = null,
    val receiptType: String? = null,
    val linkedTxId: String? = null,
    val linkedVoucherNo: String? = null,
    val paidById: String = "",
    val paidByName: String = "",
    val createdAt: String = "",
)


// --- Current server-driven expense workflow contract ---

@Serializable
data class LoginThemeResponse(val theme: String? = null)

@Serializable
data class LoginThemeUpdateRequest(val theme: String? = null)

@Serializable
data class ExpenseWorkflowOption(
    val value: String = "",
    val label: String = "",
)

@Serializable
data class ExpenseWorkflowFilterBy(
    val step: String = "",
    val match: String = "",
)

@Serializable
data class ExpenseWorkflowShowWhen(
    val step: String = "",
    val equals: List<String>? = null,
)

@Serializable
data class ExpenseWorkflowLedger(
    val department: String? = null,
    val counterparty: String? = null,
)

@Serializable
data class ExpenseWorkflowStep(
    val key: String = "",
    val label: String = "",
    val kind: String = "text",
    val required: Boolean? = null,
    val help: String? = null,
    val together: Boolean? = null,
    val source: String? = null,
    val options: List<ExpenseWorkflowOption>? = null,
    val optionsFrom: String? = null,
    val filterBy: ExpenseWorkflowFilterBy? = null,
    val showWhen: ExpenseWorkflowShowWhen? = null,
    val role: String? = null,
    val channels: List<String>? = null,
    val prefill: String? = null,
)

@Serializable
data class ExpenseWorkflow(
    val version: Int = 1,
    val effect: String = "none",
    val steps: List<ExpenseWorkflowStep> = emptyList(),
    val ledger: ExpenseWorkflowLedger? = null,
)

@Serializable
data class ExpenseCategoryField(
    val key: String = "",
    val label: String = "",
    val type: String = "text",
    val required: Boolean = false,
    val options: List<String>? = null,
    val dependsOn: String? = null,
)

@Serializable
data class ExpenseCategory(
    val id: String = "",
    val name: String = "",
    val systemKey: String = "custom",
    val active: Boolean = true,
    val sortOrder: Int = 0,
    val fields: List<ExpenseCategoryField> = emptyList(),
    val workflow: ExpenseWorkflow = ExpenseWorkflow(),
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class ExpenseCategoryCreateRequest(val name: String)

@Serializable
data class ExpenseCategoryUpdateRequest(
    val name: String? = null,
    val fields: List<ExpenseCategoryField>? = null,
    val active: Boolean? = null,
    val workflow: ExpenseWorkflow? = null,
)

@Serializable
data class ExpenseArea(
    val id: String = "",
    val name: String = "",
    val active: Boolean = true,
)

@Serializable
data class ExpenseAreaUpsertRequest(
    val name: String,
    val active: Boolean? = null,
)

@Serializable
data class ExpenseAreaUpdateRequest(
    val name: String? = null,
    val active: Boolean? = null,
)

@Serializable
data class ExpenseReseller(
    val id: String = "",
    val areaId: String = "",
    val areaName: String = "",
    val name: String = "",
    val active: Boolean = true,
)

@Serializable
data class ExpenseResellerUpsertRequest(
    val areaId: String,
    val name: String,
    val active: Boolean? = null,
)

@Serializable
data class ExpenseResellerUpdateRequest(
    val areaId: String? = null,
    val name: String? = null,
    val active: Boolean? = null,
)

@Serializable
data class IctPerson(
    val id: String = "",
    val department: String = "",
    val name: String = "",
    val active: Boolean = true,
)

@Serializable
data class IctPersonUpsertRequest(
    val department: String,
    val name: String,
    val active: Boolean? = null,
)

@Serializable
data class IctPersonUpdateRequest(
    val department: String? = null,
    val name: String? = null,
    val active: Boolean? = null,
)

@Serializable
data class PurchaseCompany(
    val id: String = "",
    val name: String = "",
    val active: Boolean = true,
)

@Serializable
data class PurchaseCompanyUpsertRequest(
    val name: String,
    val active: Boolean? = null,
)

@Serializable
data class PurchaseCompanyUpdateRequest(
    val name: String? = null,
    val active: Boolean? = null,
)

@Serializable
data class InventoryProduct(
    val id: String = "",
    val name: String = "",
    val unit: String = "pcs",
    val quantityOnHand: Int = 0,
    val active: Boolean = true,
)

@Serializable
data class InventoryProductUpsertRequest(
    val name: String,
    val unit: String = "pcs",
    val active: Boolean? = null,
)

@Serializable
data class InventoryProductUpdateRequest(
    val name: String? = null,
    val unit: String? = null,
    val active: Boolean? = null,
)

@Serializable
data class ProductPurchaseLine(
    val productId: String = "",
    val productName: String = "",
    val unit: String = "pcs",
    val quantity: Int = 0,
    val unitPricePaisa: Long = 0L,
    val totalPaisa: Long = 0L,
)

@Serializable
data class ExpenseCustomFieldValue(
    val key: String = "",
    val label: String = "",
    val type: String = "text",
    val value: String = "",
    val displayValue: String? = null,
)

@Serializable
data class ExpenseEntryDetails(
    val expenseType: String = "",
    val categoryId: String? = null,
    val categorySystemKey: String? = null,
    val customFields: List<ExpenseCustomFieldValue>? = null,
    val division: String? = null,
    val areaId: String? = null,
    val areaName: String? = null,
    val resellerId: String? = null,
    val resellerName: String? = null,
    val ictPersonId: String? = null,
    val ictPersonName: String? = null,
    val billMonthKey: String? = null,
    val rentType: String? = null,
    val companyId: String? = null,
    val companyName: String? = null,
    val invoiceNo: String? = null,
    val invoiceDate: String? = null,
    val productItems: List<ProductPurchaseLine>? = null,
)

@Serializable
data class WorkflowEntryRequest(
    val kind: String = "expense",
    val txDate: String,
    val amount: String,
    val remarks: String = "",
    val fundSourceId: String,
    val category: String,
    val categoryId: String,
    val answers: JsonObject,
    val receipt: ReceiptUpload? = null,
)

@Serializable
data class ExpenseReturnCandidate(
    val transaction: LedgerTransaction = LedgerTransaction(),
    val returnedPaisa: Long = 0L,
    val remainingPaisa: Long = 0L,
)

@Serializable
data class EmployeePayrollAdvanceLine(
    val advanceNo: String = "",
    val issuedDate: String = "",
    val principalPaisa: Long = 0L,
    val remainingPaisa: Long = 0L,
    val purpose: String = "",
)

@Serializable
data class EmployeePayrollLoanLine(
    val loanNo: String = "",
    val issuedDate: String = "",
    val principalPaisa: Long = 0L,
    val remainingPaisa: Long = 0L,
    val monthlyInstallmentPaisa: Long = 0L,
)

@Serializable
data class EmployeePayrollSummary(
    val employeeId: String = "",
    val employeeName: String = "",
    val monthKey: String = "",
    val monthlySalaryPaisa: Long = 0L,
    val bonusPaisa: Long = 0L,
    val otherDeductionPaisa: Long = 0L,
    val advancesPaisa: Long = 0L,
    val advances: List<EmployeePayrollAdvanceLine> = emptyList(),
    val paidPaisa: Long = 0L,
    val paymentCount: Int = 0,
    val remainingPaisa: Long = 0L,
    val loans: List<EmployeePayrollLoanLine> = emptyList(),
    val loanRemainingPaisa: Long = 0L,
    val loanLimitPaisa: Long = 0L,
    val loanAvailablePaisa: Long? = null,
)

// Finance routes retained by the current API contract. The primary Android entry UI
// remains the workflow-driven POST /entries journey.
@Serializable
data class AdvanceCreateRequest(
    val employeeId: String,
    val issuedDate: String,
    val monthKey: String? = null,
    val amountPaisa: Long,
    val department: String,
    val fundSourceId: String,
    val paymentMethod: String,
    val purpose: String,
)

@Serializable
data class SalaryPayRequest(
    val employeeId: String,
    val monthKey: String,
    val paidDate: String,
    val baseSalaryPaisa: Long? = null,
    val payAmountPaisa: Long? = null,
    val bonusPaisa: Long? = null,
    val otherDeductionPaisa: Long? = null,
    val paymentMethod: String,
    val referenceNo: String? = null,
    val department: String,
    val head: String? = null,
    val fundSourceId: String,
    val notes: String? = null,
    val receipt: ReceiptUpload? = null,
)

@Serializable
data class LoanIssueRequest(
    val employeeId: String,
    val issuedDate: String,
    val amountPaisa: Long,
    val monthlyInstallmentPaisa: Long? = null,
    val paymentMethod: String,
    val referenceNo: String? = null,
    val department: String,
    val head: String? = null,
    val fundSourceId: String,
    val purpose: String,
    val receipt: ReceiptUpload? = null,
)

@Serializable
data class LoanRepayRequest(
    val paidDate: String,
    val amountPaisa: Long,
    val paymentMethod: String,
    val referenceNo: String? = null,
    val department: String,
    val head: String? = null,
    val fundSourceId: String,
    val note: String? = null,
    val receipt: ReceiptUpload? = null,
)

@Serializable
data class RentPaymentCreateRequest(
    val rentItemId: String,
    val monthKey: String,
    val paidDate: String,
    val amountPaisa: Long,
    val department: String,
    val fundSourceId: String,
    val paymentMethod: String,
    val referenceNo: String? = null,
    val notes: String? = null,
    val receipt: ReceiptUpload? = null,
)

// --- Locks, Audit, Activity, Admin ---

@Serializable
data class PeriodLock(
    val id: String = "",
    val periodKey: String = "",
    val label: String = "",
    val openingPaisa: Long = 0L,
    val incomePaisa: Long = 0L,
    val expensePaisa: Long = 0L,
    val closingPaisa: Long = 0L,
    val lockedAt: String = "",
    val lockedById: String = "",
    val lockedByName: String = "",
    val note: String? = null,
)

@Serializable
data class LockPeriodRequest(
    val periodKey: String,
    val note: String = "",
)

@Serializable
data class UnlockPeriodRequest(
    val reason: String,
    val password: String,
)

@Serializable
data class AuditChainEntry(
    val seq: Int = 0,
    val at: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val eventType: String = "",
    val entryId: String = "",
    val voucherNo: String = "",
    val reason: String = "",
    val diff: List<FieldDiff> = emptyList(),
    val amountDeltaPaisa: Long = 0L,
    val prevHash: String = "",
    val entryHash: String = "",
)

@Serializable
data class BrokenAuditLink(
    val seq: Int = 0,
    val voucherNo: String = "",
    val issue: String = "",
)

@Serializable
data class AuditStateMismatch(
    val txId: String = "",
    val voucherNo: String = "",
    val issue: String = "",
)

@Serializable
data class ChainVerificationResult(
    val ok: Boolean = false,
    val totalEntries: Int = 0,
    val checkedAt: String = "",
    val brokenLinks: List<BrokenAuditLink> = emptyList(),
    val stateMismatches: List<AuditStateMismatch> = emptyList(),
)

@Serializable
data class ActivityEvent(
    val id: String = "",
    val at: String = "",
    val by: String = "",
    val action: String = "",
    val voucherNo: String? = null,
    val head: String? = null,
    val amountPaisa: Long? = null,
    val detail: String? = null,
)

@Serializable
data class SecurityEventMeta(
    val browser: String? = null,
    val os: String? = null,
    val device: String? = null,
    val ua: String? = null,
    val deviceId: String? = null,
    val screen: String? = null,
    val tz: String? = null,
    val lang: String? = null,
    val host: String? = null,
    val mac: String? = null,
    val newDevice: Boolean? = null,
)

@Serializable
data class SecurityEvent(
    val id: String = "",
    val at: String = "",
    val type: String = "",
    val username: String = "",
    val ip: String = "",
    val detail: String = "",
    val meta: SecurityEventMeta? = null,
)

@Serializable
data class AdminCreateUserRequest(
    val username: String,
    val displayName: String,
    val password: String,
    val role: String,
)

@Serializable
data class AdminUpdateUserRequest(
    val username: String? = null,
    val displayName: String? = null,
    val role: String? = null,
    val phoneNumber: String? = null,
    val email: String? = null,
)

@Serializable
data class AdminDisableUserRequest(val disabled: Boolean)

@Serializable
data class AdminResetPasswordRequest(val password: String)

@Serializable
data class AdminUserUpdateEnvelope(
    val ok: Boolean = true,
    val user: AdminUserSummary,
)

@Serializable
data class RestoreJsonRequest(
    val password: String,
    val backup: JsonElement,
)

@Serializable
data class RestoreSqliteResponse(
    val ok: Boolean = true,
    val transactionCount: Int = 0,
    val previousDatabasePath: String = "",
)

@Serializable
data class WipeDatabaseRequest(
    val password: String,
    val confirmText: String = "WIPE",
    val includeUsers: Boolean = false,
)

@Serializable
data class WipeDatabaseResponse(
    val ok: Boolean = true,
    val factoryReset: Boolean = false,
)

// --- Excel Import ---

@Serializable
data class RowIssue(
    val level: String = "info",
    val message: String = "",
)

@Serializable
data class PayrollHint(
    val employeeRef: String = "",
    val type: String = "salary",
)

@Serializable
data class PlanEntry(
    val id: String = "",
    val include: Boolean = true,
    val source: String = "",
    val skipReason: String? = null,
    val issues: List<RowIssue> = emptyList(),
    val kind: String = "expense",
    val txDate: String = "",
    val amount: String = "",
    val department: String = "",
    val head: String = "",
    val subCategory: String = "",
    val paymentMethod: String = "",
    val counterparty: String = "",
    val purpose: String = "",
    val referenceNo: String = "",
    val notes: String = "",
    val fundSource: String = "",
    val guessed: List<String> = emptyList(),
    val coveredBy: String? = null,
    val payrollHint: PayrollHint? = null,
)

@Serializable
data class PlanEmployee(
    val id: String = "",
    val include: Boolean = true,
    val source: String = "",
    val skipReason: String? = null,
    val issues: List<RowIssue> = emptyList(),
    val key: String = "",
    val name: String = "",
    val role: String = "",
    val branch: String = "",
    val department: String = "",
    val monthlySalary: String = "",
    val linkExistingId: String = "",
)

@Serializable
data class PlanSalaryPayment(
    val id: String = "",
    val include: Boolean = true,
    val source: String = "",
    val skipReason: String? = null,
    val issues: List<RowIssue> = emptyList(),
    val existingAction: String? = null,
    val existingMatch: String? = null,
    val employeeRef: String = "",
    val type: String = "salary",
    val txDate: String = "",
    val monthKey: String = "",
    val amount: String = "",
    val paymentMethod: String = "",
    val department: String = "",
    val fundSource: String = "",
    val note: String = "",
)

@Serializable
data class PlanLoan(
    val id: String = "",
    val include: Boolean = true,
    val source: String = "",
    val skipReason: String? = null,
    val issues: List<RowIssue> = emptyList(),
    val existingAction: String? = null,
    val existingMatch: String? = null,
    val employeeRef: String = "",
    val txDate: String = "",
    val amount: String = "",
    val paymentMethod: String = "",
    val department: String = "",
    val fundSource: String = "",
    val purpose: String = "",
    val referenceNo: String = "",
)

@Serializable
data class PlanLoanRepayment(
    val id: String = "",
    val include: Boolean = true,
    val source: String = "",
    val skipReason: String? = null,
    val issues: List<RowIssue> = emptyList(),
    val employeeRef: String = "",
    val loanRef: String = "",
    val txDate: String = "",
    val amount: String = "",
    val paymentMethod: String = "",
    val department: String = "",
    val fundSource: String = "",
    val treatment: String = "review",
    val note: String = "",
)

@Serializable
data class PlanRentItem(
    val id: String = "",
    val include: Boolean = true,
    val source: String = "",
    val skipReason: String? = null,
    val issues: List<RowIssue> = emptyList(),
    val name: String = "",
    val category: String = "regular",
    val monthlyAmount: String = "",
    val urgentAmount: String = "",
    val department: String = "",
    val notes: String = "",
    val linkExistingId: String = "",
)

@Serializable
data class SheetTotals(
    val income: Double = 0.0,
    val expense: Double = 0.0,
    val balance: Double = 0.0,
    val salaryPaid: Double = 0.0,
    val salaryPending: Double = 0.0,
    val loanIssued: Double = 0.0,
    val loanPaid: Double = 0.0,
    val rentRegular: Double = 0.0,
    val rentUrgent: Double = 0.0,
)

@Serializable
data class ImportPlan(
    val version: Int = 1,
    val fileName: String = "",
    val fileHash: String = "",
    val sheetMonth: String = "",
    val sheetOpeningBalance: Double? = null,
    val defaultFundSource: String = "",
    val openingPaidBy: String? = null,
    val shortfallPaidBy: String? = null,
    val entries: List<PlanEntry> = emptyList(),
    val employees: List<PlanEmployee> = emptyList(),
    val salaryPayments: List<PlanSalaryPayment> = emptyList(),
    val loans: List<PlanLoan> = emptyList(),
    val loanRepayments: List<PlanLoanRepayment> = emptyList(),
    val rentItems: List<PlanRentItem> = emptyList(),
    val sheetTotals: SheetTotals = SheetTotals(),
    val notes: List<String> = emptyList(),
)

@Serializable
data class ReconcileLine(
    val label: String = "",
    val sheet: Double? = null,
    val imported: Double? = null,
    val ok: Boolean? = null,
    val detail: String? = null,
)

@Serializable
data class FundProjection(
    val fundSource: String = "",
    val existingBalance: Double = 0.0,
    val incoming: Double = 0.0,
    val outgoing: Double = 0.0,
    val closing: Double = 0.0,
)

@Serializable
data class ImportCounts(
    val entries: Int = 0,
    val employees: Int = 0,
    val salaryPayments: Int = 0,
    val loans: Int = 0,
    val loanRepayments: Int = 0,
    val rentItems: Int = 0,
    val skipped: Int = 0,
)

@Serializable
data class ImportExistingRef(
    val id: String = "",
    val label: String = "",
)

@Serializable
data class ImportExistingEmployee(
    val id: String = "",
    val name: String = "",
    val code: String = "",
)

@Serializable
data class ImportValidation(
    val plan: ImportPlan = ImportPlan(),
    val errorCount: Int = 0,
    val warnCount: Int = 0,
    val planIssues: List<RowIssue> = emptyList(),
    val reconcile: List<ReconcileLine> = emptyList(),
    val funds: List<FundProjection> = emptyList(),
    val counts: ImportCounts = ImportCounts(),
    val newHeads: List<String> = emptyList(),
    val newDepartments: List<String> = emptyList(),
    val fundSources: List<String> = emptyList(),
    val existingLoans: List<ImportExistingRef> = emptyList(),
    val existingEmployees: List<ImportExistingEmployee> = emptyList(),
)

@Serializable
data class ImportValidationEnvelope(
    val validation: ImportValidation,
)

@Serializable
data class ImportValidateRequest(
    val plan: ImportPlan,
)

@Serializable
data class ImportCommitRequest(
    val plan: ImportPlan,
    val password: String,
)

@Serializable
data class ImportCommitResponse(
    val ok: Boolean = true,
    val result: Map<String, JsonElement> = emptyMap(),
)
