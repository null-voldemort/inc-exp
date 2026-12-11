package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.LedgerTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "cache_entries")
data class CacheEntryEntity(
    @PrimaryKey val cacheKey: String,
    val jsonPayload: String,
    val updatedAtEpochMs: Long,
)

@Entity(tableName = "cached_transactions")
data class CachedTransactionEntity(
    @PrimaryKey val id: String,
    val txDate: String,
    val kind: String,
    val amountPaisa: Long,
    val head: String,
    val counterparty: String,
    val voucherNo: String,
    val status: String,
    val jsonPayload: String,
    val updatedAtEpochMs: Long,
)

@Dao
interface OfflineCacheDao {
    @Query("SELECT * FROM cache_entries WHERE cacheKey = :key LIMIT 1")
    suspend fun getEntry(key: String): CacheEntryEntity?

    @Query("SELECT * FROM cache_entries WHERE cacheKey = :key LIMIT 1")
    fun observeEntry(key: String): Flow<CacheEntryEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: CacheEntryEntity)

    @Query("SELECT * FROM cached_transactions ORDER BY txDate DESC, voucherNo DESC LIMIT :limit")
    fun observeRecentTransactions(limit: Int): Flow<List<CachedTransactionEntity>>

    @Query("SELECT * FROM cached_transactions ORDER BY txDate DESC, voucherNo DESC LIMIT :limit")
    suspend fun getRecentTransactions(limit: Int): List<CachedTransactionEntity>

    @Query("SELECT * FROM cached_transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: String): CachedTransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(items: List<CachedTransactionEntity>)

    @Query("DELETE FROM cache_entries")
    suspend fun clearEntries()

    @Query("DELETE FROM cached_transactions")
    suspend fun clearTransactions()
}

@Database(
    entities = [CacheEntryEntity::class, CachedTransactionEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class OfflineCacheDatabase : RoomDatabase() {
    abstract fun offlineCacheDao(): OfflineCacheDao

    companion object {
        fun build(context: Context): OfflineCacheDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                OfflineCacheDatabase::class.java,
                "income_expense_offline_cache.db",
            )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}

data class CachedSnapshot<T>(
    val value: T,
    val updatedAtEpochMs: Long,
)

class OfflineCacheRepository(
    @PublishedApi internal val dao: OfflineCacheDao,
) {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend inline fun <reified T> saveSnapshot(key: String, value: T, nowMs: Long = System.currentTimeMillis()) {
        val payload = json.encodeToString(value)
        dao.upsertEntry(CacheEntryEntity(cacheKey = key, jsonPayload = payload, updatedAtEpochMs = nowMs))
    }

    suspend inline fun <reified T> loadSnapshot(key: String): CachedSnapshot<T>? {
        val entry = dao.getEntry(key) ?: return null
        val decoded = runCatching { json.decodeFromString<T>(entry.jsonPayload) }.getOrNull() ?: return null
        return CachedSnapshot(decoded, entry.updatedAtEpochMs)
    }

    suspend fun cacheTransactions(items: List<LedgerTransaction>, nowMs: Long = System.currentTimeMillis()) {
        if (items.isEmpty()) return
        val entities = items.map { tx ->
            CachedTransactionEntity(
                id = tx.id,
                txDate = tx.txDate,
                kind = tx.kind,
                amountPaisa = tx.amountPaisa,
                head = tx.head,
                counterparty = tx.counterparty,
                voucherNo = tx.voucherNo,
                status = tx.status,
                jsonPayload = json.encodeToString(tx),
                updatedAtEpochMs = nowMs,
            )
        }
        dao.upsertTransactions(entities)
    }

    suspend fun loadCachedTransaction(id: String): CachedSnapshot<LedgerTransaction>? {
        val row = dao.getTransactionById(id) ?: return null
        val decoded = runCatching { json.decodeFromString<LedgerTransaction>(row.jsonPayload) }.getOrNull() ?: return null
        return CachedSnapshot(decoded, row.updatedAtEpochMs)
    }

    suspend fun loadRecentCachedTransactions(limit: Int = 50): Pair<List<LedgerTransaction>, Long?> {
        val rows = dao.getRecentTransactions(limit)
        if (rows.isEmpty()) return emptyList<LedgerTransaction>() to null
        val decoded = rows.mapNotNull { r ->
            runCatching { json.decodeFromString<LedgerTransaction>(r.jsonPayload) }.getOrNull()
        }
        val latestMs = rows.maxOfOrNull { it.updatedAtEpochMs }
        return decoded to latestMs
    }

    suspend fun clearAll() {
        dao.clearEntries()
        dao.clearTransactions()
    }
}
