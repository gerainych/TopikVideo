package com.topikvideo.app.data.history

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {

    @Query("SELECT * FROM watch_history ORDER BY updatedAt DESC LIMIT 30")
    fun watchHistory(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE `key` = :key")
    fun observeWatch(key: String): Flow<WatchHistoryEntity?>

    @Query("SELECT * FROM watch_history WHERE `key` = :key")
    suspend fun findWatch(key: String): WatchHistoryEntity?

    @Upsert
    suspend fun upsertWatch(entry: WatchHistoryEntity)

    @Query(
        "UPDATE watch_history SET positionMs = :positionMs, durationMs = :durationMs, " +
            "updatedAt = :updatedAt WHERE `key` = :key",
    )
    suspend fun updateProgress(key: String, positionMs: Long, durationMs: Long, updatedAt: Long)

    @Query("DELETE FROM watch_history WHERE `key` = :key")
    suspend fun deleteWatch(key: String)

    @Query("SELECT `query` FROM search_history ORDER BY updatedAt DESC LIMIT 15")
    fun searchHistory(): Flow<List<String>>

    @Upsert
    suspend fun upsertSearch(entry: SearchHistoryEntity)

    @Query(
        "DELETE FROM search_history WHERE `query` NOT IN " +
            "(SELECT `query` FROM search_history ORDER BY updatedAt DESC LIMIT 15)",
    )
    suspend fun trimSearch()

    @Query("DELETE FROM search_history")
    suspend fun clearSearch()

    @Query("SELECT * FROM watch_progress WHERE tmdbId = :tmdbId AND season = :season AND episode = :episode")
    suspend fun findProgress(tmdbId: Int, season: Int, episode: Int): WatchProgressEntity?

    @Upsert
    suspend fun upsertProgress(entry: WatchProgressEntity)

    // --- Резервное копирование истории (JSON) ---

    @Query("SELECT * FROM watch_progress ORDER BY updatedAt DESC")
    fun watchProgress(): Flow<List<WatchProgressEntity>>

    @Query("SELECT * FROM watch_history")
    suspend fun allWatchHistory(): List<WatchHistoryEntity>

    @Query("SELECT * FROM watch_progress")
    suspend fun allWatchProgress(): List<WatchProgressEntity>

    @Query("SELECT COUNT(*) FROM watch_history")
    suspend fun countWatchHistory(): Int

    @Query("SELECT COUNT(*) FROM watch_progress")
    suspend fun countWatchProgress(): Int
}
