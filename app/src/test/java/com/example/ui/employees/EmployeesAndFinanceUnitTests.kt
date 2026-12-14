package com.example.ui.employees

import com.example.core.network.NetworkFactory
import com.example.data.model.EmployeeDocumentUploadRequest
import com.example.data.model.EmployeeUpsertRequest
import com.example.data.model.RentItemUpsertRequest
import com.example.data.repository.EmployeesRepository
import com.example.data.repository.FinanceRepository
import com.example.ui.finance.FinanceViewModel
import com.example.ui.finance.LoanStatusFilter
import com.example.ui.finance.RentCategoryFilter
import com.example.core.network.InMemoryCookieStoreForTest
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.Executors

@OptIn(ExperimentalCoroutinesApi::class)
class EmployeesAndFinanceUnitTests {

    private val mainExecutor = Executors.newSingleThreadExecutor()
    private val mainDispatcher = mainExecutor.asCoroutineDispatcher()
    private lateinit var server: MockWebServer
    private lateinit var employeesRepo: EmployeesRepository
    private lateinit var financeRepo: FinanceRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        server = MockWebServer()
        server.start()
        val api = NetworkFactory.createLedgerApi(
            NetworkFactory.createStandardClient(
                cookieJar = com.example.core.network.PersistentCookieJar(InMemoryCookieStoreForTest()),
                deviceIdProvider = { "unit-test-device" },
                baseUrlProvider = { server.url("/api/").toString() },
                onUnauthorized = {},
                onMaintenance = { _, _ -> },
            ),
        )
        employeesRepo = EmployeesRepository(api)
        financeRepo = FinanceRepository(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
        Dispatchers.resetMain()
        mainExecutor.shutdownNow()
    }

