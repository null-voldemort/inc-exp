package com.example.data.repository

import com.example.core.network.ApiErrorParser
import com.example.data.local.OfflineCacheRepository
import com.example.data.model.FundSource
import com.example.data.model.PeriodLock
import com.example.data.model.PeriodSummaryResponse
import com.example.data.remote.LedgerApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

data class DashboardBundle(
    val summary: PeriodSummaryResponse,
    val fundSources: List<FundSource>,
    val locks: List<PeriodLock>,
    val fromCache: Boolean = false,
    val cachedAtEpochMs: Long? = null,
)

class DashboardRepository(
    private val api: LedgerApi,
    private val cache: OfflineCacheRepository? = null,
) {
    suspend fun loadDashboard(
        from: String,
        to: String,
        label: String,
    ): Result<DashboardBundle> = try {
        coroutineScope {
            val summaryDef = async { api.getPeriodSummary(from = from, to = to, label = label) }
            val fundsDef = async { api.getFundSources() }
            val locksDef = async { runCatching { api.getLocks() }.getOrDefault(emptyList()) }
            val summary = summaryDef.await()
            val funds = fundsDef.await()
            val locks = locksDef.await()
            cache?.let { c ->
                val now = System.currentTimeMillis()
                c.saveSnapshot("dash_summary_${from}_${to}", summary, now)
                c.saveSnapshot("fund_sources", funds, now)
                c.saveSnapshot("period_locks", locks, now)
                c.cacheTransactions(summary.periodTransactions, now)
            }
            Result.success(
                DashboardBundle(
                    summary = summary,
                    fundSources = funds,
                    locks = locks,
                    fromCache = false,
                ),
            )
        }
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        val err = ApiErrorParser.fromThrowable(t)
        if (err.statusCode == -1 && cache != null) {
            val cachedSummary = cache.loadSnapshot<PeriodSummaryResponse>("dash_summary_${from}_${to}")
            val cachedFunds = cache.loadSnapshot<List<FundSource>>("fund_sources")
            val cachedLocks = cache.loadSnapshot<List<PeriodLock>>("period_locks")
            if (cachedSummary != null) {
                return Result.success(
                    DashboardBundle(
                        summary = cachedSummary.value,
                        fundSources = cachedFunds?.value.orEmpty(),
                        locks = cachedLocks?.value.orEmpty(),
                        fromCache = true,
                        cachedAtEpochMs = cachedSummary.updatedAtEpochMs,
                    ),
                )
            }
        }
        Result.failure(err)
    }
}
