package com.topikvideo.app.ui.home

import android.content.Context
import android.util.Log
import com.topikvideo.app.di.NetworkModule
import com.topikvideo.app.domain.model.MediaSummary
import com.topikvideo.app.domain.model.MediaType
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/**
 * Локальный кэш последнего успешного ответа каталога.
 *
 * Нужен для мгновенной отрисовки главного экрана на слабых ТВ: при обрыве сети
 * интерфейс показывает сохранённые данные, а не пустой экран с ошибкой.
 */
object HomeCatalogCache {

    private const val TAG = "HomeCatalogCache"
    private const val FILE_NAME = "home_catalog.json"

    fun load(context: Context): HomeCatalog? = runCatching {
        val file = file(context)
        if (!file.exists()) return null
        val cached = NetworkModule.json.decodeFromString<CachedCatalog>(file.readText())
        cached.toHomeCatalog()
    }.onFailure { Log.w(TAG, "Не удалось прочитать кэш каталога", it) }.getOrNull()

    fun save(context: Context, catalog: HomeCatalog) = runCatching {
        val data = CachedCatalog(
            newMovies = catalog.newMovies.map { it.toCached() },
            newShows = catalog.newShows.map { it.toCached() },
            popular = catalog.popular.map { it.toCached() },
            freshHasMore = catalog.freshHasMore,
            popularHasMore = catalog.popularHasMore,
        )
        file(context).writeText(NetworkModule.json.encodeToString(data))
    }.onFailure { Log.w(TAG, "Не удалось сохранить кэш каталога", it) }

    private fun file(context: Context) = File(context.filesDir, FILE_NAME)
}

@Serializable
private data class CachedCatalog(
    val newMovies: List<CachedMedia> = emptyList(),
    val newShows: List<CachedMedia> = emptyList(),
    val popular: List<CachedMedia> = emptyList(),
    val freshHasMore: Boolean = false,
    val popularHasMore: Boolean = false,
) {
    fun toHomeCatalog() = HomeCatalog(
        loading = false,
        error = null,
        newMovies = newMovies.map { it.toMedia() },
        newShows = newShows.map { it.toMedia() },
        popular = popular.map { it.toMedia() },
        freshHasMore = freshHasMore,
        popularHasMore = popularHasMore,
    )
}

@Serializable
private data class CachedMedia(
    val id: Int,
    val type: String,
    val title: String,
    val originalTitle: String,
    val overview: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val year: Int?,
    val rating: Double?,
    val genreIds: List<Int> = emptyList(),
)

private fun MediaSummary.toCached() = CachedMedia(
    id = id,
    type = type.name,
    title = title,
    originalTitle = originalTitle,
    overview = overview,
    posterUrl = posterUrl,
    backdropUrl = backdropUrl,
    year = year,
    rating = rating,
    genreIds = genreIds,
)

private fun CachedMedia.toMedia() = MediaSummary(
    id = id,
    type = MediaType.entries.firstOrNull { it.name == type } ?: MediaType.MOVIE,
    title = title,
    originalTitle = originalTitle,
    overview = overview,
    posterUrl = posterUrl,
    backdropUrl = backdropUrl,
    year = year,
    rating = rating,
    genreIds = genreIds,
)
