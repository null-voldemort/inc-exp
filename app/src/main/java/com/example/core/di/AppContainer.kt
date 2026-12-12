package com.example.core.di

import android.content.Context
import coil.ImageLoader
import com.example.core.network.AppPreferences
import com.example.core.network.NetworkConnectivityObserver
import com.example.core.network.NetworkFactory
import com.example.core.network.PersistentCookieJar
import com.example.core.network.SseEventManager
import com.example.core.security.KeystoreCookieStore
import com.example.core.update.UpdateManager
import com.example.data.local.OfflineCacheDatabase
import com.example.data.local.OfflineCacheRepository
import com.example.data.remote.LedgerApi
import com.example.data.repository.AdminRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.DashboardRepository
import com.example.data.repository.EmployeesRepository
import com.example.data.repository.FinanceRepository
import com.example.data.repository.TransactionsRepository
import com.example.data.repository.UpdateRepository
import okhttp3.OkHttpClient
import java.util.concurrent.atomic.AtomicReference

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val preferences: AppPreferences by lazy { AppPreferences(appContext) }

    val cookieStore: KeystoreCookieStore by lazy { KeystoreCookieStore(appContext) }

    val cookieJar: PersistentCookieJar by lazy { PersistentCookieJar(cookieStore) }

    private val cachedDeviceId = AtomicReference("")
    private val cachedBaseUrl = AtomicReference("")

    @Volatile
    private var authRepoRef: AuthRepository? = null

    val standardOkHttpClient: OkHttpClient by lazy {
        NetworkFactory.createStandardClient(
            cookieJar = cookieJar,
            deviceIdProvider = { cachedDeviceId.get() },
            baseUrlProvider = { cachedBaseUrl.get() },
            onUnauthorized = { authRepoRef?.handleUnauthorizedFromInterceptor() },
            onMaintenance = { reason, retryAfter ->
                authRepoRef?.handleMaintenanceFromInterceptor(reason, retryAfter)
            },
        )
    }

    val sseOkHttpClient: OkHttpClient by lazy {
        NetworkFactory.createSseClient(standardOkHttpClient)
    }

    val api: LedgerApi by lazy {
        NetworkFactory.createLedgerApi(standardOkHttpClient)
    }

    val imageLoader: ImageLoader by lazy {
        NetworkFactory.createCoilImageLoader(appContext, standardOkHttpClient)
    }

    val offlineCacheDatabase: OfflineCacheDatabase by lazy {
        OfflineCacheDatabase.build(appContext)
    }

    val offlineCacheRepository: OfflineCacheRepository by lazy {
        OfflineCacheRepository(offlineCacheDatabase.offlineCacheDao())
    }

    val connectivityObserver: NetworkConnectivityObserver by lazy {
        NetworkConnectivityObserver(appContext)
    }

    val sseEventManager: SseEventManager by lazy {
        SseEventManager(
            sseOkHttpClient = sseOkHttpClient,
            baseUrlProvider = { cachedBaseUrl.get() },
            onUnauthorized = { authRepoRef?.handleUnauthorizedFromInterceptor() },
        )
    }

    val authRepository: AuthRepository by lazy {
        AuthRepository(
            api = api,
            preferences = preferences,
            cookieJar = cookieJar,
            deviceIdSetter = { cachedDeviceId.set(it) },
            baseUrlSetter = { cachedBaseUrl.set(it) },
        ).also { authRepoRef = it }
    }

    val dashboardRepository: DashboardRepository by lazy {
        DashboardRepository(api = api, cache = offlineCacheRepository)
    }

    val transactionsRepository: TransactionsRepository by lazy {
        TransactionsRepository(api = api, cache = offlineCacheRepository)
    }

    val employeesRepository: EmployeesRepository by lazy {
        EmployeesRepository(api = api, cache = offlineCacheRepository)
    }

    val financeRepository: FinanceRepository by lazy {
        FinanceRepository(api = api, cache = offlineCacheRepository)
    }

    val adminRepository: AdminRepository by lazy {
        AdminRepository(api = api)
    }

    val updateRepository: UpdateRepository by lazy {
        UpdateRepository()
    }

    val updateManager: UpdateManager by lazy {
        UpdateManager(context = appContext, repository = updateRepository)
    }

    fun currentServerBaseUrl(): String = cachedBaseUrl.get()
}
