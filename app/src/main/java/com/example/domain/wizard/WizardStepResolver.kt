package com.example.domain.wizard

import com.example.core.money.Money
import com.example.core.time.DhakaTime
import com.example.data.model.Employee
import com.example.data.model.EmployeeLoan
import com.example.data.model.EntryRequest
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
        data.departments.filter { it.active }.map { it.name }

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

    fun resolveSteps(state: EntryWizardUiState, data: WizardMasterData): List<WizardStepId> {
        if (state.kind == "income") {
            val cash = isCashIncome(state)
            val steps = mutableListOf(WizardStepId.KIND, WizardStepId.INCOME_CATEGORY)
            if (state.incomeCategory == "general") {
                steps += WizardStepId.CHANNEL
                if (isBankChannel(state.channel)) {
                    steps += WizardStepId.BANK
                    steps += WizardStepId.BRANCH
                }
                if (cash) {
                    steps += WizardStepId.SOURCE
                }
            }
            if (!cash) {
                steps += WizardStepId.METHOD
            }
            if (state.incomeCategory == "loan_repayment") {
                steps += WizardStepId.PERSON
                if (employeeActiveLoans(state, data).isNotEmpty()) {
                    steps += WizardStepId.LOAN
                }
            }
            steps += WizardStepId.FUND_SOURCE
            steps += WizardStepId.REMARKS
            steps += WizardStepId.AMOUNT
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

    fun validateStep(stepId: WizardStepId, state: EntryWizardUiState, data: WizardMasterData): String? {
        fun fromList(options: List<String>, value: String, noun: String): String? {
            if (listed(options, value) != null) return null
            return if (options.isNotEmpty()) {
                "Pick a $noun from the list."
            } else {
                "No $noun is set up yet. Ask an admin to add one."
            }
        }

        val group = expenseGroup(state)
        return when (stepId) {
            WizardStepId.KIND -> if (state.kind == "income" || state.kind == "expense") null else "Choose Income or Expense."
            WizardStepId.INCOME_CATEGORY -> if (state.incomeCategory == "general" || state.incomeCategory == "loan_repayment") null else "Choose an income category."
            WizardStepId.CHANNEL -> fromList(channelOptions(data), state.channel, "channel")
            WizardStepId.BANK -> fromList(bankOptions(data), state.bankName, "bank")
            WizardStepId.BRANCH -> fromList(branchOptions(data), state.bankBranch, "branch")
            WizardStepId.SOURCE -> if (state.source.isNotBlank()) null else "Enter who sent the money."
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
                    fromList(personOptions(data), state.person, "name")
                } else if (group == ExpenseCategoryGroup.RENT) {
                    if (matchedRentItem(state, data) != null) null else "Pick a rent item from the list."
                } else if (group != ExpenseCategoryGroup.GENERAL) {
                    if (matchedEmployee(state, data) != null) {
                        null
                    } else {
                        "Pick an employee from the list. ${state.category} updates payroll/loan records, so it must be an employee."
                    }
                } else {
                    fromList(personOptions(data), state.person, "name")
                }
            }
            WizardStepId.LOAN -> if (selectedLoan(state, data) != null) null else "Select the outstanding loan being repaid."
            WizardStepId.FUND_SOURCE -> when {
                data.fundSources.none { it.active } ->
                    "No fund source is set up yet. Ask an admin to add one."
                matchedFundSource(state, data) != null -> null
                state.kind == "income" -> "Choose the fund source that received this money."
                else -> "Choose the fund source this was paid from."
            }
            WizardStepId.REMARKS -> if (state.remarks.length <= 400) null else "Remarks must be 400 characters or fewer."
            WizardStepId.AMOUNT -> {
                val p = Money.toPaisa(state.amount)
                if (p == null || p <= 0L) {
                    return "Enter an amount greater than ৳0.00. Negative amounts are not allowed."
                }
                val avail = data.availablePaisa
                if (state.kind == "expense" && avail != null && p > maxOf(0L, avail)) {
                    return "Not enough income. Available balance is ${Money.formatBDT(maxOf(0L, avail))}. Record the income first."
                }
                val emp = matchedEmployee(state, data)
                if (state.kind == "expense" &&
                    group == ExpenseCategoryGroup.LOAN_ISSUE &&
                    emp != null &&
                    emp.loanLimitPaisa > 0L
                ) {
                    val activeLoanPaisa = employeeActiveLoans(state, data).sumOf { it.remainingPaisa }
                    if (activeLoanPaisa + p > emp.loanLimitPaisa) {
                        val remainingCap = maxOf(0L, emp.loanLimitPaisa - activeLoanPaisa)
                        return "${emp.name}'s loan limit is ${Money.formatBDT(emp.loanLimitPaisa)} " +
                            "(active: ${Money.formatBDT(activeLoanPaisa)}, available: ${Money.formatBDT(remainingCap)})."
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
            state.copy(incomeCategory = nextCategory, person = "", loanId = "", error = "")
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
                source = "",
                method = "",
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

    fun reviewRows(state: EntryWizardUiState, data: WizardMasterData): List<WizardReviewRow> {
        val rows = mutableListOf<WizardReviewRow>()
        val cash = isCashIncome(state)
        val emp = matchedEmployee(state, data)
        val rent = matchedRentItem(state, data)
        val loan = selectedLoan(state, data)
        val group = expenseGroup(state)

        if (state.kind.isNotEmpty()) {
            rows += WizardReviewRow(
                WizardStepId.KIND,
                "Type",
                if (state.kind == "income") "Income (Money In)" else "Expense (Money Out)",
            )
        }
        if (state.kind == "income") {
            rows += WizardReviewRow(
                WizardStepId.INCOME_CATEGORY,
                "Category",
                if (state.incomeCategory == "loan_repayment") "Loan Repayment" else "General Income",
            )
            if (state.incomeCategory == "general") {
                rows += WizardReviewRow(WizardStepId.CHANNEL, "Channel", state.channel)
                if (isBankChannel(state.channel)) {
                    rows += WizardReviewRow(WizardStepId.BANK, "Bank", state.bankName)
                    rows += WizardReviewRow(WizardStepId.BRANCH, "Branch", state.bankBranch)
                }
            }
            if (cash) {
                rows += WizardReviewRow(WizardStepId.SOURCE, "Received from", state.source)
            } else {
                rows += WizardReviewRow(WizardStepId.METHOD, "Method", state.method)
            }
            if (state.incomeCategory == "loan_repayment") {
                rows += WizardReviewRow(WizardStepId.PERSON, "Received from", emp?.name ?: state.person)
                if (loan != null) {
                    rows += WizardReviewRow(
                        WizardStepId.LOAN,
                        "Loan",
                        "${loan.loanNo} · Due ${Money.formatBDT(loan.remainingPaisa)}",
                    )
                }
            }
        } else if (state.kind == "expense") {
            rows += WizardReviewRow(WizardStepId.DEPT, "Department", state.department)
            rows += WizardReviewRow(WizardStepId.CATEGORY, "Category", state.category)
            rows += WizardReviewRow(
                WizardStepId.PERSON,
                if (group == ExpenseCategoryGroup.RENT) "Rent item" else "Paid to",
                emp?.name ?: rent?.name ?: state.person,
            )
            rows += WizardReviewRow(WizardStepId.PAY_VIA, "Paid via", when (state.payVia) {
                "cash" -> "Cash"
                "bank" -> "Bank"
                "mobile" -> "Mobile · ${state.mobileProvider}"
                else -> ""
            })
            if (state.payVia == "bank") {
                rows += WizardReviewRow(WizardStepId.BANK, "Bank", state.bankName)
                rows += WizardReviewRow(WizardStepId.METHOD, "Method", state.method)
            }
            if (state.payVia == "mobile") rows += WizardReviewRow(WizardStepId.MOBILE, "Service", state.mobileProvider)
        }
        if (state.kind.isNotEmpty()) {
            rows += WizardReviewRow(
                WizardStepId.FUND_SOURCE,
                if (state.kind == "income") "Into fund" else "From fund",
                matchedFundSource(state, data)?.name ?: state.fundSource,
            )
            rows += WizardReviewRow(WizardStepId.REMARKS, "Remarks", state.remarks.trim().ifEmpty { "—" })
            val parsedAmount = Money.toPaisa(state.amount)
            rows += WizardReviewRow(
                WizardStepId.AMOUNT,
                "Amount",
                if (parsedAmount != null) Money.formatBDT(parsedAmount) else state.amount,
            )
        }
        return rows
    }

    fun buildEntryRequest(state: EntryWizardUiState, data: WizardMasterData): EntryRequest {
        val amountPaisa = Money.toPaisa(state.amount)
            ?: throw IllegalStateException("Enter a valid positive amount.")
        val receipt = state.receipt?.let { ReceiptUpload(data = it.dataUri, name = it.name) }

        if (state.kind == "income") {
            val cash = isCashIncome(state)
            val emp = matchedEmployee(state, data)
            val loan = selectedLoan(state, data)
            val payee = payeeOptions(data)
            val channels = channelOptions(data)
            val banks = bankOptions(data)
            val branches = branchOptions(data)
            val isRepay = state.incomeCategory == "loan_repayment"

            return EntryRequest(
                kind = "income",
                txDate = state.txDate,
                amountPaisa = amountPaisa,
                remarks = state.remarks.trim(),
                channel = if (isRepay) "Loan Repayment" else listed(channels, state.channel).orEmpty(),
                bankName = if (!isRepay && isBankChannel(state.channel)) listed(banks, state.bankName).orEmpty() else "",
                bankBranch = if (!isRepay && isBankChannel(state.channel)) listed(branches, state.bankBranch).orEmpty() else "",
                incomeCategory = if (isRepay) "Loan Repayment" else "General Income",
                method = if (cash) "Cash" else listed(incomeMethodOptions(data), state.method).orEmpty(),
                categoryGroup = state.incomeCategory,
                loanId = loan?.id.orEmpty(),
                employeeId = emp?.id,
                personName = when {
                    cash -> listed(sourceOptions(data), state.source) ?: state.source.trim()
                    emp != null -> ""
                    else -> listed(payee, state.person).orEmpty()
                },
                fundSourceId = matchedFundSource(state, data)?.id.orEmpty(),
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
            personName = if (emp != null || group == ExpenseCategoryGroup.RENT) {
                ""
            } else {
                listed(payee, state.person).orEmpty()
            },
            rentItemId = if (group == ExpenseCategoryGroup.RENT) rent?.id else null,
            payVia = state.payVia,
            bankName = if (state.payVia == "bank") listed(bankOptions(data), state.bankName).orEmpty() else null,
            mobileBanking = if (state.payVia == "mobile") listed(mobileBankingOptions(data), state.mobileProvider).orEmpty() else null,
            method = when (state.payVia) {
                "cash" -> "Cash"
                "mobile" -> listed(mobileBankingOptions(data), state.mobileProvider).orEmpty()
                "bank" -> state.method
                else -> null
            },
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
            WizardStepId.CHANNEL -> "Which channel did the money come through?"
            WizardStepId.BANK -> "Which bank?"
            WizardStepId.BRANCH -> "Which branch?"
            WizardStepId.SOURCE -> "Who gave it, or where is it coming from?"
            WizardStepId.METHOD -> if (state.kind == "income") "How was it received?" else "Which bank payment method?"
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
            WizardStepId.AMOUNT -> "How much?"
            WizardStepId.REVIEW -> "Please check that everything is correct"
        }
    }

    fun hintForStep(stepId: WizardStepId, state: EntryWizardUiState): String? {
        val group = expenseGroup(state)
        return when (stepId) {
            WizardStepId.INCOME_CATEGORY -> "Choose Loan Repayment when an employee or another person returns money previously lent by the company."
            WizardStepId.CHANNEL -> "e.g. Bank, Hard Cash, Paid Upfront."
            WizardStepId.PERSON -> when {
                state.kind == "income" && state.incomeCategory == "loan_repayment" ->
                    "Choose an employee or payee from the list. Select an outstanding loan when one exists."
                group == ExpenseCategoryGroup.RENT ->
                    "This is recorded against the rent item and shows on the Rent tab."
                group != ExpenseCategoryGroup.GENERAL ->
                    "${state.category} updates payroll/loan records, so pick the employee from the list."
                else -> "Pick an employee or payee from the list."
            }
            WizardStepId.LOAN -> "Link the receipt to the employee loan so its outstanding balance is reduced automatically."
            WizardStepId.MONTH -> "Choose the month this salary, advance or rent payment belongs to."
            WizardStepId.PAY_VIA -> "Choose Cash, Bank or Mobile Banking."
            WizardStepId.MOBILE -> "Choose a configured provider such as bKash, Nagad or Rocket."
            WizardStepId.FUND_SOURCE -> "Fund sources are the pots of money you track, such as an owner or a company account. An admin adds them."
            WizardStepId.REMARKS -> "Optional. Leave blank and tap Next to skip."
            else -> null
        }
    }
}
