package com.example.ui.statement

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.core.money.Money
import com.example.data.model.PeriodLock
import com.example.data.model.PeriodSummaryResponse
import com.example.data.model.LedgerTransaction
import java.io.OutputStream

/** Generates a paginated, printable statement locally from the authoritative server summary. */
object StatementPdfExporter {
    /** Rejects inconsistent or incomplete input before any PDF bytes are written. */
    fun validate(summary: PeriodSummaryResponse, transactions: List<LedgerTransaction>) {
        require(summary.from.isNotBlank() && summary.to.isNotBlank() && summary.from <= summary.to) {
            "The server returned an invalid statement date range. Refresh and try again."
        }
        require(transactions.size == summary.periodTransactionCount) {
            "The transaction list does not match the statement count. Refresh and try again."
        }
        require(transactions.map { it.id }.toSet().size == transactions.size) {
            "The transaction list contains duplicate records. Refresh and try again."
        }
        require(transactions.all { tx ->
            tx.txDate >= summary.from && tx.txDate <= summary.to &&
                tx.deletedAt.isNullOrBlank() && tx.amountPaisa > 0L &&
                (tx.kind == "income" || tx.kind == "expense")
        }) {
            "The transaction list contains an invalid, deleted, or out-of-range record. Refresh and try again."
        }

        val incomeRows = transactions.filter { it.kind == "income" }
        val expenseRows = transactions.filter { it.kind == "expense" }
        val income = incomeRows.fold(0L) { total, tx -> Math.addExact(total, tx.amountPaisa) }
        val expense = expenseRows.fold(0L) { total, tx -> Math.addExact(total, tx.amountPaisa) }
        val available = Math.addExact(summary.openingBalancePaisa, summary.periodIncomePaisa)
        val closing = Math.subtractExact(available, summary.periodExpensePaisa)

        require(incomeRows.size == summary.incomeCount && expenseRows.size == summary.expenseCount &&
            expenseRows.size == summary.periodExpenseCount &&
            transactions.size == summary.incomeCount + summary.expenseCount) {
            "The transaction types do not match the statement summary. Refresh and try again."
        }
        require(income == summary.periodIncomePaisa && expense == summary.periodExpensePaisa) {
            "The transaction totals do not reconcile with the server statement. Refresh and try again."
        }
        fun categoryTotals(rows: List<LedgerTransaction>): Map<String, Triple<Long, Int, Int>> =
            rows.groupBy { it.head }.mapValues { (_, group) ->
                Triple(
                    group.fold(0L) { total, tx -> Math.addExact(total, tx.amountPaisa) },
                    group.size,
                    group.count { it.editCount > 0 },
                )
            }
        fun summaryCategoryTotals(rows: List<com.example.data.model.HeadTotal>): Map<String, Triple<Long, Int, Int>> =
            rows.filter { it.count > 0 || it.totalPaisa != 0L || it.editedCount > 0 }
                .associate { it.head to Triple(it.totalPaisa, it.count, it.editedCount) }
        require(categoryTotals(incomeRows) == summaryCategoryTotals(summary.incomeByHead) &&
            categoryTotals(expenseRows) == summaryCategoryTotals(summary.expenseByHead)) {
            "The category totals do not reconcile with the transaction list. Refresh and try again."
        }
        require(summary.totalAvailablePaisa == available && summary.closingBalancePaisa == closing) {
            "The server statement balance is internally inconsistent. Refresh and try again."
        }
    }

