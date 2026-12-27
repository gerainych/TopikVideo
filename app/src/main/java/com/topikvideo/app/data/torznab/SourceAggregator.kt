package com.topikvideo.app.data.torznab

import com.topikvideo.app.data.settings.AppSettings
import com.topikvideo.app.log.ErrorLogManager
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

/**
 * Потоковый мульти-агрегатор источников раздач.
 *
 * Все источники опрашиваются параллельно под [supervisorScope] с жёстким индивидуальным
 * таймаутом [SOURCE_TIMEOUT_MS]: медленные и упавшие зеркала молча отсекаются и не тормозят UI.
 * Как только первый источник вернул раздачи — снимок списка сразу уходит в UI; ответы
 * остальных дописываются фоном. Дубли удаляются по infoHash (остаётся вариант с максимумом
 * сидов), результаты кэшируются в памяти на [CACHE_TTL_MS].
 */
class SourceAggregator(
    httpClient: OkHttpClient,
    json: Json,
    private val trackers: suspend () -> List<String>,
    private val torznab: TorznabClient,
    private val settings: suspend () -> AppSettings,
) {
    private val jacred = JacredSource(httpClient, json)
    private val rutor = RutorSource(httpClient)
    private val nnmClub = NnmClubSource(httpClient)
    private val anilibria = AniLibriaSource(httpClient, json)
    private val apibay = ApibaySource(httpClient, json)
    private val yts = YtsSource(httpClient, json)

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    fun stream(query: AggregatorQuery): Flow<SearchOutcome> = channelFlow {
        val titles = query.titles.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val hasImdb = query.imdbId?.startsWith("tt") == true
        if (titles.isEmpty() && !hasImdb) {
            send(SearchOutcome(emptyList()))
            return@channelFlow
        }

        val key = cacheKey(query)
        freshCache(key)?.let { cached ->
            send(SearchOutcome(cached))
            return@channelFlow
        }

        val trackerList = runCatching { trackers() }.getOrDefault(emptyList())
        val providers = buildProviders()
        val merged = LinkedHashMap<String, TorznabItem>()
        val lock = Any()
        val sentAny = AtomicBoolean(false)

        supervisorScope {
            providers.map { provider ->
                launch {
                    val items = try {
                        withTimeoutOrNull(SOURCE_TIMEOUT_MS) { provider.fetch(query) } ?: emptyList()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        emptyList()
                    }
                    if (items.isNotEmpty()) {
                        val snapshot = synchronized(lock) {
                            items.forEach { merge(merged, it) }
                            enriched(merged, trackerList)
                        }
                        sentAny.set(true)
                        send(SearchOutcome(snapshot))
                    }
                }
            }.joinAll()
        }

        val finalItems = synchronized(lock) { enriched(merged, trackerList) }
        cache[key] = CacheEntry(System.currentTimeMillis(), finalItems)
        if (!sentAny.get()) send(SearchOutcome(emptyList()))
    }

    private suspend fun buildProviders(): List<TorrentProvider> {
        val config = runCatching { settings() }.getOrDefault(AppSettings())
        val providers = mutableListOf<TorrentProvider>()
        if (config.useBuiltinSearch) {
            providers += jacred.provider()
            providers += wrap(rutor, allTitles = false)
            providers += wrap(nnmClub, allTitles = false)
            providers += wrap(anilibria, allTitles = false)
            providers += wrap(apibay)
            providers += wrap(yts)
        }
        if (config.isTorznabConfigured) providers += torznabProvider()
        return providers
    }

    /** Пользовательский Torznab/Jackett: поиск по каждому названию. */
    private fun torznabProvider(): TorrentProvider = object : TorrentProvider {
        override val name: String = "Torznab"

        override suspend fun fetch(query: AggregatorQuery): List<TorznabItem> = coroutineScope {
            query.titles.map { title ->
                async { runCatching { torznab.search(title, query.type) }.getOrDefault(emptyList()) }
            }.awaitAll().flatten()
        }
    }

    /** Обёртка над открытым источником: опрос названий (при необходимости — только первого). */
    private fun wrap(source: TorrentSearchSource, allTitles: Boolean = true): TorrentProvider =
        object : TorrentProvider {
            override val name: String = source.name

            override suspend fun fetch(query: AggregatorQuery): List<TorznabItem> = coroutineScope {
                val queries = (if (allTitles) query.titles else query.titles.take(1))
                    .filter { source.accepts(it) }
                queries.map { title ->
                    async { runCatching { source.search(title, query.year, query.type) }.getOrDefault(emptyList()) }
                }.awaitAll().flatten()
            }
        }

    private fun enriched(items: Map<String, TorznabItem>, trackers: List<String>): List<TorznabItem> =
        runCatching {
            items.values.map { MagnetTrackers.enrich(it, trackers) }.sortedWith(ORDER)
        }.getOrElse { failure ->
            // Сортировка/обогащение не должны ронять открытие карточки: логируем и отдаём список как есть.
            ErrorLogManager.log("torznab", "Ошибка обогащения/сортировки источников", failure)
            items.values.toList()
        }

    private fun merge(map: MutableMap<String, TorznabItem>, item: TorznabItem) {
        if (item.magnetUrl == null && item.link == null && item.infoHash.isNullOrBlank() &&
            item.enclosureUrl == null && item.guid == null
        ) {
            return
        }
        val key = dedupeKey(item)
        val existing = map[key]
        if (existing == null || (item.seeders ?: 0) > (existing.seeders ?: 0)) map[key] = item
    }

    private fun dedupeKey(item: TorznabItem): String {
        item.infoHash?.takeIf { it.isNotBlank() }?.let { return "h:${it.lowercase()}" }
        item.magnetUrl?.let { magnet ->
            INFO_HASH.find(magnet)?.let { return "h:${it.groupValues[1].lowercase()}" }
        }
        return "t:${item.title.lowercase()}|${item.sizeBytes ?: 0}"
    }

    private fun freshCache(key: String): List<TorznabItem>? {
        val entry = cache[key] ?: return null
        if (System.currentTimeMillis() - entry.at > CACHE_TTL_MS) {
            cache.remove(key)
            return null
        }
        return entry.items
    }

    private fun cacheKey(query: AggregatorQuery): String = listOf(
        query.type.name,
        query.imdbId.orEmpty(),
        query.titles.joinToString("|").lowercase(),
        query.year?.toString().orEmpty(),
        query.season?.toString().orEmpty(),
        query.episode?.toString().orEmpty(),
    ).joinToString("#")

    private class CacheEntry(val at: Long, val items: List<TorznabItem>)

    private companion object {
        const val SOURCE_TIMEOUT_MS = 3_500L
        const val CACHE_TTL_MS = 10L * 60 * 1000

        // Все числовые ключи сравнения приводим к Long, чтобы компаратор никогда
        // не сравнивал разнотипные Number (Int против Long) — иначе ClassCastException.
        val ORDER: Comparator<TorznabItem> = compareByDescending<TorznabItem> { (it.seeders ?: 0).toLong() }
            .thenByDescending { (it.sizeBytes ?: 0L).toLong() }

        val INFO_HASH = Regex("xt=urn:btih:([A-Fa-f0-9]{40}|[A-Za-z2-7]{32})", RegexOption.IGNORE_CASE)
    }
}
