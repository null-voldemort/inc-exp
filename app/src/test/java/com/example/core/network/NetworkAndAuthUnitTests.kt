package com.example.core.network

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.core.security.CookiePersistenceStore
import com.example.data.model.AdminUserUpdateEnvelope
import com.example.data.model.LoginDeviceInfo
import com.example.data.repository.AuthRepository
import com.example.data.repository.AuthSessionState
import com.example.domain.model.PasswordRules
import com.example.domain.model.UserRole
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.ConcurrentHashMap

private class InMemoryCookieStore : CookiePersistenceStore {
    private val map = ConcurrentHashMap<String, String>()
    override fun get(key: String): String? = map[key]
    override fun put(key: String, value: String) { map[key] = value }
    override fun remove(key: String) { map.remove(key) }
    override fun clearAll() { map.clear() }
}

class NetworkAndAuthUnitTests {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `server url normalizer requires https in release and allows http in debug`() {
        val httpsOk = AppPreferences.normalizeAndValidateServerUrl("finance.example.com", allowCleartext = false)
        assertTrue(httpsOk.isSuccess)
        assertEquals("https://finance.example.com/api/", httpsOk.getOrNull())

        val alreadyApi = AppPreferences.normalizeAndValidateServerUrl("https://finance.example.com/api/", allowCleartext = false)
        assertEquals("https://finance.example.com/api/", alreadyApi.getOrNull())

        val httpBlocked = AppPreferences.normalizeAndValidateServerUrl("http://10.0.2.2:5000", allowCleartext = false)
        assertTrue(httpBlocked.isFailure)

        val httpAllowedDebug = AppPreferences.normalizeAndValidateServerUrl("http://10.0.2.2:5000", allowCleartext = true)
        assertTrue(httpAllowedDebug.isSuccess)
        assertEquals("http://10.0.2.2:5000/api/", httpAllowedDebug.getOrNull())
    }

    @Test
    fun `persistent cookie jar saves reloads and clears pace_it_session`() {
        val store = InMemoryCookieStore()
        val url = "https://ledger.example.com/api/auth/login".toHttpUrl()
        val jar = PersistentCookieJar(store)

        val cookie = Cookie.Builder()
            .name("pace_it_session")
            .value("tok_abc123")
            .domain("ledger.example.com")
            .path("/")
            .httpOnly()
            .secure()
            .expiresAt(System.currentTimeMillis() + 3_600_000L)
            .build()
        jar.saveFromResponse(url, listOf(cookie))
        assertTrue(jar.hasSessionCookie(url))

        val restoredJar = PersistentCookieJar(store)
        val loaded = restoredJar.loadForRequest(url)
        assertEquals(1, loaded.size)
        assertEquals("tok_abc123", loaded.first().value)

        restoredJar.clearAll()
        assertFalse(restoredJar.hasSessionCookie(url))
    }

    @Test
    fun `header sanitizer strips Origin and Sec-Fetch-Site and adds X-Device-Id`() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
            val client = OkHttpClient.Builder()
                .addInterceptor(HeaderSanitizerInterceptor { "device-1234-5678" })
                .build()
            val req = Request.Builder()
                .url(server.url("/api/status"))
                .header("Origin", "https://evil.example")
                .header("Sec-Fetch-Site", "cross-site")
                .build()
            client.newCall(req).execute().close()

