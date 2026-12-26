package com.topikvideo.app.data.media

import com.topikvideo.app.data.playback.TorrentFileProbe
import com.topikvideo.app.data.release.AudioReleaseFilter
import com.topikvideo.app.data.release.ReleaseGrouper
import com.topikvideo.app.data.release.ReleaseMatcher
import com.topikvideo.app.data.release.ReleaseRequest
import com.topikvideo.app.data.resultOf
import com.topikvideo.app.data.settings.AppSettings
import com.topikvideo.app.data.settings.Languages
import com.topikvideo.app.data.tmdb.TmdbDataSource
import com.topikvideo.app.data.torznab.BuiltinTorrentSearchClient
import com.topikvideo.app.data.torznab.SearchOutcome
import com.topikvideo.app.data.torznab.TorznabClient
import com.topikvideo.app.data.torznab.TorznabItem
import com.topikvideo.app.domain.model.EpisodeRef
import com.topikvideo.app.domain.model.MediaDetails
import com.topikvideo.app.domain.model.MediaSummary
import com.topikvideo.app.domain.model.MediaType
import com.topikvideo.app.domain.model.MediaWithReleases
import com.topikvideo.app.domain.model.PagedCatalog
import com.topikvideo.app.domain.model.ReleaseCatalog
import com.topikvideo.app.domain.model.SeasonDetails
import com.topikvideo.app.domain.model.TrendingCatalog
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Найденный каталог раздач и диагностика источников, которые не ответили. */
data class ReleaseSearch(
    val catalog: ReleaseCatalog,
    val diagnostics: List<String> = emptyList(),
) {
    /** Строка для экрана, если раздачи не нашлись из-за ошибок/таймаутов источников. */
    val notice: String?
        get() = diagnostics.takeIf { it.isNotEmpty() && catalog.isEmpty }
            ?.joinToString("; ")
}


