package com.example.core.network

import com.example.BuildConfig
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import org.json.JSONObject

/**
 * Strips Origin and Sec-Fetch-Site headers (the server rejects cross-site browser origins),
 * attaches X-Device-Id and a recognizable User-Agent.
 */
class HeaderSanitizerInterceptor(
    private val deviceIdProvider: () -> String,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val builder = original.newBuilder()
            .removeHeader("Origin")
            .removeHeader("Sec-Fetch-Site")
            .header("User-Agent", "IncomeExpense-Android/${BuildConfig.VERSION_NAME}")
        val devId = deviceIdProvider().trim()
        if (devId.isNotEmpty()) {
            builder.header("X-Device-Id", devId)
        }
        return chain.proceed(builder.build())
    }
}

/**
 * Rewrites the placeholder Retrofit base URL (https://placeholder.invalid/api/) to the
 * fixed server URL supplied by the build configuration.
 */
class DynamicBaseUrlInterceptor(
    private val baseUrlProvider: () -> String,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val rawTarget = baseUrlProvider().trim()
        if (rawTarget.isEmpty()) {
            throw IllegalStateException("Server URL is not configured.")
        }
        val targetUrl: HttpUrl = rawTarget.toHttpUrlOrNull()
            ?: throw IllegalStateException("Configured server URL is invalid.")
        val currentUrl = original.url
        // Absolute URLs (such as externally hosted photos) keep their own host.
        if (currentUrl.host != "placeholder.invalid") return chain.proceed(original)
        val baseSegments = targetUrl.pathSegments.filter { it.isNotEmpty() }
        val rawRelSegments = currentUrl.pathSegments.filter { it.isNotEmpty() }
        val endpointSegments = if (
            original.url.host == "placeholder.invalid" &&
            rawRelSegments.firstOrNull() == "api"
        ) {
            rawRelSegments.drop(1)
        } else {
            rawRelSegments
        }
        val newUrlBuilder = currentUrl.newBuilder()
            .scheme(targetUrl.scheme)
            .host(targetUrl.host)
            .port(targetUrl.port)
        // Rebuild path from configured base segments + endpoint relative segments
        for (i in currentUrl.pathSegments.indices) {
            newUrlBuilder.removePathSegment(0)
        }
        for (seg in baseSegments) newUrlBuilder.addPathSegment(seg)
        for (seg in endpointSegments) newUrlBuilder.addPathSegment(seg)
        return chain.proceed(original.newBuilder().url(newUrlBuilder.build()).build())
    }
}

/**
 * Monitors HTTP responses for 401 session expiry and 503 maintenance mode.
 */
class ResponseMonitorInterceptor(
    private val onUnauthorized: () -> Unit,
    private val onMaintenance: (reason: String, retryAfterSec: Int) -> Unit,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        val path = request.url.encodedPath
        val isAuthEndpoint = path.endsWith("/auth/login") ||
            path.endsWith("/auth/father-login") ||
            path.endsWith("/auth/setup") ||
            path.endsWith("/auth/setup-status")

        if (response.code == 401 && !isAuthEndpoint) {
            onUnauthorized()
        } else if (response.code == 503) {
            val retryAfter = response.header("Retry-After")?.toIntOrNull()?.coerceAtLeast(1) ?: 60
            val peekBody = response.peekBody(4096).string()
            val (isMaint, reason) = try {
                val obj = JSONObject(peekBody)
                obj.optBoolean("maintenance", false) to obj.optString("error", "System under maintenance.")
            } catch (_: Exception) {
                false to ""
            }
            if (isMaint) {
                onMaintenance(reason.ifBlank { "System under maintenance. Please wait a moment." }, retryAfter)
            }
        }
        return response
    }
}
