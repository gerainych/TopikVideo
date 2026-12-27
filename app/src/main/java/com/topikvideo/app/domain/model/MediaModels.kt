package com.topikvideo.app.domain.model

enum class MediaType { MOVIE, TV }

/** Карточка каталога (тренды и поиск). */
data class MediaSummary(
    val id: Int,
    val type: MediaType,
    val title: String,
    val originalTitle: String,
    val overview: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val year: Int?,
    val rating: Double?,
    /** Популярность TMDB — для сортировки живых подсказок поиска. */
    val popularity: Double = 0.0,
    /** Оригинальный язык TMDB (ISO 639-1) — резерв для предупреждения о языке. */
    val originalLanguage: String? = null,
    /** Идентификаторы жанров TMDB — для фильтра главного экрана. */
    val genreIds: List<Int> = emptyList(),
)

data class TrendingCatalog(
    val movies: List<MediaSummary>,
    val shows: List<MediaSummary>,
)

/** Страница каталога с признаком наличия следующих страниц (для бесконечной прокрутки). */
data class PagedCatalog(
    val movies: List<MediaSummary>,
    val shows: List<MediaSummary>,
    val hasMore: Boolean,
)

/** Подробная информация о фильме или сериале. */
data class MediaDetails(
    val summary: MediaSummary,
    val genres: List<String>,
    val runtimeMinutes: Int?,
    val imdbId: String?,
    /** Пусто для фильмов. */
    val seasons: List<SeasonSummary>,
)

data class SeasonSummary(
    val number: Int,
    val title: String,
    val episodeCount: Int,
    val posterUrl: String?,
    val year: Int?,
)

data class SeasonDetails(
    val number: Int,
    val title: String,
    val episodes: List<Episode>,
)

data class Episode(
    val number: Int,
    val title: String,
    val overview: String,
    val stillUrl: String?,
    val airDate: String?,
    val rating: Double?,
)
