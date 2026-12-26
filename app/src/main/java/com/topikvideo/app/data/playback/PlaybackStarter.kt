package com.topikvideo.app.data.playback

import com.topikvideo.app.data.DataError
import com.topikvideo.app.data.magnet.MagnetLink
import com.topikvideo.app.data.resultOf
import com.topikvideo.app.domain.model.EpisodeRef
import com.topikvideo.app.domain.model.PlaybackSource
import com.topikvideo.app.torrent.TorrentEngineManager
import java.io.File

/**
 * Передаёт выбранный вариант или введённую вручную magnet-ссылку в torrent-движок.
 *
 * Внутренний режим (libtorrent4j): результат — info-hash потока в локальном HTTP-сервере.
 * Внешний режим (TorrServer): результат — прямая ссылка на стриминг и имя файла.
 */
class PlaybackStarter(
    private val engine: Lazy<TorrentEngineManager>,
    private val fetcher: TorrentFileFetcher,
    private val downloadDir: File,
    private val external: ExternalTorrServerClient,
) {

    /** Прямой ввод magnet: ссылки в обход TMDB и Torznab (внутренний режим). */
    suspend fun openMagnet(input: String): Result<String> = resultOf {
        val magnet = MagnetLink.parse(input) ?: throw DataError.InvalidMagnet()
        addMagnet(magnet.uri, null)
    }

    /** Внутренний режим: добавляет раздачу в libtorrent4j и возвращает info-hash. */
    suspend fun start(source: PlaybackSource, episode: EpisodeRef? = null): Result<String> = resultOf {
        when (source) {
            is PlaybackSource.Magnet -> addMagnet(source.uri, episode)
            is PlaybackSource.TorrentUrl -> when (val fetched = fetcher.fetch(source.url)) {
                is TorrentFileFetcher.Fetched.Magnet -> addMagnet(fetched.source.uri, episode)
                is TorrentFileFetcher.Fetched.TorrentFile -> {
                    engine.value.start().getOrThrow()
                    engine.value.addTorrentFile(fetched.file, downloadDir, episode).getOrThrow()
                }
            }
            // Онлайн-потоки запускаются напрямую, минуя торрент-движок.
            is PlaybackSource.Online -> throw DataError.Torznab("Онлайн-поток запускается напрямую")
        }
    }

    /** Внешний режим: добавляет раздачу в TorrServer и возвращает готовый поток. */
    suspend fun startExternal(
        source: PlaybackSource,
        episode: EpisodeRef? = null,
        title: String? = null,
    ): Result<ExternalTorrServerClient.ExternalStream> = resultOf {
        when (source) {
            is PlaybackSource.Magnet -> resolveExternal(source.uri, episode, title)
            is PlaybackSource.TorrentUrl -> when (val fetched = fetcher.fetch(source.url)) {
                is TorrentFileFetcher.Fetched.Magnet -> resolveExternal(fetched.source.uri, episode, title)
                is TorrentFileFetcher.Fetched.TorrentFile ->
                    external.addTorrentFile(fetched.file, title).getOrThrow()
                        .let { hash -> external.resolveStream(hash, episode).getOrThrow() }
            }
            // Онлайн-потоки не проходят через TorrServer.
            is PlaybackSource.Online -> throw DataError.Torznab("Онлайн-поток запускается напрямую")
        }
    }

    private suspend fun addMagnet(uri: String, episode: EpisodeRef?): String {
        engine.value.start().getOrThrow()
        return engine.value.addMagnet(uri, downloadDir, episode).getOrThrow()
    }

    private suspend fun resolveExternal(
        magnet: String,
        episode: EpisodeRef?,
        title: String?,
    ): ExternalTorrServerClient.ExternalStream {
        val hash = external.addMagnet(magnet, title).getOrThrow()
        return external.resolveStream(hash, episode).getOrThrow()
    }
}
