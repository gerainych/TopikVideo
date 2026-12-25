package com.topikvideo.app.data.release

import com.topikvideo.app.data.torznab.TorznabItem

/**
 * Отбрасывает раздачи без видеофайлов по косвенным признакам (Torznab не отдаёт список файлов).
 * Окончательная проверка файлов выполняется torrent-движком после получения метаданных.
 */
object ReleaseFilter {

    private const val MIN_VIDEO_BYTES = 50L * 1024 * 1024

    /** Категории Torznab: игры, музыка, ПО, книги. */
    private val NON_VIDEO_CATEGORIES = setOf(1, 3, 4, 7)

    private val NOT_VIDEO = tokenRegex(
        "Soundtrack|Саундтрек|EPUB|FB2|MOBI|PDF|Аудиокнига|RePack|APK|ISO|Трейлер|Trailer",
    )
    private val AUDIO_ONLY = tokenRegex("MP3|FLAC|ALAC|OST|lossless")
    private val VIDEO_MARK = tokenRegex(
        "\\d{3,4}[pi]|[\\p{L}-]*Rip|WEB[ ._-]?DL(?:Rip)?|Blu[ ._-]?Ray|(?:BD)?Remux|HDTV|" +
            "[HX][ ._]?26[45]|HEVC|AVC|XviD|MKV|MP4|AVI",
    )

    fun isLikelyVideo(item: TorznabItem): Boolean {
        val size = item.sizeBytes
        if (size != null && size < MIN_VIDEO_BYTES) return false

        // Собственные категории трекеров (100000+) не учитываются.
        val standard = item.categories.filter { it in 1000..8999 }
        if (standard.isNotEmpty() && standard.all { it / 1000 in NON_VIDEO_CATEGORIES }) return false

        if (NOT_VIDEO.containsMatchIn(item.title)) return false
        return !AUDIO_ONLY.containsMatchIn(item.title) || VIDEO_MARK.containsMatchIn(item.title)
    }
}
