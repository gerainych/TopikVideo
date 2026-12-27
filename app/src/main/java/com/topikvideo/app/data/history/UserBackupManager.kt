package com.topikvideo.app.data.history

import android.content.Context
import android.util.Log
import com.topikvideo.app.domain.model.MediaType
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Лёгкий JSON-бэкап истории просмотра (с тайм-кодами) и избранного в filesDir/user_backup.json.
 * Пишется при каждом изменении; если после обновления таблицы Room пусты, а файл существует —
 * записи автоматически восстанавливаются.
 */
class UserBackupManager(private val context: Context) {

    private val file = File(context.filesDir, FILE_NAME)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun restoreIfNeeded(history: HistoryRepository, favorites: FavoritesRepository) {
        if (!file.exists()) return
        if (!history.isWatchEmpty() || !favorites.isEmpty()) return
        runCatching {
            val backup = json.decodeFromString(BackupData.serializer(), file.readText())
            history.restoreWatch(backup.watch.map { it.toEntity() })
            history.restoreProgress(backup.progress.map { it.toEntity() })
            favorites.restore(backup.favorites.map { it.toEntity() })
        }.onFailure { Log.e(TAG, "Не удалось восстановить бэкап", it) }
    }

    fun write(
        watch: List<WatchHistoryEntity>,
        progress: List<WatchProgressEntity>,
        favorites: List<FavoriteEntity>,
    ) {
        runCatching {
            val data = BackupData(
                watch = watch.map(WatchBackup::from),
                progress = progress.map(ProgressBackup::from),
                favorites = favorites.map(FavoriteBackup::from),
            )
            val temp = File(context.filesDir, "$FILE_NAME.tmp")
            temp.writeText(json.encodeToString(BackupData.serializer(), data))
            if (file.exists()) file.delete()
            temp.renameTo(file)
        }.onFailure { Log.e(TAG, "Не удалось сохранить бэкап", it) }
    }

    private companion object {
        const val TAG = "UserBackupManager"
        const val FILE_NAME = "user_backup.json"
    }
}

@Serializable
private data class BackupData(
    val version: Int = 1,
    val watch: List<WatchBackup> = emptyList(),
    val progress: List<ProgressBackup> = emptyList(),
    val favorites: List<FavoriteBackup> = emptyList(),
)

@Serializable
private data class WatchBackup(
    val key: String,
    val mediaId: Int?,
    val mediaType: MediaType?,
    val title: String,
    val posterUrl: String?,
    val season: Int?,
    val episode: Int?,
    val positionMs: Long,
    val durationMs: Long,
    val magnetUri: String?,
    val updatedAt: Long,
) {
    fun toEntity() = WatchHistoryEntity(
        key, mediaId, mediaType, title, posterUrl, season, episode, positionMs, durationMs, magnetUri, updatedAt,
    )

    companion object {
        fun from(e: WatchHistoryEntity) = WatchBackup(
            e.key, e.mediaId, e.mediaType, e.title, e.posterUrl, e.season, e.episode,
            e.positionMs, e.durationMs, e.magnetUri, e.updatedAt,
        )
    }
}

@Serializable
private data class ProgressBackup(
    val tmdbId: Int,
    val season: Int,
    val episode: Int,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
) {
    fun toEntity() = WatchProgressEntity(tmdbId, season, episode, positionMs, durationMs, updatedAt)

    companion object {
        fun from(e: WatchProgressEntity) =
            ProgressBackup(e.tmdbId, e.season, e.episode, e.positionMs, e.durationMs, e.updatedAt)
    }
}

@Serializable
private data class FavoriteBackup(
    val key: String,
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
    fun toEntity() = FavoriteEntity(
        key, mediaId, mediaType, title, originalTitle, overview, posterUrl, backdropUrl, year, rating, addedAt,
    )

    companion object {
        fun from(e: FavoriteEntity) = FavoriteBackup(
            e.key, e.mediaId, e.mediaType, e.title, e.originalTitle, e.overview,
            e.posterUrl, e.backdropUrl, e.year, e.rating, e.addedAt,
        )
    }
}
