package com.example.domain.wizard

import com.example.core.money.Money
import com.example.core.time.DhakaTime
import com.example.data.model.Employee
import com.example.data.model.EmployeeLoan
import com.example.data.model.EntryRequest
import com.example.data.model.ExpenseReturnCandidate
import com.example.data.model.FundSource
import com.example.data.model.ReceiptUpload
import com.example.data.model.RentItem

/**
 * Pure Kotlin state machine matching `src/components/EntryWizard.tsx` and `src/utils/ledger.ts`.
 */
object WizardStepResolver {


    private val BANK_CHANNEL_REGEX = Regex("^bank(\\b|$)", RegexOption.IGNORE_CASE)
    private val CASH_CHANNEL_REGEX = Regex("\\bcash\\b", RegexOption.IGNORE_CASE)

    fun norm(value: String?): String = value.orEmpty().trim().lowercase()

    fun isBankChannel(channel: String?): Boolean =
        BANK_CHANNEL_REGEX.containsMatchIn(channel.orEmpty().trim())

    fun isCashChannel(channel: String?): Boolean {
        val c = channel.orEmpty()
        return !isBankChannel(c) && CASH_CHANNEL_REGEX.containsMatchIn(c)
    }

    fun isCashIncome(state: EntryWizardUiState): Boolean =
        state.kind == "income" && state.incomeCategory == "general" && isCashChannel(state.channel)

    fun isMobileChannel(channel: String?): Boolean =
        Regex("mobile|b\\s*kash|nagad|rocket|upay|tap", RegexOption.IGNORE_CASE).containsMatchIn(channel.orEmpty())

    fun channelOptions(data: WizardMasterData): List<String> =
        data.heads.filter { it.kind == "income" && it.active }.map { it.name }.distinct()

    fun incomeMethodOptions(data: WizardMasterData): List<String> =
        data.heads.filter { it.kind == "income_method" && it.active }.map { it.name }

    fun bankOptions(data: WizardMasterData): List<String> =
        data.heads.filter { it.kind == "bank" && it.active }.map { it.name }

    fun expenseMethodOptions(data: WizardMasterData): List<String> =
        data.heads.filter { it.kind == "expense_method" && it.active }.map { it.name }

    fun mobileBankingOptions(data: WizardMasterData): List<String> =
        data.heads.filter { it.kind == "mobile_banking" && it.active }.map { it.name }

    fun branchOptions(data: WizardMasterData): List<String> =
        data.heads.filter { it.kind == "branch" && it.active }.map { it.name }

    fun payeeOptions(data: WizardMasterData): List<String> =
        data.heads.filter { it.kind == "payee" && it.active }.map { it.name }

    fun sourceOptions(data: WizardMasterData): List<String> =
        data.heads.filter { it.kind == "source" && it.active }.map { it.name }

    fun departmentOptions(data: WizardMasterData): List<String> =
        data.departments.filter { it.active && it.division != "ict" }.map { it.name }

    fun categoryOptions(data: WizardMasterData): List<String> =
        data.heads.filter { it.kind == "category" && it.active }.map { it.name }.distinct()

    /** Fund sources are created by an admin; none are built in. Only active ones can take new entries. */
    fun fundSourceOptions(data: WizardMasterData): List<String> =
        data.fundSources.filter { it.active }.map { it.name }

    fun matchedFundSource(state: EntryWizardUiState, data: WizardMasterData): FundSource? {
        val target = norm(state.fundSource)
        if (target.isEmpty()) return null
        return data.fundSources.firstOrNull { it.active && norm(it.name) == target }
    }

    fun activeRentItems(data: WizardMasterData): List<RentItem> =
        data.rentItems.filter { it.active }

    fun employeeOptions(data: WizardMasterData): List<EmployeeOption> {
        val repaymentEmpIds = data.loans
            .filter { it.status == "active" && it.remainingPaisa > 0L }
            .map { it.employeeId }
            .toSet()
        val selectable = data.employees.filter { it.active || it.id in repaymentEmpIds }
        val counts = HashMap<String, Int>()
        selectable.forEach { e ->
            val key = norm(e.name)
            counts[key] = (counts[key] ?: 0) + 1
        }
        return selectable.map { e ->
            val dup = (counts[norm(e.name)] ?: 0) > 1
            EmployeeOption(
                employee = e,
                label = if (dup) "${e.name} (${e.code})" else e.name,
            )
        }
    }

