package com.example.data.repository

import com.example.core.network.ApiErrorParser
import com.example.data.local.OfflineCacheRepository
import com.example.data.model.DepartmentRecord
import com.example.data.model.EmployeeAdvance
import com.example.data.model.EmployeeLoan
import com.example.data.model.PaymentSlip
import com.example.data.model.RentItem
import com.example.data.model.RentItemUpsertRequest
import com.example.data.model.RentPayment
import com.example.data.model.SalaryPayment
import com.example.data.remote.LedgerApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

data class FinanceSnapshot(
    val salaries: List<SalaryPayment> = emptyList(),
    val advances: List<EmployeeAdvance> = emptyList(),
    val loans: List<EmployeeLoan> = emptyList(),
    val rentItems: List<RentItem> = emptyList(),
    val rentPayments: List<RentPayment> = emptyList(),
    val departments: List<DepartmentRecord> = emptyList(),
)

/**
 * Finance read-only feeds + Admin RentItem CRUD. The current web UI creates salary, loan and
 * rent movements through workflow-driven entries; legacy direct-write routes remain exposed
 * by the API for contract compatibility but are intentionally not shown as duplicate UI forms.
 */
class FinanceRepository(
    private val api: LedgerApi,
    private val cache: OfflineCacheRepository? = null,
) {
    suspend fun loadSnapshot(
        salaryMonthKey: String,
        rentMonthKey: String,
    ): Result<FinanceSnapshot> = try {
        coroutineScope {
            val salariesDef = async { api.getSalaries(salaryMonthKey) }
            val advancesDef = async { api.getAdvances() }
            val loansDef = async { api.getLoans() }
            val rentItemsDef = async { api.getRentItems() }
            val rentPaymentsDef = async { api.getRentPayments(rentMonthKey) }
            val departmentsDef = async {
                runCatching { api.getDepartments() }.getOrDefault(emptyList())
            }
            val snap = FinanceSnapshot(
                salaries = salariesDef.await(),
                advances = advancesDef.await(),
                loans = loansDef.await(),
                rentItems = rentItemsDef.await(),
                rentPayments = rentPaymentsDef.await(),
                departments = departmentsDef.await(),
            )
            cache?.let { c ->
                c.saveSnapshot("salaries_$salaryMonthKey", snap.salaries)
                c.saveSnapshot("advances", snap.advances)
                c.saveSnapshot("loans", snap.loans)
                c.saveSnapshot("rent_items", snap.rentItems)
                c.saveSnapshot("rent_payments_$rentMonthKey", snap.rentPayments)
                c.saveSnapshot("departments", snap.departments)
            }
            Result.success(snap)
        }
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        val err = ApiErrorParser.fromThrowable(t)
        if (err.statusCode == -1 && cache != null) {
            val s = cache.loadSnapshot<List<SalaryPayment>>("salaries_$salaryMonthKey")?.value
            val a = cache.loadSnapshot<List<EmployeeAdvance>>("advances")?.value
            val l = cache.loadSnapshot<List<EmployeeLoan>>("loans")?.value
            val ri = cache.loadSnapshot<List<RentItem>>("rent_items")?.value
            val rp = cache.loadSnapshot<List<RentPayment>>("rent_payments_$rentMonthKey")?.value
            val depts = cache.loadSnapshot<List<DepartmentRecord>>("departments")?.value.orEmpty()
            if (s != null || a != null || l != null || ri != null || rp != null) {
                return Result.success(
                    FinanceSnapshot(
                        salaries = s.orEmpty(),
                        advances = a.orEmpty(),
                        loans = l.orEmpty(),
                        rentItems = ri.orEmpty(),
                        rentPayments = rp.orEmpty(),
                        departments = depts,
                    ),
                )
            }
        }
        Result.failure(err)
    }

    suspend fun loadSalariesForMonth(monthKey: String): Result<List<SalaryPayment>> = try {
        val list = api.getSalaries(monthKey)
        cache?.saveSnapshot("salaries_$monthKey", list)
        Result.success(list)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        val err = ApiErrorParser.fromThrowable(t)
        if (err.statusCode == -1 && cache != null) {
            val cached = cache.loadSnapshot<List<SalaryPayment>>("salaries_$monthKey")
            if (cached != null) return Result.success(cached.value)
        }
        Result.failure(err)
    }

    suspend fun loadRentPaymentsForMonth(monthKey: String): Result<List<RentPayment>> = try {
        val list = api.getRentPayments(monthKey)
        cache?.saveSnapshot("rent_payments_$monthKey", list)
        Result.success(list)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        val err = ApiErrorParser.fromThrowable(t)
        if (err.statusCode == -1 && cache != null) {
            val cached = cache.loadSnapshot<List<RentPayment>>("rent_payments_$monthKey")
            if (cached != null) return Result.success(cached.value)
        }
        Result.failure(err)
    }

    suspend fun getPaymentSlip(salaryPaymentId: String): Result<PaymentSlip> = try {
        val slip = api.getPaymentSlip(salaryPaymentId)
        cache?.saveSnapshot("slip_$salaryPaymentId", slip)
        Result.success(slip)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        val err = ApiErrorParser.fromThrowable(t)
        if (err.statusCode == -1 && cache != null) {
            val cached = cache.loadSnapshot<PaymentSlip>("slip_$salaryPaymentId")
            if (cached != null) return Result.success(cached.value)
        }
        Result.failure(err)
    }

    suspend fun createRentItem(req: RentItemUpsertRequest): Result<RentItem> = try {
        Result.success(api.createRentItem(req))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun updateRentItem(id: String, req: RentItemUpsertRequest): Result<RentItem> = try {
        Result.success(api.updateRentItem(id, req))
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun deleteRentItem(id: String): Result<Unit> = try {
        api.deleteRentItem(id)
        Result.success(Unit)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }
}
