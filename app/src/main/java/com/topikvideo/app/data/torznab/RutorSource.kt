package com.topikvideo.app.data.torznab

import com.topikvideo.app.domain.model.MediaType
import java.net.URLEncoder
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/**
 * Открытые зеркала Rutor: HTML-выдача поиска содержит magnet-ссылки прямо в строках,
 * поэтому отдельный запрос к странице раздачи не нужен.
 */
class RutorSource(
    httpClient: OkHttpClient,
) : TorrentSearchSource(httpClient, "Rutor") {

    override suspend fun search(query: String, year: Int?, type: MediaType): List<TorznabItem> {
        var lastError: Throwable? = null
        for (mirror in MIRRORS) {
            try {
                // Формат пути Rutor: /search/<страница>/<категория>/<метод><in>0/<сортировка>/<запрос>.
                // Метод 1 — «все слова», поэтому год в запрос не добавляем: его проверит ReleaseMatcher.
                val encoded = URLEncoder.encode(query.trim(), "UTF-8").replace("+", "%20")
                val url = "https://$mirror/search/0/0/100/0/$encoded".toHttpUrl()
                return fetch(url) { body -> BuiltinTorrentParser.parseHtml(body, type) }
            } catch (error: Exception) {
                lastError = error
            }
        }
        throw lastError ?: IllegalStateException("Rutor недоступен")
    }

    private companion object {
        /** Актуальные зеркала (сайт публикует их в новостях трекера). */
        val MIRRORS = listOf("rutor.info", "rutor.is")
    }
}