    fun personOptions(data: WizardMasterData): List<String> =
        employeeOptions(data).map { it.label } + payeeOptions(data)

    fun matchedEmployee(state: EntryWizardUiState, data: WizardMasterData): Employee? {
        val target = norm(state.person)
        if (target.isEmpty()) return null
        return employeeOptions(data).firstOrNull { opt ->
            norm(opt.label) == target || norm(opt.employee.name) == target
        }?.employee
    }

    fun matchedRentItem(state: EntryWizardUiState, data: WizardMasterData): RentItem? {
        val target = norm(state.person)
        if (target.isEmpty()) return null
        return activeRentItems(data).firstOrNull { norm(it.name) == target }
    }

    fun employeeActiveLoans(state: EntryWizardUiState, data: WizardMasterData): List<EmployeeLoan> {
        val emp = matchedEmployee(state, data) ?: return emptyList()
        return data.loans.filter {
            it.employeeId == emp.id && it.status == "active" && it.remainingPaisa > 0L
        }
    }

    fun selectedLoan(state: EntryWizardUiState, data: WizardMasterData): EmployeeLoan? {
        if (state.loanId.isBlank()) return null
        return employeeActiveLoans(state, data).firstOrNull { it.id == state.loanId }
    }

    fun expenseGroup(state: EntryWizardUiState): ExpenseCategoryGroup =
        if (state.kind == "expense") ExpenseCategoryGroup.fromCategory(state.category) else ExpenseCategoryGroup.GENERAL

    fun showsMonthOnReview(state: EntryWizardUiState): Boolean {
        val group = expenseGroup(state)
        return state.kind == "expense" && (
            group == ExpenseCategoryGroup.SALARY ||
                group == ExpenseCategoryGroup.SALARY_ADVANCE ||
                group == ExpenseCategoryGroup.RENT
            )
    }

    fun listed(options: List<String>, value: String): String? {
        val key = norm(value)
        if (key.isEmpty()) return null
        return options.firstOrNull { norm(it) == key }
    }

    fun requiresLoanFundSelection(state: EntryWizardUiState, data: WizardMasterData): Boolean {
        if (state.kind != "income" || state.incomeCategory != "loan_repayment") return false
        val loan = selectedLoan(state, data) ?: return false
        return data.fundSources.none { it.active && it.id == loan.fundSourceId }
    }

    fun resolveSteps(state: EntryWizardUiState, data: WizardMasterData): List<WizardStepId> {
        if (state.kind == "income") {
            val steps = mutableListOf(WizardStepId.KIND, WizardStepId.INCOME_CATEGORY)
            when (state.incomeCategory) {
                "general" -> {
                    steps += WizardStepId.CHANNEL
                    when {
                        isBankChannel(state.channel) -> {
                            steps += WizardStepId.BANK
                            steps += WizardStepId.BRANCH
                            steps += WizardStepId.METHOD
                        }
                        isMobileChannel(state.channel) -> steps += WizardStepId.MOBILE
                    }
                    steps += WizardStepId.SOURCE
                    steps += WizardStepId.FUND_SOURCE
                    steps += WizardStepId.REMARKS
                    steps += WizardStepId.AMOUNT
                }
                "expense_return" -> {
                    steps += WizardStepId.ORIGINAL_EXPENSE
                    // The web wizard places optional remarks before the amount for every income path.
                    steps += WizardStepId.REMARKS
                    steps += WizardStepId.AMOUNT
                    steps += WizardStepId.CHANNEL
                    when {
                        isBankChannel(state.channel) -> {
                            steps += WizardStepId.BANK
                            steps += WizardStepId.BRANCH
                            steps += WizardStepId.METHOD
                        }
                        isMobileChannel(state.channel) -> steps += WizardStepId.MOBILE
                    }
                    steps += WizardStepId.SOURCE
                    steps += WizardStepId.FUND_SOURCE
                }
                "loan_repayment" -> {
                    steps += WizardStepId.PERSON
                    steps += WizardStepId.LOAN
                    if (requiresLoanFundSelection(state, data)) steps += WizardStepId.FUND_SOURCE
                    steps += WizardStepId.REMARKS
                    steps += WizardStepId.AMOUNT
                }
                else -> return listOf(WizardStepId.KIND, WizardStepId.INCOME_CATEGORY)
            }
            steps += WizardStepId.REVIEW
            return steps
        }
        if (state.kind == "expense") {
            val group = expenseGroup(state)
            val steps = mutableListOf(
                WizardStepId.KIND,
                WizardStepId.DEPT,
                WizardStepId.CATEGORY,
                WizardStepId.PERSON,
            )
            if (group == ExpenseCategoryGroup.SALARY || group == ExpenseCategoryGroup.SALARY_ADVANCE || group == ExpenseCategoryGroup.RENT) {
                steps += WizardStepId.MONTH
            }
            steps += WizardStepId.PAY_VIA
            when (state.payVia) {
                "bank" -> { steps += WizardStepId.BANK; steps += WizardStepId.METHOD }
                "mobile" -> steps += WizardStepId.MOBILE
            }
            steps += WizardStepId.FUND_SOURCE
            steps += WizardStepId.REMARKS
            steps += WizardStepId.AMOUNT
            steps += WizardStepId.REVIEW
            return steps
        }
        return listOf(WizardStepId.KIND)
    }