    @Test
    fun employeesViewModel_loadsDirectoryAndProfileVault() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/api/employees") && request.method == "GET" -> json(
                        """[
                          {"id":"e1","code":"EMP-01","name":"Farhana Yasmin","role":"Accountant","department":"Finance","branch":"Dhaka","monthlySalaryPaisa":5000000,"active":true,"documentCount":1},
                          {"id":"e2","code":"EMP-02","name":"Kamrul Islam","role":"Driver","department":"Ops","branch":"Chittagong","monthlySalaryPaisa":2000000,"active":false}
                        ]""",
                    )
                    path.endsWith("/api/transactions/employee-stats") -> json(
                        """[
                          {"employee":{"id":"e1","name":"Farhana Yasmin","active":true},"totalTakenPaisa":5500000,"txCount":2,"spendLevel":"elevated"}
                        ]""",
                    )
                    path.endsWith("/api/transactions/employee-activity") -> json("""["e1"]""")
                    path.endsWith("/api/employees/e1") && request.method == "GET" -> json(
                        """{"id":"e1","code":"EMP-01","name":"Farhana Yasmin","role":"Accountant","department":"Finance","branch":"Dhaka","monthlySalaryPaisa":5000000,"active":true,"nidNumber":"1990123456"}""",
                    )
                    path.endsWith("/api/employees/e1/documents") && request.method == "GET" -> json(
                        """[{"id":"d1","employeeId":"e1","category":"nid_front","title":"NID Front","fileSha":"abc","fileName":"nid.jpg","mimeType":"image/jpeg","size":2048}]""",
                    )
                    path.endsWith("/api/employees/e1/documents") && request.method == "POST" -> json(
                        """{"id":"d2","employeeId":"e1","category":"cv","title":"CV","fileSha":"def","fileName":"cv.pdf","mimeType":"application/pdf","size":4096}""",
                    )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val vm = EmployeesViewModel(employeesRepo)
        vm.refresh()
        waitUntil { !vm.uiState.value.loading }

        // Default ACTIVE filter excludes e2
        assertEquals(1, vm.uiState.value.filteredEmployees.size)
        assertEquals("elevated", vm.uiState.value.statsById["e1"]?.spendLevel)
        assertTrue(vm.uiState.value.activePeriodIds.contains("e1"))

        vm.setStatusFilter(EmployeeStatusFilter.ALL)
        assertEquals(2, vm.uiState.value.filteredEmployees.size)

        vm.openEmployeeProfile("e1")
        waitUntil {
            !vm.profileState.value.loading &&
                vm.profileState.value.employee?.nidNumber != null &&
                vm.profileState.value.documents.isNotEmpty()
        }
        assertEquals("1990123456", vm.profileState.value.employee?.nidNumber)
        assertEquals(1, vm.profileState.value.documents.size)

        vm.uploadDocument(
            "e1",
            EmployeeDocumentUploadRequest(
                category = "cv",
                title = "CV",
                fileData = "data:application/pdf;base64,JVBERi0xLjQK",
                fileName = "cv.pdf",
            ),
        )
        waitUntil { !vm.profileState.value.uploadingDoc && vm.profileState.value.documents.size == 2 }
        assertEquals(2, vm.profileState.value.documents.size)
    }

    @Test
    fun financeViewModel_loadsReadOnlyFeedsSlipAndAdminRentCrud() = runBlocking {
        var createdRent = false
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/api/salaries") -> json(
                        """[{"id":"sal1","employeeId":"e1","employeeName":"Farhana Yasmin","monthKey":"2026-12","paidDate":"2026-12-05","baseSalaryPaisa":5000000,"netPaidPaisa":5000000,"paymentMethod":"Bank Transfer","slipNo":"SLP-001","linkedTxId":"tx1","linkedVoucherNo":"EXP-001"}]""",
                    )
                    path.endsWith("/api/salaries/sal1/slip") -> json(
                        """{"id":"slip1","salaryPaymentId":"sal1","slipNo":"SLP-001","employeeId":"e1","monthKey":"2026-12","status":"issued","revision":1,"contentSha":"abcd1234","data":{"employee":{"id":"e1","code":"EMP-01","name":"Farhana Yasmin"},"monthKey":"2026-12","paidDate":"2026-12-05","voucherNo":"EXP-001","baseSalaryPaisa":5000000,"netPaidPaisa":5000000,"installmentNo":1}}""",
                    )
                    path.endsWith("/api/advances") -> json(
                        """[{"id":"adv1","advanceNo":"ADV-01","employeeId":"e1","employeeName":"Farhana Yasmin","monthKey":"2026-12","issuedDate":"2026-12-01","principalPaisa":500000,"remainingPaisa":200000,"status":"active"}]""",
                    )
                    path.endsWith("/api/loans") -> json(
                        """[{"id":"ln1","loanNo":"LN-01","employeeId":"e1","employeeName":"Farhana Yasmin","issuedDate":"2026-11-01","principalPaisa":1000000,"remainingPaisa":600000,"status":"active","repayments":[{"id":"rp1","loanId":"ln1","paidDate":"2026-12-01","amountPaisa":400000,"paymentMethod":"Cash"}]}]""",
                    )
                    path.endsWith("/api/rent-items") && request.method == "GET" -> json(
                        if (!createdRent) {
                            """[{"id":"r1","name":"HQ Office","category":"regular","monthlyAmountPaisa":3000000,"urgentAmountPaisa":0,"department":"Admin","active":true}]"""
                        } else {
                            """[{"id":"r1","name":"HQ Office","category":"regular","monthlyAmountPaisa":3000000,"urgentAmountPaisa":0,"department":"Admin","active":true},{"id":"r2","name":"Annex","category":"urgent","monthlyAmountPaisa":0,"urgentAmountPaisa":500000,"department":"Admin","active":true}]"""
                        },
                    )
                    path.endsWith("/api/rent-items") && request.method == "POST" -> {
                        createdRent = true
                        json("""{"id":"r2","name":"Annex","category":"urgent","monthlyAmountPaisa":0,"urgentAmountPaisa":500000,"department":"Admin","active":true}""")
                    }
                    path.endsWith("/api/rent-payments") -> json(
                        """[{"id":"rpay1","rentItemId":"r1","rentItemName":"HQ Office","monthKey":"2026-12","paidDate":"2026-12-03","amountPaisa":3000000,"paymentMethod":"Bank Transfer"}]""",
                    )
                    path.endsWith("/api/departments") -> json("""[{"id":"d1","name":"Admin","active":true}]""")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val vm = FinanceViewModel(financeRepo)
        vm.refresh()
        waitUntil { !vm.uiState.value.loading }

        assertEquals(1, vm.uiState.value.salaries.size)
        assertEquals(1, vm.uiState.value.advances.size)
        assertEquals(1, vm.uiState.value.loans.size)
        assertEquals(1, vm.uiState.value.rentItems.size)

        vm.setLoanFilter(LoanStatusFilter.SETTLED)
        assertEquals(0, vm.uiState.value.filteredLoans.size)
        vm.setLoanFilter(LoanStatusFilter.ACTIVE)
        assertEquals(1, vm.uiState.value.filteredLoans.size)

        vm.openPaymentSlip("sal1")
        waitUntil { !vm.uiState.value.slipLoading && vm.uiState.value.activeSlip != null }
        assertEquals("SLP-001", vm.uiState.value.activeSlip?.slipNo)

        vm.saveRentItem(
            editingId = null,
            req = RentItemUpsertRequest(
                name = "Annex",
                category = "urgent",
                monthlyAmountPaisa = 0L,
                urgentAmountPaisa = 500000L,
                department = "Admin",
            ),
        )
        waitUntil { !vm.uiState.value.rentItemBusy && vm.uiState.value.rentItems.size == 2 }
        vm.setRentCategoryFilter(RentCategoryFilter.URGENT)
        assertEquals(1, vm.uiState.value.filteredRentItems.size)
        assertEquals("Annex", vm.uiState.value.filteredRentItems.first().name)
    }

    private fun json(body: String): MockResponse =
        MockResponse().setResponseCode(200).addHeader("Content-Type", "application/json").setBody(body)

    private fun waitUntil(predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!predicate()) {
            if (System.currentTimeMillis() > deadline) {
                throw AssertionError("Timed out waiting for state update")
            }
            Thread.sleep(15)
        }
    }
}