/** Единая точка доступа UI к каталогу TMDB и раздачам (автономный поиск или Torznab). */
class MediaRepository(
    private val tmdb: TmdbDataSource,
    private val torznab: TorznabClient,
    private val builtinSearch: BuiltinTorrentSearchClient,
    private val settings: suspend () -> AppSettings,
    private val fileProbe: TorrentFileProbe? = null,
) {

    suspend fun trending(): Result<TrendingCatalog> = resultOf { tmdb.trending() }

    suspend fun fresh(): Result<TrendingCatalog> = resultOf { tmdb.fresh() }

    /** Страница трендов (популярное) для бесконечной прокрутки. */
    suspend fun trendingPage(page: Int): Result<PagedCatalog> = resultOf { tmdb.trendingPage(page) }

    /** Страница новинок для бесконечной прокрутки. */
    suspend fun freshPage(page: Int): Result<PagedCatalog> = resultOf { tmdb.freshPage(page) }

    suspend fun search(query: String): Result<List<MediaSummary>> = resultOf { tmdb.search(query) }

    /**
     * Живые подсказки поиска: результаты /search/multi, отсортированные по точному
     * совпадению названия, затем по популярности.
     */
    suspend fun preview(query: String): Result<List<MediaSummary>> = resultOf {
        tmdb.search(query).sortedWith(previewOrder(query))
    }

    private fun previewOrder(query: String): Comparator<MediaSummary> {
        val needle = query.trim().lowercase()
        return compareByDescending<MediaSummary> {
            it.title.trim().lowercase() == needle || it.originalTitle.trim().lowercase() == needle
        }.thenByDescending { it.popularity }
    }

    suspend fun details(type: MediaType, id: Int): Result<MediaDetails> = resultOf { tmdb.details(type, id) }

    suspend fun season(showId: Int, number: Int): Result<SeasonDetails> =
        resultOf { tmdb.season(showId, number) }

    /**
     * Раздачи для фильма либо для сезона/серии сериала.
     *
     * Для конкретной серии работает каскад:
     * 1) точный запрос «Название S01E02» / «Название 1 сезон 2 серия»;
     * 2) при нехватке вариантов — поиск по сезону и проверка файлов через TorrServer;
     * 3) при пустом результате — повтор по оригинальному названию из TMDB.
     */
    suspend fun releases(
        details: MediaDetails,
        season: Int? = null,
        episode: Int? = null,
    ): Result<ReleaseSearch> = resultOf {
        val summary = details.summary
        val isShow = summary.type == MediaType.TV
        val ruTitle = summary.title.trim()
        val originalTitle = summary.originalTitle.trim()
        val titles = listOf(ruTitle, originalTitle).filter { it.isNotBlank() }.distinct()
        val request = ReleaseRequest(
            titles = titles,
            year = summary.year,
            isShow = isShow,
            season = season,
            episode = episode,
            totalSeasons = details.seasons.size,
        )
        val config = settings()
        val audioCode = Languages.resolveAudioCode(config.audioLanguage, config.uiLanguage)

        suspend fun runQueries(queries: List<String>): SearchOutcome {
            val clean = queries.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            if (clean.isEmpty()) return SearchOutcome(emptyList())
            return if (config.useBuiltinSearch) {
                searchAllBuiltin(clean, summary.type, summary.year)
            } else {
                searchAllTorznab(clean, summary.type)
            }
        }

        fun matched(items: List<TorznabItem>): List<TorznabItem> =
            AudioReleaseFilter.apply(items.filter { ReleaseMatcher.matches(it.title, request) }, audioCode)

        val diagnostics = mutableListOf<String>()
        var items: List<TorznabItem> = emptyList()
        val episodeRef = if (isShow && season != null && episode != null) EpisodeRef(season, episode) else null

        if (episodeRef != null) {
            val s = episodeRef.season
            val e = episodeRef.episode
            val sCode = s.toString().padStart(2, '0')
            val eCode = e.toString().padStart(2, '0')

            // Ступень 1: точный запрос по серии.
            val step1 = runQueries(
                listOf("$ruTitle S${sCode}E${eCode}", "$ruTitle $s сезон $e серия"),
            )
            diagnostics += step1.diagnostics
            items = matched(step1.items)

            // Ступень 2: весь сезон + список файлов через TorrServer.
            if (items.size < 2) {
                val step2 = runQueries(listOf("$ruTitle $s сезон", "$ruTitle S$sCode"))
                diagnostics += step2.diagnostics
                val known = items.mapTo(mutableSetOf()) { it.dedupeKey }
                val fresh = matched(step2.items).filter { it.dedupeKey !in known }
                val verified = verifyEpisodes(fresh, episodeRef)
                items = (items + verified).distinctBy { it.dedupeKey }
            }

            // Ступень 3: повтор по оригинальному названию из TMDB.
            if (items.isEmpty() && originalTitle.isNotBlank() && originalTitle != ruTitle) {
                val step3 = runQueries(
                    listOf(
                        "$originalTitle S${sCode}E${eCode}",
                        "$originalTitle $s сезон $e серия",
                        "$originalTitle $s сезон",
                    ),
                )
                diagnostics += step3.diagnostics
                items = matched(step3.items)
            }
        } else {
            val found = runQueries(titles)
            diagnostics += found.diagnostics
            items = matched(found.items)
        }

        val catalog = ReleaseGrouper.group(
            AudioReleaseFilter.apply(items.distinctBy { it.dedupeKey }, audioCode),
        )
        ReleaseSearch(catalog, diagnostics)
    }

    /**
     * Проверяет сезонные раздачи через TorrServer: оставляет те, где есть файл серии.
     * Если список файлов получить не удалось, раздача сохраняется.
     */
    private suspend fun verifyEpisodes(
        items: List<TorznabItem>,
        episode: EpisodeRef,
    ): List<TorznabItem> {
        val probe = fileProbe ?: return items
        val sorted = items.sortedByDescending { it.seeders ?: 0 }
        val toCheck = sorted.take(MAX_PROBED_RELEASES)
        val rest = sorted.drop(MAX_PROBED_RELEASES)
        val checked = coroutineScope {
            toCheck.map { item ->
                async {
                    val source = item.playbackSource() ?: return@async null
                    if (probe.containsEpisode(source, episode) == false) null else item
                }
            }.awaitAll()
        }
        return checked.filterNotNull() + rest
    }

    suspend fun detailsWithReleases(
        type: MediaType,
        id: Int,
        season: Int? = null,
        episode: Int? = null,
    ): Result<MediaWithReleases> = resultOf {
        val details = tmdb.details(type, id)
        MediaWithReleases(details, releases(details, season, episode).map { it.catalog })
    }

    /** Ищет по русскому и оригинальному названию; ошибка — только если не удались все запросы. */
    private suspend fun searchAllTorznab(queries: List<String>, type: MediaType): SearchOutcome =
        coroutineScope {
            val results = queries.map { query ->
                async { resultOf { torznab.search(query, type) }.map { items -> SearchOutcome(items) } }
            }.awaitAll()
            combineOutcomes(results)
        }

    /** Автономный комбинированный поиск по названию и году через открытые источники. */
    private suspend fun searchAllBuiltin(
        queries: List<String>,
        type: MediaType,
        year: Int?,
    ): SearchOutcome = coroutineScope {
        val results = queries.map { query ->
            async { resultOf { builtinSearch.search(query, type, year) } }
        }.awaitAll()
        combineOutcomes(results)
    }

    /** Объединяет результаты; ошибка — только если не удался ни один запрос. */
    private fun combineOutcomes(results: List<Result<SearchOutcome>>): SearchOutcome {
        if (results.isNotEmpty() && results.all { it.isFailure }) results.first().getOrThrow()
        return SearchOutcome(
            items = results.flatMap { it.getOrNull()?.items.orEmpty() }.distinctBy { it.dedupeKey },
            diagnostics = results.flatMap { result ->
                result.getOrNull()?.diagnostics ?: listOfNotNull(result.exceptionOrNull()?.message)
            },
        )
    }

    private companion object {
        const val MAX_PROBED_RELEASES = 6
    }
}
