package com.topikvideo.app.data.torznab

import com.topikvideo.app.data.DataError
import com.topikvideo.app.domain.model.MediaType
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

/**
 * Автономный комбинированный поиск раздач без внешнего сервера.
 *
 * Все открытые источники опрашиваются параллельно, результаты объединяются,
 * очищаются от дублей и сортируются по сидам и размеру. К каждой magnet-ссылке
 * подмешиваются публичные трекеры. Если источник ответил ошибкой или таймаутом,
 * в [SearchOutcome.diagnostics] попадает понятная строка для экрана.
 */
class BuiltinTorrentSearchClient(
    httpClient: OkHttpClient,
    json: Json,
    private val trackers: suspend () -> List<String>,
) {
    private val sources: List<TorrentSearchSource> = listOf(
        RutorSource(httpClient),
        ApibaySource(httpClient, json),
        YtsSource(httpClient, json),
        JacredSource(httpClient, json),
    )

    suspend fun search(query: String, type: MediaType, year: Int? = null): SearchOutcome {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return SearchOutcome(emptyList())

        val applicable = sources.filter { it.accepts(trimmed) }
        val results = coroutineScope {
            applicable.map { source ->
                async { runSource(source, trimmed, year, type) }
            }.awaitAll()
        }

        val trackerList = runCatching { trackers() }.getOrDefault(emptyList())
        val items = results.flatMap { it.items }
            .distinctBy { it.dedupeKey }
            .map { MagnetTrackers.enrich(it, trackerList) }
            .sortedWith(
                compareByDescending<TorznabItem> { it.seeders ?: 0 }
                    .thenByDescending { it.sizeBytes ?: 0 },
            )
        val diagnostics = results.mapNotNull { result ->
            result.error?.let { "${result.name}: $it" }
        }
        return SearchOutcome(items, diagnostics)
    }

    private suspend fun runSource(
        source: TorrentSearchSource,
        query: String,
        year: Int?,
        type: MediaType,
    ): SourceResult = try {
        SourceResult(source.name, withTimeout(SOURCE_TIMEOUT_MS) { source.search(query, year, type) })
    } catch (error: TimeoutCancellationException) {
        SourceResult(source.name, emptyList(), "таймаут")
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        SourceResult(source.name, emptyList(), describe(error))
    }

    private fun describe(error: Throwable): String = when (error) {
        is DataError -> error.message.orEmpty().removePrefix("Ошибка поиска: ").ifBlank { "ошибка" }
        is UnknownHostException -> "домен недоступен"
        is SocketTimeoutException -> "таймаут"
        is IOException -> "сеть недоступна"
        else -> error.message?.take(60)?.ifBlank { null } ?: error.javaClass.simpleName
    }

    private class SourceResult(
        val name: String,
        val items: List<TorznabItem>,
        val error: String? = null,
    )

    private companion object {
        const val SOURCE_TIMEOUT_MS = 18_000L
    }
}
