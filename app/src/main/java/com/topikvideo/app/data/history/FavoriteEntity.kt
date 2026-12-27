package com.topikvideo.app.data.history

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.topikvideo.app.domain.model.MediaSummary
import com.topikvideo.app.domain.model.MediaType

/** Избранный фильм или сериал (значок «закладка» на карточке). */
@Entity(tableName = "favorites")
data class FavoriteEntity(
    /** «MOVIE:id» или «TV:id». */
    @PrimaryKey val key: String,
    val mediaId: Int,
    val mediaType: MediaType,
    val title: String,
    val originalTitle: String,
    val overview: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val year: Int?,
    val rating: Double?,
    val addedAt: Long,
) {
    fun toSummary() = MediaSummary(
        id = mediaId,
        type = mediaType,
        title = title,
        originalTitle = originalTitle,
        overview = overview,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        year = year,
        rating = rating,
    )

    companion object {
        fun from(summary: MediaSummary, addedAt: Long) = FavoriteEntity(
            key = WatchHistoryEntity.mediaKey(summary.type, summary.id),
            mediaId = summary.id,
            mediaType = summary.type,
            title = summary.title,
            originalTitle = summary.originalTitle,
            overview = summary.overview,
            posterUrl = summary.posterUrl,
            backdropUrl = summary.backdropUrl,
            year = summary.year,
            rating = summary.rating,
            addedAt = addedAt,
        )
    }
}
