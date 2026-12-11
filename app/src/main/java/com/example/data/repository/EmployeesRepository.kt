package com.example.data.repository

import com.example.core.network.ApiErrorParser
import com.example.core.time.DhakaTime
import com.example.data.local.OfflineCacheRepository
import com.example.data.model.Employee
import com.example.data.model.EmployeeDocument
import com.example.data.model.EmployeeDocumentUploadRequest
import com.example.data.model.EmployeeSpendStat
import com.example.data.model.EmployeeUpsertRequest
import com.example.data.remote.LedgerApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

data class EmployeeDirectorySnapshot(
    val employees: List<Employee>,
    val stats: List<EmployeeSpendStat>,
    val activePeriodEmployeeIds: Set<String>,
)

data class EmployeeDetailSnapshot(
    val employee: Employee,
    val documents: List<EmployeeDocument>,
)

class EmployeesRepository(
    private val api: LedgerApi,
    private val cache: OfflineCacheRepository? = null,
) {
    suspend fun loadDirectory(
        from: String? = null,
        to: String? = null,
    ): Result<EmployeeDirectorySnapshot> = try {
        val monthRange = DhakaTime.monthRangeOf(DhakaTime.currentMonth())
        val effectiveFrom = from?.takeIf { it.isNotBlank() } ?: monthRange.from
        val effectiveTo = to?.takeIf { it.isNotBlank() } ?: monthRange.to
        coroutineScope {
            val emps = async { api.getEmployees() }
            val stats = async {
                runCatching { api.getEmployeeSpendStats(from = effectiveFrom, to = effectiveTo) }
                    .getOrDefault(emptyList())
            }
            val activity = async {
                runCatching { api.getEmployeeActivityIds(from = effectiveFrom, to = effectiveTo) }
                    .getOrDefault(emptyList())
            }
            val empList = emps.await()
            val statList = stats.await()
            val actIds = activity.await().toSet()
            cache?.let { c ->
                c.saveSnapshot("employees", empList)
                c.saveSnapshot("employee_stats", statList)
                c.saveSnapshot("employee_activity", actIds.toList())
            }
            Result.success(EmployeeDirectorySnapshot(empList, statList, actIds))
        }
    } catch (t: Throwable) {
        val err = ApiErrorParser.fromThrowable(t)
        if (err.statusCode == -1 && cache != null) {
            val emps = cache.loadSnapshot<List<Employee>>("employees")?.value
            if (emps != null) {
                val stats = cache.loadSnapshot<List<EmployeeSpendStat>>("employee_stats")?.value.orEmpty()
                val actIds = cache.loadSnapshot<List<String>>("employee_activity")?.value.orEmpty().toSet()
                return Result.success(EmployeeDirectorySnapshot(emps, stats, actIds))
            }
        }
        Result.failure(err)
    }

    suspend fun loadEmployeeDetail(employeeId: String): Result<EmployeeDetailSnapshot> = try {
        coroutineScope {
            val emp = async { api.getEmployee(employeeId) }
            val docs = async { api.getEmployeeDocuments(employeeId) }
            val empObj = emp.await()
            val docList = docs.await()
            cache?.let { c ->
                c.saveSnapshot("emp_$employeeId", empObj)
                c.saveSnapshot("emp_docs_$employeeId", docList)
            }
            Result.success(EmployeeDetailSnapshot(employee = empObj, documents = docList))
        }
    } catch (t: Throwable) {
        val err = ApiErrorParser.fromThrowable(t)
        if (err.statusCode == -1 && cache != null) {
            val empObj = cache.loadSnapshot<Employee>("emp_$employeeId")?.value
            if (empObj != null) {
                val docList = cache.loadSnapshot<List<EmployeeDocument>>("emp_docs_$employeeId")?.value.orEmpty()
                return Result.success(EmployeeDetailSnapshot(empObj, docList))
            }
        }
        Result.failure(err)
    }

    suspend fun createEmployee(req: EmployeeUpsertRequest): Result<Employee> = try {
        Result.success(api.createEmployee(req))
    } catch (t: Throwable) {
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun updateEmployee(employeeId: String, req: EmployeeUpsertRequest): Result<Employee> = try {
        Result.success(api.updateEmployee(employeeId, req))
    } catch (t: Throwable) {
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun uploadDocument(
        employeeId: String,
        req: EmployeeDocumentUploadRequest,
    ): Result<EmployeeDocument> = try {
        Result.success(api.uploadEmployeeDocument(employeeId, req))
    } catch (t: Throwable) {
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun deleteDocument(employeeId: String, docId: String): Result<Unit> = try {
        api.deleteEmployeeDocument(employeeId, docId)
        Result.success(Unit)
    } catch (t: Throwable) {
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun downloadDocumentBytes(
        employeeId: String,
        docId: String,
    ): Result<Pair<String, ByteArray>> = withContext(Dispatchers.IO) {
        try {
            val body = api.downloadEmployeeDocumentFile(employeeId, docId)
            val mime = body.contentType()?.toString() ?: "application/octet-stream"
            val bytes = body.use { it.bytes() }
            Result.success(mime to bytes)
        } catch (t: Throwable) {
            Result.failure(ApiErrorParser.fromThrowable(t))
        }
    }
}