    fun currentStep(state: EntryWizardUiState, data: WizardMasterData): WizardStepId {
        val steps = resolveSteps(state, data)
        return steps[state.stepIndex.coerceIn(0, steps.lastIndex)]
    }

    fun validateStep(
        stepId: WizardStepId,
        state: EntryWizardUiState,
        data: WizardMasterData,
        returnCandidate: ExpenseReturnCandidate? = null,
    ): String? {
        fun fromList(options: List<String>, value: String, noun: String): String? {
            if (listed(options, value) != null) return null
            return if (options.isNotEmpty()) "Pick a $noun from the list." else "No $noun is set up yet. Ask an admin to add one."
        }

        val group = expenseGroup(state)
        return when (stepId) {
            WizardStepId.KIND -> if (state.kind == "income" || state.kind == "expense") null else "Choose Income or Expense."
            WizardStepId.INCOME_CATEGORY -> if (state.incomeCategory in setOf("general", "loan_repayment", "expense_return")) null else "Choose an income type."
            WizardStepId.ORIGINAL_EXPENSE -> when {
                state.originalExpenseId.isBlank() -> "Find and select the original expense being returned."
                returnCandidate == null || returnCandidate.transaction.id != state.originalExpenseId -> "Refresh and select an available original expense."
                returnCandidate.remainingPaisa <= 0L -> "This expense has already been fully returned."
                else -> null
            }
            WizardStepId.CHANNEL -> fromList(channelOptions(data), state.channel, "channel")
            WizardStepId.BANK -> fromList(bankOptions(data), state.bankName, "bank")
            WizardStepId.BRANCH -> fromList(branchOptions(data), state.bankBranch, "branch")
            WizardStepId.SOURCE -> if (state.source.isNotBlank()) null else if (state.incomeCategory == "expense_return") "Enter who returned the money." else "Enter who sent or provided the money."
            WizardStepId.METHOD -> {
                val options = if (state.kind == "income") incomeMethodOptions(data) else expenseMethodOptions(data)
                if (listed(options, state.method) != null) null else fromList(options, state.method, "payment method")
            }
            WizardStepId.MONTH -> if (DhakaTime.isValidMonthKey(state.effectiveMonth)) null else "Choose a valid month (YYYY-MM)."
            WizardStepId.PAY_VIA -> if (state.payVia in setOf("cash", "bank", "mobile")) null else "Choose Cash, Bank or Mobile Banking."
            WizardStepId.MOBILE -> if (listed(mobileBankingOptions(data), state.mobileProvider) != null) null else fromList(mobileBankingOptions(data), state.mobileProvider, "mobile banking service")
            WizardStepId.DEPT -> fromList(departmentOptions(data), state.department, "department")
            WizardStepId.CATEGORY -> fromList(categoryOptions(data), state.category, "category")
            WizardStepId.PERSON -> {
                if (state.kind == "income" && state.incomeCategory == "loan_repayment") {
                    val employee = matchedEmployee(state, data)
                    when {
                        employee == null -> "Pick the employee who is repaying the loan."
                        employeeActiveLoans(state, data).isEmpty() -> "This employee has no outstanding loan to repay."
                        else -> null
                    }
                } else if (group == ExpenseCategoryGroup.RENT) {
                    if (matchedRentItem(state, data) != null) null else "Pick a rent item from the list."
                } else if (group != ExpenseCategoryGroup.GENERAL) {
                    if (matchedEmployee(state, data) != null) null else "Pick an employee from the list. ${state.category} updates payroll/loan records, so it must be an employee."
                } else {
                    fromList(personOptions(data), state.person, "name")
                }
            }
            WizardStepId.LOAN -> if (selectedLoan(state, data) != null) null else "Select the outstanding loan being repaid."
            WizardStepId.FUND_SOURCE -> when {
                data.fundSources.none { it.active } -> "No fund source is set up yet. Ask an admin to add one."
                matchedFundSource(state, data) != null -> null
                state.kind == "income" -> "Choose the fund source that received this money."
                else -> "Choose the fund source this was paid from."
            }
            WizardStepId.REMARKS -> if (state.remarks.length <= 400) null else "Remarks must be 400 characters or fewer."
            WizardStepId.AMOUNT -> {
                val p = Money.toPaisa(state.amount)
                if (p == null || p <= 0L) return "Enter an amount greater than ৳0.00. Negative amounts are not allowed."
                if (state.kind == "expense" && data.availablePaisa != null && p > maxOf(0L, data.availablePaisa)) {
                    return "Not enough income. Available balance is ${Money.formatBDT(maxOf(0L, data.availablePaisa))}. Record the income first."
                }
                if (state.kind == "income" && state.incomeCategory == "expense_return" && returnCandidate != null && p > returnCandidate.remainingPaisa) {
                    return "The remaining amount available to return is ${Money.formatBDT(returnCandidate.remainingPaisa)}."
                }
                if (state.kind == "income" && state.incomeCategory == "loan_repayment") {
                    val loan = selectedLoan(state, data) ?: return "Select the outstanding loan being repaid."
                    if (p > loan.remainingPaisa) return "The selected loan has only ${Money.formatBDT(loan.remainingPaisa)} remaining."
                }
                val emp = matchedEmployee(state, data)
                if (state.kind == "expense" && group == ExpenseCategoryGroup.LOAN_ISSUE && emp != null && emp.loanLimitPaisa > 0L) {
                    val activeLoanPaisa = employeeActiveLoans(state, data).sumOf { it.remainingPaisa }
                    if (activeLoanPaisa + p > emp.loanLimitPaisa) {
                        val remainingCap = maxOf(0L, emp.loanLimitPaisa - activeLoanPaisa)
                        return "${emp.name}'s loan limit is ${Money.formatBDT(emp.loanLimitPaisa)} (active: ${Money.formatBDT(activeLoanPaisa)}, available: ${Money.formatBDT(remainingCap)})."
                    }
                }
                null
            }
            WizardStepId.REVIEW -> null
        }
    }

