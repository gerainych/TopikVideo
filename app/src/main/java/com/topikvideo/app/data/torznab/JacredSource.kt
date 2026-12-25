package com.topikvideo.app.data.torznab

import com.topikvideo.app.domain.model.MediaType
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/** Публичный JSON-агрегатор jacred: индексирует русскоязычные трекеры и отдаёт magnet-ссылки. */
class JacredSource(
    httpClient: OkHttpClient,
    private val json: Json,
) : TorrentSearchSource(httpClient, "jacred") {

    override suspend fun search(query: String, year: Int?, type: MediaType): List<TorznabItem> {
        val terms = listOfNotNull(query.trim(), year?.toString()).joinToString(" ")
        val url = BASE.toHttpUrl().newBuilder().setQueryParameter("search", terms).build()
        return fetch(url) { body -> BuiltinTorrentParser.parseJson(body, json, type) }
    }

    private companion object {
        const val BASE = "https://jacred.xyz/api/v1.0/torrents"
    }
}
