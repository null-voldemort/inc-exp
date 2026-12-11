package com.example.core.network

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "income_expense_prefs")

data class UserSettings(
    val serverBaseUrl: String = "",
    val deviceId: String = "",
    val biometricLockEnabled: Boolean = false,
    val flagSecureEnabled: Boolean = false,
    val lastSyncEpochMs: Long = 0L,
    val localThemeOverride: String? = null,
)

class AppPreferences(private val prefsDataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.dataStore)

    private object Keys {
        val SERVER_BASE_URL = stringPreferencesKey("server_base_url")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val FLAG_SECURE = booleanPreferencesKey("flag_secure")
        val LAST_SYNC_MS = longPreferencesKey("last_sync_ms")
        val THEME_OVERRIDE = stringPreferencesKey("theme_override")
    }

    val settingsFlow: Flow<UserSettings> = prefsDataStore.data.map { prefs ->
        UserSettings(
            serverBaseUrl = prefs[Keys.SERVER_BASE_URL].orEmpty(),
            deviceId = prefs[Keys.DEVICE_ID].orEmpty(),
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            flagSecureEnabled = prefs[Keys.FLAG_SECURE] ?: false,
            lastSyncEpochMs = prefs[Keys.LAST_SYNC_MS] ?: 0L,
            localThemeOverride = prefs[Keys.THEME_OVERRIDE],
        )
    }

    suspend fun getOrCreateDeviceId(): String {
        val current = prefsDataStore.data.first()[Keys.DEVICE_ID].orEmpty()
        if (DEVICE_ID_REGEX.matches(current)) return current
        val generated = UUID.randomUUID().toString()
        prefsDataStore.edit { it[Keys.DEVICE_ID] = generated }
        return generated
    }

    suspend fun getServerBaseUrl(): String =
        prefsDataStore.data.first()[Keys.SERVER_BASE_URL].orEmpty()

    suspend fun setServerBaseUrl(rawUrl: String): Result<String> {
        val normalized = normalizeAndValidateServerUrl(rawUrl, allowCleartext = BuildConfig.DEBUG)
            .getOrElse { return Result.failure(it) }
        prefsDataStore.edit { it[Keys.SERVER_BASE_URL] = normalized }
        return Result.success(normalized)
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        prefsDataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }

    suspend fun setFlagSecureEnabled(enabled: Boolean) {
        prefsDataStore.edit { it[Keys.FLAG_SECURE] = enabled }
    }

    suspend fun setLastSyncEpochMs(epochMs: Long) {
        prefsDataStore.edit { it[Keys.LAST_SYNC_MS] = epochMs }
    }

    suspend fun setLocalThemeOverride(theme: String?) {
        prefsDataStore.edit { prefs ->
            if (theme == null) prefs.remove(Keys.THEME_OVERRIDE)
            else prefs[Keys.THEME_OVERRIDE] = theme
        }
    }

    companion object {
        private val DEVICE_ID_REGEX = Regex("^[A-Za-z0-9-]{8,64}$")

        /**
         * Validates and normalizes the server URL so it ends with `/api/`.
         * Release builds strictly enforce HTTPS. Debug builds allow HTTP for local testing.
         */
        fun normalizeAndValidateServerUrl(raw: String, allowCleartext: Boolean): Result<String> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                return Result.failure(IllegalArgumentException("Enter the server URL."))
            }
            val withScheme = when {
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                trimmed.startsWith("http://", ignoreCase = true) -> trimmed
                else -> "https://$trimmed"
            }
            val parsed = withScheme.toHttpUrlOrNull()
                ?: return Result.failure(IllegalArgumentException("Enter a valid URL (e.g. https://finance.example.com)."))

            if (!allowCleartext && !parsed.isHttps) {
                return Result.failure(IllegalArgumentException("HTTPS is required in release builds."))
            }
            if (parsed.scheme != "https" && parsed.scheme != "http") {
                return Result.failure(IllegalArgumentException("URL must start with https:// or http://."))
            }
            val cleanBase = withScheme.trimEnd('/')
            val apiUrl = if (cleanBase.endsWith("/api")) "$cleanBase/" else "$cleanBase/api/"
            return Result.success(apiUrl)
        }
    }
}
