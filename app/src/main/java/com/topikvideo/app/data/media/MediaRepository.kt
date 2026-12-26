package com.topikvideo.app.data.media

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

    /** Раздачи для фильма либо для сезона/серии сериала. */
    suspend fun releases(
        details: MediaDetails,
        season: Int? = null,
        episode: Int? = null,
    ): Result<ReleaseSearch> = resultOf {
        val summary = details.summary
        val request = ReleaseRequest(
            titles = listOf(summary.title, summary.originalTitle).filter { it.isNotBlank() }.distinct(),
            year = summary.year,
            isShow = summary.type == MediaType.TV,
            season = season,
            episode = episode,
            totalSeasons = details.seasons.size,
        )
        val config = settings()
        val found = if (config.useBuiltinSearch) {
            searchAllBuiltin(request.titles, summary.type, summary.year)
        } else {
            searchAllTorznab(request.titles, summary.type)
        }
        // Строгая фильтрация озвучки по выбранному языку (регион BY — только русский/белорусский).
        val audioCode = Languages.resolveAudioCode(config.audioLanguage, config.uiLanguage)
        val matched = found.items.filter { ReleaseMatcher.matches(it.title, request) }
        val catalog = ReleaseGrouper.group(AudioReleaseFilter.apply(matched, audioCode))
        ReleaseSearch(catalog, found.diagnostics)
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
}
