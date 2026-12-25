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

/** Запросы к TMDB с ключом и серверами из настроек. */
class TmdbDataSource(
    private val apiProvider: suspend () -> TmdbApi,
    private val apiKey: suspend () -> String,
    private val imageServer: suspend () -> String,
) {

    suspend fun trending(): TrendingCatalog = call { key, imageBase ->
        val api = apiProvider()
        coroutineScope {
            val movies = async { api.trendingMovies(key).results }
            val shows = async { api.trendingShows(key).results }
            TrendingCatalog(
                movies = movies.await().map { TmdbMapper.summary(it, MediaType.MOVIE, imageBase) },
                shows = shows.await().map { TmdbMapper.summary(it, MediaType.TV, imageBase) },
            )
        }
    }

    /** Страница трендов для бесконечной прокрутки. */
    suspend fun trendingPage(page: Int): PagedCatalog = call { key, imageBase ->
        val api = apiProvider()
        coroutineScope {
            val movies = async { api.trendingMovies(key, page = page) }
            val shows = async { api.trendingShows(key, page = page) }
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
    suspend fun fresh(): TrendingCatalog = call { key, imageBase ->
        val api = apiProvider()
        coroutineScope {
            val movies = async { api.nowPlayingMovies(key).results }
            val shows = async { api.onTheAirShows(key).results }
            TrendingCatalog(
                movies = movies.await().map { TmdbMapper.summary(it, MediaType.MOVIE, imageBase) },
                shows = shows.await().map { TmdbMapper.summary(it, MediaType.TV, imageBase) },
            )
        }
    }

    /** Страница новинок для бесконечной прокрутки. */
    suspend fun freshPage(page: Int): PagedCatalog = call { key, imageBase ->
        val api = apiProvider()
        coroutineScope {
            val movies = async { api.nowPlayingMovies(key, page = page) }
            val shows = async { api.onTheAirShows(key, page = page) }
            val moviePage = movies.await()
            val showPage = shows.await()
            PagedCatalog(
                movies = moviePage.results.map { TmdbMapper.summary(it, MediaType.MOVIE, imageBase) },
                shows = showPage.results.map { TmdbMapper.summary(it, MediaType.TV, imageBase) },
                hasMore = page < maxOf(moviePage.totalPages, showPage.totalPages, page),
            )
        }
    }

    /** Поиск фильмов и сериалов; персоны из выдачи отбрасываются. */
    suspend fun search(query: String): List<MediaSummary> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        return call { key, imageBase ->
            apiProvider().searchMulti(key, trimmed).results.mapNotNull { item ->
                when (item.mediaType) {
                    "movie" -> TmdbMapper.summary(item, MediaType.MOVIE, imageBase)
                    "tv" -> TmdbMapper.summary(item, MediaType.TV, imageBase)
                    else -> null
                }
            }
        }
    }

    suspend fun details(type: MediaType, id: Int): MediaDetails = call { key, imageBase ->
        val api = apiProvider()
        val dto = if (type == MediaType.MOVIE) api.movie(id, key) else api.show(id, key)
        TmdbMapper.details(dto, type, imageBase)
    }

    suspend fun season(showId: Int, number: Int): SeasonDetails = call { key, imageBase ->
        TmdbMapper.season(apiProvider().season(showId, number, key), imageBase)
    }

    private suspend fun <T> call(block: suspend (String, String) -> T): T {
        // API-ключ больше не обязателен: авторизацию (Bearer) подставляет прокси-воркер.
        val key = com.topikvideo.app.data.settings.AppSettings.sanitizeTmdbApiKey(apiKey())
        val imageBase = TmdbEndpoints.imageBase(imageServer())
        return try {
            block(key, imageBase)
        } catch (error: HttpException) {
            val retrofitResponse = error.response()
            val raw = retrofitResponse?.raw()
            // Полный дамп реально отправленного запроса: метод+URL, заголовки запроса,
            // заголовки ответа сервера (см. TmdbDiagnostics.describe).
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
