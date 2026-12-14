package com.example.ui.auth

import android.net.Uri
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.media.MediaTarget
import com.example.core.media.ReceiptMediaHelper
import com.example.core.network.ApiException
import com.example.core.network.AppPreferences
import com.example.core.network.UserSettings
import com.example.data.model.AppUser
import com.example.data.model.LoginDeviceInfo
import com.example.data.model.UpdateProfileRequest
import com.example.data.repository.AuthRepository
import com.example.data.repository.AuthSessionState
import com.example.domain.model.PasswordRules
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AuthActionState(
    val busy: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null,
    val lockoutRemainingSeconds: Int = 0,
    val maintenanceCountdownSeconds: Int = 0,
)

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val preferences: AppPreferences,
    private val onSessionCleared: suspend () -> Unit = {},
) : ViewModel() {

    val sessionState: StateFlow<AuthSessionState> = authRepository.sessionState

    val userSettings: StateFlow<UserSettings> = preferences.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UserSettings(),
    )

    private val _actionState = MutableStateFlow(AuthActionState())
    val actionState: StateFlow<AuthActionState> = _actionState.asStateFlow()

    private val _globalLoginTheme = MutableStateFlow<String?>(null)
    val globalLoginTheme: StateFlow<String?> = _globalLoginTheme.asStateFlow()

    private var lockoutJob: Job? = null
    private var maintenanceJob: Job? = null
    private var reconnectJob: Job? = null

    init {
        viewModelScope.launch {
            authRepository.bootstrap()
        }
        viewModelScope.launch {
            sessionState.collect { state ->
                if (state is AuthSessionState.Maintenance) {
                    reconnectJob?.cancel()
                    reconnectJob = null
                    startMaintenanceAutoRetry(state.retryAfterSeconds.coerceAtLeast(15))
                } else {
                    maintenanceJob?.cancel()
                    maintenanceJob = null
                }

                if (state is AuthSessionState.Reconnecting) {
                    startConnectionAutoRetry()
                } else {
                    reconnectJob?.cancel()
                    reconnectJob = null
                }
            }
        }
    }

    fun retryServerCheck() {
        viewModelScope.launch {
            _actionState.value = _actionState.value.copy(busy = true, error = null)
            val expectSession = when (val state = sessionState.value) {
                is AuthSessionState.Reconnecting -> state.hadSession
                is AuthSessionState.Maintenance -> state.hadSession
                is AuthSessionState.Authenticated,
                is AuthSessionState.BiometricLocked -> true
                else -> false
            }
            authRepository.checkServerAndSession(expectSession = expectSession)
            _actionState.value = _actionState.value.copy(busy = false)
        }
    }

    /** Called when Android reports that a validated network connection has returned. */
    fun onNetworkAvailable() {
        when (val state = sessionState.value) {
            is AuthSessionState.Reconnecting -> retryServerCheck()
            is AuthSessionState.Authenticated,
            is AuthSessionState.BiometricLocked -> refreshSession()
            is AuthSessionState.Maintenance -> retryServerCheck()
            is AuthSessionState.Unauthenticated -> {
                if (state.reasonMessage != null) retryServerCheck()
            }
            else -> Unit
        }
    }

    fun refreshSession() {
        viewModelScope.launch {
            authRepository.refreshSessionUser()
        }
    }

    fun login(username: String, password: String, screenSpec: String, tz: String, lang: String) {
        if (_actionState.value.lockoutRemainingSeconds > 0) return
        val cleanUser = username.trim()
        if (cleanUser.isEmpty() || password.isEmpty()) {
            _actionState.value = _actionState.value.copy(error = "Enter your username and password.")
            return
        }
        viewModelScope.launch {
            _actionState.value = _actionState.value.copy(busy = true, error = null, successMessage = null)
            val device = LoginDeviceInfo(screen = screenSpec, tz = tz, lang = lang)
            authRepository.login(cleanUser, password, device).fold(
                onSuccess = {
                    lockoutJob?.cancel()
                    _actionState.value = AuthActionState()
                },
                onFailure = { t ->
                    val apiErr = t as? ApiException
                    if (apiErr?.isRateLimited == true) {
                        val sec = apiErr.retryAfterSeconds ?: 900
                        startLockoutCountdown(sec)
                    }
                    _actionState.value = _actionState.value.copy(
                        busy = false,
                        error = t.message ?: "Sign in failed.",
                    )
                },
            )
        }
    }

    fun setupFirstAdmin(
        username: String,
        displayName: String,
        password: String,
        confirmPassword: String,
        screenSpec: String,
        tz: String,
        lang: String,
    ) {
        val userErr = PasswordRules.validateUsername(username)
        if (userErr != null) {
            _actionState.value = _actionState.value.copy(error = userErr)
            return
        }
        if (displayName.trim().length < 2) {
            _actionState.value = _actionState.value.copy(error = "Enter a full name (at least 2 characters).")
            return
        }
        val pwProblem = PasswordRules.passwordProblem(password, username)
        if (pwProblem != null) {
            _actionState.value = _actionState.value.copy(error = pwProblem)
            return
        }
        if (password != confirmPassword) {
            _actionState.value = _actionState.value.copy(error = "Passwords do not match.")
            return
        }
        viewModelScope.launch {
            _actionState.value = _actionState.value.copy(busy = true, error = null)
            val device = LoginDeviceInfo(screen = screenSpec, tz = tz, lang = lang)
            authRepository.setupFirstAdmin(username, displayName, password, device).fold(
                onSuccess = {
                    _actionState.value = AuthActionState()
                },
                onFailure = { t ->
                    _actionState.value = _actionState.value.copy(
                        busy = false,
                        error = t.message ?: "Could not create administrator account.",
                    )
                },
            )
        }
    }

    fun refreshGlobalLoginTheme() {
        viewModelScope.launch {
            authRepository.getGlobalLoginTheme().onSuccess { theme ->
                _globalLoginTheme.value = theme
            }
        }
    }

    fun updateGlobalLoginTheme(themeWireId: String?) {
        viewModelScope.launch {
            _actionState.value = _actionState.value.copy(busy = true, error = null, successMessage = null)
            authRepository.setGlobalLoginTheme(themeWireId).fold(
                onSuccess = { theme ->
                    _globalLoginTheme.value = theme
                    _actionState.value = _actionState.value.copy(
                        busy = false,
                        successMessage = if (theme == null) {
                            "Sign-in screen now follows each device's system appearance."
                        } else {
                            "Global sign-in screen theme saved."
                        },
                    )
                },
                onFailure = { t ->
                    _actionState.value = _actionState.value.copy(
                        busy = false,
                        error = t.message ?: "Could not save the sign-in screen theme.",
                    )
                },
            )
        }
    }

    fun updateTheme(themeWireId: String) {
        viewModelScope.launch {
            _actionState.value = _actionState.value.copy(busy = true, error = null, successMessage = null)
            authRepository.updateThemePreference(themeWireId).fold(
                onSuccess = {
                    _actionState.value = _actionState.value.copy(
                        busy = false,
                        successMessage = "Theme saved to your account and synced with the web app.",
                    )
                },
                onFailure = { t ->
                    _actionState.value = _actionState.value.copy(
                        busy = false,
                        error = t.message ?: "Could not sync theme preference.",
                    )
                },
            )
        }
    }

    fun updateProfile(
        currentUser: AppUser,
        displayName: String,
        username: String,
        currentPassword: String,
        phone: String,
        email: String,
        photoDataUri: String?,
    ) {
        val normUser = PasswordRules.normalizeUsername(username)
        val userErr = PasswordRules.validateUsername(normUser)
        if (userErr != null) {
            _actionState.value = _actionState.value.copy(error = userErr)
            return
        }
        if (displayName.trim().length < 2) {
            _actionState.value = _actionState.value.copy(error = "Name must be at least 2 characters.")
            return
        }
        val usernameChanged = normUser != currentUser.username
        if (usernameChanged && currentPassword.isBlank()) {
            _actionState.value = _actionState.value.copy(error = "Enter your current password to change your username.")
            return
        }
        viewModelScope.launch {
            _actionState.value = _actionState.value.copy(busy = true, error = null, successMessage = null)
            val req = UpdateProfileRequest(
                username = if (usernameChanged) normUser else null,
                currentPassword = if (usernameChanged) currentPassword else null,
                displayName = displayName.trim(),
                phoneNumber = phone.trim(),
                email = email.trim(),
                photoUrl = photoDataUri,
            )
            authRepository.updateProfile(req).fold(
                onSuccess = {
                    _actionState.value = _actionState.value.copy(
                        busy = false,
                        successMessage = "Profile saved.",
                    )
                },
                onFailure = { t ->
                    _actionState.value = _actionState.value.copy(
                        busy = false,
                        error = t.message ?: "Could not save profile.",
                    )
                },
            )
        }
    }

    fun uploadProfilePhotoFromUri(context: Context, uri: Uri, onPrepared: (String) -> Unit) {
        viewModelScope.launch {
            _actionState.value = _actionState.value.copy(busy = true, error = null)
            ReceiptMediaHelper.prepareFromUri(context, uri, MediaTarget.PROFILE_PHOTO).fold(
                onSuccess = { prepared ->
                    _actionState.value = _actionState.value.copy(busy = false)
                    onPrepared(prepared.dataUri)
                },
                onFailure = { t ->
                    _actionState.value = _actionState.value.copy(
                        busy = false,
                        error = t.message ?: "Could not process selected image.",
                    )
                },
            )
        }
    }

    fun changePassword(currentPassword: String, newPassword: String, confirmPassword: String, username: String) {
        if (currentPassword.isEmpty()) {
            _actionState.value = _actionState.value.copy(error = "Enter your current password.")
            return
        }
        val problem = PasswordRules.passwordProblem(newPassword, username)
        if (problem != null) {
            _actionState.value = _actionState.value.copy(error = problem)
            return
        }
        if (newPassword != confirmPassword) {
            _actionState.value = _actionState.value.copy(error = "New passwords do not match.")
            return
        }
        viewModelScope.launch {
            _actionState.value = _actionState.value.copy(busy = true, error = null, successMessage = null)
            authRepository.changePassword(currentPassword, newPassword).fold(
                onSuccess = {
                    _actionState.value = _actionState.value.copy(
                        busy = false,
                        successMessage = "Password changed. Other sessions were signed out.",
                    )
                },
                onFailure = { t ->
                    _actionState.value = _actionState.value.copy(
                        busy = false,
                        error = t.message ?: "Could not change password.",
                    )
                },
            )
        }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setBiometricLockEnabled(enabled)
        }
    }

    fun setFlagSecureEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setFlagSecureEnabled(enabled)
        }
    }

    fun unlockBiometric() {
        authRepository.unlockBiometric()
    }

    fun logout() {
        viewModelScope.launch {
            _actionState.value = _actionState.value.copy(busy = true, error = null)
            onSessionCleared()
            authRepository.logout()
            _actionState.value = AuthActionState()
        }
    }

    fun logoutAll() {
        viewModelScope.launch {
            _actionState.value = _actionState.value.copy(busy = true, error = null)
            authRepository.logoutAll().fold(
                onSuccess = {
                    onSessionCleared()
                    _actionState.value = AuthActionState()
                },
                onFailure = { t ->
                    _actionState.value = _actionState.value.copy(
                        busy = false,
                        error = t.message ?: "Could not sign out all sessions.",
                    )
                },
            )
        }
    }

    private fun startLockoutCountdown(seconds: Int) {
        lockoutJob?.cancel()
        lockoutJob = viewModelScope.launch {
            var remaining = seconds.coerceAtLeast(1)
            while (remaining > 0) {
                _actionState.value = _actionState.value.copy(lockoutRemainingSeconds = remaining)
                delay(1000)
                remaining--
            }
            _actionState.value = _actionState.value.copy(lockoutRemainingSeconds = 0)
        }
    }

    private fun startConnectionAutoRetry() {
        if (reconnectJob?.isActive == true) return
        reconnectJob = viewModelScope.launch {
            var waitMs = 2_000L
            while (sessionState.value is AuthSessionState.Reconnecting) {
                delay(waitMs)
                val state = sessionState.value as? AuthSessionState.Reconnecting ?: break
                authRepository.checkServerAndSession(expectSession = state.hadSession)
                waitMs = (waitMs * 2).coerceAtMost(30_000L)
            }
        }
    }

    private fun startMaintenanceAutoRetry(intervalSec: Int) {
        if (maintenanceJob?.isActive == true) return
        maintenanceJob = viewModelScope.launch {
            while (true) {
                var remaining = intervalSec
                while (remaining > 0) {
                    _actionState.value = _actionState.value.copy(maintenanceCountdownSeconds = remaining)
                    delay(1000)
                    remaining--
                }
                _actionState.value = _actionState.value.copy(maintenanceCountdownSeconds = 0)
                authRepository.checkServerAndSession(expectSession = true)
            }
        }
    }

    class Factory(
        private val authRepository: AuthRepository,
        private val preferences: AppPreferences,
        private val onSessionCleared: suspend () -> Unit = {},
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthViewModel(authRepository, preferences, onSessionCleared) as T
        }
    }
}
