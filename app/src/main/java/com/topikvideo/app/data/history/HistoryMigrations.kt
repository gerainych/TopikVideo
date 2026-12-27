package com.topikvideo.app.data.history

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Безопасные миграции истории просмотра и избранного.
 * Используется `CREATE TABLE IF NOT EXISTS` — данные никогда не теряются при обновлении,
 * а недостающие таблицы создаются без удаления уже сохранённых записей.
 */
object HistoryMigrations {

    private const val CREATE_WATCH_HISTORY = """
        CREATE TABLE IF NOT EXISTS `watch_history` (
            `key` TEXT NOT NULL PRIMARY KEY,
            `mediaId` INTEGER,
            `mediaType` TEXT,
            `title` TEXT NOT NULL,
            `posterUrl` TEXT,
            `season` INTEGER,
            `episode` INTEGER,
            `positionMs` INTEGER NOT NULL,
            `durationMs` INTEGER NOT NULL,
            `magnetUri` TEXT,
            `updatedAt` INTEGER NOT NULL
        )
    """

    private const val CREATE_SEARCH_HISTORY = """
        CREATE TABLE IF NOT EXISTS `search_history` (
            `query` TEXT NOT NULL PRIMARY KEY,
            `updatedAt` INTEGER NOT NULL
        )
    """

    private const val CREATE_WATCH_PROGRESS = """
        CREATE TABLE IF NOT EXISTS `watch_progress` (
            `tmdbId` INTEGER NOT NULL,
            `season` INTEGER NOT NULL,
            `episode` INTEGER NOT NULL,
            `positionMs` INTEGER NOT NULL,
            `durationMs` INTEGER NOT NULL,
            `updatedAt` INTEGER NOT NULL,
            PRIMARY KEY(`tmdbId`, `season`, `episode`)
        )
    """

    private const val CREATE_FAVORITES = """
        CREATE TABLE IF NOT EXISTS `favorites` (
            `key` TEXT NOT NULL PRIMARY KEY,
            `mediaId` INTEGER NOT NULL,
            `mediaType` TEXT NOT NULL,
            `title` TEXT NOT NULL,
            `originalTitle` TEXT NOT NULL,
            `overview` TEXT NOT NULL,
            `posterUrl` TEXT,
            `backdropUrl` TEXT,
            `year` INTEGER,
            `rating` REAL,
            `addedAt` INTEGER NOT NULL
        )
    """

    private fun SupportSQLiteDatabase.ensureSchema() {
        execSQL(CREATE_WATCH_HISTORY)
        execSQL(CREATE_SEARCH_HISTORY)
        execSQL(CREATE_WATCH_PROGRESS)
        execSQL(CREATE_FAVORITES)
    }

    /** Старые версии → актуальная схема без потери данных. */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) = db.ensureSchema()
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) = db.ensureSchema()
    }

    val ALL = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
}
