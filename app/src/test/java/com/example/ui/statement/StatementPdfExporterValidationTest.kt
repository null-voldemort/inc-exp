package com.example.ui.statement

import com.example.data.model.HeadTotal
import com.example.data.model.LedgerTransaction
import com.example.data.model.PeriodSummaryResponse
import org.junit.Assert.assertThrows
import org.junit.Test

class StatementPdfExporterValidationTest {
    private val summary = PeriodSummaryResponse(
        from = "2026-12-01",
        to = "2026-12-31",
        label = "December 2026",
        openingBalancePaisa = 0L,
        periodIncomePaisa = 100_000L,
        totalAvailablePaisa = 100_000L,
        periodExpensePaisa = 30_000L,
        closingBalancePaisa = 70_000L,
        incomeByHead = listOf(HeadTotal(head = "Sales", totalPaisa = 100_000L, count = 1)),
        expenseByHead = listOf(HeadTotal(head = "Office", totalPaisa = 30_000L, count = 1)),
        periodTransactionCount = 2,
        incomeCount = 1,
        expenseCount = 1,
        periodExpenseCount = 1,
    )

    private val rows = listOf(
        LedgerTransaction(
            id = "income-1",
            kind = "income",
            txDate = "2026-12-04",
            amountPaisa = 100_000L,
            voucherNo = "INC-001",
            head = "Sales",
        ),
        LedgerTransaction(
            id = "expense-1",
            kind = "expense",
            txDate = "2026-12-05",
            amountPaisa = 30_000L,
            voucherNo = "EXP-001",
            head = "Office",
        ),
    )

    @Test
    fun acceptsCompleteRowsThatReconcileToServerSummary() {
        StatementPdfExporter.validate(summary, rows)
    }

    @Test
    fun rejectsChangedTotalsEvenWhenRowCountIsUnchanged() {
        val changedRows = rows.toMutableList().apply {
            this[0] = this[0].copy(amountPaisa = 99_999L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            StatementPdfExporter.validate(summary, changedRows)
        }
    }

    @Test
    fun rejectsDuplicateTransactionIds() {
        val duplicated = rows + rows.first()
        assertThrows(IllegalArgumentException::class.java) {
            StatementPdfExporter.validate(summary.copy(periodTransactionCount = 3, incomeCount = 2), duplicated)
        }
    }

    @Test
    fun rejectsCategoryTotalsThatDoNotMatchRows() {
        val changedSummary = summary.copy(
            incomeByHead = listOf(HeadTotal(head = "Other", totalPaisa = 100_000L, count = 1)),
        )
        assertThrows(IllegalArgumentException::class.java) {
            StatementPdfExporter.validate(changedSummary, rows)
        }
    }

    @Test
    fun rejectsBalanceArithmeticThatDoesNotMatchTotals() {
        val changedSummary = summary.copy(closingBalancePaisa = 69_999L)
        assertThrows(IllegalArgumentException::class.java) {
            StatementPdfExporter.validate(changedSummary, rows)
        }
    }

    @Test
    fun rejectsRowsOutsideSelectedDateRange() {
        val outOfRange = rows.toMutableList().apply {
            this[0] = this[0].copy(txDate = "2027-01-01")
        }
        assertThrows(IllegalArgumentException::class.java) {
            StatementPdfExporter.validate(summary, outOfRange)
        }
    }
}