    // --- Upstream Change Clearing Rules ---

    fun selectKind(state: EntryWizardUiState, nextKind: String): EntryWizardUiState {
        if (nextKind == state.kind) {
            return state.copy(stepIndex = 1, error = "")
        }
        return state.copy(
            kind = nextKind,
            incomeCategory = "general",
            originalExpenseId = "",
            channel = "",
            bankName = "",
            bankBranch = "",
            source = "",
            method = "",
            department = "",
            category = "",
            person = "",
            loanId = "",
            payVia = "",
            mobileProvider = "",
            monthKey = "",
            stepIndex = 1,
            error = "",
        )
    }

    fun selectIncomeCategory(state: EntryWizardUiState, nextCategory: String): EntryWizardUiState {
        val cleared = if (nextCategory != state.incomeCategory) {
            state.copy(incomeCategory = nextCategory, person = "", loanId = "", originalExpenseId = "", channel = "", bankName = "", bankBranch = "", method = "", mobileProvider = "", source = "", fundSource = "", amount = "", error = "")
        } else {
            state.copy(error = "")
        }
        return cleared.copy(stepIndex = cleared.stepIndex + 1)
    }

    fun selectChannel(state: EntryWizardUiState, nextChannel: String): EntryWizardUiState {
        val cleared = if (norm(nextChannel) != norm(state.channel)) {
            state.copy(
                channel = nextChannel,
                bankName = "",
                bankBranch = "",
                method = "",
                mobileProvider = "",
                error = "",
            )
        } else {
            state.copy(channel = nextChannel, error = "")
        }
        return cleared.copy(stepIndex = cleared.stepIndex + 1)
    }