            val recorded = server.takeRequest()
            assertNull(recorded.getHeader("Origin"))
            assertNull(recorded.getHeader("Sec-Fetch-Site"))
            assertEquals("device-1234-5678", recorded.getHeader("X-Device-Id"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `father mode login 401 does not trigger normal session expiry handling`() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":"Invalid father password."}"""))
            var unauthorizedTriggered = false
            val client = OkHttpClient.Builder()
                .addInterceptor(
                    ResponseMonitorInterceptor(
                        onUnauthorized = { unauthorizedTriggered = true },
                        onMaintenance = { _, _ -> },
                    ),
                )
                .build()
            val request = Request.Builder()
                .url(server.url("/api/auth/father-login"))
                .post("{\"username\":\"father\",\"password\":\"invalid\",\"theme\":null}".toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().close()
            assertFalse(unauthorizedTriggered)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `api error parser extracts message retryAfter and maintenance flag`() {
        val rateLimited = ApiErrorParser.parseHttpError(
            429,
            """{"error":"Too many failed login attempts.","retryAfter":600}""",
            headerRetryAfter = 600,
        )
        assertTrue(rateLimited.isRateLimited)
        assertEquals(600, rateLimited.retryAfterSeconds)
        assertEquals("Too many failed login attempts.", rateLimited.message)

        val maint = ApiErrorParser.parseHttpError(
            503,
            """{"error":"Restoring database.","maintenance":true}""",
            headerRetryAfter = 60,
        )
        assertTrue(maint.isMaintenance)
        assertEquals(60, maint.retryAfterSeconds)
        assertEquals("Restoring database.", maint.message)
    }

    @Test
    fun `roles and password rules match backend definitions`() {
        assertTrue(UserRole.fromWire("admin").isAdmin)
        assertTrue(UserRole.fromWire("accountant").canEdit)
        assertFalse(UserRole.fromWire("accountant").isAdmin)
        assertFalse(UserRole.fromWire("ceo").canEdit)
        assertEquals(UserRole.USER, UserRole.fromWire("unknown_role"))

        assertNotNull(PasswordRules.passwordProblem("12345", "alice"))
        assertNotNull(PasswordRules.passwordProblem("paceit123", "alice"))
        assertNotNull(PasswordRules.passwordProblem("myalice99", "alice"))
        assertNull(PasswordRules.passwordProblem("StrongPass#42", "alice"))
    }

    @Test
    fun `kotlinx serialization handles AdminUserUpdateEnvelope and unknown fields`() {
        val raw = """{"ok":true,"extraField":123,"user":{"id":"u1","username":"jdoe","displayName":"Jane Doe","role":"accountant","disabled":false,"createdAt":"2026-01-01"}}"""
        val decoded = NetworkFactory.json.decodeFromString(AdminUserUpdateEnvelope.serializer(), raw)
        assertTrue(decoded.ok)
        assertEquals("jdoe", decoded.user.username)
        assertEquals("accountant", decoded.user.role)
    }


    @Test
    fun `android recognizes every theme id exposed by the website`() {
        val websiteThemeIds = listOf(
            "light",
            "dark",
            "cream-blue",
            "midnight-blue",
            "obsidian-amber",
            "mulberry",
            "neumorphic",
        )

        websiteThemeIds.forEach { themeId ->
            assertEquals(themeId, AppThemeMode.fromWire(themeId, systemDark = false).wireId)
        }
        assertEquals("light", AppThemeMode.fromWire("unknown-theme", systemDark = false).wireId)
    }

    @Test
    fun `theme preference is saved to the server profile shared with the web app`() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val baseUrl = server.url("/").toString()
            val prefsFile = File(tempFolder.root, "theme_sync_prefs.preferences_pb")
            val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { prefsFile }
            val prefs = AppPreferences(dataStore)
            val jar = PersistentCookieJar(InMemoryCookieStore())
            var devId = ""
            var currentBase = ""
            val client = NetworkFactory.createStandardClient(
                cookieJar = jar,
                deviceIdProvider = { devId },
                baseUrlProvider = { currentBase },
                onUnauthorized = {},
                onMaintenance = { _, _ -> },
            )
            val repo = AuthRepository(
                NetworkFactory.createLedgerApi(client), prefs, jar,
                { devId = it }, { currentBase = it }, builtInServerUrl = baseUrl,
            )

            server.enqueue(MockResponse().setBody("""{"maintenance":{"on":false}}"""))
            server.enqueue(MockResponse().setBody("""{"needsSetup":false}"""))
            assertTrue(repo.bootstrap() is AuthSessionState.Unauthenticated)

            server.enqueue(
                MockResponse()
                    .addHeader("Set-Cookie", "pace_it_session=theme_session; Path=/; HttpOnly")
                    .setBody("""{"user":{"id":"u1","username":"admin","displayName":"Admin","role":"admin","theme":"light"}}"""),
            )
            assertTrue(repo.login("admin", "Secret#99", LoginDeviceInfo("400x800", "Asia/Dhaka", "en-US")).isSuccess)

            server.enqueue(
                MockResponse().setBody(
                    """{"ok":true,"user":{"id":"u1","username":"admin","displayName":"Admin","role":"admin","theme":"neumorphic"}}""",
                ),
            )
            val result = repo.updateThemePreference("neumorphic")
            assertTrue(result.isSuccess)
            assertEquals("neumorphic", result.getOrThrow().theme)
            val session = repo.sessionState.value as AuthSessionState.Authenticated
            assertEquals("neumorphic", session.user.theme)

            server.takeRequest() // status
            server.takeRequest() // setup status
            server.takeRequest() // login
            val update = server.takeRequest()
            assertEquals("PUT", update.method)
            assertEquals("/api/auth/preferences", update.path)
            assertTrue(update.getHeader("Cookie")?.contains("pace_it_session=theme_session") == true)
            assertTrue(update.body.readUtf8().contains("\"theme\":\"neumorphic\""))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `auth repository keeps session and recovers after temporary server outage`() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val prefsFile = File(tempFolder.root, "reconnect_prefs.preferences_pb")
            val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { prefsFile }
            val prefs = AppPreferences(dataStore)
            val jar = PersistentCookieJar(InMemoryCookieStore())
            val baseUrl = server.url("/").toString()
            val serverRoot = server.url("/")

            jar.saveFromResponse(
                serverRoot,
                listOf(
                    Cookie.Builder()
                        .name("pace_it_session")
                        .value("existing-session")
                        .hostOnlyDomain(server.hostName)
                        .path("/")
                        .httpOnly()
                        .build(),
                ),
            )

            var devId = ""
            var currentBase = ""
            val client = NetworkFactory.createStandardClient(
                cookieJar = jar,
                deviceIdProvider = { devId },
                baseUrlProvider = { currentBase },
                onUnauthorized = {},
                onMaintenance = { _, _ -> },
            )
            val api = NetworkFactory.createLedgerApi(client)
            val repo = AuthRepository(api, prefs, jar, { devId = it }, { currentBase = it }, builtInServerUrl = baseUrl)

            // The status endpoint is unavailable during bootstrap. The app must not
            // mistake that for a signed-out user or discard the persistent cookie.
            server.enqueue(
                MockResponse()
                    .setResponseCode(502)
                    .setBody("""{"error":"Bad gateway"}"""),
            )
            val first = repo.bootstrap()
            assertTrue(first is AuthSessionState.Reconnecting)
            assertTrue(jar.hasSessionCookie(serverRoot))

            // Once the server is reachable again, the same cookie authenticates.
            server.enqueue(MockResponse().setBody("""{"maintenance":{"on":false}}"""))
            server.enqueue(
                MockResponse().setBody(
                    """{"user":{"id":"u1","username":"restored","displayName":"Restored User","role":"admin"}}""",
                ),
            )
            val recovered = repo.checkServerAndSession(expectSession = true)
            assertTrue(recovered is AuthSessionState.Authenticated)
            assertEquals("restored", (recovered as AuthSessionState.Authenticated).user.username)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `auth repository authenticates with MockWebServer and handles 401 expiry`() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val baseUrl = server.url("/").toString()
            val prefsFile = File(tempFolder.root, "test_prefs.preferences_pb")
            val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { prefsFile }
            val prefs = AppPreferences(dataStore)
            val jar = PersistentCookieJar(InMemoryCookieStore())

            var devId = ""
            var currentBase = ""
            var repoRef: AuthRepository? = null
            val client = NetworkFactory.createStandardClient(
                cookieJar = jar,
                deviceIdProvider = { devId },
                baseUrlProvider = { currentBase },
                onUnauthorized = { repoRef?.handleUnauthorizedFromInterceptor() },
                onMaintenance = { r, s -> repoRef?.handleMaintenanceFromInterceptor(r, s) },
            )
            val api = NetworkFactory.createLedgerApi(client)
            val repo = AuthRepository(api, prefs, jar, { devId = it }, { currentBase = it }, builtInServerUrl = baseUrl)
            repoRef = repo

            server.enqueue(MockResponse().setBody("""{"maintenance":{"on":false}}"""))
            server.enqueue(MockResponse().setBody("""{"needsSetup":false}"""))

            val bootstrapResult = repo.bootstrap()
            assertTrue(bootstrapResult is AuthSessionState.Unauthenticated)

            server.enqueue(
                MockResponse()
                    .addHeader("Set-Cookie", "pace_it_session=sess_xyz; Path=/; HttpOnly")
                    .setBody("""{"user":{"id":"u1","username":"acc1","displayName":"Accountant One","role":"accountant"}}"""),
            )
            val loginRes = repo.login("acc1", "Secret#99", LoginDeviceInfo("400x800", "Asia/Dhaka", "en-US"))
            assertTrue(loginRes.isSuccess)
            assertTrue(repo.sessionState.value is AuthSessionState.Authenticated)

            server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":"Session expired."}"""))
            val refreshRes = repo.refreshSessionUser()
            assertTrue(refreshRes.isFailure)
            assertTrue(repo.sessionState.value is AuthSessionState.Unauthenticated)

            server.takeRequest()
            server.takeRequest()
            val loginReq = server.takeRequest()
            assertEquals("/api/auth/login", loginReq.path)
            val meReq = server.takeRequest()
            assertTrue(meReq.getHeader("Cookie")?.contains("pace_it_session=sess_xyz") == true)
        } finally {
            server.shutdown()
        }
    }
    @Test
    fun `authentication required response during bootstrap leads to login not reconnect`() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val prefsFile = File(tempFolder.root, "auth_required_prefs.preferences_pb")
            val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { prefsFile }
            val prefs = AppPreferences(dataStore)
            val jar = PersistentCookieJar(InMemoryCookieStore())
            var devId = ""
            var currentBase = ""
            val client = NetworkFactory.createStandardClient(
                cookieJar = jar,
                deviceIdProvider = { devId },
                baseUrlProvider = { currentBase },
                onUnauthorized = {},
                onMaintenance = { _, _ -> },
            )
            val api = NetworkFactory.createLedgerApi(client)
            val repo = AuthRepository(
                api, prefs, jar,
                { devId = it },
                { currentBase = it },
                builtInServerUrl = server.url("/").toString(),
            )

            server.enqueue(
                MockResponse()
                    .setResponseCode(401)
                    .setBody("""{"error":"Authentication required. Please sign in."}"""),
            )

            val result = repo.bootstrap()
            assertTrue(result is AuthSessionState.Unauthenticated)
            assertFalse(result is AuthSessionState.Reconnecting)
            assertEquals(server.url("/").toString().trimEnd('/') + "/api/", currentBase)
        } finally {
            server.shutdown()
        }
    }

}
