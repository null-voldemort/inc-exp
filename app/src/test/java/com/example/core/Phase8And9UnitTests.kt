package com.example.core

import com.example.core.network.InMemoryCookieStoreForTest
import com.example.core.network.NetworkFactory
import com.example.core.network.PersistentCookieJar
import com.example.core.network.SseEventManager
import com.example.data.local.CacheEntryEntity
import com.example.data.local.CachedTransactionEntity
import com.example.data.local.OfflineCacheDao
import com.example.data.local.OfflineCacheRepository
import com.example.data.model.LedgerTransaction
import com.example.data.repository.DashboardRepository
import com.example.data.repository.UpdateRepository
import com.example.domain.update.UpdateManifest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

private class FakeOfflineCacheDao : OfflineCacheDao {
    private val entries = ConcurrentHashMap<String, CacheEntryEntity>()
    private val txs = ConcurrentHashMap<String, CachedTransactionEntity>()
    private val entriesFlow = MutableStateFlow<Map<String, CacheEntryEntity>>(emptyMap())
    private val txsFlow = MutableStateFlow<List<CachedTransactionEntity>>(emptyList())

    override suspend fun getEntry(key: String): CacheEntryEntity? = entries[key]

    override fun observeEntry(key: String): Flow<CacheEntryEntity?> =
        entriesFlow.map { it[key] }

    override suspend fun upsertEntry(entry: CacheEntryEntity) {
        entries[entry.cacheKey] = entry
        entriesFlow.value = entries.toMap()
    }

    override fun observeRecentTransactions(limit: Int): Flow<List<CachedTransactionEntity>> =
        txsFlow.map { it.take(limit) }

    override suspend fun getRecentTransactions(limit: Int): List<CachedTransactionEntity> =
        txs.values.sortedWith(compareByDescending<CachedTransactionEntity> { it.txDate }.thenByDescending { it.voucherNo }).take(limit)

    override suspend fun getTransactionById(id: String): CachedTransactionEntity? = txs[id]

    override suspend fun upsertTransactions(items: List<CachedTransactionEntity>) {
        items.forEach { txs[it.id] = it }
        txsFlow.value = txs.values.toList()
    }

    override suspend fun clearEntries() {
        entries.clear()
        entriesFlow.value = emptyMap()
    }

    override suspend fun clearTransactions() {
        txs.clear()
        txsFlow.value = emptyList()
    }
}

class Phase8And9UnitTests {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun sseEventParser_parsesServerIsoTimestampPayload() {
        val sse = SseEventManager(
            sseOkHttpClient = NetworkFactory.createSseClient(
                NetworkFactory.createStandardClient(
                    cookieJar = PersistentCookieJar(InMemoryCookieStoreForTest()),
                    deviceIdProvider = { "device-123" },
                    baseUrlProvider = { server.url("/api/").toString() },
                    onUnauthorized = {},
                    onMaintenance = { _, _ -> },
                ),
            ),
            baseUrlProvider = { server.url("/api/").toString() },
        )
        val parsed = sse.parseEventData("""{"type":"transactions","timestamp":"2026-12-11T10:15:30.000Z"}""")
        assertNotNull(parsed)
        assertEquals("transactions", parsed?.type)
        assertEquals("2026-12-11T10:15:30.000Z", parsed?.timestamp)
    }