    fun selectDepartment(state: EntryWizardUiState, nextDept: String): EntryWizardUiState {
        return state.copy(
            department = nextDept,
            error = "",
            stepIndex = state.stepIndex + 1,
        )
    }

    fun selectExpenseCategory(state: EntryWizardUiState, nextCategory: String): EntryWizardUiState {
        val cleared = if (norm(nextCategory) != norm(state.category)) {
            state.copy(
                category = nextCategory,
                person = "",
                monthKey = "",
                payVia = "",
                mobileProvider = "",
                bankName = "",
                method = "",
                error = "",
            )
        } else {
            state.copy(category = nextCategory, error = "")
        }
        return cleared.copy(stepIndex = cleared.stepIndex + 1)
    }

    fun selectPerson(state: EntryWizardUiState, nextPerson: String, autoAdvance: Boolean): EntryWizardUiState {
        val cleared = if (norm(nextPerson) != norm(state.person)) {
            state.copy(person = nextPerson, loanId = "", error = "")
        } else {
            state.copy(person = nextPerson, error = "")
        }
        return if (autoAdvance) cleared.copy(stepIndex = cleared.stepIndex + 1) else cleared
    }

    fun reviewRows(
        state: EntryWizardUiState,
        data: WizardMasterData,
        returnCandidate: ExpenseReturnCandidate? = null,
    ): List<WizardReviewRow> {
        val rows = mutableListOf<WizardReviewRow>()
        val emp = matchedEmployee(state, data)
        val rent = matchedRentItem(state, data)
        val loan = selectedLoan(state, data)
        val group = expenseGroup(state)
        val selectedFund = matchedFundSource(state, data)
            ?: loan?.fundSourceId?.let { id -> data.fundSources.firstOrNull { it.active && it.id == id } }

        if (state.kind.isNotEmpty()) {
            rows += WizardReviewRow(WizardStepId.KIND, "Type", if (state.kind == "income") "Income (Money In)" else "Expense (Money Out)")
        }
        if (state.kind == "income") {
            val incomeLabel = when (state.incomeCategory) {
                "loan_repayment" -> "Loan Repayment"
                "expense_return" -> "Expense Return"
                else -> "General Income"
            }
            rows += WizardReviewRow(WizardStepId.INCOME_CATEGORY, "Income type", incomeLabel)
            when (state.incomeCategory) {
                "loan_repayment" -> {
                    rows += WizardReviewRow(WizardStepId.PERSON, "Repaid by", emp?.name ?: state.person)
                    if (loan != null) rows += WizardReviewRow(WizardStepId.LOAN, "Loan", "${loan.loanNo} · ${Money.formatBDT(loan.remainingPaisa)} remaining")
                    if (WizardStepId.FUND_SOURCE in resolveSteps(state, data)) {
                        rows += WizardReviewRow(WizardStepId.FUND_SOURCE, "Into fund", selectedFund?.name.orEmpty())
                    }
                    rows += WizardReviewRow(WizardStepId.REMARKS, "Remarks", state.remarks.trim().ifEmpty { "—" })
                    rows += WizardReviewRow(WizardStepId.AMOUNT, "Amount", Money.toPaisa(state.amount)?.let { Money.formatBDT(it) } ?: state.amount)
                }
                "expense_return" -> {
                    rows += WizardReviewRow(WizardStepId.ORIGINAL_EXPENSE, "Original expense", returnCandidate?.let { "${it.transaction.voucherNo} · ${it.transaction.counterparty}" } ?: state.originalExpenseId)
                    rows += WizardReviewRow(WizardStepId.REMARKS, "Remarks", state.remarks.trim().ifEmpty { "—" })
                    rows += WizardReviewRow(WizardStepId.AMOUNT, "Returned amount", Money.toPaisa(state.amount)?.let { Money.formatBDT(it) } ?: state.amount)
                    rows += WizardReviewRow(WizardStepId.CHANNEL, "Receiving channel", state.channel)
                    if (isBankChannel(state.channel)) {
                        rows += WizardReviewRow(WizardStepId.BANK, "Bank", state.bankName)
                        rows += WizardReviewRow(WizardStepId.BRANCH, "Branch", state.bankBranch)
                        rows += WizardReviewRow(WizardStepId.METHOD, "Method", state.method)
                    } else if (isMobileChannel(state.channel)) {
                        rows += WizardReviewRow(WizardStepId.MOBILE, "Service", state.mobileProvider)
                    }
                    rows += WizardReviewRow(WizardStepId.SOURCE, "Returned by", state.source)
                    rows += WizardReviewRow(WizardStepId.FUND_SOURCE, "Into fund", selectedFund?.name.orEmpty())
                }
                else -> {
                    rows += WizardReviewRow(WizardStepId.CHANNEL, "Channel", state.channel)
                    if (isBankChannel(state.channel)) {
                        rows += WizardReviewRow(WizardStepId.BANK, "Bank", state.bankName)
                        rows += WizardReviewRow(WizardStepId.BRANCH, "Branch", state.bankBranch)
                        rows += WizardReviewRow(WizardStepId.METHOD, "Method", state.method)
                    } else if (isMobileChannel(state.channel)) {
                        rows += WizardReviewRow(WizardStepId.MOBILE, "Service", state.mobileProvider)
                    }
                    rows += WizardReviewRow(WizardStepId.SOURCE, "Received from", state.source)
                    rows += WizardReviewRow(WizardStepId.FUND_SOURCE, "Into fund", selectedFund?.name.orEmpty())
                    rows += WizardReviewRow(WizardStepId.REMARKS, "Remarks", state.remarks.trim().ifEmpty { "—" })
                    rows += WizardReviewRow(WizardStepId.AMOUNT, "Amount", Money.toPaisa(state.amount)?.let { Money.formatBDT(it) } ?: state.amount)
                }
            }
        } else if (state.kind == "expense") {
            rows += WizardReviewRow(WizardStepId.DEPT, "Department", state.department)
            rows += WizardReviewRow(WizardStepId.CATEGORY, "Category", state.category)
            rows += WizardReviewRow(WizardStepId.PERSON, if (group == ExpenseCategoryGroup.RENT) "Rent item" else "Paid to", emp?.name ?: rent?.name ?: state.person)
            if (showsMonthOnReview(state)) rows += WizardReviewRow(WizardStepId.MONTH, "For month", state.effectiveMonth)
            rows += WizardReviewRow(WizardStepId.PAY_VIA, "Paid via", when (state.payVia) { "cash" -> "Cash"; "bank" -> "Bank"; "mobile" -> "Mobile · ${state.mobileProvider}"; else -> "" })
            if (state.payVia == "bank") {
                rows += WizardReviewRow(WizardStepId.BANK, "Bank", state.bankName)
                rows += WizardReviewRow(WizardStepId.METHOD, "Method", state.method)
            }
            if (state.payVia == "mobile") rows += WizardReviewRow(WizardStepId.MOBILE, "Service", state.mobileProvider)
            rows += WizardReviewRow(WizardStepId.FUND_SOURCE, "From fund", selectedFund?.name.orEmpty())
            rows += WizardReviewRow(WizardStepId.REMARKS, "Remarks", state.remarks.trim().ifEmpty { "—" })
            rows += WizardReviewRow(WizardStepId.AMOUNT, "Amount", Money.toPaisa(state.amount)?.let { Money.formatBDT(it) } ?: state.amount)
        }
        return rows
    }

