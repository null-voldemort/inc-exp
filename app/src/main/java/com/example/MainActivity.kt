package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.repository.AuthSessionState
import com.example.domain.update.UpdateState
import com.example.ui.auth.AuthViewModel
import com.example.ui.auth.BiometricLockScreen
import com.example.ui.auth.BuildConfigurationErrorScreen
import com.example.ui.auth.LoginScreen
import com.example.ui.auth.OriginalLoginTheme
import com.example.ui.auth.MaintenanceScreen
import com.example.ui.auth.ReconnectingScreen
import com.example.ui.shell.MainAppShell
import com.example.ui.shell.UpdatePromptDialog
import com.example.ui.theme.IncomeExpenseTheme

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyImmersiveFullscreen()

        val container = (application as IncomeExpenseApp).container

        setContent {
            val authViewModel: AuthViewModel = viewModel(
                factory = AuthViewModel.Factory(
                    authRepository = container.authRepository,
                    preferences = container.preferences,
                    onSessionCleared = { container.offlineCacheRepository.clearAll() },
                ),
            )
            val sessionState by authViewModel.sessionState.collectAsStateWithLifecycle()
            val actionState by authViewModel.actionState.collectAsStateWithLifecycle()
            val settings by authViewModel.userSettings.collectAsStateWithLifecycle()
            val globalLoginTheme by authViewModel.globalLoginTheme.collectAsStateWithLifecycle()
            val isOnline by container.connectivityObserver.isOnline.collectAsStateWithLifecycle()
            val updateState by container.updateManager.state.collectAsStateWithLifecycle()

            var manualUpdateFeedback by remember { mutableStateOf(false) }

            splashScreen.setKeepOnScreenCondition {
                sessionState is AuthSessionState.Initializing
            }

            DisposableEffect(container.sseEventManager) {
                lifecycle.addObserver(container.sseEventManager)
                onDispose {
                    lifecycle.removeObserver(container.sseEventManager)
                    container.sseEventManager.forceDisconnect()
                }
            }

            LaunchedEffect(sessionState, isOnline) {
                container.sseEventManager.setOnline(isOnline)
                container.sseEventManager.setAuthenticated(sessionState is AuthSessionState.Authenticated)
                container.sseEventManager.setMaintenance(sessionState is AuthSessionState.Maintenance)
                if (isOnline && sessionState !is AuthSessionState.Initializing &&
                    sessionState !is AuthSessionState.Validating &&
                    sessionState !is AuthSessionState.Maintenance &&
                    sessionState !is AuthSessionState.Reconnecting &&
                    sessionState !is AuthSessionState.ConfigurationError) {
                    authViewModel.refreshGlobalLoginTheme()
                }
            }

            LaunchedEffect(isOnline) {
                if (isOnline) authViewModel.onNetworkAvailable()
            }

            LaunchedEffect(Unit) {
                container.updateManager.checkNow(silentIfUpToDate = true)
            }

            LaunchedEffect(updateState) {
                if (updateState is UpdateState.Idle) {
                    manualUpdateFeedback = false
                }
            }

            LaunchedEffect(settings.flagSecureEnabled) {
                if (settings.flagSecureEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // Preserve the original Android sign-in appearance. Signed-in accounts use
            // their own synced theme; logged-out sign-in/setup screens remain on Light.
            // The server's global login-theme setting applies to the web app only.
            val activeThemeId = when (val current = sessionState) {
                is AuthSessionState.Authenticated -> current.user.theme
                is AuthSessionState.BiometricLocked -> current.user.theme
                else -> null
            } ?: "light"

            IncomeExpenseTheme(themeWireId = activeThemeId) {
                val focusManager = LocalFocusManager.current
                val keyboardController = LocalSoftwareKeyboardController.current

                // A parent tap detector only handles taps not claimed by child controls.
                // This dismisses the IME on blank-space taps while preserving TextField/Button taps.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(focusManager, keyboardController) {
                            detectTapGestures(
                                onTap = {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                },
                            )
                        },
                ) {
                    when (val s = sessionState) {
                    AuthSessionState.Initializing,
                    is AuthSessionState.Validating,
                    -> {
                        Scaffold { innerPadding ->
                            Box(
                                modifier = Modifier.fillMaxSize().padding(innerPadding),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    AuthSessionState.ConfigurationError -> {
                        BuildConfigurationErrorScreen()
                    }

                    is AuthSessionState.NeedsSetup -> {
                        OriginalLoginTheme {
                            LoginScreen(
                                needsFirstAdminSetup = true,
                                reasonMessage = null,
                                actionState = actionState,
                                onLogin = { u, p, scr, tz, lang -> authViewModel.login(u, p, scr, tz, lang) },
                                onSetupAdmin = { u, d, p, c, scr, tz, lang ->
                                    authViewModel.setupFirstAdmin(u, d, p, c, scr, tz, lang)
                                },
                            )
                        }
                    }

                    is AuthSessionState.Unauthenticated -> {
                        OriginalLoginTheme {
                            LoginScreen(
                                needsFirstAdminSetup = false,
                                reasonMessage = s.reasonMessage,
                                actionState = actionState,
                                onLogin = { u, p, scr, tz, lang -> authViewModel.login(u, p, scr, tz, lang) },
                                onSetupAdmin = { u, d, p, c, scr, tz, lang ->
                                    authViewModel.setupFirstAdmin(u, d, p, c, scr, tz, lang)
                                },
                            )
                        }
                    }

                    is AuthSessionState.Maintenance -> {
                        MaintenanceScreen(
                            reason = s.reason,
                            countdownSeconds = actionState.maintenanceCountdownSeconds,
                            busy = actionState.busy,
                            onRetryNow = { authViewModel.retryServerCheck() },
                        )
                    }

                    is AuthSessionState.Reconnecting -> {
                        ReconnectingScreen(
                            reason = s.reason,
                            hadSession = s.hadSession,
                            busy = actionState.busy,
                            onRetryNow = { authViewModel.retryServerCheck() },
                        )
                    }

                    is AuthSessionState.BiometricLocked -> {
                        BiometricLockScreen(
                            userDisplayName = s.user.displayName,
                            onUnlocked = { authViewModel.unlockBiometric() },
                            onSignOut = { authViewModel.logout() },
                        )
                    }

                    is AuthSessionState.Authenticated -> {
                        MainAppShell(
                            container = container,
                            user = s.user,
                            settings = settings,
                            authActionState = actionState,
                            authViewModel = authViewModel,
                            isOnline = isOnline,
                            onCheckUpdates = {
                                manualUpdateFeedback = true
                                container.updateManager.checkNow(silentIfUpToDate = false)
                            },
                        )
                    }
                }

                    UpdatePromptDialog(
                        state = updateState,
                        manualCheckVisible = manualUpdateFeedback,
                        updateManager = container.updateManager,
                        onDismissManualFeedback = { manualUpdateFeedback = false },
                    )
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveFullscreen()
    }

    private fun applyImmersiveFullscreen() {
        WindowInsetsControllerCompat(window, window.decorView).let { controller ->
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}
