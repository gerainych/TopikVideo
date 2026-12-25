package com.topikvideo.app.torrent

import com.topikvideo.app.data.release.EpisodeParser
import com.topikvideo.app.domain.model.EpisodeRef

/** Выбирает файл нужной серии среди видеофайлов сезонной раздачи. */
object EpisodeFilePicker {

    /** «05. Название.mkv» или «Title - 05 [1080p].mkv». */
    private val PLAIN_NUMBER = Regex("(?:^|\\s-\\s)(\\d{1,3})(?=[\\s._\\[(])")

    class VideoFile(val index: Int, val path: String, val size: Long)

    /** @return индекс файла; без [episode] или совпадений — самый большой файл, -1 — список пуст. */
    fun pick(files: List<VideoFile>, episode: EpisodeRef?): Int {
        val candidates = episode?.let { wanted -> files.filter { matches(it.path, wanted) } }
        val pool = if (candidates.isNullOrEmpty()) files else candidates
        return pool.maxByOrNull { it.size }?.index ?: -1
    }

    private fun matches(path: String, wanted: EpisodeRef): Boolean {
        val name = path.substringAfterLast('/').substringAfterLast('\\')
        val parsed = EpisodeParser.parse(name)
        val season = parsed.seasons ?: EpisodeParser.parse(path).seasons
        if (season != null && wanted.season !in season) return false
        parsed.episodes?.let { return wanted.episode in it }
        return PLAIN_NUMBER.find(name)?.groupValues?.get(1)?.toIntOrNull() == wanted.episode
    }
}