    fun buildEntryRequest(
        state: EntryWizardUiState,
        data: WizardMasterData,
        returnCandidate: ExpenseReturnCandidate? = null,
    ): EntryRequest {
        val amountPaisa = Money.toPaisa(state.amount) ?: throw IllegalStateException("Enter a valid positive amount.")
        val receipt = state.receipt?.let { ReceiptUpload(data = it.dataUri, name = it.name) }

        if (state.kind == "income") {
            val emp = matchedEmployee(state, data)
            val loan = selectedLoan(state, data)
            val isRepay = state.incomeCategory == "loan_repayment"
            val isReturn = state.incomeCategory == "expense_return"
            if (isReturn) {
                val candidate = returnCandidate ?: throw IllegalStateException("Select an eligible original expense before recording a return.")
                if (candidate.transaction.id != state.originalExpenseId) {
                    throw IllegalStateException("The selected original expense has changed. Refresh and select it again.")
                }
                if (amountPaisa > candidate.remainingPaisa) {
                    throw IllegalStateException("The remaining amount available to return is ${Money.formatBDT(candidate.remainingPaisa)}.")
                }
            }
            val activeFund = matchedFundSource(state, data)
            val loanFundId = loan?.fundSourceId?.takeIf { id -> data.fundSources.any { it.active && it.id == id } }
            val fundId = activeFund?.id ?: loanFundId.orEmpty()
            val bank = isBankChannel(state.channel)
            val mobile = isMobileChannel(state.channel)
            val channel = if (isRepay) "" else listed(channelOptions(data), state.channel).orEmpty()
            val selectedMethod = when {
                isRepay -> "Cash"
                bank -> listed(incomeMethodOptions(data), state.method).orEmpty()
                mobile -> listed(mobileBankingOptions(data), state.mobileProvider).orEmpty()
                else -> "Cash"
            }
            return EntryRequest(
                kind = "income",
                txDate = state.txDate,
                amountPaisa = amountPaisa,
                remarks = state.remarks.trim(),
                channel = channel,
                bankName = if (bank) listed(bankOptions(data), state.bankName).orEmpty() else "",
                bankBranch = if (bank) listed(branchOptions(data), state.bankBranch).orEmpty() else "",
                incomeCategory = when { isRepay -> "Loan Repayment"; isReturn -> "Expense Return"; else -> "General Income" },
                method = selectedMethod,
                mobileBanking = if (mobile) listed(mobileBankingOptions(data), state.mobileProvider).orEmpty() else "",
                categoryGroup = when { isRepay -> "loan_repayment"; isReturn -> "expense_return"; else -> "general" },
                loanId = if (isRepay) loan?.id.orEmpty() else null,
                originalExpenseId = if (isReturn) state.originalExpenseId else null,
                employeeId = if (isRepay) emp?.id else null,
                personName = if (isRepay) emp?.name.orEmpty() else state.source.trim(),
                fundSourceId = fundId,
                receipt = receipt,
            )
        }

        val group = expenseGroup(state)
        val emp = matchedEmployee(state, data)
        val rent = matchedRentItem(state, data)
        val depts = departmentOptions(data)
        val cats = categoryOptions(data)
        val payee = payeeOptions(data)
        return EntryRequest(
            kind = "expense",
            txDate = state.txDate,
            amountPaisa = amountPaisa,
            remarks = state.remarks.trim(),
            department = listed(depts, state.department).orEmpty(),
            category = listed(cats, state.category).orEmpty(),
            employeeId = emp?.id,
            personName = if (emp != null || group == ExpenseCategoryGroup.RENT) "" else listed(payee, state.person).orEmpty(),
            rentItemId = if (group == ExpenseCategoryGroup.RENT) rent?.id else null,
            payVia = state.payVia,
            bankName = if (state.payVia == "bank") listed(bankOptions(data), state.bankName).orEmpty() else null,
            mobileBanking = if (state.payVia == "mobile") listed(mobileBankingOptions(data), state.mobileProvider).orEmpty() else null,
            method = when (state.payVia) { "cash" -> "Cash"; "mobile" -> listed(mobileBankingOptions(data), state.mobileProvider).orEmpty(); "bank" -> state.method; else -> null },
            monthKey = if (showsMonthOnReview(state)) state.effectiveMonth else null,
            fundSourceId = matchedFundSource(state, data)?.id.orEmpty(),
            receipt = receipt,
        )
    }

