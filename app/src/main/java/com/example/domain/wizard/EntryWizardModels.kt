package com.example.domain.wizard

import com.example.core.media.PreparedUploadFile
import com.example.data.model.DepartmentRecord
import com.example.data.model.Employee
import com.example.data.model.EmployeeLoan
import com.example.data.model.FundSource
import com.example.data.model.LedgerHead
import com.example.data.model.RentItem

enum class WizardStepId {
    KIND,
    INCOME_CATEGORY,
    ORIGINAL_EXPENSE,
    CHANNEL,
    BANK,
    BRANCH,
    SOURCE,
    METHOD,
    DEPT,
    CATEGORY,
    PERSON,
    LOAN,
    MONTH,
    PAY_VIA,
    MOBILE,
    FUND_SOURCE,
    REMARKS,
    AMOUNT,
    REVIEW,
}

enum class ExpenseCategoryGroup(val wireName: String) {
    GENERAL("general"),
    SALARY("salary"),
    SALARY_ADVANCE("salary_advance"),
    LOAN_ISSUE("loan_issue"),
    RENT("rent"),
    ;

    companion object {
        fun fromCategory(category: String): ExpenseCategoryGroup {
            return when (category.trim().lowercase()) {
                "salary" -> SALARY
                "salary advance" -> SALARY_ADVANCE
                "loan" -> LOAN_ISSUE
                "rent" -> RENT
                else -> GENERAL
            }
        }
    }
}

data class EmployeeOption(
    val employee: Employee,
    val label: String,
)

data class WizardReviewRow(
    val stepId: WizardStepId,
    val label: String,
    val value: String,
)

data class WizardMasterData(
    val heads: List<LedgerHead> = emptyList(),
    val departments: List<DepartmentRecord> = emptyList(),
    val employees: List<Employee> = emptyList(),
    val loans: List<EmployeeLoan> = emptyList(),
    val rentItems: List<RentItem> = emptyList(),
    val fundSources: List<FundSource> = emptyList(),
    val availablePaisa: Long? = null,
)

data class EntryWizardUiState(
    val kind: String = "", // "", "income", "expense"
    val incomeCategory: String = "general", // general, loan_repayment, expense_return
    val originalExpenseId: String = "",
    val channel: String = "",
    val bankName: String = "",
    val bankBranch: String = "",
    val source: String = "",
    val method: String = "",
    val department: String = "",
    val category: String = "",
    val person: String = "",
    val loanId: String = "",
    val payVia: String = "", // cash, bank, mobile
    val mobileProvider: String = "",
    /** Name of the chosen fund source (resolved to an id from [WizardMasterData.fundSources]). */
    val fundSource: String = "",
    val remarks: String = "",
    val amount: String = "",
    val txDate: String = "",
    val monthKey: String = "",
    val receipt: PreparedUploadFile? = null,
    val stepIndex: Int = 0,
    val error: String = "",
    val busy: Boolean = false,
) {
    val effectiveMonth: String
        get() = monthKey.ifBlank { txDate.take(7) }
}
