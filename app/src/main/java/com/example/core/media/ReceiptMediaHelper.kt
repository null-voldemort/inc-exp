package com.example.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class PreparedUploadFile(
    val name: String,
    val mimeType: String,
    val dataUri: String,
    val rawBytesSize: Int,
)

enum class MediaTarget(
    val maxRawBytes: Int,
    val maxDataUriLength: Int,
    val maxDimensionPx: Int,
    val allowPdf: Boolean,
) {
    /** Entry wizard `/api/entries` sits behind Express 2 MB JSON body limit. */
    ENTRY_RECEIPT(
        maxRawBytes = 1_200_000,
        maxDataUriLength = 1_650_000,
        maxDimensionPx = 1800,
        allowPdf = true,
    ),

    /** Direct `/api/transactions` / vault uploads allow up to 10 MB server-side. */
    VAULT_OR_TRANSACTION(
        maxRawBytes = 9_500_000,
        maxDataUriLength = 13_000_000,
        maxDimensionPx = 2400,
        allowPdf = true,
    ),

    /** User/Employee photoUrl allows 600,000-character data URI string max. */
    PROFILE_PHOTO(
        maxRawBytes = 420_000,
        maxDataUriLength = 580_000,
        maxDimensionPx = 800,
        allowPdf = false,
    ),
}

object ReceiptMediaHelper {

    fun createCameraTempFile(context: Context): File {
        val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
        return File.createTempFile("receipt_${System.currentTimeMillis()}_", ".jpg", dir)
    }