    fun titleForStep(stepId: WizardStepId, state: EntryWizardUiState): String {
        val group = expenseGroup(state)
        return when (stepId) {
            WizardStepId.KIND -> "What are you recording?"
            WizardStepId.INCOME_CATEGORY -> "What type of income is this?"
            WizardStepId.ORIGINAL_EXPENSE -> "Find the original expense"
            WizardStepId.CHANNEL -> if (state.incomeCategory == "expense_return") "Where was the returned money received?" else "Which channel did the money come through?"
            WizardStepId.BANK -> "Which bank?"
            WizardStepId.BRANCH -> "Which branch?"
            WizardStepId.SOURCE -> if (state.incomeCategory == "expense_return") "Who returned this money?" else "Who sent or provided the money?"
            WizardStepId.METHOD -> if (state.kind == "income") "How was the money received?" else "Which bank payment method?"
            WizardStepId.DEPT -> "Which department is this for?"
            WizardStepId.CATEGORY -> "What is it for?"
            WizardStepId.PERSON -> when {
                state.kind == "income" -> "Who is returning the loan?"
                group == ExpenseCategoryGroup.RENT -> "Which rent item?"
                else -> "Who was it paid to?"
            }
            WizardStepId.LOAN -> "Which outstanding loan is being repaid?"
            WizardStepId.MONTH -> if (group == ExpenseCategoryGroup.RENT) "Which rent month?" else "Which payroll month?"
            WizardStepId.PAY_VIA -> "How was this expense paid?"
            WizardStepId.MOBILE -> "Which mobile banking service?"
            WizardStepId.FUND_SOURCE -> if (state.kind == "income") "Which fund source received this money?" else "Which fund source paid for this?"
            WizardStepId.REMARKS -> "Remarks (optional)"
            WizardStepId.AMOUNT -> if (state.incomeCategory == "expense_return") "How much was returned?" else "How much?"
            WizardStepId.REVIEW -> "Please check that everything is correct"
        }
    }

