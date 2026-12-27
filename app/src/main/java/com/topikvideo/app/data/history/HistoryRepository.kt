package com.topikvideo.app.data.history

import android.util.Log
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

/** История просмотров и поиска. */
class HistoryRepository(private val dao: HistoryDao) {

    val watchHistory: Flow<List<WatchHistoryEntity>> = dao.watchHistory().orDefault(emptyList())

    val searchHistory: Flow<List<String>> = dao.searchHistory().orDefault(emptyList())

    /** Все сохранённые позиции тайм-кодов (для резервного копирования). */
    val watchProgress: Flow<List<WatchProgressEntity>> = dao.watchProgress().orDefault(emptyList())

    fun observeWatch(key: String): Flow<WatchHistoryEntity?> = dao.observeWatch(key).orDefault(null)

    /**
     * Отмечает запуск просмотра. Позиция сохраняется, только если открыта та же серия.
     * @return сохранённая запись с позицией для продолжения.
     */
    suspend fun markStarted(entry: WatchHistoryEntity): WatchHistoryEntity = guarded(entry) {
        val previous = dao.findWatch(entry.key)
            ?.takeIf { it.season == entry.season && it.episode == entry.episode }
        val saved = entry.copy(
            positionMs = previous?.resumePositionMs ?: 0L,
            durationMs = previous?.durationMs ?: 0L,
            updatedAt = System.currentTimeMillis(),
        )
        dao.upsertWatch(saved)
        saved
    }

    suspend fun updateProgress(key: String, positionMs: Long, durationMs: Long) {
        if (positionMs < 0 || durationMs <= 0) return
        guarded(Unit) { dao.updateProgress(key, positionMs, durationMs, System.currentTimeMillis()) }
    }

    /** Сохранённая позиция для контента TMDB (фильм: season/episode = 0). */
    suspend fun resumePosition(tmdbId: Int, season: Int, episode: Int): Long =
        guarded(0L) { dao.findProgress(tmdbId, season, episode)?.resumePositionMs ?: 0L }

    /** Позиция просмотра по tmdbId — не зависит от выбранной раздачи. */
    suspend fun saveWatchProgress(tmdbId: Int, season: Int, episode: Int, positionMs: Long, durationMs: Long) {
        if (positionMs < 0) return
        guarded(Unit) {
            dao.upsertProgress(
                WatchProgressEntity(
                    tmdbId = tmdbId,
                    season = season,
                    episode = episode,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun removeWatch(key: String) = guarded(Unit) { dao.deleteWatch(key) }

    suspend fun addSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        guarded(Unit) {
            dao.upsertSearch(SearchHistoryEntity(trimmed, System.currentTimeMillis()))
            // Держим только 15 последних уникальных запросов.
            dao.trimSearch()
        }
    }

    suspend fun clearSearch() = guarded(Unit) { dao.clearSearch() }

    // --- Резервное копирование и восстановление ---

    suspend fun allWatchHistory(): List<WatchHistoryEntity> = guarded(emptyList()) { dao.allWatchHistory() }

    suspend fun allWatchProgress(): List<WatchProgressEntity> = guarded(emptyList()) { dao.allWatchProgress() }

    suspend fun isWatchEmpty(): Boolean =
        guarded(true) { dao.countWatchHistory() == 0 && dao.countWatchProgress() == 0 }

    suspend fun restoreWatch(list: List<WatchHistoryEntity>) =
        guarded(Unit) { list.forEach { dao.upsertWatch(it) } }

    suspend fun restoreProgress(list: List<WatchProgressEntity>) =
        guarded(Unit) { list.forEach { dao.upsertProgress(it) } }

    /** Сбой базы не должен ронять приложение: история — не критичные данные. */
    private suspend fun <T> guarded(fallback: T, block: suspend () -> T): T = try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.e(TAG, "Ошибка базы истории", error)
        fallback
    }

    private fun <T> Flow<T>.orDefault(fallback: T): Flow<T> = catch { error ->
        Log.e(TAG, "Ошибка чтения истории", error)
        emit(fallback)
    }

    private companion object {
        const val TAG = "HistoryRepository"
    }
}
