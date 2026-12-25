package com.topikvideo.app.data.history

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.topikvideo.app.domain.model.MediaType

/** Одна запись на тайтл: для сериала хранится последняя открытая серия. */
@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    /** «MOVIE:id», «TV:id» или «magnet:hash». */
    @PrimaryKey val key: String,
    /** null — запуск по magnet-ссылке без карточки TMDB. */
    val mediaId: Int?,
    val mediaType: MediaType?,
    val title: String,
    val posterUrl: String?,
    val season: Int?,
    val episode: Int?,
    val positionMs: Long,
    val durationMs: Long,
    val magnetUri: String?,
    val updatedAt: Long,
) {
    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    val isFinished: Boolean get() = progress >= FINISHED_PROGRESS

    /** Позиция, с которой продолжать; досмотренное начинается сначала. */
    val resumePositionMs: Long get() = if (isFinished) 0L else positionMs

    companion object {
        const val FINISHED_PROGRESS = 0.95f

        fun mediaKey(type: MediaType, id: Int): String = "${type.name}:$id"

        fun magnetKey(infoHash: String): String = "magnet:$infoHash"
    }
}

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val updatedAt: Long,
)

/**
 * Позиция просмотра, привязанная к идентификатору контента TMDB, а не к раздаче.
 * Благодаря этому переключение качества/озвучки не сбрасывает продолжение.
 * Для фильмов season = 0 и episode = 0.
 */
@Entity(tableName = "watch_progress", primaryKeys = ["tmdbId", "season", "episode"])
data class WatchProgressEntity(
    val tmdbId: Int,
    val season: Int,
    val episode: Int,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
) {
    /** Позиция, с которой продолжать; досмотренное начинается сначала. */
    val resumePositionMs: Long
        get() {
            val progress = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f
            return if (progress >= WatchHistoryEntity.FINISHED_PROGRESS) 0L else positionMs
        }
}
