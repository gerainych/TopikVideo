package com.topikvideo.app.data.torznab

import com.topikvideo.app.domain.model.MediaType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/** The Pirate Bay (apibay.org): публичный JSON API, сразу отдаёт info-hash и сиды. */
class ApibaySource(
    httpClient: OkHttpClient,
    private val json: Json,
) : TorrentSearchSource(httpClient, "apibay.org") {

    override fun accepts(query: String): Boolean = query.isLatinLetter()

    override suspend fun search(query: String, year: Int?, type: MediaType): List<TorznabItem> {
        val terms = listOfNotNull(query.trim(), year?.toString()).joinToString(" ")
        val url = BASE.toHttpUrl().newBuilder()
            .setQueryParameter("q", terms)
            .setQueryParameter("cat", "200")
            .build()
        return fetch(url) { body -> parse(body, type) }
    }

    private fun parse(body: String, type: MediaType): List<TorznabItem> {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonArray
            ?: return emptyList()
        return root.mapNotNull { it as? JsonObject }.mapNotNull { obj ->
            val title = obj.str("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            if (title.contains("no results", ignoreCase = true)) return@mapNotNull null
            val hash = obj.str("info_hash")?.takeIf { it.length == 40 } ?: return@mapNotNull null
            TorznabItem(
                title = title,
                magnetUrl = MagnetTrackers.baseMagnet(hash, title),
                infoHash = hash,
                sizeBytes = obj.str("size")?.toLongOrNull()?.takeIf { it > 0 },
                seeders = obj.str("seeders")?.toIntOrNull(),
                categories = listOf(if (type == MediaType.MOVIE) 2000 else 5000),
            )
        }
    }

    private companion object {
        const val BASE = "https://apibay.org/q.php"
    }
}
