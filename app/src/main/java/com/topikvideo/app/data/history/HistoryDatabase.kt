package com.topikvideo.app.data.history

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [WatchHistoryEntity::class, SearchHistoryEntity::class, WatchProgressEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class HistoryDatabase : RoomDatabase() {

    abstract fun historyDao(): HistoryDao

    companion object {
        fun create(context: Context): HistoryDatabase =
            Room.databaseBuilder(context, HistoryDatabase::class.java, "topik_history.db")
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
