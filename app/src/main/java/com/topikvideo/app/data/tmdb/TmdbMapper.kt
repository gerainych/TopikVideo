package com.topikvideo.app.data.tmdb

import com.topikvideo.app.domain.model.Episode
import com.topikvideo.app.domain.model.MediaDetails
import com.topikvideo.app.domain.model.MediaSummary
import com.topikvideo.app.domain.model.MediaType
import com.topikvideo.app.domain.model.SeasonDetails
import com.topikvideo.app.domain.model.SeasonSummary

/** Преобразование DTO TMDB в модели приложения. */
object TmdbMapper {

    private const val POSTER = "w500"
    private const val BACKDROP = "w1280"
    private const val STILL = "w300"

    fun summary(dto: TmdbItemDto, type: MediaType, imageBase: String): MediaSummary = MediaSummary(
        id = dto.id,
        type = type,
        title = firstText(dto.title, dto.name, dto.originalTitle, dto.originalName),
        originalTitle = firstText(dto.originalTitle, dto.originalName, dto.title, dto.name),
        overview = dto.overview.orEmpty(),
        posterUrl = image(imageBase, dto.posterPath, POSTER),
        backdropUrl = image(imageBase, dto.backdropPath, BACKDROP),
        year = year(dto.releaseDate ?: dto.firstAirDate),
        rating = rating(dto.voteAverage),
        popularity = dto.popularity ?: 0.0,
        originalLanguage = dto.originalLanguage,
        genreIds = dto.genreIds,
    )

    fun details(dto: TmdbDetailsDto, type: MediaType, imageBase: String): MediaDetails {
        val item = TmdbItemDto(
            id = dto.id,
            title = dto.title,
            name = dto.name,
            originalTitle = dto.originalTitle,
            originalName = dto.originalName,
            overview = dto.overview,
            posterPath = dto.posterPath,
            backdropPath = dto.backdropPath,
            releaseDate = dto.releaseDate,
            firstAirDate = dto.firstAirDate,
            voteAverage = dto.voteAverage,
            originalLanguage = dto.originalLanguage,
        )
        return MediaDetails(
            summary = summary(item, type, imageBase),
            genres = dto.genres.map { it.name }.filter { it.isNotBlank() },
            runtimeMinutes = (dto.runtime ?: dto.episodeRunTime.firstOrNull())?.takeIf { it > 0 },
            imdbId = dto.imdbId ?: dto.externalIds?.imdbId,
            // Сезон 0 («Спецматериалы») не показываем.
            seasons = dto.seasons.filter { it.seasonNumber > 0 }.map { season ->
                SeasonSummary(
                    number = season.seasonNumber,
                    title = season.name ?: "Сезон ${season.seasonNumber}",
                    episodeCount = season.episodeCount ?: 0,
                    posterUrl = image(imageBase, season.posterPath, POSTER),
                    year = year(season.airDate),
                )
            },
        )
    }

    fun season(dto: TmdbSeasonDto, imageBase: String): SeasonDetails = SeasonDetails(
        number = dto.seasonNumber,
        title = dto.name ?: "Сезон ${dto.seasonNumber}",
        episodes = dto.episodes.map { episode ->
            Episode(
                number = episode.episodeNumber,
                title = episode.name ?: "Серия ${episode.episodeNumber}",
                overview = episode.overview.orEmpty(),
                stillUrl = image(imageBase, episode.stillPath, STILL),
                airDate = episode.airDate,
                rating = rating(episode.voteAverage),
            )
        },
    )

    private fun firstText(vararg values: String?): String =
        values.firstOrNull { !it.isNullOrBlank() }.orEmpty()

    private fun image(imageBase: String, path: String?, size: String): String? {
        val cleanPath = path?.trim()?.takeIf { it.isNotBlank() } ?: return null
        // Гарантируем ровно один слэш между базой, размером и путём (без «//»).
        val base = imageBase.trimEnd('/')
        val suffix = if (cleanPath.startsWith("/")) cleanPath else "/$cleanPath"
        return "$base/$size$suffix"
    }

    private fun year(date: String?): Int? = date?.take(4)?.toIntOrNull()

    private fun rating(value: Double?): Double? = value?.takeIf { it > 0.0 }
}
