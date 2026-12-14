package com.example.ui.wizard

import com.example.core.network.InMemoryCookieStoreForTest
import com.example.core.network.NetworkFactory
import com.example.core.network.PersistentCookieJar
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class EntryWizardViewModelTest {

    private val mainThread = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private lateinit var server: MockWebServer
    private val entryPostMode = AtomicInteger(201)

    @Before
    fun setUp() {
        Dispatchers.setMain(mainThread)
        server = MockWebServer().apply {
            dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    return when (request.path) {
                        "/api/heads" -> MockResponse().setBody(
                            """[{"id":"h1","kind":"income","name":"Bank","active":true},{"id":"h2","kind":"bank","name":"BRAC Bank","active":true},{"id":"h3","kind":"branch","name":"Banani","active":true},{"id":"h4","kind":"income_method","name":"Cheque","active":true}]""",
                        )
                        "/api/departments" -> MockResponse().setBody(
                            """[{"id":"d1","name":"Operations","active":true}]""",
                        )
                        "/api/employees" -> MockResponse().setBody(
                            """[{"id":"e1","code":"E01","name":"Rahim","loanLimitPaisa":500000,"active":true}]""",
                        )
                        "/api/loans" -> MockResponse().setBody("""[]""")
                        "/api/rent-items" -> MockResponse().setBody(
                            """[{"id":"r1","name":"Office Rent","active":true}]""",
                        )
                        "/api/fund-sources" -> MockResponse().setBody(
                            """[{"id":"fs1","name":"Main Cash","active":true,"balancePaisa":500000}]""",
                        )
                        "/api/entries" -> {
                            if (entryPostMode.get() == 400) {
                                MockResponse().setResponseCode(400).setBody("""{"error":"Period 2026-04 is locked."}""")
                            } else {
                                MockResponse().setResponseCode(201).setBody(
                                    """{"id":"tx1","voucherNo":"INC-001","kind":"income","txDate":"2026-04-10","amountPaisa":150000,"department":"","head":"Bank","subCategory":"Banani","paymentMethod":"Cheque","counterparty":"BRAC Bank"}""",
                                )
                            }
                        }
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
    fun `offline submit blocks write and keeps answers intact`() = runBlocking {
        val api = createTestApi()
        val vm = EntryWizardViewModel(api, todayProvider = { "2026-04-10" })
        vm.refreshMasterData()
        withTimeout(5_000) {
            vm.masterData.first { it.heads.isNotEmpty() }
        }

        vm.selectKind("income")
        vm.selectIncomeCategory("general")
        vm.selectChannel("Bank")
        vm.selectBank("BRAC Bank")
        vm.selectBranch("Banani")
        vm.selectMethod("Cheque")
        vm.updateSource("Client")
        vm.goNext()
        vm.selectFundSource("Main Cash")
        vm.updateRemarks("Client advance")
        vm.goNext()
        vm.updateAmount("1500")
        vm.goNext()

        vm.submitEntry(isOnline = false)
        assertTrue(vm.state.value.error.contains("offline", ignoreCase = true))
        assertEquals("1500", vm.state.value.amount)
        assertNull(vm.savedTransaction.value)
    }

    @Test
    fun `server 400 error preserves wizard state and successful submit resets wizard`() = runBlocking {
        val api = createTestApi()
        val vm = EntryWizardViewModel(api, todayProvider = { "2026-04-10" })
        vm.refreshMasterData()
        withTimeout(5_000) {
            vm.masterData.first { it.heads.isNotEmpty() }
        }

        vm.selectKind("income")
        vm.selectIncomeCategory("general")
        vm.selectChannel("Bank")
        vm.selectBank("BRAC Bank")
        vm.selectBranch("Banani")
        vm.selectMethod("Cheque")
        // General income requires a Received From value before selecting its fund source.
        vm.updateSource("Client")
        vm.goNext()
        vm.selectFundSource("Main Cash")
        vm.updateRemarks("Test entry")
        vm.goNext()
        vm.updateAmount("1500")
        vm.goNext()

        // Server rejects with 400 (e.g., locked period) -> keep answers!
        entryPostMode.set(400)
        vm.submitEntry(isOnline = true)
        withTimeout(5_000) {
            vm.state.first { !it.busy && it.error.isNotEmpty() }
        }

        assertEquals("Period 2026-04 is locked.", vm.state.value.error)
        assertEquals("1500", vm.state.value.amount)
        assertEquals("BRAC Bank", vm.state.value.bankName)

        // Now server accepts 201 and resets wizard cleanly
        entryPostMode.set(201)
        vm.submitEntry(isOnline = true)
        withTimeout(5_000) {
            vm.savedTransaction.first { it != null }
        }

        assertNotNull(vm.savedTransaction.value)
        assertEquals("INC-001", vm.savedTransaction.value?.voucherNo)
        // The wizard reset is applied right after savedTransaction is emitted; wait for it.
        withTimeout(5_000) {
            vm.state.first { it.kind == "" && it.amount == "" && !it.busy }
        }
        assertEquals("", vm.state.value.kind)
        assertEquals("", vm.state.value.amount)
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
