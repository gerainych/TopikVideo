package com.topikvideo.app.data.torznab

import com.topikvideo.app.data.DataError
import com.topikvideo.app.data.settings.AppSettings
import com.topikvideo.app.domain.model.MediaType
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/** Клиент Torznab XML API. */
class TorznabClient(
    httpClient: OkHttpClient,
    private val settings: suspend () -> AppSettings,
) {
    // Агрегаторы опрашивают много трекеров и отвечают заметно дольше обычного API.
    private val client = httpClient.newBuilder()
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(75, TimeUnit.SECONDS)
        .build()

    suspend fun search(query: String, type: MediaType): List<TorznabItem> {
        val config = settings()
        if (!config.isTorznabConfigured) throw DataError.TorznabNotConfigured()
        val url = buildUrl(config.torznabUrl, config.torznabApiKey, query, type)
        val request = Request.Builder().url(url).header("User-Agent", "TopikVideo/1.0").build()
        return runInterruptible(Dispatchers.IO) {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw DataError.Torznab("HTTP ${response.code}")
                val body = response.body ?: throw DataError.Torznab("пустой ответ")
                try {
                    TorznabXmlParser.parse(body.byteStream())
                } catch (error: org.xml.sax.SAXException) {
                    throw DataError.Torznab("сервер вернул не Torznab XML")
                }
            }
        }
    }

    companion object {
        private const val MOVIE_CATEGORY = "2000"
        private const val TV_CATEGORY = "5000"

        /** Принимает адрес как с «/api» на конце, так и без него. */
        fun buildUrl(baseUrl: String, apiKey: String, query: String, type: MediaType): HttpUrl {
            val raw = baseUrl.trim()
            val withScheme = if ("://" in raw) raw else "http://$raw"
            val base = withScheme.toHttpUrlOrNull() ?: throw DataError.Torznab("неверный адрес Torznab")
            val builder = base.newBuilder()
            if (base.pathSegments.last().isEmpty()) builder.removePathSegment(base.pathSize - 1)
            if (base.pathSegments.lastOrNull { it.isNotEmpty() } != "api") builder.addPathSegment("api")
            builder.setQueryParameter("t", "search")
            builder.setQueryParameter("q", query)
            builder.setQueryParameter("cat", if (type == MediaType.MOVIE) MOVIE_CATEGORY else TV_CATEGORY)
            builder.setQueryParameter("extended", "1")
            if (apiKey.isNotBlank()) builder.setQueryParameter("apikey", apiKey.trim())
            return builder.build()
        }
    }
}