    suspend fun prepareFromUri(
        context: Context,
        uri: Uri,
        target: MediaTarget,
    ): Result<PreparedUploadFile> = withContext(Dispatchers.IO) {
        try {
            val fileName = resolveFileName(context, uri)
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalArgumentException("Could not read selected file."))
            prepareFromBytes(rawBytes, fileName, target)
        } catch (e: OutOfMemoryError) {
            Result.failure(IllegalStateException("File is too large to process on device."))
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(t)
        }
    }

    suspend fun prepareFromFile(
        file: File,
        target: MediaTarget,
    ): Result<PreparedUploadFile> = withContext(Dispatchers.IO) {
        try {
            if (!file.exists()) {
                return@withContext Result.failure(IllegalArgumentException("Captured file no longer exists."))
            }
            prepareFromBytes(file.readBytes(), file.name, target)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(t)
        }
    }

    fun prepareFromBytes(
        bytes: ByteArray,
        fileName: String,
        target: MediaTarget,
    ): Result<PreparedUploadFile> {
        if (bytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("Selected file is empty."))
        }
        val detectedMime = detectMimeByMagicBytes(bytes)
            ?: return Result.failure(
                IllegalArgumentException("Unsupported file format. Only JPG, PNG, WebP, and PDF are accepted."),
            )

        if (detectedMime == "application/pdf") {
            if (!target.allowPdf) {
                return Result.failure(IllegalArgumentException("Photos must be JPG, PNG, or WebP."))
            }
            val dataUri = "data:application/pdf;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (bytes.size > target.maxRawBytes || dataUri.length > target.maxDataUriLength) {
                val limitMb = String.format(Locale.US, "%.1f MB", target.maxRawBytes / 1_000_000.0)
                return Result.failure(
                    IllegalArgumentException("PDF exceeds the $limitMb upload limit. Compress or split the PDF first."),
                )
            }
            val safeName = ensureExtension(fileName, ".pdf")
            return Result.success(PreparedUploadFile(safeName, detectedMime, dataUri, bytes.size))
        }

        // Image path: decode, auto-orient from EXIF, scale down & compress as JPEG cleanly
        val compressed = compressImageBytes(bytes, detectedMime, target)
            ?: return Result.failure(IllegalArgumentException("Could not decode the selected image."))

        val b64 = Base64.encodeToString(compressed.bytes, Base64.NO_WRAP)
        val dataUri = "data:${compressed.mimeType};base64,$b64"
        if (dataUri.length > target.maxDataUriLength) {
            return Result.failure(
                IllegalArgumentException("Image remains too large after compression. Choose a smaller photo."),
            )
        }
        val ext = if (compressed.mimeType == "image/png") ".png" else ".jpg"
        return Result.success(
            PreparedUploadFile(
                name = replaceOrAppendExtension(fileName, ext),
                mimeType = compressed.mimeType,
                dataUri = dataUri,
                rawBytesSize = compressed.bytes.size,
            ),
        )
    }

    fun detectMimeByMagicBytes(bytes: ByteArray): String? {
        if (bytes.size >= 5) {
            val headerWindow = bytes.copyOfRange(0, minOf(bytes.size, 1024)).toString(Charsets.ISO_8859_1)
            if (headerWindow.contains("%PDF-")) return "application/pdf"
        }
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        ) {
            return "image/jpeg"
        }
        if (bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
        ) {
            return "image/png"
        }
        if (bytes.size >= 12 &&
            bytes.copyOfRange(0, 4).toString(Charsets.US_ASCII) == "RIFF" &&
            bytes.copyOfRange(8, 12).toString(Charsets.US_ASCII) == "WEBP"
        ) {
            return "image/webp"
        }
        return null
    }

    private data class CompressedResult(val bytes: ByteArray, val mimeType: String)

    private fun compressImageBytes(
        original: ByteArray,
        originalMime: String,
        target: MediaTarget,
    ): CompressedResult? {
        // Keep small already-valid non-JPEG/JPEG files if under half target raw size and no orientation issue
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(original, 0, original.size, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        var sampleSize = 1
        var maxSide = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        while (maxSide / sampleSize > target.maxDimensionPx * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var bitmap = BitmapFactory.decodeByteArray(original, 0, original.size, decodeOpts) ?: return null

        // Apply EXIF rotation when present
        val rotationDeg = readExifRotationDegrees(original)
        if (rotationDeg != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDeg) }
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated != bitmap) {
                bitmap.recycle()
                bitmap = rotated
            }
        }

        // Scale down cleanly to target.maxDimensionPx
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest > target.maxDimensionPx) {
            val ratio = target.maxDimensionPx.toFloat() / longest.toFloat()
            val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
            val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(bitmap, newW, newH, true)
            if (scaled != bitmap) {
                bitmap.recycle()
                bitmap = scaled
            }
        }

        // Preserve crisp small PNG if already tiny, otherwise JPEG iterative compression
        if (originalMime == "image/png" && original.size <= target.maxRawBytes / 2 && rotationDeg == 0f) {
            bitmap.recycle()
            return CompressedResult(original, "image/png")
        }

        val stream = ByteArrayOutputStream()
        var quality = 88
        var working = bitmap
        try {
            while (true) {
                stream.reset()
                working.compress(Bitmap.CompressFormat.JPEG, quality, stream)
                if (stream.size() <= target.maxRawBytes || (quality <= 48 && working.width <= 720)) {
                    break
                }
                if (quality > 52) {
                    quality -= 12
                } else {
                    val nextW = (working.width * 0.78f).toInt().coerceAtLeast(320)
                    val nextH = (working.height * 0.78f).toInt().coerceAtLeast(320)
                    val resized = Bitmap.createScaledBitmap(working, nextW, nextH, true)
                    if (resized != working) {
                        working.recycle()
                        working = resized
                    }
                    quality = 76
                }
            }
            return CompressedResult(stream.toByteArray(), "image/jpeg")
        } finally {
            working.recycle()
        }
    }

    private fun readExifRotationDegrees(bytes: ByteArray): Float {
        return try {
            val exif = ExifInterface(ByteArrayInputStream(bytes))
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } catch (_: Exception) {
            0f
        }
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "attachment"
    }

    private fun ensureExtension(name: String, ext: String): String {
        val base = name.substringBeforeLast('.').ifBlank { "document" }
        return "$base$ext"
    }

    private fun replaceOrAppendExtension(name: String, ext: String): String {
        val clean = name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "attachment" }
        val base = clean.substringBeforeLast('.').ifBlank { clean }
        return "$base$ext"
    }

    suspend fun saveStreamToCacheFile(
        context: Context,
        subdir: String,
        fileName: String,
        bytes: ByteArray,
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, subdir).apply { mkdirs() }
        val safe = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "file" }
        val target = File(dir, safe)
        FileOutputStream(target).use { it.write(bytes) }
        target
    }
}
