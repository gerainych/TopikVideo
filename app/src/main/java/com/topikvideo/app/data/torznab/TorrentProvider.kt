package com.topikvideo.app.data.torznab

import com.topikvideo.app.domain.model.MediaType

/**
 * Запрос к источникам раздач, собранный из карточки TMDB.
 *
 * [titles] — русское и оригинальное название, [imdbId] — идентификатор вида tt1234567,
 * который индексаторы (JacRed) понимают напрямую.
 */
data class AggregatorQuery(
    val titles: List<String>,
    val year: Int?,
    val type: MediaType,
    val imdbId: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
)

/** Один источник раздач для потокового агрегатора. */
interface TorrentProvider {
    val name: String

    suspend fun fetch(query: AggregatorQuery): List<TorznabItem>
}
