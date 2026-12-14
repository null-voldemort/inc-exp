package com.example.ui.dashboard

import com.example.core.network.InMemoryCookieStoreForTest
import com.example.core.network.NetworkFactory
import com.example.core.network.PersistentCookieJar
import com.example.data.model.TransactionUpsertRequest
import com.example.data.repository.DashboardRepository
import com.example.data.repository.TransactionsRepository
import com.example.ui.transactions.TransactionsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardAndTransactionsUnitTests {

    private val mainThread = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        Dispatchers.setMain(mainThread)
        server = MockWebServer().apply {
            dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.path.orEmpty()
                    return when {
                        path.startsWith("/api/transactions/summary") -> MockResponse().setBody(
                            """{"from":"2026-04-01","to":"2026-04-30","label":"April 2026","periodIncomePaisa":500000,"periodExpensePaisa":150000,"closingBalancePaisa":350000,"incomeCount":2,"expenseCount":1,"periodTransactionCount":3}""",
                        )
                        path == "/api/fund-sources" -> MockResponse().setBody(
                            """[{"id":"fs1","name":"Main Cash","active":true,"balancePaisa":350000}]""",
                        )
                        path == "/api/locks" -> MockResponse().setBody(
                            """[{"id":"lk1","periodKey":"2026-04","label":"April 2026"}]""",
                        )
                        path == "/api/heads" || path == "/api/departments" || path == "/api/employees" ->
                            MockResponse().setBody("[]")
                        path == "/api/transactions/facets" ->
                            MockResponse().setBody("""{"departments":[],"paymentMethods":[]}""")
                        path.startsWith("/api/transactions/export.csv") ->
                            MockResponse().setBody("voucherNo,amount\nINC-001,100.00\n")
                        path.startsWith("/api/transactions?") && path.contains("cursor=c2") -> MockResponse().setBody(
                            """{"items":[{"id":"tx2","voucherNo":"EXP-002","kind":"expense","txDate":"2026-04-09","amountPaisa":10000,"department":"Ops","head":"Office","subCategory":"Tea","paymentMethod":"Cash","counterparty":"Shop"}],"nextCursor":null,"hasMore":false,"totalCount":2,"incomePaisa":50000,"expensePaisa":10000,"netPaisa":40000}""",
                        )
                        path.startsWith("/api/transactions") -> MockResponse().setBody(
                            """{"items":[{"id":"tx1","voucherNo":"INC-001","kind":"income","txDate":"2026-04-10","amountPaisa":50000,"department":"","head":"Bank","subCategory":"Deposit","paymentMethod":"Cheque","counterparty":"Client"}],"nextCursor":"c2","hasMore":true,"totalCount":2,"incomePaisa":50000,"expensePaisa":10000,"netPaisa":40000}""",
                        )
                        else -> MockResponse().setResponseCode(404)
                    }
                }
            }
            start()
        }
    }

    @After
    fun tearDown() {
        server.shutdown()
        Dispatchers.resetMain()
        mainThread.close()
    }

    @Test
    fun `dashboard loads summary fund sources and period lock indicator`() = runBlocking {
        val api = createTestApi()
        val vm = DashboardViewModel(DashboardRepository(api))
        vm.refresh()
        withTimeout(5_000) {
            vm.state.first { !it.loading && it.summary != null }
        }
        assertEquals(350000L, vm.state.value.summary?.closingBalancePaisa)
        assertEquals(1, vm.state.value.fundSources.size)
        vm.selectMode(TimeframeMode.DAILY)
        assertEquals(TimeframeMode.DAILY, vm.state.value.mode)
    }

    @Test
    fun `transactions cursor pagination appends page 2 and validates edit void rules`() = runBlocking {
        val api = createTestApi()
        val vm = TransactionsViewModel(TransactionsRepository(api))
        vm.loadFirstPage()
        withTimeout(5_000) {
            vm.state.first { !it.loading && it.items.isNotEmpty() }
        }
        assertEquals(1, vm.state.value.items.size)
        assertTrue(vm.state.value.hasMore)

        vm.loadNextPage()
        withTimeout(5_000) {
            vm.state.first { !it.loadingMore && it.items.size == 2 }
        }
        assertFalse(vm.state.value.hasMore)
        assertEquals("EXP-002", vm.state.value.items[1].voucherNo)

        // Validate short edit reason and void reason are rejected client-side
        vm.editTransaction(
            "tx1",
            TransactionUpsertRequest(
                kind = "income",
                txDate = "2026-04-10",
                amountPaisa = 50000L,
                subCategory = "Deposit",
                paymentMethod = "Cheque",
                counterparty = "Client",
                fundSourceId = "fs1",
                reason = "ab",
            ),
        )
        assertTrue(vm.detailState.value.error.orEmpty().contains("3 and 300"))

        vm.voidTransaction("tx1", "no")
        assertTrue(vm.detailState.value.error.orEmpty().contains("4 characters"))

        // Export CSV stream
        val out = ByteArrayOutputStream()
        vm.export("csv", "April", out)
        withTimeout(5_000) {
            vm.state.first { !it.exporting && it.message != null }
        }
        assertTrue(out.toString(Charsets.UTF_8.name()).contains("INC-001,100.00"))
    }

    private fun createTestApi() = NetworkFactory.createLedgerApi(
        NetworkFactory.createStandardClient(
            cookieJar = PersistentCookieJar(InMemoryCookieStoreForTest()),
            deviceIdProvider = { "test-device-1234" },
            baseUrlProvider = { server.url("/api/").toString() },
            onUnauthorized = {},
            onMaintenance = { _, _ -> },
        ),
    )
}
