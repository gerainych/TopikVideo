package com.topikvideo.app.ui.details

import com.topikvideo.app.data.history.WatchHistoryEntity
import com.topikvideo.app.domain.model.EpisodeRef
import com.topikvideo.app.domain.model.MediaDetails
import com.topikvideo.app.domain.model.MediaType
import com.topikvideo.app.domain.model.ReleaseCatalog
import com.topikvideo.app.domain.model.ReleaseOption

data class DetailsUiState(
    val details: MediaDetails? = null,
    val error: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val episodes: List<Int> = emptyList(),
    val catalog: ReleaseCatalog? = null,
    /** Прямые онлайн-потоки от внешних JS-парсеров (.m3u8 / .mp4). */
    val onlineOptions: List<ReleaseOption> = emptyList(),
    val releasesLoading: Boolean = false,
    val releasesError: String? = null,
    /** Диагностика источников, когда раздачи не нашлись из-за ошибок/таймаутов. */
    val releasesNotice: String? = null,
    val filter: ReleaseFilterState = ReleaseFilterState(),
    val history: WatchHistoryEntity? = null,
    /** Тайтл добавлен в избранное (закладку). */
    val isFavorite: Boolean = false,
    /** Выбранный язык озвучки (ISO 639-1) — для предупреждения о языке раздачи. */
    val audioLanguage: String = "ru",
) {
    val isShow: Boolean get() = details?.summary?.type == MediaType.TV

    val episodeRef: EpisodeRef?
        get() {
            if (!isShow) return null
            return EpisodeRef(season ?: return null, episode ?: return null)
        }

    /** Позиция продолжения для выбранного фильма или серии; 0 — с начала. */
    val resumePositionMs: Long
        get() = history?.takeIf { it.season == episodeRef?.season && it.episode == episodeRef?.episode }
            ?.resumePositionMs ?: 0L

    val selection: ReleaseSelection? get() = catalog?.let { ReleaseSelector.select(it, filter) }
}
