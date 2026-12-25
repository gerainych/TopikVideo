package com.topikvideo.app.data.torznab

import com.topikvideo.app.domain.model.PlaybackSource

/** Раздача из выдачи Torznab (внутренняя модель, в UI не передаётся). */
data class TorznabItem(
    val title: String,
    val link: String? = null,
    val guid: String? = null,
    val enclosureUrl: String? = null,
    val magnetUrl: String? = null,
    val infoHash: String? = null,
    val sizeBytes: Long? = null,
    val seeders: Int? = null,
    val categories: List<Int> = emptyList(),
) {
    /** Ключ для удаления дублей из разных запросов и индексаторов. */
    val dedupeKey: String
        get() = infoHash?.lowercase() ?: magnetUrl ?: link ?: guid ?: "$title|$sizeBytes"

    fun playbackSource(): PlaybackSource? {
        val magnet = listOfNotNull(magnetUrl, link, guid, enclosureUrl)
            .firstOrNull { it.startsWith("magnet:", ignoreCase = true) }
        if (magnet != null) return PlaybackSource.Magnet(magnet)

        val url = listOfNotNull(enclosureUrl, link).firstOrNull { it.startsWith("http", ignoreCase = true) }
        if (url != null) return PlaybackSource.TorrentUrl(url)

        return infoHash?.takeIf { it.isNotBlank() }
            ?.let { PlaybackSource.Magnet("magnet:?xt=urn:btih:$it") }
    }
}
