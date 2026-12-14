package com.example.core.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.data.repository.UpdateRepository
import com.example.domain.update.AvailableUpdate
import com.example.domain.update.UpdateManifest
import com.example.domain.update.UpdateState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.security.MessageDigest

class UpdateManager(
    private val context: Context,
    private val repository: UpdateRepository = UpdateRepository(),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    fun checkNow(silentIfUpToDate: Boolean = false) {
        if (_state.value is UpdateState.Checking || _state.value is UpdateState.Downloading) return
        scope.launch {
            _state.value = UpdateState.Checking
            repository.checkForUpdate(BuildConfig.VERSION_CODE).fold(
                onSuccess = { available ->
                    _state.value = when {
                        available != null -> UpdateState.Available(available)
                        silentIfUpToDate -> UpdateState.Idle
                        else -> UpdateState.UpToDate
                    }
                },
                onFailure = { err ->
                    _state.value = if (silentIfUpToDate) {
                        UpdateState.Idle
                    } else {
                        UpdateState.Error(err.message ?: "Could not check for updates.")
                    }
                },
            )
        }
    }

    fun startDownload(update: AvailableUpdate) {
        scope.launch {
            _state.value = UpdateState.Downloading(0)
            val updatesDir = File(context.cacheDir, "updates")
            repository.downloadAndVerifyApk(
                manifest = update.manifest,
                updatesDir = updatesDir,
                onProgress = { pct -> _state.value = UpdateState.Downloading(pct) },
            ).fold(
                onSuccess = { apkFile ->
                    _state.value = UpdateState.Verifying
                    val verifyErr = verifyApkPackage(apkFile, update.manifest)
                    if (verifyErr != null) {
                        apkFile.delete()
                        _state.value = UpdateState.Error(verifyErr, mandatory = update.mandatory)
                    } else {
                        _state.value = UpdateState.ReadyToInstall(apkFile, update)
                    }
                },
                onFailure = { err ->
                    _state.value = UpdateState.Error(
                        err.message ?: "Download failed.",
                        mandatory = update.mandatory,
                    )
                },
            )
        }
    }

    fun dismissIfOptional() {
        val current = _state.value
        val isMandatory = when (current) {
            is UpdateState.Available -> current.update.mandatory
            is UpdateState.ReadyToInstall -> current.update.mandatory
            is UpdateState.Error -> current.mandatory
            is UpdateState.Downloading -> true
            is UpdateState.Verifying -> true
            else -> false
        }
        if (!isMandatory) {
            _state.value = UpdateState.Idle
        }
    }

    fun canRequestPackageInstalls(): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun createInstallPermissionIntent(): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun createInstallApkIntent(apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun verifyApkPackage(apkFile: File, manifest: UpdateManifest): String? {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            ?: return "Downloaded APK archive could not be parsed."

        if (archiveInfo.packageName != context.packageName) {
            return "Update package ID mismatch (${archiveInfo.packageName})."
        }
        val archiveVersion = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            archiveInfo.versionCode.toLong()
        }
        if (archiveVersion < manifest.versionCode.toLong()) {
            return "Downloaded APK version is lower than manifest version."
        }

        // Verify signing certificate matches currently installed app
        val installedDigests = readPackageCertDigests(context.packageName, flags)
        val archiveDigests = extractCertDigests(archiveInfo)
        if (installedDigests.isNotEmpty() && archiveDigests.isNotEmpty() &&
            installedDigests.intersect(archiveDigests).isEmpty()
        ) {
            return "APK signing certificate does not match this app."
        }
        return null
    }

    private fun readPackageCertDigests(packageName: String, flags: Int): Set<String> = runCatching {
        val info = context.packageManager.getPackageInfo(packageName, flags)
        extractCertDigests(info)
    }.getOrDefault(emptySet())

    private fun extractCertDigests(info: android.content.pm.PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val sInfo = info.signingInfo ?: return emptySet()
            if (sInfo.hasMultipleSigners()) sInfo.apkContentsSigners else sInfo.signingCertificateHistory
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        } ?: return emptySet()

        return sigs.map { sig ->
            val digest = MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
            digest.joinToString("") { "%02x".format(it) }
        }.toSet()
    }
}
