package com.topikvideo.app.ui.playback

import com.topikvideo.app.data.history.WatchHistoryEntity
import com.topikvideo.app.data.settings.PlayerType
import com.topikvideo.app.domain.model.EpisodeRef
import com.topikvideo.app.domain.model.MediaSummary
import com.topikvideo.app.domain.model.MediaType
import com.topikvideo.app.domain.model.PlaybackSource

/** Что запустить и под какой записью сохранить в истории. */
data class PlayRequest(
    val source: PlaybackSource,
    /** null — прямая magnet-ссылка без карточки TMDB. */
    val media: MediaSummary? = null,
    val episode: EpisodeRef? = null,
    /** Заголовок для magnet-записи, если он уже известен. */
    val title: String? = null,
    /** null — плеер из настроек. */
    val player: PlayerType? = null,
    /**
     * Явная стартовая позиция в мс. null — продолжить с сохранённой позиции истории,
     * 0 — смотреть сначала.
     */
    val startPositionMs: Long? = null,
) {
    fun historyEntry(infoHash: String, fileName: String): WatchHistoryEntity = WatchHistoryEntity(
        key = media?.let { WatchHistoryEntity.mediaKey(it.type, it.id) }
            ?: WatchHistoryEntity.magnetKey(infoHash),
        mediaId = media?.id,
        mediaType = media?.type,
        title = media?.title ?: title ?: fileName,
        posterUrl = media?.posterUrl,
        season = episode?.season,
        episode = episode?.episode,
        positionMs = 0L,
        durationMs = 0L,
        magnetUri = if (media == null) (source as? PlaybackSource.Magnet)?.uri else null,
        updatedAt = 0L,
    )
}

/** Подготовленный к воспроизведению поток. */
data class ActivePlayback(
    val url: String,
    val title: String,
    val historyKey: String,
    val startPositionMs: Long,
    val player: PlayerType,
    /** Поток отдаёт встроенный движок, и на время просмотра нужен foreground-сервис. */
    val internalEngine: Boolean = false,
    /** Идентификатор TMDB для сохранения позиции, не зависящей от раздачи. */
    val tmdbId: Int? = null,
    /** Тип контента TMDB (фильм/сериал) — нужен для автозапуска следующей серии. */
    val mediaType: MediaType? = null,
    /** Сезон/серия для сериалов; для фильмов 0. */
    val season: Int = 0,
    val episode: Int = 0,
)
