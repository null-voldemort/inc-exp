package com.example.data.repository

import com.example.core.network.ApiErrorParser
import com.example.data.local.OfflineCacheRepository
import com.example.data.model.DepartmentRecord
import com.example.data.model.Employee
import com.example.data.model.FundSource
import com.example.data.model.LedgerHead
import com.example.data.model.LedgerTransaction
import com.example.data.model.ReasonRequest
import com.example.data.model.TransactionFacets
import com.example.data.model.TransactionPage
import com.example.data.model.TransactionUpsertRequest
import com.example.data.model.VerifyRequest
import com.example.data.remote.LedgerApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.OutputStream

data class LedgerFilterParams(
    val from: String? = null,
    val to: String? = null,
    val kind: String = "all",
    val head: String? = null,
    val department: String? = null,
    val paymentMethod: String? = null,
    val employeeId: String? = null,
    val fundSourceId: String? = null,
    val auditFilter: String = "all",
    val search: String = "",
    val sort: String = "newest",
)

data class LedgerFilterMetadata(
    val heads: List<LedgerHead> = emptyList(),
    val departments: List<DepartmentRecord> = emptyList(),
    val employees: List<Employee> = emptyList(),
    val fundSources: List<FundSource> = emptyList(),
    val facets: TransactionFacets = TransactionFacets(),
)

