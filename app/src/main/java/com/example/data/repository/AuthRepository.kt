package com.example.data.repository

import com.example.BuildConfig
import com.example.core.network.ApiErrorParser
import com.example.core.network.ApiException
import com.example.core.network.AppPreferences
import com.example.core.network.PersistentCookieJar
import com.example.data.model.AppUser
import com.example.data.model.ChangePasswordRequest
import com.example.data.model.LoginDeviceInfo
import com.example.data.model.LoginRequest
import com.example.data.model.LoginThemeUpdateRequest
import com.example.data.model.SetupRequest
import com.example.data.model.UpdatePreferencesRequest
import com.example.data.model.UpdateProfileRequest
import com.example.data.remote.LedgerApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

sealed interface AuthSessionState {
    data object Initializing : AuthSessionState
    data object ConfigurationError : AuthSessionState
    data class Validating(val serverUrl: String) : AuthSessionState
    data class NeedsSetup(val serverUrl: String) : AuthSessionState
    data class Unauthenticated(
        val serverUrl: String,
        val reasonMessage: String? = null,
    ) : AuthSessionState
    data class Maintenance(
        val serverUrl: String,
        val reason: String,
        val retryAfterSeconds: Int,
        val hadSession: Boolean,
    ) : AuthSessionState
    data class Reconnecting(
        val serverUrl: String,
        val reason: String,
        val hadSession: Boolean,
    ) : AuthSessionState
    data class BiometricLocked(
        val serverUrl: String,
        val user: AppUser,
    ) : AuthSessionState
    data class Authenticated(
        val serverUrl: String,
        val user: AppUser,
    ) : AuthSessionState
}

