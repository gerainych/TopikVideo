package com.topikvideo.app.data.torznab

import com.topikvideo.app.domain.model.MediaType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/** YTS: публичный JSON API только для фильмов, отдаёт готовые info-hash и размеры. */
class YtsSource(
    httpClient: OkHttpClient,
    private val json: Json,
) : TorrentSearchSource(httpClient, "YTS") {

    override fun accepts(query: String): Boolean = query.isLatinLetter()

    override suspend fun search(query: String, year: Int?, type: MediaType): List<TorznabItem> {
        if (type != MediaType.MOVIE) return emptyList()
        var lastError: Throwable? = null
        for (base in BASES) {
            try {
                val url = base.toHttpUrl().newBuilder()
                    .setQueryParameter("query_term", query.trim())
                    .setQueryParameter("limit", "50")
                    .build()
                return fetch(url) { parse(it) }
            } catch (error: Exception) {
                lastError = error
            }
        }
        throw lastError ?: IllegalStateException("YTS недоступен")
    }

    private fun parse(body: String): List<TorznabItem> {
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject
            ?: return emptyList()
        val movies = (root["data"] as? JsonObject)?.get("movies") as? JsonArray ?: return emptyList()
        return movies.mapNotNull { it as? JsonObject }.flatMap { movie ->
            val title = movie.str("title_english") ?: movie.str("title") ?: return@flatMap emptyList()
            val year = movie.str("year")
            val torrents = movie["torrents"] as? JsonArray ?: return@flatMap emptyList()
            torrents.mapNotNull { element ->
                val obj = element as? JsonObject ?: return@mapNotNull null
                val hash = obj.str("hash")?.takeIf { it.length == 40 } ?: return@mapNotNull null
                val fullTitle = listOfNotNull(
                    title,
                    year?.let { "($it)" },
                    obj.str("quality"),
                    obj.str("type"),
                    obj.str("video_codec"),
                ).joinToString(" ")
                TorznabItem(
                    title = fullTitle,
                    magnetUrl = MagnetTrackers.baseMagnet(hash, fullTitle),
                    infoHash = hash,
                    sizeBytes = obj.str("size_bytes")?.toLongOrNull()?.takeIf { it > 0 },
                    seeders = obj.str("seeds")?.toIntOrNull(),
                    categories = listOf(2000),
                )
            }
        }
    }

    private companion object {
        /** Официальный домен и анонсированный новый базовый адрес API. */
        val BASES = listOf(
            "https://yts.lt/api/v2/list_movies.json",
            "https://movies-api.accel.li/api/v2/list_movies.json",
        )
    }
}
