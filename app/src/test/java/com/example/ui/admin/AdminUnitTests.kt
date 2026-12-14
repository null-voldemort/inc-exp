package com.example.ui.admin

import com.example.core.network.InMemoryCookieStoreForTest
import com.example.core.network.NetworkFactory
import com.example.core.network.PersistentCookieJar
import com.example.data.model.AdminCreateUserRequest
import com.example.data.model.HeadUpsertRequest
import com.example.data.repository.AdminRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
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
import java.util.concurrent.Executors

@OptIn(ExperimentalCoroutinesApi::class)
class AdminUnitTests {

    private val mainExecutor = Executors.newSingleThreadExecutor()
    private val mainDispatcher = mainExecutor.asCoroutineDispatcher()
    private lateinit var server: MockWebServer
    private lateinit var repo: AdminRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        server = MockWebServer()
        server.start()
        val api = NetworkFactory.createLedgerApi(
            NetworkFactory.createStandardClient(
                cookieJar = PersistentCookieJar(InMemoryCookieStoreForTest()),
                deviceIdProvider = { "admin-test-device" },
                baseUrlProvider = { server.url("/api/").toString() },
                onUnauthorized = {},
                onMaintenance = { _, _ -> },
            ),
        )
        repo = AdminRepository(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
        Dispatchers.resetMain()
        mainExecutor.shutdownNow()
    }

    @Test
    fun adminViewModel_managesUsersMasterDataLocksAndAuditVerify() = runBlocking {
        var userCount = 1
        var verified = false
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/api/admin/users") && request.method == "GET" -> json(
                        if (userCount == 1) {
                            """[{"id":"u1","username":"admin","displayName":"Admin","role":"admin","disabled":false}]"""
                        } else {
                            """[{"id":"u1","username":"admin","displayName":"Admin","role":"admin","disabled":false},{"id":"u2","username":"rahim","displayName":"Rahim","role":"accountant","disabled":false}]"""
                        },
                    )
                    path.endsWith("/api/admin/users") && request.method == "POST" -> {
                        userCount = 2
                        json("""{"id":"u2","username":"rahim","displayName":"Rahim","role":"accountant","disabled":false}""")
                    }
                    path.endsWith("/api/heads") && request.method == "GET" -> json(
                        """[{"id":"h1","kind":"income","name":"Tuition","active":true}]""",
                    )
                    path.endsWith("/api/heads") && request.method == "POST" -> json(
                        """{"id":"h2","kind":"expense","name":"Utilities","active":true}""",
                    )
                    path.endsWith("/api/departments") -> json("""[{"id":"d1","name":"IT","active":true}]""")
                    path.endsWith("/api/fund-sources") -> json("""[{"id":"fs1","name":"Cash in Hand","balancePaisa":100000,"active":true}]""")
                    path.endsWith("/api/locks") && request.method == "GET" -> json(
                        """[{"id":"l1","periodKey":"2026-11","label":"November 2026","closingPaisa":500000,"lockedByName":"Admin"}]""",
                    )
                    path.endsWith("/api/locks/2026-11/unlock") && request.method == "POST" -> {
                        MockResponse()
                            .setResponseCode(429)
                            .addHeader("Retry-After", "3")
                            .addHeader("Content-Type", "application/json")
                            .setBody("""{"error":"Too many unlock attempts.","retryAfter":3}""")
                    }
                    path.endsWith("/api/audit") -> json("""[{"seq":1,"eventType":"tx_created","voucherNo":"INC-001","actorName":"Admin","actorRole":"admin"}]""")
                    path.endsWith("/api/audit/verify") -> {
                        verified = true
                        json("""{"ok":true,"totalEntries":1,"checkedAt":"2026-12-11T10:00:00Z","brokenLinks":[],"stateMismatches":[]}""")
                    }
                    path.endsWith("/api/activity") -> json("""[]""")
                    path.endsWith("/api/admin/security-events") -> json("""[]""")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val vm = AdminViewModel(repo)
        vm.openSection(AdminSection.USERS)
        waitUntil { !vm.uiState.value.loading && vm.uiState.value.users.size == 1 }