class AuthRepository(
    private val api: LedgerApi,
    private val preferences: AppPreferences,
    private val cookieJar: PersistentCookieJar,
    private val deviceIdSetter: (String) -> Unit,
    private val baseUrlSetter: (String) -> Unit,
    private val builtInServerUrl: String = BuildConfig.SERVER_BASE_URL,
) {
    private val _sessionState = MutableStateFlow<AuthSessionState>(AuthSessionState.Initializing)
    val sessionState: StateFlow<AuthSessionState> = _sessionState.asStateFlow()

    @Volatile
    private var currentServerUrl: String = ""

    @Volatile
    private var currentUser: AppUser? = null

    @Volatile
    private var biometricUnlockedThisProcess: Boolean = false

    suspend fun bootstrap(): AuthSessionState {
        val devId = preferences.getOrCreateDeviceId()
        deviceIdSetter(devId)
        val normalizedUrl = AppPreferences.normalizeAndValidateServerUrl(
            builtInServerUrl,
            allowCleartext = BuildConfig.DEBUG,
        ).getOrElse {
            // The endpoint is supplied by the build pipeline. Never ask end users
            // to enter or change it at runtime.
            _sessionState.value = AuthSessionState.ConfigurationError
            return _sessionState.value
        }
        currentServerUrl = normalizedUrl
        baseUrlSetter(normalizedUrl)

        val parsedUrl = normalizedUrl.toHttpUrlOrNull()
        val hasCookie = cookieJar.hasSessionCookie(parsedUrl)
        _sessionState.value = AuthSessionState.Validating(normalizedUrl)
        return checkServerAndSession(hasCookie)
    }

    suspend fun checkServerAndSession(expectSession: Boolean = true): AuthSessionState {
        val url = currentServerUrl
        if (url.isBlank()) {
            _sessionState.value = AuthSessionState.ConfigurationError
            return _sessionState.value
        }
        // Check maintenance status first (GET /api/status)
        try {
            val status = api.getStatus()
            if (status.maintenance.on) {
                val state = AuthSessionState.Maintenance(
                    serverUrl = url,
                    reason = status.maintenance.reason.ifBlank { "System under maintenance. Please wait a moment." },
                    retryAfterSeconds = 60,
                    hadSession = expectSession,
                )
                _sessionState.value = state
                return state
            }
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            val apiErr = ApiErrorParser.fromThrowable(t)
            if (apiErr.isMaintenance) {
                val state = AuthSessionState.Maintenance(
                    serverUrl = url,
                    reason = apiErr.message,
                    retryAfterSeconds = apiErr.retryAfterSeconds ?: 60,
                    hadSession = expectSession,
                )
                _sessionState.value = state
                return state
            }
            if (isAuthenticationFailure(apiErr)) {
                // A 401 proves the server is reachable. Do not put the user into
                // an endless reconnect loop for an authentication problem.
                cookieJar.clearAll()
                currentUser = null
                biometricUnlockedThisProcess = false
                val state = AuthSessionState.Unauthenticated(
                    serverUrl = url,
                    reasonMessage = "Authentication required. Please sign in.",
                )
                _sessionState.value = state
                return state
            }
            // A network/server failure is not proof that the user was signed out.
            // Preserve a still-valid cookie and retry when connectivity returns.
            val state = AuthSessionState.Reconnecting(
                serverUrl = url,
                reason = apiErr.message,
                hadSession = expectSession,
            )
            _sessionState.value = state
            return state
        }

        if (expectSession) {
            try {
                val me = api.getMe().user
                currentUser = me
                val requireBiometric = preferences.settingsFlowOnce().biometricLockEnabled && !biometricUnlockedThisProcess
                val next = if (requireBiometric) {
                    AuthSessionState.BiometricLocked(url, me)
                } else {
                    AuthSessionState.Authenticated(url, me)
                }
                _sessionState.value = next
                return next
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                val err = ApiErrorParser.fromThrowable(t)
                if (err.isMaintenance) {
                    val state = AuthSessionState.Maintenance(url, err.message, err.retryAfterSeconds ?: 60, true)
                    _sessionState.value = state
                    return state
                }
                if (isAuthenticationFailure(err)) {
                    // The server responded, but the saved cookie is no longer
                    // accepted. Move to Login immediately instead of falling
                    // through to setup-status (which may itself require auth).
                    cookieJar.clearAll()
                    currentUser = null
                    biometricUnlockedThisProcess = false
                    val state = AuthSessionState.Unauthenticated(
                        serverUrl = url,
                        reasonMessage = "Your session expired. Please sign in again.",
                    )
                    _sessionState.value = state
                    return state
                }
                val state = AuthSessionState.Reconnecting(
                    serverUrl = url,
                    reason = err.message,
                    hadSession = true,
                )
                _sessionState.value = state
                return state
            }
        }

        return try {
            val setup = api.getSetupStatus()
            val next = if (setup.needsSetup) {
                AuthSessionState.NeedsSetup(url)
            } else {
                AuthSessionState.Unauthenticated(url)
            }
            _sessionState.value = next
            next
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            val err = ApiErrorParser.fromThrowable(t)
            if (isAuthenticationFailure(err)) {
                // Some deployments protect setup-status once initial setup is
                // complete. A 401 still means the backend is reachable; it means
                // the app needs credentials, not another network retry.
                cookieJar.clearAll()
                currentUser = null
                biometricUnlockedThisProcess = false
                val next = AuthSessionState.Unauthenticated(
                    serverUrl = url,
                    reasonMessage = "Authentication required. Please sign in.",
                )
                _sessionState.value = next
                next
            } else if (err.isMaintenance) {
                val next = AuthSessionState.Maintenance(
                    serverUrl = url,
                    reason = err.message,
                    retryAfterSeconds = err.retryAfterSeconds ?: 60,
                    hadSession = expectSession,
                )
                _sessionState.value = next
                next
            } else {
                val next = AuthSessionState.Reconnecting(
                    serverUrl = url,
                    reason = err.message,
                    hadSession = expectSession,
                )
                _sessionState.value = next
                next
            }
        }
    }

    suspend fun refreshSessionUser(): Result<AppUser> {
        return try {
            val user = api.getMe().user
            currentUser = user
            val url = currentServerUrl
            val current = _sessionState.value
            if (current is AuthSessionState.Authenticated) {
                _sessionState.value = current.copy(user = user)
            } else if (current is AuthSessionState.BiometricLocked) {
                _sessionState.value = current.copy(user = user)
            } else if (url.isNotBlank()) {
                _sessionState.value = AuthSessionState.Authenticated(url, user)
            }
            Result.success(user)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(ApiErrorParser.fromThrowable(t))
        }
    }

    suspend fun login(
        username: String,
        password: String,
        device: LoginDeviceInfo,
    ): Result<AppUser> {
        return try {
            val user = api.login(LoginRequest(username.trim(), password, device)).user
            currentUser = user
            biometricUnlockedThisProcess = true
            _sessionState.value = AuthSessionState.Authenticated(currentServerUrl, user)
            Result.success(user)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            val err = ApiErrorParser.fromThrowable(t)
            if (err.isMaintenance) {
                _sessionState.value = AuthSessionState.Maintenance(
                    serverUrl = currentServerUrl,
                    reason = err.message,
                    retryAfterSeconds = err.retryAfterSeconds ?: 60,
                    hadSession = false,
                )
            }
            Result.failure(err)
        }
    }

    suspend fun setupFirstAdmin(
        username: String,
        displayName: String,
        password: String,
        device: LoginDeviceInfo,
    ): Result<AppUser> {
        return try {
            val user = api.setupFirstAdmin(
                SetupRequest(
                    username = username.trim(),
                    displayName = displayName.trim(),
                    password = password,
                    device = device,
                ),
            ).user
            currentUser = user
            biometricUnlockedThisProcess = true
            _sessionState.value = AuthSessionState.Authenticated(currentServerUrl, user)
            Result.success(user)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(ApiErrorParser.fromThrowable(t))
        }
    }

    suspend fun logout(): Result<Unit> {
        return try {
            try {
                api.logout()
            } finally {
                clearSessionState(reasonMessage = null)
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(ApiErrorParser.fromThrowable(t))
        }
    }

    suspend fun logoutAll(): Result<Unit> {
        return try {
            api.logoutAll()
            clearSessionState(reasonMessage = "Signed out from all devices.")
            Result.success(Unit)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(ApiErrorParser.fromThrowable(t))
        }
    }

    suspend fun getGlobalLoginTheme(): Result<String?> = try {
        Result.success(api.getLoginTheme().theme)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun setGlobalLoginTheme(theme: String?): Result<String?> = try {
        Result.success(api.updateLoginTheme(LoginThemeUpdateRequest(theme)).theme)
    } catch (t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.failure(ApiErrorParser.fromThrowable(t))
    }

    suspend fun updateThemePreference(theme: String): Result<AppUser> {
        return try {
            val updated = api.updatePreferences(UpdatePreferencesRequest(theme)).user
            // The server's users.theme value is the source of truth shared with the web app.
            applyUpdatedUser(updated)
            Result.success(updated)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(ApiErrorParser.fromThrowable(t))
        }
    }

    suspend fun updateProfile(request: UpdateProfileRequest): Result<AppUser> {
        return try {
            val updated = api.updateProfile(request).user
            applyUpdatedUser(updated)
            Result.success(updated)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(ApiErrorParser.fromThrowable(t))
        }
    }

    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
        return try {
            api.changePassword(ChangePasswordRequest(currentPassword, newPassword))
            Result.success(Unit)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(ApiErrorParser.fromThrowable(t))
        }
    }

    fun unlockBiometric() {
        biometricUnlockedThisProcess = true
        val current = _sessionState.value
        if (current is AuthSessionState.BiometricLocked) {
            _sessionState.value = AuthSessionState.Authenticated(current.serverUrl, current.user)
        }
    }

    fun handleUnauthorizedFromInterceptor() {
        val current = _sessionState.value
        if (current is AuthSessionState.Authenticated || current is AuthSessionState.BiometricLocked) {
            cookieJar.clearAll()
            currentUser = null
            biometricUnlockedThisProcess = false
            _sessionState.value = AuthSessionState.Unauthenticated(
                serverUrl = currentServerUrl,
                reasonMessage = "Your session expired. Sign in again to continue.",
            )
        }
    }

    fun handleMaintenanceFromInterceptor(reason: String, retryAfterSeconds: Int) {
        val hadSession = _sessionState.value is AuthSessionState.Authenticated ||
            _sessionState.value is AuthSessionState.BiometricLocked
        _sessionState.value = AuthSessionState.Maintenance(
            serverUrl = currentServerUrl,
            reason = reason,
            retryAfterSeconds = retryAfterSeconds,
            hadSession = hadSession,
        )
    }

    private fun clearSessionState(reasonMessage: String?) {
        cookieJar.clearAll()
        currentUser = null
        biometricUnlockedThisProcess = false
        val url = currentServerUrl
        _sessionState.value = if (url.isBlank()) {
            AuthSessionState.ConfigurationError
        } else {
            AuthSessionState.Unauthenticated(url, reasonMessage)
        }
    }

    private fun applyUpdatedUser(user: AppUser) {
        currentUser = user
        val current = _sessionState.value
        if (current is AuthSessionState.Authenticated) {
            _sessionState.value = current.copy(user = user)
        } else if (current is AuthSessionState.BiometricLocked) {
            _sessionState.value = current.copy(user = user)
        }
    }

    private fun isAuthenticationFailure(error: ApiException): Boolean {
        if (error.isUnauthorized) return true
        // Some API gateways use 403 for an unauthenticated request. Only treat
        // it as a login requirement when the response explicitly says so; normal
        // permission-denied responses must keep their existing meaning.
        return error.isForbidden && (
            error.message.contains("authentication required", ignoreCase = true) ||
                error.message.contains("please sign in", ignoreCase = true) ||
                error.message.contains("sign in required", ignoreCase = true)
            )
    }

    private suspend fun AppPreferences.settingsFlowOnce() =
        settingsFlow.first()
}