    fun hintForStep(stepId: WizardStepId, state: EntryWizardUiState): String? {
        val group = expenseGroup(state)
        return when (stepId) {
            WizardStepId.INCOME_CATEGORY -> "General Income records new funds. Loan Repayment records money returned against an employee loan. Expense Return records unused money returned against an earlier expense."
            WizardStepId.ORIGINAL_EXPENSE -> "Search for the earlier eligible expense. Partial returns are allowed, but the total returned amount cannot exceed the original expense."
            WizardStepId.CHANNEL -> "Choose the receiving channel: Cash, Bank or Mobile Banking."
            WizardStepId.PERSON -> when {
                state.kind == "income" && state.incomeCategory == "loan_repayment" -> "Choose the employee who is returning the loan. Then select the exact outstanding loan."
                group == ExpenseCategoryGroup.RENT -> "This is recorded against the rent item and shows on the Rent tab."
                group != ExpenseCategoryGroup.GENERAL -> "${state.category} updates payroll/loan records, so pick the employee from the list."
                else -> "Pick an employee or payee from the list."
            }
            WizardStepId.LOAN -> "Select the exact outstanding loan so this repayment reduces the correct balance."
            WizardStepId.MONTH -> "Choose the month this salary, advance or rent payment belongs to."
            WizardStepId.PAY_VIA -> "Choose Cash, Bank or Mobile Banking."
            WizardStepId.MOBILE -> "Choose the configured provider such as bKash, Nagad or Rocket."
            WizardStepId.SOURCE -> if (state.incomeCategory == "expense_return") "Enter the person or organization who brought the unused money back." else "Select or type the person, customer or organization that provided the money."
            WizardStepId.FUND_SOURCE -> "Fund sources are the pots of money you track, such as an owner or company account. An admin adds them."
            WizardStepId.REMARKS -> "Optional. Leave blank and tap Next to skip."
            else -> null
        }
    }
}