    fun write(summary: PeriodSummaryResponse, lock: PeriodLock?, transactions: List<LedgerTransaction>, output: OutputStream) {
        validate(summary, transactions)
        val document = PdfDocument()
        // Landscape A4 leaves enough room for readable debit, credit and balance columns.
        val width = 842
        val height = 595
        val left = 42f
        val right = 800f
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 21f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val heading = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 13f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10.5f }
        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f; color = 0xff555555.toInt() }
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 0.7f; color = 0xffaaaaaa.toInt() }
        var pageNumber = 0
        var page: PdfDocument.Page? = null
        var y = 0f
        fun finishCurrentPage() {
            val current = page ?: return
            val footerY = height - 30f
            current.canvas.drawLine(left, footerY - 12f, right, footerY - 12f, rule)
            current.canvas.drawText("Income & Expense  ·  Confidential", left, footerY, muted)
            val pageText = "Page $pageNumber"
            current.canvas.drawText(pageText, right - muted.measureText(pageText), footerY, muted)
            document.finishPage(current)
            page = null
        }
        fun newPage(subtitle: String = "DAILY LEDGER") {
            finishCurrentPage()
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(width, height, pageNumber).create())
            y = 48f
            page!!.canvas.drawText("Income & Expense  ·  $subtitle", left, y, muted)
            val pageText = "Page $pageNumber"
            page!!.canvas.drawText(pageText, right - muted.measureText(pageText), y, muted)
            y += 30f
        }
        fun ensure(space: Float) { if (y + space > height - 48f) newPage() }
        fun line(label: String, value: String, bold: Boolean = false) {
            ensure(22f)
            page!!.canvas.drawText(label, left, y, if (bold) heading else body)
            val paint = if (bold) heading else body
            page!!.canvas.drawText(value, right - paint.measureText(value), y, paint)
            y += 21f
        }
        fun section(label: String) {
            ensure(34f)
            y += 8f
            page!!.canvas.drawText(label, left, y, heading)
            y += 9f
            page!!.canvas.drawLine(left, y, right, y, rule)
            y += 18f
        }
        fun categories(label: String, rows: List<com.example.data.model.HeadTotal>, sign: String) {
            section(label)
            val populatedRows = rows.filter { it.count > 0 || it.totalPaisa != 0L }
            if (populatedRows.isEmpty()) { page!!.canvas.drawText("No records in this period.", left, y, muted); y += 20f; return }
            populatedRows.forEach { row ->
                ensure(20f)
                val name = if (row.head.length > 54) row.head.take(51) + "…" else row.head
                page!!.canvas.drawText("$name  (${row.count})", left, y, body)
                val amount = sign + Money.formatBDT(row.totalPaisa)
                page!!.canvas.drawText(amount, right - body.measureText(amount), y, body)
                y += 19f
            }
        }
        try {
            newPage()
            page!!.canvas.drawText("Statement Sheet", left, y, title); y += 25f
            page!!.canvas.drawText(summary.label, left, y, body); y += 23f
            page!!.canvas.drawText("Generated from Daily Ledger · Amounts in BDT", left, y, muted); y += 26f
            section("Financial summary")
            line("Opening balance", Money.formatBDT(summary.openingBalancePaisa))
            line("Period income", Money.formatBDT(summary.periodIncomePaisa))
            line("Total available", Money.formatBDT(summary.totalAvailablePaisa))
            line("Period expense", Money.formatBDT(summary.periodExpensePaisa))
            line("Closing balance", Money.formatBDT(summary.closingBalancePaisa), true)
            line("Transactions", summary.periodTransactionCount.toString())
            categories("Income by category", summary.incomeByHead, "+")
            categories("Expense by category", summary.expenseByHead, "−")
            section("Sign-off")
            if (lock != null) {
                line("Status", "LOCKED")
                line("Signed off by", lock.lockedByName.ifBlank { "Administrator" })
                line("Locked at", lock.lockedAt)
                if (!lock.note.isNullOrBlank()) { ensure(34f); page!!.canvas.drawText("Note: ${lock.note.take(100)}", left, y, muted); y += 18f }
            } else {
                line("Status", "Not signed off")
            }
            ensure(28f)
            y += 8f
            page!!.canvas.drawLine(left, y, right, y, rule); y += 15f
            page!!.canvas.drawText("This report reflects the selected date range and server-calculated balances.", left, y, muted)
            // Itemized ledger: fetches are paginated before this writer is called, so no page is silently omitted.
            newPage("STATEMENT · ${summary.label}")
            section("Transaction details · oldest first (${transactions.size} entries)")
            val datePaint = Paint(body).apply { textSize = 8.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            val smallPaint = Paint(muted).apply { textSize = 7.5f }
            val amountPaint = Paint(body).apply { textSize = 8.2f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            val colDate = left
            val colParty = 145f
            val colHead = 315f
            val debitRight = 590f
            val creditRight = 695f
            val colBalance = right
            val header = Paint(heading).apply { textSize = 8f }
            fun tableHeader() {
                ensure(30f)
                page!!.canvas.drawLine(left, y - 5f, right, y - 5f, rule)
                page!!.canvas.drawText("DATE / VOUCHER", colDate, y + 7f, header)
                page!!.canvas.drawText("PARTICULARS", colParty, y + 7f, header)
                page!!.canvas.drawText("CATEGORY / METHOD", colHead, y + 7f, header)
                page!!.canvas.drawText("DEBIT", debitRight - header.measureText("DEBIT"), y + 7f, header)
                page!!.canvas.drawText("CREDIT", creditRight - header.measureText("CREDIT"), y + 7f, header)
                page!!.canvas.drawText("BALANCE", colBalance - header.measureText("BALANCE"), y + 7f, header)
                y += 17f
                page!!.canvas.drawLine(left, y, right, y, rule)
                y += 13f
            }
            tableHeader()
            var runningBalance = summary.openingBalancePaisa
            var totalCredit = 0L
            var totalDebit = 0L
            transactions.forEachIndexed { index, tx ->
                if (y + 27f > height - 54f) {
                    newPage("STATEMENT · ${summary.label}")
                    tableHeader()
                }
                val isIncome = tx.kind == "income"
                if (isIncome) {
                    runningBalance = Math.addExact(runningBalance, tx.amountPaisa)
                    totalCredit = Math.addExact(totalCredit, tx.amountPaisa)
                } else {
                    runningBalance = Math.subtractExact(runningBalance, tx.amountPaisa)
                    totalDebit = Math.addExact(totalDebit, tx.amountPaisa)
                }
                val date = tx.txDate
                val voucher = tx.voucherNo.take(17)
                val party = (tx.counterparty.ifBlank { tx.employeeName.orEmpty() }.ifBlank { "-" }).take(34)
                val purpose = tx.purpose.ifBlank { tx.notes.orEmpty() }.take(36)
                val headText = tx.head.take(46)
                val method = tx.paymentMethod.take(38)
                page!!.canvas.drawText(date, colDate, y, datePaint)
                page!!.canvas.drawText(voucher, colDate, y + 10f, smallPaint)
                page!!.canvas.drawText(party, colParty, y, datePaint)
                if (purpose.isNotBlank()) page!!.canvas.drawText(purpose, colParty, y + 10f, smallPaint)
                page!!.canvas.drawText(headText, colHead, y, datePaint)
                if (method.isNotBlank()) page!!.canvas.drawText(method, colHead, y + 10f, smallPaint)
                val debitText = if (isIncome) "" else Money.formatBDT(tx.amountPaisa)
                val creditText = if (isIncome) Money.formatBDT(tx.amountPaisa) else ""
                if (debitText.isNotBlank()) page!!.canvas.drawText(debitText, debitRight - amountPaint.measureText(debitText), y, amountPaint)
                if (creditText.isNotBlank()) page!!.canvas.drawText(creditText, creditRight - amountPaint.measureText(creditText), y, amountPaint)
                val balanceText = Money.formatBDT(runningBalance)
                page!!.canvas.drawText(balanceText, colBalance - amountPaint.measureText(balanceText), y, amountPaint)
                y += 24f
                page!!.canvas.drawLine(left, y - 5f, right, y - 5f, rule)
            }
            ensure(66f)
            y += 5f
            section("Period totals and reconciliation")
            line("Total debit", Money.formatBDT(totalDebit))
            line("Total credit", Money.formatBDT(totalCredit))
            line("Running closing balance", Money.formatBDT(runningBalance), true)
            check(runningBalance == summary.closingBalancePaisa) {
                "The PDF running balance does not match the server summary."
            }
            page!!.canvas.drawText("Reconciled: running balance matches the server account summary.", left, y + 4f, muted)
            y += 24f
            ensure(44f)
            page!!.canvas.drawLine(left, y, left + 170f, y, rule)
            page!!.canvas.drawText("Prepared by", left, y + 13f, muted)
            page!!.canvas.drawText("Verified and approved by", left + 260f, y + 13f, muted)
            finishCurrentPage()
            document.writeTo(output)
            output.flush()
        } finally {
            page?.let { document.finishPage(it) }
            document.close()
        }
    }
}