    @Test
    fun offlineCacheAndDashboardRepository_fallsBackGracefullyWhenServerUnreachable() = runBlocking {
        val cache = OfflineCacheRepository(FakeOfflineCacheDao())
        val api = NetworkFactory.createLedgerApi(
            NetworkFactory.createStandardClient(
                cookieJar = PersistentCookieJar(InMemoryCookieStoreForTest()),
                deviceIdProvider = { "device-123" },
                baseUrlProvider = { server.url("/api/").toString() },
                onUnauthorized = {},
                onMaintenance = { _, _ -> },
            ),
        )
        val repo = DashboardRepository(api, cache)

        server.dispatcher = object : okhttp3.mockwebserver.Dispatcher() {
            override fun dispatch(request: okhttp3.mockwebserver.RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/api/transactions/summary") -> MockResponse().setResponseCode(200)
                        .addHeader("Content-Type", "application/json")
                        .setBody("""{"from":"2026-12-01","to":"2026-12-31","label":"December 2026","periodIncomePaisa":250000,"periodExpensePaisa":100000,"closingBalancePaisa":150000}""")
                    path.endsWith("/api/fund-sources") -> MockResponse().setResponseCode(200)
                        .addHeader("Content-Type", "application/json")
                        .setBody("""[{"id":"fs1","name":"Cash in Hand","balancePaisa":150000,"active":true}]""")
                    path.endsWith("/api/locks") -> MockResponse().setResponseCode(200)
                        .addHeader("Content-Type", "application/json")
                        .setBody("[]")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val live = repo.loadDashboard("2026-12-01", "2026-12-31", "December 2026").getOrThrow()
        assertFalse(live.fromCache)
        assertEquals(250000L, live.summary.periodIncomePaisa)

        cache.cacheTransactions(
            listOf(LedgerTransaction(id = "tx1", voucherNo = "INC-001", txDate = "2026-12-10", amountPaisa = 250000L)),
        )
        assertEquals("INC-001", cache.loadCachedTransaction("tx1")?.value?.voucherNo)

        // Now shut down server to simulate offline failure -> falls back to Room cache
        server.shutdown()
        val offline = repo.loadDashboard("2026-12-01", "2026-12-31", "December 2026").getOrThrow()
        assertTrue(offline.fromCache)
        assertEquals(250000L, offline.summary.periodIncomePaisa)
        assertEquals(1, offline.fundSources.size)
    }

    @Test
    fun updateManifest_acceptsLegacyApkDownloadUrlField() {
        val manifest = Json.decodeFromString<UpdateManifest>(
            """{"versionCode":10005,"versionName":"1.0.5","apkDownloadUrl":"https://example.com/app.apk","sha256":"${"a".repeat(64)}"}""",
        )

        assertEquals("https://example.com/app.apk", manifest.apkUrl)
    }

    @Test
    fun updateRepository_evaluatesMandatoryVersionAndVerifiesSha256Apk() = runBlocking {
        val apkBytes = "FAKE_APK_PAYLOAD_BINARY_FOR_HASH_TEST".toByteArray()
        val sha256 = MessageDigest.getInstance("SHA-256").digest(apkBytes)
            .joinToString("") { "%02x".format(it) }

        val manifestUrl = server.url("/update.json").toString()
        val apkUrl = server.url("/app-release.apk").toString()

        server.enqueue(
            MockResponse().setResponseCode(200).addHeader("Content-Type", "application/json").setBody(
                """{"versionCode":10005,"versionName":"1.0.5","apkUrl":"$apkUrl","sha256":"$sha256","mandatoryUpdate":false,"minimumSupportedVersionCode":10002,"releaseNotes":"Bug fixes"}""",
            ),
        )

        val repo = UpdateRepository(manifestUrl = manifestUrl, requireHttps = false)

        // Up-to-date when current >= remote
        assertNull(
            repo.evaluateManifest(
                UpdateManifest(10000, "1.0.0", apkUrl, sha256),
                currentVersionCode = 10000,
            ),
        )

        // Mandatory forced when current < minimumSupportedVersionCode
        val update = repo.checkForUpdate(currentVersionCode = 10001).getOrThrow()!!
        assertTrue(update.mandatory)
        assertEquals("1.0.5", update.manifest.versionName)

        // Successful download + checksum verify
        val tempDir = File(System.getProperty("java.io.tmpdir"), "upd_test_${System.nanoTime()}")
        try {
            server.enqueue(MockResponse().setResponseCode(200).setBody(String(apkBytes)))
            val downloaded = repo.downloadAndVerifyApk(update.manifest, tempDir).getOrThrow()
            assertTrue(downloaded.exists())
            assertEquals(sha256, repo.sha256Hex(downloaded))

            // Tampered APK checksum rejected
            server.enqueue(MockResponse().setResponseCode(200).setBody("TAMPERED_PAYLOAD"))
            val bad = repo.downloadAndVerifyApk(update.manifest, tempDir)
            assertTrue(bad.isFailure)
            assertTrue(bad.exceptionOrNull() is SecurityException)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
