package com.example.core.network

import com.example.core.security.CookiePersistenceStore
import java.util.concurrent.ConcurrentHashMap

class InMemoryCookieStoreForTest : CookiePersistenceStore {
    private val map = ConcurrentHashMap<String, String>()
    override fun get(key: String): String? = map[key]
    override fun put(key: String, value: String) { map[key] = value }
    override fun remove(key: String) { map.remove(key) }
    override fun clearAll() { map.clear() }
}
