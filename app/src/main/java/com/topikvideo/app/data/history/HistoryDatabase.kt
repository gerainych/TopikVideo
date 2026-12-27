package com.topikvideo.app.data.history

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [WatchHistoryEntity::class, SearchHistoryEntity::class, WatchProgressEntity::class, FavoriteEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class HistoryDatabase : RoomDatabase() {

    abstract fun historyDao(): HistoryDao

    abstract fun favoritesDao(): FavoritesDao

    companion object {
        fun create(context: Context): HistoryDatabase =
            Room.databaseBuilder(context, HistoryDatabase::class.java, "topik_history.db")
                // Безопасные миграции: история просмотра и избранное сохраняются при обновлениях.
                .addMigrations(*HistoryMigrations.ALL)
                .build()
    }
}
