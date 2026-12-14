package com.example.data.repository

import com.example.BuildConfig
import com.example.domain.update.AvailableUpdate
import com.example.domain.update.UpdateManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class UpdateRepository(
    private val manifestUrl: String = defaultManifestUrl(),
    private val requireHttps: Boolean = true,
    private val cleanClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdate(
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
    ): Result<AvailableUpdate?> = withContext(Dispatchers.IO) {
        try {
            if (BuildConfig.GITHUB_REPO == "owner/repo" && manifestUrl.contains("owner/repo")) {
                return@withContext Result.failure(
                    IllegalStateException("GitHub release repository is not configured for this build."),
                )
            }
            if (requireHttps && !manifestUrl.startsWith("https://")) {
                return@withContext Result.failure(IllegalArgumentException("Update manifest URL must use HTTPS."))
            }
            val request = Request.Builder()
                .url(manifestUrl)
                .header("Accept", "application/json")
                .build()
            cleanClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Update check returned HTTP ${response.code}."),
                    )
                }
                val raw = response.body?.string().orEmpty()
                val manifest = json.decodeFromString<UpdateManifest>(raw)
                Result.success(evaluateManifest(manifest, currentVersionCode))
            }
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(t)
        }
    }

    internal fun evaluateManifest(manifest: UpdateManifest, currentVersionCode: Int): AvailableUpdate? {
        if (manifest.versionCode <= currentVersionCode) return null
        val mandatory = manifest.mandatoryUpdate || currentVersionCode < manifest.minimumSupportedVersionCode
        return AvailableUpdate(manifest = manifest, mandatory = mandatory)
    }

    suspend fun downloadAndVerifyApk(
        manifest: UpdateManifest,
        updatesDir: File,
        onProgress: (Int) -> Unit = {},
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            if (requireHttps && !manifest.apkUrl.startsWith("https://")) {
                return@withContext Result.failure(IllegalArgumentException("APK download URL must use HTTPS."))
            }
            if (manifest.sha256.trim().length != 64) {
                return@withContext Result.failure(IllegalArgumentException("Update manifest has invalid SHA-256 checksum."))
            }

            updatesDir.mkdirs()
            val safeVer = manifest.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val targetFile = File(updatesDir, "income-expense-$safeVer.apk")
            val partialFile = File(updatesDir, "income-expense-$safeVer.apk.part")

            val reqBuilder = Request.Builder().url(manifest.apkUrl)
            val existingLen = if (partialFile.exists()) partialFile.length() else 0L
            if (existingLen > 0L) {
                reqBuilder.header("Range", "bytes=$existingLen-")
            }

            cleanClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 206) {
                    partialFile.delete()
                    return@withContext Result.failure(
                        IllegalStateException("APK download failed with HTTP ${resp.code}."),
                    )
                }
                val append = resp.code == 206 && existingLen > 0L
                val body = resp.body ?: return@withContext Result.failure(
                    IllegalStateException("Empty APK download response."),
                )
                val remainingLen = body.contentLength()
                val totalLen = if (remainingLen > 0L) remainingLen + (if (append) existingLen else 0L) else -1L
                val requiredFree = (if (remainingLen > 0L) remainingLen else 50_000_000L) + 20_000_000L
                if (updatesDir.usableSpace < requiredFree) {
                    return@withContext Result.failure(
                        IllegalStateException("Insufficient storage space to download the update."),
                    )
                }

                body.byteStream().use { input ->
                    FileOutputStream(partialFile, append).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = if (append) existingLen else 0L
                        var lastPct = -1
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalLen > 0L) {
                                val pct = ((downloaded * 100L) / totalLen).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                        output.flush()
                    }
                }
            }

            val actualHash = sha256Hex(partialFile)
            if (!actualHash.equals(manifest.sha256.trim(), ignoreCase = true)) {
                partialFile.delete()
                return@withContext Result.failure(
                    SecurityException("Downloaded APK checksum mismatch. Update aborted."),
                )
            }
            if (targetFile.exists()) targetFile.delete()
            if (!partialFile.renameTo(targetFile)) {
                partialFile.copyTo(targetFile, overwrite = true)
                partialFile.delete()
            }
            Result.success(targetFile)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(t)
        }
    }

    internal fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val r = input.read(buf)
                if (r <= 0) break
                digest.update(buf, 0, r)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        fun defaultManifestUrl(): String =
            "https://github.com/${BuildConfig.GITHUB_REPO}/releases/latest/download/update.json"
    }
}
