package com.example.core.network

import android.content.Context
import coil.ImageLoader
import com.example.BuildConfig
import com.example.data.remote.LedgerApi
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

object NetworkFactory {
    const val PLACEHOLDER_BASE_URL = "https://placeholder.invalid/api/"

    @OptIn(ExperimentalSerializationApi::class)
    val json: Json by lazy {
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = false
            isLenient = false
        }
    }

    fun createStandardClient(
        cookieJar: PersistentCookieJar,
        deviceIdProvider: () -> String,
        baseUrlProvider: () -> String,
        onUnauthorized: () -> Unit,
        onMaintenance: (String, Int) -> Unit,
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(HeaderSanitizerInterceptor(deviceIdProvider))
            .addInterceptor(DynamicBaseUrlInterceptor(baseUrlProvider))
            .addInterceptor(ResponseMonitorInterceptor(onUnauthorized, onMaintenance))

        if (BuildConfig.DEBUG) {
            val logging = HttpLoggingInterceptor().apply {
                // Never log full bodies so passwords, receipts, and backups stay out of Logcat.
                level = HttpLoggingInterceptor.Level.BASIC
                redactHeader("Cookie")
                redactHeader("Set-Cookie")
                redactHeader("X-Admin-Password")
            }
            builder.addInterceptor(logging)
        }
        return builder.build()
    }

    fun createSseClient(standardClient: OkHttpClient): OkHttpClient {
        return standardClient.newBuilder()
            .readTimeout(0, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun createLedgerApi(client: OkHttpClient, baseUrl: String = PLACEHOLDER_BASE_URL): LedgerApi {
        val contentType = "application/json".toMediaType()
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
            .create(LedgerApi::class.java)
    }

    fun createCoilImageLoader(context: Context, okHttpClient: OkHttpClient): ImageLoader {
        return ImageLoader.Builder(context.applicationContext)
            .okHttpClient(okHttpClient)
            .components { add(DataUriFetcher.Factory()) }
            .crossfade(true)
            .build()
    }
}
