package com.topikvideo.app.data.torznab

import com.topikvideo.app.domain.model.MediaType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/**
 * Публичный API AniLibria для аниме и мультсериалов: отдаёт magnet/info-hash, размер и сиды.
 * Запрос: /v3/torrents?search=<название>.
 */
class AniLibriaSource(
    httpClient: OkHttpClient,
    private val json: Json,
) : TorrentSearchSource(httpClient, "AniLibria") {

    override suspend fun search(query: String, year: Int?, type: MediaType): List<TorznabItem> {
        val term = query.trim()
        if (term.isEmpty()) return emptyList()
        val url = BASE.toHttpUrl().newBuilder()
            .setQueryParameter("search", term)
            .setQueryParameter("limit", "30")
            .build()
        return fetch(url) { body -> parse(body, type) }
    }

    private fun parse(body: String, type: MediaType): List<TorznabItem> {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() ?: return emptyList()
        val array = when (root) {
            is JsonArray -> root
            is JsonObject -> root.values.filterIsInstance<JsonArray>().maxByOrNull { it.size }
            else -> null
        } ?: return emptyList()
        return array.mapNotNull { it as? JsonObject }.mapNotNull { obj ->
            val hash = obj.str("hash")?.takeIf { it.length == 40 }
            val magnet = obj.str("magnet")?.takeIf { it.startsWith("magnet:", true) }
                ?: hash?.let { MagnetTrackers.baseMagnet(it, obj.str("title")) }
            val name = obj.str("title", "name", "originalTitle")
            if (magnet == null || name.isNullOrBlank()) return@mapNotNull null
            TorznabItem(
                title = name,
                magnetUrl = magnet,
                infoHash = hash,
                sizeBytes = obj.str("size")?.toLongOrNull()?.takeIf { it > 0 },
                seeders = obj.str("seeders", "sid")?.toIntOrNull(),
                categories = listOf(if (type == MediaType.MOVIE) 2000 else 5000),
            )
        }.distinctBy { it.dedupeKey }
    }

    private fun JsonObject.str(vararg keys: String): String? {
        keys.forEach { key ->
            val primitive = this[key] as? JsonPrimitive ?: return@forEach
            val value = if (primitive.isString) primitive.content else primitive.contentOrNull
            if (!value.isNullOrBlank()) return value.trim()
        }
        return null
    }

    private companion object {
        const val BASE = "https://api.anilibria.tv/v3/torrents"
    }
}