class TransactionsRepository(
    private val api: LedgerApi,
    private val cache: OfflineCacheRepository? = null,
) {
    suspend fun loadPage(
        params: LedgerFilterParams,
        cursor: String? = null,
        limit: Int = 50,
    ): Result<TransactionPage> = try {
        val page = api.getTransactions(
            limit = limit,
            cursor = cursor,
            from = params.from?.takeIf { it.isNotBlank() },
            to = params.to?.takeIf { it.isNotBlank() },
            kind = params.kind,
            head = params.head?.takeIf { it.isNotBlank() },
            department = params.department?.takeIf { it.isNotBlank() },
            paymentMethod = params.paymentMethod?.takeIf { it.isNotBlank() },
            employeeId = params.employeeId?.takeIf { it.isNotBlank() },
            fundSourceId = params.fundSourceId?.takeIf { it.isNotBlank() },
            auditFilter = params.auditFilter,
            search = params.search.trim().takeIf { it.isNotEmpty() },
            sort = params.sort,
        )
        cache?.let { c ->
            c.cacheTransactions(page.items)
            if (cursor == null && params == LedgerFilterParams()) {
                c.saveSnapshot("tx_page_default", page)
            }
        }
        Result.success(page)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        val err = ApiErrorParser.fromThrowable(t)
        if (err.statusCode == -1 && cache != null && cursor == null) {
            val cachedDefault = cache.loadSnapshot<TransactionPage>("tx_page_default")
            if (cachedDefault != null) {
                return Result.success(cachedDefault.value)
            }
            val (rows, _) = cache.loadRecentCachedTransactions(limit)
            if (rows.isNotEmpty()) {
                return Result.success(
                    TransactionPage(
                        items = rows,
                        hasMore = false,
                        totalCount = rows.size.toLong(),
                        incomePaisa = rows.filter { it.kind == "income" }.sumOf { it.amountPaisa },
                        expensePaisa = rows.filter { it.kind == "expense" }.sumOf { it.amountPaisa },
                        netPaisa = rows.filter { it.kind == "income" }.sumOf { it.amountPaisa } -
                            rows.filter { it.kind == "expense" }.sumOf { it.amountPaisa },
                    ),
                )
            }
        }
        Result.failure(err)
    }

    suspend fun loadFilterMetadata(): Result<LedgerFilterMetadata> = try {
        coroutineScope {
            val heads = async { api.getHeads() }
            val depts = async { api.getDepartments() }
            val emps = async { api.getEmployees() }
            val funds = async { api.getFundSources() }
            val facets = async { runCatching { api.getTransactionFacets() }.getOrDefault(TransactionFacets()) }
            val meta = LedgerFilterMetadata(
                heads = heads.await(),
                departments = depts.await(),
                employees = emps.await(),
                fundSources = funds.await(),
                facets = facets.await(),
            )
            cache?.let { c ->
                c.saveSnapshot("heads", meta.heads)
                c.saveSnapshot("departments", meta.departments)
                c.saveSnapshot("employees", meta.employees)
                c.saveSnapshot("fund_sources", meta.fundSources)
            }
            Result.success(meta)
        }
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        val err = ApiErrorParser.fromThrowable(t)
        if (err.statusCode == -1 && cache != null) {
            val heads = cache.loadSnapshot<List<LedgerHead>>("heads")?.value.orEmpty()
            val depts = cache.loadSnapshot<List<DepartmentRecord>>("departments")?.value.orEmpty()
            val emps = cache.loadSnapshot<List<Employee>>("employees")?.value.orEmpty()
            val funds = cache.loadSnapshot<List<FundSource>>("fund_sources")?.value.orEmpty()
            if (heads.isNotEmpty() || depts.isNotEmpty() || emps.isNotEmpty() || funds.isNotEmpty()) {
                return Result.success(LedgerFilterMetadata(heads, depts, emps, funds))
            }
        }
        Result.failure(err)
    }

    suspend fun getTransaction(id: String): Result<LedgerTransaction> = try {
        val tx = api.getTransaction(id)
        cache?.cacheTransactions(listOf(tx))
        Result.success(tx)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        val err = ApiErrorParser.fromThrowable(t)
        if (err.statusCode == -1 && cache != null) {
            val cached = cache.loadCachedTransaction(id)
            if (cached != null) return Result.success(cached.value)
        }
        Result.failure(err)
    }

    suspend fun editTransaction(id: String, body: TransactionUpsertRequest): Result<LedgerTransaction> = try {
        val updated = api.editTransaction(id, body)
        cache?.cacheTransactions(listOf(updated))
        Result.success(updated)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun verifyOrFlag(id: String, status: String, note: String): Result<LedgerTransaction> = try {
        val updated = api.verifyTransaction(id, VerifyRequest(status = status, note = note))
        cache?.cacheTransactions(listOf(updated))
        Result.success(updated)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun voidTransaction(id: String, reason: String): Result<Unit> = try {
        api.voidTransaction(id, ReasonRequest(reason))
        Result.success(Unit)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun restoreTransaction(id: String): Result<Unit> = try {
        api.restoreTransaction(id)
        Result.success(Unit)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun downloadReceiptBytes(sha: String): Result<Pair<String, ByteArray>> = withContext(Dispatchers.IO) {
        try {
            val body = api.downloadReceipt(sha)
            val mime = body.contentType()?.toString() ?: "application/octet-stream"
            val bytes = body.use { it.bytes() }
            Result.success(mime to bytes)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(ApiErrorParser.fromThrowable(t))
        }
    }

    suspend fun exportToStream(
        params: LedgerFilterParams,
        format: String, // "csv", "xlsx", "statement_xlsx"
        label: String?,
        out: OutputStream,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val body = if (format == "csv") {
                api.exportTransactionsCsv(
                    from = params.from?.takeIf { it.isNotBlank() },
                    to = params.to?.takeIf { it.isNotBlank() },
                    kind = params.kind,
                    head = params.head?.takeIf { it.isNotBlank() },
                    department = params.department?.takeIf { it.isNotBlank() },
                    paymentMethod = params.paymentMethod?.takeIf { it.isNotBlank() },
                    employeeId = params.employeeId?.takeIf { it.isNotBlank() },
                    fundSourceId = params.fundSourceId?.takeIf { it.isNotBlank() },
                    auditFilter = params.auditFilter,
                    search = params.search.trim().takeIf { it.isNotEmpty() },
                    sort = params.sort,
                    label = label,
                )
            } else {
                api.exportTransactionsXlsx(
                    from = params.from?.takeIf { it.isNotBlank() },
                    to = params.to?.takeIf { it.isNotBlank() },
                    kind = params.kind,
                    head = params.head?.takeIf { it.isNotBlank() },
                    department = params.department?.takeIf { it.isNotBlank() },
                    paymentMethod = params.paymentMethod?.takeIf { it.isNotBlank() },
                    employeeId = params.employeeId?.takeIf { it.isNotBlank() },
                    fundSourceId = params.fundSourceId?.takeIf { it.isNotBlank() },
                    auditFilter = params.auditFilter,
                    search = params.search.trim().takeIf { it.isNotEmpty() },
                    sort = params.sort,
                    label = label,
                    report = if (format == "statement_xlsx") "statement" else null,
                )
            }
            body.use { resp ->
                resp.byteStream().use { input ->
                    input.copyTo(out)
                }
            }
            out.flush()
            Result.success(Unit)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(ApiErrorParser.fromThrowable(t))
        }
    }
}
