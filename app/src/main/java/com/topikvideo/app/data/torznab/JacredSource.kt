package com.topikvideo.app.data.torznab

import com.topikvideo.app.domain.model.MediaType
import com.topikvideo.app.log.ErrorLogManager
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/**
 * Публичный JSON-агрегатор jacred: индексирует русскоязычные трекеры и отдаёт magnet-ссылки.
 * Опрашивается кластер зеркал: первое ответившее используется, остальные молча отсекаются.
 */
class JacredSource(
    httpClient: OkHttpClient,
    private val json: Json,
) : TorrentSearchSource(httpClient, "JacRed") {

    // JacRed рвёт поток при переиспользовании keep-alive соединения: закрываем соединение после ответа.
    protected override val closeConnection: Boolean get() = true

    // Неудача одного зеркала не считается ошибкой: в ToViRep.txt пишем только при отказе всех.
    protected override val suppressNetworkErrorLog: Boolean get() = true

    override suspend fun search(query: String, year: Int?, type: MediaType): List<TorznabItem> {
        val terms = listOfNotNull(query.trim(), year?.toString()).joinToString(" ")
        return searchTerm(terms, type)
    }

    /** Поиск по произвольному запросу (imdb_id или название) по всем зеркалам кластера. */
    suspend fun searchTerm(term: String, type: MediaType): List<TorznabItem> {
        val trimmed = term.trim()
        if (trimmed.isEmpty()) return emptyList()
        var lastError: Throwable? = null
        for (base in MIRRORS) {
            try {
                val url = "$base/api/v1.0/torrents".toHttpUrl().newBuilder()
                    .setQueryParameter("search", trimmed)
                    .build()
                return fetch(url) { body -> BuiltinTorrentParser.parseJson(body, json, type) }
            } catch (error: Exception) {
                lastError = error
            }
        }
        // В ToViRep.txt пишем только если НИ ОДНО зеркало не ответило результатами.
        lastError?.let { ErrorLogManager.log("jacred", "Все зеркала JacRed недоступны", it) }
        throw lastError ?: IllegalStateException("JacRed недоступен")
    }

    /** Провайдер для агрегатора: imdb_id и оба названия опрашиваются параллельно. */
    fun provider(): TorrentProvider = object : TorrentProvider {
        override val name: String = "JacRed"

        override suspend fun fetch(query: AggregatorQuery): List<TorznabItem> = coroutineScope {
            val terms = buildList {
                query.imdbId?.takeIf { it.startsWith("tt") }?.let(::add)
                addAll(query.titles)
            }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            terms.map { term ->
                async { runCatching { searchTerm(term, query.type) }.getOrDefault(emptyList()) }
            }.awaitAll().flatten()
        }
    }

    private companion object {
        /** Кластер зеркал JacRed: сначала более стабильные, нестабильный jacred.xyz — в конце. */
        val MIRRORS = listOf(
            "https://jac.red",
            "https://jacred.pro",
            "https://jr.maxvol.pro",
            "https://jacred.ru",
            "https://jacred.xyz",
        )
    }
}
