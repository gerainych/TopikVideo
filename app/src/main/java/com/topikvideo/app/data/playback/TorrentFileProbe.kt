package com.topikvideo.app.data.playback

import com.topikvideo.app.domain.model.EpisodeRef
import com.topikvideo.app.domain.model.PlaybackSource
import com.topikvideo.app.stream.MimeTypes
import com.topikvideo.app.torrent.EpisodeFilePicker
import kotlin.coroutines.cancellation.CancellationException

/**
 * Проверка сезонной раздачи через TorrServer: получает список файлов и ищет
 * видеофайл нужной серии (E02, 02, x02, «2 серия»).
 */
class TorrentFileProbe(
    private val external: ExternalTorrServerClient,
    private val fetcher: TorrentFileFetcher,
) {

    /** Пути файлов раздачи или null, если список получить не удалось. */
    suspend fun listPaths(source: PlaybackSource): List<String>? {
        var hash: String? = null
        return try {
            hash = addToTorrServer(source)
            hash?.let { external.listFilePaths(it).getOrNull()?.takeIf { paths -> paths.isNotEmpty() } }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            null
        } finally {
            hash?.let { runCatching { external.remove(it) } }
        }
    }

    /** true/false — есть ли серия в раздаче; null — список файлов недоступен. */
    suspend fun containsEpisode(source: PlaybackSource, episode: EpisodeRef): Boolean? {
        val paths = listPaths(source) ?: return null
        val videos = paths.withIndex()
            .filter { MimeTypes.isVideo(it.value) }
            .map { EpisodeFilePicker.VideoFile(it.index, it.value, 0L) }
        return EpisodeFilePicker.find(videos, episode) != null
    }

    private suspend fun addToTorrServer(source: PlaybackSource): String? = when (source) {
        is PlaybackSource.Magnet -> external.addMagnet(source.uri).getOrNull()
        is PlaybackSource.TorrentUrl -> when (val fetched = fetcher.fetch(source.url)) {
            is TorrentFileFetcher.Fetched.Magnet -> external.addMagnet(fetched.source.uri).getOrNull()
            is TorrentFileFetcher.Fetched.TorrentFile -> external.addTorrentFile(fetched.file).getOrNull()
        }
        // Онлайн-потоки в TorrServer не добавляются.
        is PlaybackSource.Online -> null
    }
}
