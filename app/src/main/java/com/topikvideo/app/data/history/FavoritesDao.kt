package com.topikvideo.app.data.history

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoritesDao {

    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun favorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites WHERE `key` = :key")
    fun observeFavorite(key: String): Flow<FavoriteEntity?>

    @Query("SELECT * FROM favorites WHERE `key` = :key")
    suspend fun findFavorite(key: String): FavoriteEntity?

    @Upsert
    suspend fun upsert(entry: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE `key` = :key")
    suspend fun delete(key: String)

    @Query("SELECT * FROM favorites")
    suspend fun allFavorites(): List<FavoriteEntity>

    @Query("SELECT COUNT(*) FROM favorites")
    suspend fun countFavorites(): Int
}
