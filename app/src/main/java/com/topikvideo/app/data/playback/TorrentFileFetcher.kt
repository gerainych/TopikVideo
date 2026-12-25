package com.topikvideo.app.data.playback

import com.topikvideo.app.data.DataError
import com.topikvideo.app.domain.model.PlaybackSource
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Скачивает .torrent по ссылке индексатора.
 * Редиректы обрабатываются вручную: OkHttp не умеет переходить на схему magnet:.
 */
class TorrentFileFetcher(
    httpClient: OkHttpClient,
    private val cacheDir: File,
) {
    private val client = httpClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    sealed class Fetched {
        class Magnet(val source: PlaybackSource.Magnet) : Fetched()
        class TorrentFile(val file: File) : Fetched()
    }

    suspend fun fetch(url: String): Fetched = runInterruptible(Dispatchers.IO) {
        var current = url
        repeat(MAX_REDIRECTS) {
            client.newCall(Request.Builder().url(current).build()).execute().use { response ->
                if (response.isRedirect) {
                    val location = response.header("Location") ?: throw DataError.Torznab("пустой редирект")
                    if (location.startsWith("magnet:", ignoreCase = true)) {
                        return@runInterruptible Fetched.Magnet(PlaybackSource.Magnet(location))
                    }
                    current = response.request.url.resolve(location)?.toString()
                        ?: throw DataError.Torznab("неверный редирект")
                } else {
                    if (!response.isSuccessful) throw DataError.Torznab("HTTP ${response.code}")
                    val source = response.body?.source() ?: throw DataError.Torznab("пустой ответ")
                    if (source.request(MAX_TORRENT_BYTES + 1)) {
                        throw DataError.Torznab("слишком большой .torrent")
                    }
                    val directory = File(cacheDir, "torrents").apply { mkdirs() }
                    val file = File(directory, "${UUID.randomUUID()}.torrent")
                    file.writeBytes(source.readByteArray())
                    return@runInterruptible Fetched.TorrentFile(file)
                }
            }
        }
        throw DataError.Torznab("слишком много редиректов")
    }

    private companion object {
        const val MAX_REDIRECTS = 5
        const val MAX_TORRENT_BYTES = 10L * 1024 * 1024
    }
}
