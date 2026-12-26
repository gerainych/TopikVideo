package com.topikvideo.app.data.torznab

import com.topikvideo.app.domain.model.MediaType
import java.net.URLEncoder
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/**
 * Прямой поиск по зеркалам NNM-Club (tracker.php).
 *
 * В строке выдачи парсится magnet-ссылка (если трекер её отдаёт), размер и количество сидов.
 * Если magnet отсутствует, формируется ссылка на скачивание .torrent — движок её принимает.
 */
class NnmClubSource(
    httpClient: OkHttpClient,
) : TorrentSearchSource(httpClient, "NNM-Club") {

    override suspend fun search(query: String, year: Int?, type: MediaType): List<TorznabItem> {
        val term = query.trim()
        if (term.isEmpty()) return emptyList()
        val encoded = URLEncoder.encode(term, "UTF-8").replace("+", "%20")
        var lastError: Throwable? = null
        for (mirror in MIRRORS) {
            try {
                val url = "https://$mirror/forum/tracker.php?nm=$encoded".toHttpUrl()
                return fetch(url) { body -> parse(body, mirror, type) }
            } catch (error: Exception) {
                lastError = error
            }
        }
        throw lastError ?: IllegalStateException("NNM-Club недоступен")
    }

    private fun parse(body: String, mirror: String, type: MediaType): List<TorznabItem> {
        val items = mutableListOf<TorznabItem>()
        ROW.findAll(body).forEach { match ->
            val row = match.value
            val topic = TOPIC.find(row) ?: return@forEach
            val topicId = topic.groupValues[1]
            val title = stripTags(topic.groupValues[2]).trim().takeIf { it.length >= 4 } ?: return@forEach
            val magnet = MAGNET.find(row)?.value?.let { unescape(it) }
            val link = if (magnet == null) "https://$mirror/forum/dl.php?t=$topicId" else null
            items += TorznabItem(
                title = title,
                magnetUrl = magnet,
                link = link,
                infoHash = magnet?.let { INFO_HASH.find(it)?.groupValues?.get(1) },
                sizeBytes = SIZE.find(stripTags(row))?.value?.let(::parseSize),
                seeders = SEEDERS.find(row)?.groupValues?.get(1)?.toIntOrNull(),
                categories = listOf(if (type == MediaType.MOVIE) 2000 else 5000),
            )
        }
        return items.distinctBy { it.dedupeKey }
    }

    private fun stripTags(value: String): String = value.replace(TAGS, " ").replace(WHITESPACE, " ").trim()

    private fun unescape(value: String): String = value
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    private fun parseSize(raw: String): Long? {
        val match = SIZE_PARTS.find(raw) ?: return null
        val number = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val multiplier = when (match.groupValues[2].uppercase()) {
            "TB", "ТБ" -> 1024.0 * 1024 * 1024 * 1024
            "GB", "ГБ" -> 1024.0 * 1024 * 1024
            "MB", "МБ" -> 1024.0 * 1024
            "KB", "КБ" -> 1024.0
            else -> 1.0
        }
        return (number * multiplier).toLong()
    }

    private companion object {
        val MIRRORS = listOf("nnmclub.to", "nnm-club.name", "nnmclub.ch")
        val ROW = Regex("<tr[^>]*>.*?</tr>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val TOPIC = Regex(
            "<a[^>]*href=\"[^\"]*viewtopic\\.php\\?t=(\\d+)[^\"]*\"[^>]*>(.*?)</a>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
        val MAGNET = Regex("magnet:\\?[^\"'\\s<>]+", RegexOption.IGNORE_CASE)
        val INFO_HASH = Regex("xt=urn:btih:([A-Fa-f0-9]{40}|[A-Za-z2-7]{32})", RegexOption.IGNORE_CASE)
        val SEEDERS = Regex("class=\"(?:seedmed|seed)\"[^>]*>\\s*(\\d+)", RegexOption.IGNORE_CASE)
        val SIZE = Regex("\\d+(?:[.,]\\d+)?\\s*(?:TB|GB|MB|KB|ТБ|ГБ|МБ|КБ)", RegexOption.IGNORE_CASE)
        val SIZE_PARTS = Regex("(\\d+(?:[.,]\\d+)?)\\s*(TB|GB|MB|KB|ТБ|ГБ|МБ|КБ|B)", RegexOption.IGNORE_CASE)
        val TAGS = Regex("<[^>]+>")
        val WHITESPACE = Regex("\\s+")
    }
}
