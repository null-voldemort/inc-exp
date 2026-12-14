package com.example.domain.wizard

import com.example.core.media.PreparedUploadFile
import com.example.data.model.DepartmentRecord
import com.example.data.model.Employee
import com.example.data.model.ExpenseArea
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseReseller
import com.example.data.model.FundSource
import com.example.data.model.IctPerson
import com.example.data.model.InventoryProduct
import com.example.data.model.LedgerHead
import com.example.data.model.PurchaseCompany
import com.example.data.model.RentItem

/** Read models required by the web application's server-defined expense workflow forms. */
data class WorkflowEntryMasterData(
    val categories: List<ExpenseCategory> = emptyList(),
    val departments: List<DepartmentRecord> = emptyList(),
    val employees: List<Employee> = emptyList(),
    val areas: List<ExpenseArea> = emptyList(),
    val resellers: List<ExpenseReseller> = emptyList(),
    val ictPeople: List<IctPerson> = emptyList(),
    val rentItems: List<RentItem> = emptyList(),
    val companies: List<PurchaseCompany> = emptyList(),
    val products: List<InventoryProduct> = emptyList(),
    val heads: List<LedgerHead> = emptyList(),
    val funds: List<FundSource> = emptyList(),
)

data class WorkflowLineAnswer(
    val productId: String = "",
    val quantity: String = "1",
    val unitPrice: String = "",
)

data class ExpandedWorkflowStep(
    val id: String,
    val step: com.example.data.model.ExpenseWorkflowStep,
    val paymentPart: String? = null,
)

data class WorkflowEntryUiState(
    val selectedCategoryId: String = "",
    val answers: Map<String, String> = emptyMap(),
    val lineAnswers: Map<String, List<WorkflowLineAnswer>> = emptyMap(),
    val stepIndex: Int = 0,
    val txDate: String = "",
    val receipt: PreparedUploadFile? = null,
    val error: String = "",
    val busy: Boolean = false,
    val review: Boolean = false,
)
