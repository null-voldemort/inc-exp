package com.example.core.network

import com.example.core.security.CookiePersistenceStore
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.ConcurrentHashMap

/**
 * Persistent OkHttp CookieJar storing cookies per host encrypted at rest.
 * Restores cookies lazily from the Keystore-backed store on first access.
 */
class PersistentCookieJar(
    private val store: CookiePersistenceStore,
) : CookieJar {

    private val memoryCache = ConcurrentHashMap<String, MutableList<Cookie>>()
    private val lock = Any()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        synchronized(lock) {
            val host = url.host
            val current = loadHostCookiesLocked(url).toMutableList()
            val now = System.currentTimeMillis()
            for (incoming in cookies) {
                current.removeAll { it.name == incoming.name && it.domain == incoming.domain && it.path == incoming.path }
                if (incoming.expiresAt > now) {
                    current.add(incoming)
                }
            }
            memoryCache[host] = current
            persistLocked(host, current)
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val list = loadHostCookiesLocked(url)
            val valid = list.filter { it.expiresAt > now && it.matches(url) }
            if (valid.size != list.size) {
                val active = list.filter { it.expiresAt > now }.toMutableList()
                memoryCache[url.host] = active
                persistLocked(url.host, active)
            }
            return valid
        }
    }

    fun hasSessionCookie(baseUrl: HttpUrl?): Boolean {
        if (baseUrl == null) return false
        return loadForRequest(baseUrl).any { it.name == SESSION_COOKIE_NAME && it.value.isNotBlank() }
    }

    fun clearAll() {
        synchronized(lock) {
            memoryCache.clear()
            store.clearAll()
        }
    }

    private fun loadHostCookiesLocked(url: HttpUrl): List<Cookie> {
        memoryCache[url.host]?.let { return it }
        val serialized = store.get(KEY_PREFIX + url.host).orEmpty()
        if (serialized.isBlank()) {
            memoryCache[url.host] = mutableListOf()
            return emptyList()
        }
        val parsed = serialized.lines()
            .filter { it.isNotBlank() }
            .mapNotNull { Cookie.parse(url, it) }
            .toMutableList()
        memoryCache[url.host] = parsed
        return parsed
    }

    private fun persistLocked(host: String, cookies: List<Cookie>) {
        if (cookies.isEmpty()) {
            store.remove(KEY_PREFIX + host)
        } else {
            store.put(KEY_PREFIX + host, cookies.joinToString("\n") { it.toString() })
        }
    }

    companion object {
        const val SESSION_COOKIE_NAME = "pace_it_session"
        private const val KEY_PREFIX = "cookies_"
    }
}