        vm.createUser(AdminCreateUserRequest("rahim", "Rahim", "SecretPass#99", "accountant"))
        waitUntil { !vm.uiState.value.busy && vm.uiState.value.users.size == 2 }
        assertEquals("rahim", vm.uiState.value.users[1].username)

        vm.upsertHead(HeadUpsertRequest(kind = "expense", name = "Utilities"))
        waitUntil { !vm.uiState.value.busy && vm.uiState.value.heads.isNotEmpty() }

        vm.openSection(AdminSection.LOCKS_AUDIT)
        waitUntil { !vm.uiState.value.loading && vm.uiState.value.locks.size == 1 }

        vm.verifyAuditChain()
        waitUntil { verified && vm.uiState.value.verification?.ok == true }

        // Test 429 countdown when unlock rate limited
        vm.unlockPeriod("2026-11", "Fix voucher", "wrongpass")
        waitUntil { !vm.uiState.value.busy && vm.uiState.value.rateLimitSecondsRemaining > 0 }
        assertTrue(vm.uiState.value.error?.contains("Too many unlock attempts") == true)
    }

    @Test
    fun adminViewModel_previewValidateCommitImportAndWipe() = runBlocking {
        var resetTriggered = false
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/api/admin/import/preview") -> {
                        assertTrue(request.getHeader("X-File-Name")!!.contains("Dec"))
                        json(
                            """{"validation":{"plan":{"version":1,"fileName":"Dec 2026.xlsx","entries":[{"id":"e1","include":true,"kind":"expense","txDate":"2026-12-01","amount":"500.00","head":"Admin","counterparty":"Test","fundSource":"Cash in Hand"}]},"errorCount":0,"warnCount":0,"counts":{"entries":1,"employees":0,"salaryPayments":0,"loans":0,"loanRepayments":0,"rentItems":0,"skipped":0}}}""",
                        )
                    }
                    path.endsWith("/api/admin/import/validate") -> json(
                        """{"validation":{"plan":{"version":1,"fileName":"Dec 2026.xlsx","entries":[{"id":"e1","include":false,"kind":"expense","txDate":"2026-12-01","amount":"500.00"}]},"errorCount":0,"warnCount":1,"counts":{"entries":0,"employees":0,"salaryPayments":0,"loans":0,"loanRepayments":0,"rentItems":0,"skipped":1}}}""",
                    )
                    path.endsWith("/api/admin/import/commit") -> json("""{"ok":true,"result":{"entries":0}}""")
                    path.endsWith("/api/admin/wipe") -> json("""{"ok":true,"factoryReset":true}""")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val vm = AdminViewModel(repo)
        vm.previewImport("Dec 2026.xlsx", byteArrayOf(0x50, 0x4B, 0x03, 0x04))
        waitUntil { !vm.uiState.value.busy && vm.uiState.value.importPlan != null }
        assertEquals(1, vm.uiState.value.importValidation?.counts?.entries)

        vm.updateImportPlan { p -> p.copy(entries = p.entries.map { it.copy(include = false) }) }
        waitUntil { vm.uiState.value.importValidation?.counts?.skipped == 1 }
        assertFalse(vm.uiState.value.importPlan!!.entries.first().include)

        vm.commitImport("StrongAdmin#99")
        waitUntil { !vm.uiState.value.busy && vm.uiState.value.importCommitResult?.ok == true }

        vm.wipeDatabase("StrongAdmin#99", "WIPE", includeUsers = true) { factoryReset ->
            resetTriggered = factoryReset
        }
        waitUntil { resetTriggered }
        assertTrue(resetTriggered)
    }

    private fun json(body: String): MockResponse =
        MockResponse().setResponseCode(200).addHeader("Content-Type", "application/json").setBody(body)

    private fun waitUntil(predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!predicate()) {
            if (System.currentTimeMillis() > deadline) {
                throw AssertionError("Timed out waiting for Admin state update")
            }
            Thread.sleep(15)
        }
    }
}
