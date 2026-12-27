package com.topikvideo.app.data.tmdb

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * TMDB API v3.
 *
 * Базовый URL (см. [TmdbEndpoints]) всегда заканчивается на «/3/», поэтому все пути
 * ниже записаны БЕЗ ведущего слэша и без «3/». Если добавить ведущий слэш
 * («/movie/now_playing»), Retrofit отбросит /3/ и запрос вернёт 404.
 */
interface TmdbApi {

    @GET("trending/movie/week")
    suspend fun trendingMovies(
        @Query("api_key") apiKey: String,
        @Query("language") language: String = LANGUAGE,
        @Query("page") page: Int = 1,
    ): TmdbPageDto

    @GET("trending/tv/week")
    suspend fun trendingShows(
        @Query("api_key") apiKey: String,
        @Query("language") language: String = LANGUAGE,
        @Query("page") page: Int = 1,
    ): TmdbPageDto

    @GET("movie/now_playing")
    suspend fun nowPlayingMovies(
        @Query("api_key") apiKey: String,
        @Query("language") language: String = LANGUAGE,
        @Query("page") page: Int = 1,
    ): TmdbPageDto

    @GET("tv/on_the_air")
    suspend fun onTheAirShows(
        @Query("api_key") apiKey: String,
        @Query("language") language: String = LANGUAGE,
        @Query("page") page: Int = 1,
    ): TmdbPageDto

    @GET("discover/movie")
    suspend fun discoverMovies(
        @Query("api_key") apiKey: String,
        @Query("with_genres") genres: String,
        @Query("language") language: String = LANGUAGE,
        @Query("page") page: Int = 1,
        @Query("sort_by") sortBy: String = "popularity.desc",
    ): TmdbPageDto

    @GET("discover/tv")
    suspend fun discoverShows(
        @Query("api_key") apiKey: String,
        @Query("with_genres") genres: String,
        @Query("language") language: String = LANGUAGE,
        @Query("page") page: Int = 1,
        @Query("sort_by") sortBy: String = "popularity.desc",
    ): TmdbPageDto

    @GET("search/multi")
    suspend fun searchMulti(
        @Query("api_key") apiKey: String,
        @Query("query") query: String,
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("language") language: String = LANGUAGE,
    ): TmdbPageDto

    @GET("movie/{id}")
    suspend fun movie(
        @Path("id") id: Int,
        @Query("api_key") apiKey: String,
        @Query("language") language: String = LANGUAGE,
    ): TmdbDetailsDto

    @GET("tv/{id}")
    suspend fun show(
        @Path("id") id: Int,
        @Query("api_key") apiKey: String,
        @Query("append_to_response") append: String = "external_ids",
        @Query("language") language: String = LANGUAGE,
    ): TmdbDetailsDto

    @GET("movie/{id}/external_ids")
    suspend fun movieExternalIds(
        @Path("id") id: Int,
        @Query("api_key") apiKey: String,
    ): TmdbExternalIdsDto

    @GET("tv/{id}/external_ids")
    suspend fun showExternalIds(
        @Path("id") id: Int,
        @Query("api_key") apiKey: String,
    ): TmdbExternalIdsDto

    @GET("tv/{id}/season/{season}")
    suspend fun season(
        @Path("id") id: Int,
        @Path("season") season: Int,
        @Query("api_key") apiKey: String,
        @Query("language") language: String = LANGUAGE,
    ): TmdbSeasonDto

    companion object {
        const val LANGUAGE = "ru-RU"
    }
}
