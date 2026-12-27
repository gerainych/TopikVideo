package com.topikvideo.app.data.tmdb

import com.topikvideo.app.data.DataError
import com.topikvideo.app.domain.model.MediaDetails
import com.topikvideo.app.domain.model.MediaSummary
import com.topikvideo.app.domain.model.MediaType
import com.topikvideo.app.domain.model.PagedCatalog
import com.topikvideo.app.domain.model.SeasonDetails
import com.topikvideo.app.domain.model.TrendingCatalog
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import retrofit2.HttpException

/** Запросы к TMDB с ключом, серверами и языком из настроек. */
class TmdbDataSource(
    private val apiProvider: suspend () -> TmdbApi,
    private val apiKey: suspend () -> String,
    private val imageServer: suspend () -> String,
    private val language: suspend () -> String,
) {

    suspend fun trending(): TrendingCatalog = call { key, imageBase, lang ->
        val api = apiProvider()
        coroutineScope {
            val movies = async { api.trendingMovies(key, language = lang).results }
            val shows = async { api.trendingShows(key, language = lang).results }
            TrendingCatalog(
                movies = movies.await().map { TmdbMapper.summary(it, MediaType.MOVIE, imageBase) },
                shows = shows.await().map { TmdbMapper.summary(it, MediaType.TV, imageBase) },
            )
        }
    }

    /** Страница трендов для бесконечной прокрутки. */
    suspend fun trendingPage(page: Int): PagedCatalog = call { key, imageBase, lang ->
        val api = apiProvider()
        coroutineScope {
            val movies = async { api.trendingMovies(key, language = lang, page = page) }
            val shows = async { api.trendingShows(key, language = lang, page = page) }
            val moviePage = movies.await()
            val showPage = shows.await()
            PagedCatalog(
                movies = moviePage.results.map { TmdbMapper.summary(it, MediaType.MOVIE, imageBase) },
                shows = showPage.results.map { TmdbMapper.summary(it, MediaType.TV, imageBase) },
                hasMore = page < maxOf(moviePage.totalPages, showPage.totalPages, page),
            )
        }
    }

    /** Свежие релизы: фильмы в прокате и выходящие сейчас сериалы. */
    suspend fun fresh(): TrendingCatalog = call { key, imageBase, lang ->
        val api = apiProvider()
        coroutineScope {
            val movies = async { api.nowPlayingMovies(key, language = lang).results }
            val shows = async { api.onTheAirShows(key, language = lang).results }
            TrendingCatalog(
                movies = movies.await().map { TmdbMapper.summary(it, MediaType.MOVIE, imageBase) },
                shows = shows.await().map { TmdbMapper.summary(it, MediaType.TV, imageBase) },
            )
        }
    }

    /** Страница новинок для бесконечной прокрутки. */
    suspend fun freshPage(page: Int): PagedCatalog = call { key, imageBase, lang ->
        val api = apiProvider()
        coroutineScope {
            val movies = async { api.nowPlayingMovies(key, language = lang, page = page) }
            val shows = async { api.onTheAirShows(key, language = lang, page = page) }
            val moviePage = movies.await()
            val showPage = shows.await()
            PagedCatalog(
                movies = moviePage.results.map { TmdbMapper.summary(it, MediaType.MOVIE, imageBase) },
                shows = showPage.results.map { TmdbMapper.summary(it, MediaType.TV, imageBase) },
                hasMore = page < maxOf(moviePage.totalPages, showPage.totalPages, page),
            )
        }
    }

    /** Каталог жанра (TMDB /discover) для фильтра главного экрана. */
    suspend fun discoverPage(type: MediaType, genreId: Int, page: Int = 1): PagedCatalog =
        call { key, imageBase, lang ->
            val api = apiProvider()
            val genres = genreId.toString()
            if (type == MediaType.MOVIE) {
                val result = api.discoverMovies(key, genres, language = lang, page = page)
                PagedCatalog(
                    movies = result.results.map { TmdbMapper.summary(it, MediaType.MOVIE, imageBase) },
                    shows = emptyList(),
                    hasMore = page < maxOf(result.totalPages, page),
                )
            } else {
                val result = api.discoverShows(key, genres, language = lang, page = page)
                PagedCatalog(
                    movies = emptyList(),
                    shows = result.results.map { TmdbMapper.summary(it, MediaType.TV, imageBase) },
                    hasMore = page < maxOf(result.totalPages, page),
                )
            }
        }

    /** Поиск фильмов и сериалов; персоны из выдачи отбрасываются. */
    suspend fun search(query: String): List<MediaSummary> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        return call { key, imageBase, lang ->
            apiProvider().searchMulti(key, trimmed, language = lang).results.mapNotNull { item ->
                when (item.mediaType) {
                    "movie" -> TmdbMapper.summary(item, MediaType.MOVIE, imageBase)
                    "tv" -> TmdbMapper.summary(item, MediaType.TV, imageBase)
                    else -> null
                }
            }
        }
    }

    suspend fun details(type: MediaType, id: Int): MediaDetails = call { key, imageBase, lang ->
        val api = apiProvider()
        // Детали и external_ids запрашиваются параллельно: imdb_id нужен всем модулям
        // поиска источников (JacRed, Rutor, NNM-Club, Torznab, внешние JS-парсеры).
        coroutineScope {
            val details = async {
                if (type == MediaType.MOVIE) api.movie(id, key, language = lang)
                else api.show(id, key, language = lang)
            }
            val externalIds = async {
                runCatching { externalImdbId(api, type, id, key) }.getOrNull()
            }
            val mapped = TmdbMapper.details(details.await(), type, imageBase)
            val imdb = externalIds.await() ?: mapped.imdbId
            if (imdb != null && imdb != mapped.imdbId) mapped.copy(imdbId = imdb) else mapped
        }
    }

    /** imdb_id через /movie/{id}/external_ids или /tv/{id}/external_ids. */
    private suspend fun externalImdbId(api: TmdbApi, type: MediaType, id: Int, key: String): String? {
        val dto = if (type == MediaType.MOVIE) api.movieExternalIds(id, key)
        else api.showExternalIds(id, key)
        return dto.imdbId?.takeIf { it.startsWith("tt") }
    }

    suspend fun season(showId: Int, number: Int): SeasonDetails = call { key, imageBase, lang ->
        TmdbMapper.season(apiProvider().season(showId, number, key, language = lang), imageBase)
    }

    private suspend fun <T> call(block: suspend (String, String, String) -> T): T {
        // API-ключ больше не обязателен: авторизацию (Bearer) подставляет прокси-воркер.
        val key = com.topikvideo.app.data.settings.AppSettings.sanitizeTmdbApiKey(apiKey())
        val imageBase = TmdbEndpoints.imageBase(imageServer())
        val lang = runCatching { language() }.getOrDefault(TmdbApi.LANGUAGE)
        return try {
            block(key, imageBase, lang)
        } catch (error: HttpException) {
            val retrofitResponse = error.response()
            val raw = retrofitResponse?.raw()
            val dump = raw?.let { TmdbDiagnostics.describe(it.request, it) }
                ?: "Дамп недоступен\nHTTP: ${error.code()}"
            val body = runCatching { retrofitResponse?.errorBody()?.string() }.getOrNull()
            throw DataError.TmdbError(
                buildString {
                    appendLine(dump)
                    appendLine("Тело ответа: ${body ?: error.message().orEmpty()}")
                },
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw DataError.TmdbError(
                "URL: неизвестен\nHTTP: 0\n${error.message ?: error.javaClass.simpleName}",
            )
        }
    }
}
