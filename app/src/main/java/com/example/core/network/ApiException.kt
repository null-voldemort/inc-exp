package com.example.core.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import java.io.IOException

class ApiException(
    val statusCode: Int,
    override val message: String,
    val retryAfterSeconds: Int? = null,
    val isMaintenance: Boolean = false,
) : Exception(message) {
    val isUnauthorized: Boolean get() = statusCode == 401
    val isForbidden: Boolean get() = statusCode == 403
    val isPayloadTooLarge: Boolean get() = statusCode == 413
    val isRateLimited: Boolean get() = statusCode == 429
    val isServiceUnavailable: Boolean get() = statusCode == 503
}

object ApiErrorParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun fromThrowable(t: Throwable): ApiException {
        if (t is ApiException) return t
        if (t is HttpException) {
            val code = t.code()
            val response = t.response()
            val headerRetry = response?.headers()?.get("Retry-After")?.toIntOrNull()
            val rawBody = try {
                response?.errorBody()?.string().orEmpty()
            } catch (_: Exception) {
                ""
            }
            return parseHttpError(code, rawBody, headerRetry)
        }
        if (t is IOException) {
            return ApiException(
                statusCode = -1,
                message = "Cannot reach the server. Check your internet connection and try again.",
            )
        }
        return ApiException(
            statusCode = -1,
            message = t.message?.takeIf { it.isNotBlank() } ?: "Unexpected error. Please try again.",
        )
    }

    fun parseHttpError(statusCode: Int, rawBody: String, headerRetryAfter: Int? = null): ApiException {
        var parsedMessage = ""
        var bodyRetryAfter: Int? = null
        var maintenance = false
        if (rawBody.isNotBlank()) {
            try {
                val obj = json.parseToJsonElement(rawBody) as? JsonObject
                parsedMessage = obj?.get("error")?.jsonPrimitive?.content.orEmpty()
                bodyRetryAfter = obj?.get("retryAfter")?.jsonPrimitive?.intOrNull
                maintenance = obj?.get("maintenance")?.jsonPrimitive?.booleanOrNull ?: false
            } catch (_: Exception) {
            }
        }
        val retry = headerRetryAfter ?: bodyRetryAfter
        val fallback = when (statusCode) {
            400 -> "Validation failed."
            401 -> "Session expired. Please sign in again."
            403 -> "Action not allowed."
            404 -> "Record not found."
            413 -> "Upload is too large (maximum 2 MB for entry attachments)."
            415 -> "Unsupported file format."
            429 -> if (retry != null) "Too many attempts. Try again in $retry seconds." else "Too many attempts. Please wait."
            503 -> "System under maintenance. Please wait a moment."
            else -> "Request failed ($statusCode)."
        }
        return ApiException(
            statusCode = statusCode,
            message = parsedMessage.ifBlank { fallback },
            retryAfterSeconds = retry,
            isMaintenance = maintenance || statusCode == 503,
        )
    }
}
