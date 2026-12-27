package com.topikvideo.app.data.media

import com.topikvideo.app.data.release.ReleaseGrouper
import com.topikvideo.app.data.release.ReleaseMatcher
import com.topikvideo.app.data.release.ReleaseRequest
import com.topikvideo.app.data.resultOf
import com.topikvideo.app.data.settings.AppSettings
import com.topikvideo.app.data.tmdb.TmdbDataSource
import com.topikvideo.app.data.torznab.AggregatorQuery
import com.topikvideo.app.data.torznab.SourceAggregator
import com.topikvideo.app.data.torznab.TorznabClient
import com.topikvideo.app.domain.model.MediaDetails
import com.topikvideo.app.domain.model.MediaSummary
import com.topikvideo.app.domain.model.MediaType
import com.topikvideo.app.domain.model.MediaWithReleases
import com.topikvideo.app.domain.model.PagedCatalog
import com.topikvideo.app.domain.model.ReleaseCatalog
import com.topikvideo.app.domain.model.SeasonDetails
import com.topikvideo.app.domain.model.TrendingCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.map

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
    private val aggregator: SourceAggregator,
    private val settings: suspend () -> AppSettings,
) {

    suspend fun trending(): Result<TrendingCatalog> = resultOf { tmdb.trending() }

    suspend fun fresh(): Result<TrendingCatalog> = resultOf { tmdb.fresh() }

    /** Страница трендов (популярное) для бесконечной прокрутки. */
    suspend fun trendingPage(page: Int): Result<PagedCatalog> = resultOf { tmdb.trendingPage(page) }

    /** Страница новинок для бесконечной прокрутки. */
    suspend fun freshPage(page: Int): Result<PagedCatalog> = resultOf { tmdb.freshPage(page) }

    /** Каталог выбранного жанра TMDB (/discover) для фильтра главного экрана. */
    suspend fun discoverPage(type: MediaType, genreId: Int, page: Int = 1): Result<PagedCatalog> =
        resultOf { tmdb.discoverPage(type, genreId, page) }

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
     * Потоковый поиск раздач для фильма либо сезона/серии сериала.
     *
     * Возвращает [Flow]: как только первый источник пришёл с результатами — снимок списка
     * сразу отдаётся в UI, ответы остальных дописываются фоном. Поиск идёт по русскому и
     * оригинальному названиям, imdb_id и году, без языковых и региональных фильтров.
     */
    fun releaseStream(
        details: MediaDetails,
        season: Int? = null,
        episode: Int? = null,
    ): Flow<ReleaseSearch> = flow {
        val summary = details.summary
        val request = ReleaseRequest(
            titles = listOf(summary.title, summary.originalTitle).filter { it.isNotBlank() }.distinct(),
            year = summary.year,
            isShow = summary.type == MediaType.TV,
            season = season,
            episode = episode,
            totalSeasons = details.seasons.size,
        )
        val query = AggregatorQuery(
            titles = request.titles,
            year = summary.year,
            type = summary.type,
            imdbId = details.imdbId,
            season = season,
            episode = episode,
        )
        val stream = aggregator.stream(query).map { found ->
            ReleaseSearch(
                catalog = ReleaseGrouper.group(found.items.filter { ReleaseMatcher.matches(it.title, request) }),
                diagnostics = found.diagnostics,
            )
        }
        emitAll(stream)
    }

    /** Раздачи для фильма либо для сезона/серии сериала (последний снимок потока). */
    suspend fun releases(
        details: MediaDetails,
        season: Int? = null,
        episode: Int? = null,
    ): Result<ReleaseSearch> = resultOf { releaseStream(details, season, episode).last() }

    suspend fun detailsWithReleases(
        type: MediaType,
        id: Int,
        season: Int? = null,
        episode: Int? = null,
    ): Result<MediaWithReleases> = resultOf {
        val details = tmdb.details(type, id)
        MediaWithReleases(details, releases(details, season, episode).map { it.catalog })
    }
}
