package com.topikvideo.app.data.history

import android.util.Log
import com.topikvideo.app.domain.model.MediaSummary
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** Избранное: локальный список закладок. */
class FavoritesRepository(private val dao: FavoritesDao) {

    val favorites: Flow<List<FavoriteEntity>> = dao.favorites().catch { error ->
        Log.e(TAG, "Ошибка чтения избранного", error)
        emit(emptyList())
    }

    fun observeIsFavorite(key: String): Flow<Boolean> = dao.observeFavorite(key)
        .map { it != null }
        .catch { error ->
            Log.e(TAG, "Ошибка чтения избранного", error)
            emit(false)
        }

    /** Добавляет или удаляет тайтл; возвращает true, если теперь он в избранном. */
    suspend fun toggle(summary: MediaSummary): Boolean = guarded(false) {
        val key = WatchHistoryEntity.mediaKey(summary.type, summary.id)
        if (dao.findFavorite(key) != null) {
            dao.delete(key)
            false
        } else {
            dao.upsert(FavoriteEntity.from(summary, System.currentTimeMillis()))
            true
        }
    }

    // --- Резервное копирование и восстановление ---

    suspend fun allFavorites(): List<FavoriteEntity> = guarded(emptyList()) { dao.allFavorites() }

    suspend fun isEmpty(): Boolean = guarded(true) { dao.countFavorites() == 0 }

    suspend fun restore(list: List<FavoriteEntity>) =
        guarded(Unit) { list.forEach { dao.upsert(it) } }

    private suspend fun <T> guarded(fallback: T, block: suspend () -> T): T = try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.e(TAG, "Ошибка базы избранного", error)
        fallback
    }

    private companion object {
        const val TAG = "FavoritesRepository"
    }
}
