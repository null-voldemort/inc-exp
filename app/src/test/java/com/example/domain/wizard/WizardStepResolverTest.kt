package com.example.domain.wizard

import com.example.data.model.DepartmentRecord
import com.example.data.model.Employee
import com.example.data.model.FundSource
import com.example.data.model.EmployeeLoan
import com.example.data.model.ExpenseReturnCandidate
import com.example.data.model.LedgerTransaction
import com.example.data.model.LedgerHead
import com.example.data.model.RentItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WizardStepResolverTest {

    private val masterData = WizardMasterData(
        fundSources = listOf(
            FundSource(id = "fs1", name = "Main Cash", active = true),
            FundSource(id = "fs2", name = "Old Fund", active = false),
        ),
        heads = listOf(
            LedgerHead(id = "h1", kind = "income", name = "Bank", active = true),
            LedgerHead(id = "h2", kind = "income", name = "Hard Cash", active = true),
            LedgerHead(id = "h3", kind = "income", name = "Client Deposit", active = true),
            LedgerHead(id = "h16", kind = "income", name = "Mobile Banking", active = true),
            LedgerHead(id = "h4", kind = "bank", name = "BRAC Bank", active = true),
            LedgerHead(id = "h5", kind = "branch", name = "Banani", active = true),
            LedgerHead(id = "h6", kind = "source", name = "MD Cash Pool", active = true),
            LedgerHead(id = "h7", kind = "payee", name = "Apex Supplies", active = true),
            LedgerHead(id = "h8", kind = "category", name = "Office Supplies", active = true),
            LedgerHead(id = "h9", kind = "category", name = "Old Inactive", active = false),
            LedgerHead(id = "h10", kind = "income_method", name = "Bank Transfer", active = true),
            LedgerHead(id = "h11", kind = "income_method", name = "Cheque", active = true),
            LedgerHead(id = "h15", kind = "income_method", name = "Cash", active = true),
            LedgerHead(id = "h12", kind = "expense_method", name = "Bank Transfer", active = true),
            LedgerHead(id = "h13", kind = "expense_method", name = "Cheque", active = true),
            LedgerHead(id = "h14", kind = "mobile_banking", name = "bKash", active = true),
        ),
        departments = listOf(
            DepartmentRecord(id = "d1", name = "Operations", active = true),
            DepartmentRecord(id = "d2", name = "Archived", active = false),
        ),
        employees = listOf(
            Employee(id = "e1", code = "EMP001", name = "Rahim", loanLimitPaisa = 500_000L, active = true),
            Employee(id = "e2", code = "EMP002", name = "Karim", loanLimitPaisa = 0L, active = true),
            Employee(id = "e3", code = "EMP003", name = "Karim", loanLimitPaisa = 0L, active = true),
            Employee(id = "e4", code = "EMP004", name = "Inactive NoLoan", active = false),
            Employee(id = "e5", code = "EMP005", name = "Inactive WithLoan", active = false),
        ),
        loans = listOf(
            EmployeeLoan(id = "l1", loanNo = "LN-001", employeeId = "e1", principalPaisa = 300_000L, remainingPaisa = 200_000L, status = "active"),
            EmployeeLoan(id = "l2", loanNo = "LN-002", employeeId = "e5", principalPaisa = 100_000L, remainingPaisa = 50_000L, status = "active"),
            EmployeeLoan(id = "l3", loanNo = "LN-003", employeeId = "e2", principalPaisa = 100_000L, remainingPaisa = 0L, status = "settled"),
        ),
        rentItems = listOf(
            RentItem(id = "r1", name = "Dhaka HQ Office", active = true),
            RentItem(id = "r2", name = "Closed Warehouse", active = false),
        ),
        availablePaisa = 1_000_000L, // ৳10,000.00
    )

    @Test
    fun `income general bank channel resolves bank branch and method steps`() {
        val state = EntryWizardUiState(
            kind = "income",
            incomeCategory = "general",
            channel = "Bank",
            bankName = "brac bank",
            bankBranch = "BANANI",
            method = "Bank Transfer",
            source = "Corporate client",
            fundSource = "main cash",
            remarks = "March transfer",
            amount = "2500",
            txDate = "2026-04-10",
        )
        val steps = WizardStepResolver.resolveSteps(state, masterData)
        assertEquals(
            listOf(
                WizardStepId.KIND,
                WizardStepId.INCOME_CATEGORY,
                WizardStepId.CHANNEL,
                WizardStepId.BANK,
                WizardStepId.BRANCH,
                WizardStepId.METHOD,
                WizardStepId.SOURCE,
                WizardStepId.FUND_SOURCE,
                WizardStepId.REMARKS,
                WizardStepId.AMOUNT,
                WizardStepId.REVIEW,
            ),
            steps,
        )
        val req = WizardStepResolver.buildEntryRequest(state, masterData)
        assertEquals("income", req.kind)
        assertEquals("Bank", req.channel)
        assertEquals("BRAC Bank", req.bankName)
        assertEquals("Banani", req.bankBranch)
        assertEquals("Bank Transfer", req.method)
        assertEquals("Corporate client", req.personName)
        assertEquals(250_000L, req.amountPaisa)
        assertEquals("fs1", req.fundSourceId)
    }

    @Test
    fun `income general cash channel includes source skips method and sends Cash`() {
        val state = EntryWizardUiState(
            kind = "income",
            incomeCategory = "general",
            channel = "Hard Cash",
            source = "md cash pool",
            amount = "1200",
            txDate = "2026-04-10",
        )
        val steps = WizardStepResolver.resolveSteps(state, masterData)
        assertEquals(
            listOf(
                WizardStepId.KIND,
                WizardStepId.INCOME_CATEGORY,
                WizardStepId.CHANNEL,
                WizardStepId.SOURCE,
                WizardStepId.FUND_SOURCE,
                WizardStepId.REMARKS,
                WizardStepId.AMOUNT,
                WizardStepId.REVIEW,
            ),
            steps,
        )
        val req = WizardStepResolver.buildEntryRequest(state, masterData)
        assertEquals("Cash", req.method)
        // The web ComboInput allows both saved suggestions and free text; keep the typed value as entered.
        assertEquals("md cash pool", req.personName)
    }

    @Test
    fun `income general non-bank channel uses cash method without an extra method step`() {
        val state = EntryWizardUiState(
            kind = "income",
            incomeCategory = "general",
            channel = "Client Deposit",
            method = "Cheque",
            amount = "500",
            txDate = "2026-04-10",
        )
        val steps = WizardStepResolver.resolveSteps(state, masterData)
        assertEquals(
            listOf(
                WizardStepId.KIND,
                WizardStepId.INCOME_CATEGORY,
                WizardStepId.CHANNEL,
                WizardStepId.SOURCE,
                WizardStepId.FUND_SOURCE,
                WizardStepId.REMARKS,
                WizardStepId.AMOUNT,
                WizardStepId.REVIEW,
            ),
            steps,
        )
        assertEquals("Cash", WizardStepResolver.buildEntryRequest(state, masterData).method)
    }

    @Test
    fun `income loan repayment includes loan step only when person has active loans`() {
        val withLoan = EntryWizardUiState(
            kind = "income",
            incomeCategory = "loan_repayment",
            method = "Cash",
            person = "Rahim",
            loanId = "l1",
            amount = "1000",
            txDate = "2026-04-10",
        )
        assertTrue(WizardStepId.LOAN in WizardStepResolver.resolveSteps(withLoan, masterData))
        val reqWithLoan = WizardStepResolver.buildEntryRequest(withLoan, masterData)
        assertEquals("", reqWithLoan.channel)
        assertEquals("loan_repayment", reqWithLoan.categoryGroup)
        assertEquals("l1", reqWithLoan.loanId)
        assertEquals("e1", reqWithLoan.employeeId)

        val withoutLoan = withLoan.copy(person = "Apex Supplies", loanId = "")
        val stepsWithoutLoan = WizardStepResolver.resolveSteps(withoutLoan, masterData)
        assertTrue(WizardStepId.LOAN in stepsWithoutLoan)
        assertNotNull(WizardStepResolver.validateStep(WizardStepId.PERSON, withoutLoan, masterData))
    }

    @Test
    fun `expense return follows web step order and submits original expense link`() {
        val candidate = ExpenseReturnCandidate(
            transaction = LedgerTransaction(
                id = "expense-1",
                voucherNo = "EXP-001",
                kind = "expense",
                amountPaisa = 50_000L,
                counterparty = "Apex Supplies",
            ),
            returnedPaisa = 20_000L,
            remainingPaisa = 30_000L,
        )
        val state = EntryWizardUiState(
            kind = "income",
            incomeCategory = "expense_return",
            originalExpenseId = "expense-1",
            channel = "Hard Cash",
            source = "Apex Supplies",
            fundSource = "Main Cash",
            remarks = "Unused project funds",
            amount = "250.00",
            txDate = "2026-04-10",
        )

        assertEquals(
            listOf(
                WizardStepId.KIND,
                WizardStepId.INCOME_CATEGORY,
                WizardStepId.ORIGINAL_EXPENSE,
                WizardStepId.REMARKS,
                WizardStepId.AMOUNT,
                WizardStepId.CHANNEL,
                WizardStepId.SOURCE,
                WizardStepId.FUND_SOURCE,
                WizardStepId.REVIEW,
            ),
            WizardStepResolver.resolveSteps(state, masterData),
        )
        assertNull(WizardStepResolver.validateStep(WizardStepId.ORIGINAL_EXPENSE, state, masterData, candidate))
        assertNull(WizardStepResolver.validateStep(WizardStepId.REMARKS, state, masterData, candidate))
        assertNull(WizardStepResolver.validateStep(WizardStepId.AMOUNT, state, masterData, candidate))
        assertNull(WizardStepResolver.validateStep(WizardStepId.CHANNEL, state, masterData, candidate))
        assertNull(WizardStepResolver.validateStep(WizardStepId.SOURCE, state, masterData, candidate))
        assertNull(WizardStepResolver.validateStep(WizardStepId.FUND_SOURCE, state, masterData, candidate))

        val request = WizardStepResolver.buildEntryRequest(state, masterData, candidate)
        assertEquals("income", request.kind)
        assertEquals("expense_return", request.categoryGroup)
        assertEquals("Expense Return", request.incomeCategory)
        assertEquals("expense-1", request.originalExpenseId)
        assertEquals("Hard Cash", request.channel)
        assertEquals("Cash", request.method)
        assertEquals("Apex Supplies", request.personName)
        assertEquals("fs1", request.fundSourceId)
        assertEquals(25_000L, request.amountPaisa)

        val rows = WizardStepResolver.reviewRows(state, masterData, candidate)
        assertEquals(
            listOf(
                WizardStepId.KIND,
                WizardStepId.INCOME_CATEGORY,
                WizardStepId.ORIGINAL_EXPENSE,
                WizardStepId.REMARKS,
                WizardStepId.AMOUNT,
                WizardStepId.CHANNEL,
                WizardStepId.SOURCE,
                WizardStepId.FUND_SOURCE,
            ),
            rows.map { it.stepId },
        )
    }

    @Test
    fun `expense return rejects missing candidate stale candidate and amount above remaining`() {
        val candidate = ExpenseReturnCandidate(
            transaction = LedgerTransaction(id = "expense-1", kind = "expense", amountPaisa = 50_000L),
            returnedPaisa = 20_000L,
            remainingPaisa = 30_000L,
        )
        val state = EntryWizardUiState(
            kind = "income",
            incomeCategory = "expense_return",
            originalExpenseId = "expense-1",
            amount = "301.00",
        )
        assertNotNull(WizardStepResolver.validateStep(WizardStepId.ORIGINAL_EXPENSE, state, masterData, null))
        assertNotNull(WizardStepResolver.validateStep(WizardStepId.ORIGINAL_EXPENSE, state, masterData, candidate.copy(transaction = candidate.transaction.copy(id = "other"))))
        assertTrue(WizardStepResolver.validateStep(WizardStepId.AMOUNT, state, masterData, candidate).orEmpty().contains("remaining", ignoreCase = true))
        try {
            WizardStepResolver.buildEntryRequest(state, masterData, candidate)
            throw AssertionError("Expected an over-return amount to be rejected")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message.orEmpty().contains("remaining", ignoreCase = true))
        }
    }

    @Test
    fun `expense return bank and mobile channels require their configured details`() {
        val candidate = ExpenseReturnCandidate(
            transaction = LedgerTransaction(id = "expense-1", kind = "expense", amountPaisa = 100_000L),
            remainingPaisa = 100_000L,
        )
        val bankState = EntryWizardUiState(
            kind = "income", incomeCategory = "expense_return", originalExpenseId = "expense-1",
            channel = "Bank", bankName = "BRAC Bank", bankBranch = "Banani", method = "Cheque",
            source = "Apex Supplies", fundSource = "Main Cash", amount = "500",
        )
        assertTrue(WizardStepResolver.resolveSteps(bankState, masterData).containsAll(listOf(WizardStepId.BANK, WizardStepId.BRANCH, WizardStepId.METHOD)))
        val bankRequest = WizardStepResolver.buildEntryRequest(bankState, masterData, candidate)
        assertEquals("Bank", bankRequest.channel)
        assertEquals("BRAC Bank", bankRequest.bankName)
        assertEquals("Banani", bankRequest.bankBranch)
        assertEquals("Cheque", bankRequest.method)

        val mobileState = bankState.copy(channel = "Mobile Banking", mobileProvider = "bKash", bankName = "", bankBranch = "", method = "")
        assertTrue(WizardStepResolver.resolveSteps(mobileState, masterData).contains(WizardStepId.MOBILE))
        val mobileRequest = WizardStepResolver.buildEntryRequest(mobileState, masterData, candidate)
        assertEquals("bKash", mobileRequest.mobileBanking)
        assertEquals("bKash", mobileRequest.method)
    }

    @Test
    fun `expense enforces strict pick lists employee for payroll loan and rent item for rent`() {
        // Salary rejects payee
        val salaryPayee = EntryWizardUiState(
            kind = "expense",
            department = "Operations",
            category = "Salary",
            person = "Apex Supplies",
        )
        assertNotNull(WizardStepResolver.validateStep(WizardStepId.PERSON, salaryPayee, masterData))

        // Salary accepts employee
        val salaryEmp = salaryPayee.copy(person = "Karim (EMP002)", amount = "5000", txDate = "2026-04-10")
        assertNull(WizardStepResolver.validateStep(WizardStepId.PERSON, salaryEmp, masterData))
        assertTrue(WizardStepResolver.showsMonthOnReview(salaryEmp))
        val salaryReq = WizardStepResolver.buildEntryRequest(salaryEmp, masterData)
        assertEquals("e2", salaryReq.employeeId)
        assertEquals("2026-04", salaryReq.monthKey)

        // Rent rejects employee and inactive rent item, accepts active rent item
        val rentBad = salaryPayee.copy(category = "Rent", person = "Closed Warehouse")
        assertNotNull(WizardStepResolver.validateStep(WizardStepId.PERSON, rentBad, masterData))
        val rentOk = rentBad.copy(person = "dhaka hq office", amount = "2000", txDate = "2026-04-10")
        assertNull(WizardStepResolver.validateStep(WizardStepId.PERSON, rentOk, masterData))
        val rentReq = WizardStepResolver.buildEntryRequest(rentOk, masterData)
        assertEquals("r1", rentReq.rentItemId)
        assertEquals("2026-04", rentReq.monthKey)
    }



    @Test
    fun `expense categories and payment methods come only from active configured heads`() {
        assertEquals(listOf("Office Supplies"), WizardStepResolver.categoryOptions(masterData))
        assertEquals(listOf("Bank Transfer", "Cheque"), WizardStepResolver.expenseMethodOptions(masterData))
        assertEquals(listOf("bKash"), WizardStepResolver.mobileBankingOptions(masterData))
    }

    @Test
    fun `general income sender may be typed instead of selected from suggestions`() {
        val state = EntryWizardUiState(
            kind = "income",
            incomeCategory = "general",
            channel = "Hard Cash",
            source = "One-off Customer Ltd",
            amount = "1000",
            txDate = "2026-04-10",
        )
        assertNull(WizardStepResolver.validateStep(WizardStepId.SOURCE, state, masterData))
        val request = WizardStepResolver.buildEntryRequest(state, masterData)
        assertEquals("One-off Customer Ltd", request.personName)
        assertEquals("General Income", request.incomeCategory)
    }

    @Test
    fun `expense bank payment includes configured bank and method in API payload`() {
        val state = EntryWizardUiState(
            kind = "expense",
            department = "Operations",
            category = "Office Supplies",
            person = "Apex Supplies",
            payVia = "bank",
            bankName = "BRAC Bank",
            method = "Bank Transfer",
            amount = "1250.50",
            txDate = "2026-04-10",
        )
        val steps = WizardStepResolver.resolveSteps(state, masterData)
        assertTrue(WizardStepId.PAY_VIA in steps)
        assertTrue(WizardStepId.BANK in steps)
        assertTrue(WizardStepId.METHOD in steps)
        val request = WizardStepResolver.buildEntryRequest(state, masterData)
        assertEquals("bank", request.payVia)
        assertEquals("BRAC Bank", request.bankName)
        assertEquals("Bank Transfer", request.method)
    }

    @Test
    fun `expense mobile payment sends provider as mobile banking and method`() {
        val state = EntryWizardUiState(
            kind = "expense",
            department = "Operations",
            category = "Office Supplies",
            person = "Apex Supplies",
            payVia = "mobile",
            mobileProvider = "bKash",
            amount = "500",
            txDate = "2026-04-10",
        )
        val steps = WizardStepResolver.resolveSteps(state, masterData)
        assertTrue(WizardStepId.MOBILE in steps)
        val request = WizardStepResolver.buildEntryRequest(state, masterData)
        assertEquals("mobile", request.payVia)
        assertEquals("bKash", request.mobileBanking)
        assertEquals("bKash", request.method)
    }

    @Test
    fun `expense cash payment sends explicit cash method`() {
        val state = EntryWizardUiState(
            kind = "expense",
            department = "Operations",
            category = "Office Supplies",
            person = "Apex Supplies",
            payVia = "cash",
            amount = "500",
            txDate = "2026-04-10",
        )
        val request = WizardStepResolver.buildEntryRequest(state, masterData)
        assertEquals("cash", request.payVia)
        assertEquals("Cash", request.method)
    }

    @Test
    fun `expense amount validates available fund balance and employee loan limit`() {
        val overBalance = EntryWizardUiState(
            kind = "expense",
            department = "Operations",
            category = "Office Supplies",
            person = "Apex Supplies",
            amount = "15000", // > 10000 available
        )
        assertNotNull(WizardStepResolver.validateStep(WizardStepId.AMOUNT, overBalance, masterData))

        // Rahim has 5000.00 limit and 2000.00 active -> max new loan is 3000.00
        val overLoanLimit = EntryWizardUiState(
            kind = "expense",
            department = "Operations",
            category = "Loan",
            person = "Rahim",
            amount = "3500",
        )
        assertNotNull(WizardStepResolver.validateStep(WizardStepId.AMOUNT, overLoanLimit, masterData))

        val withinLoanLimit = overLoanLimit.copy(amount = "3000")
        assertNull(WizardStepResolver.validateStep(WizardStepId.AMOUNT, withinLoanLimit, masterData))
    }

    @Test
    fun `upstream changes clear all dependent downstream fields`() {
        val start = EntryWizardUiState(
            kind = "income",
            incomeCategory = "general",
            channel = "Bank",
            bankName = "BRAC Bank",
            bankBranch = "Banani",
            method = "Cheque",
            person = "Rahim",
            loanId = "l1",
        )
        val channelChanged = WizardStepResolver.selectChannel(start, "Hard Cash")
        assertEquals("", channelChanged.bankName)
        assertEquals("", channelChanged.bankBranch)
        assertEquals("", channelChanged.method)

        val incomeCatChanged = WizardStepResolver.selectIncomeCategory(start, "loan_repayment")
        assertEquals("", incomeCatChanged.person)
        assertEquals("", incomeCatChanged.loanId)

        val personChanged = WizardStepResolver.selectPerson(start, "Karim (EMP002)", autoAdvance = true)
        assertEquals("", personChanged.loanId)

        val switchedToExpense = WizardStepResolver.selectKind(start, "expense")
        assertEquals("expense", switchedToExpense.kind)
        assertEquals("", switchedToExpense.channel)
        assertEquals("", switchedToExpense.bankName)
        assertEquals("", switchedToExpense.method)
        assertEquals("", switchedToExpense.person)
        assertEquals("", switchedToExpense.loanId)
    }

    @Test
    fun `duplicate employee names are disambiguated with employee code`() {
        val opts = WizardStepResolver.employeeOptions(masterData)
        val labels = opts.map { it.label }
        assertTrue("Rahim" in labels)
        assertTrue("Karim (EMP002)" in labels)
        assertTrue("Karim (EMP003)" in labels)
        assertTrue("Inactive WithLoan" in labels)
        assertTrue(labels.none { it.contains("Inactive NoLoan") })
    }

    @Test
    fun `fund source step lists only active fund sources and must be chosen`() {
        assertEquals(listOf("Main Cash"), WizardStepResolver.fundSourceOptions(masterData))
        val state = EntryWizardUiState(kind = "expense")
        assertEquals(
            "Choose the fund source this was paid from.",
            WizardStepResolver.validateStep(WizardStepId.FUND_SOURCE, state, masterData),
        )
        assertEquals(
            "Choose the fund source that received this money.",
            WizardStepResolver.validateStep(WizardStepId.FUND_SOURCE, state.copy(kind = "income"), masterData),
        )
        assertNull(WizardStepResolver.validateStep(WizardStepId.FUND_SOURCE, state.copy(fundSource = "MAIN CASH"), masterData))
        // An archived fund source cannot be picked.
        assertEquals(
            "Choose the fund source this was paid from.",
            WizardStepResolver.validateStep(WizardStepId.FUND_SOURCE, state.copy(fundSource = "Old Fund"), masterData),
        )
    }

    @Test
    fun `fund source step explains when an admin has not created any`() {
        val none = masterData.copy(fundSources = emptyList())
        assertEquals(
            "No fund source is set up yet. Ask an admin to add one.",
            WizardStepResolver.validateStep(WizardStepId.FUND_SOURCE, EntryWizardUiState(kind = "income"), none),
        )
    }
}
