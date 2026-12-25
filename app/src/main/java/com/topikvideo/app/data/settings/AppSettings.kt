package com.topikvideo.app.data.settings

import com.topikvideo.app.BuildConfig

/** Плеер, которым по умолчанию открывается поток. */
enum class PlayerType {
    /** Встроенный Media3 ExoPlayer. */
    EXOPLAYER,

    /** Внешний Vimu Player (app.vimu.media) через Intent.ACTION_VIEW. */
    VIMU,
}

/** Торрент-движок, который отдаёт поток для воспроизведения. */
enum class TorrentEngineType {
    /** Встроенный libtorrent4j + локальный HTTP-сервер (127.0.0.1:8090). */
    INTERNAL,

    /** Внешний TorrServer по HTTP API (по умолчанию http://127.0.0.1:8091). */
    EXTERNAL,
}

/** Режим интерфейса: лёгкий для TV Stick или с визуальными эффектами. */
enum class InterfaceMode {
    PERFORMANCE,
    QUALITY,
}

/** Режим поиска раздач. */
enum class TorrentSearchMode {
    /** Автономный поиск через встроенный клиент (публичные агрегаторы), без внешнего сервера. */
    BUILTIN,

    /** Свой сервер Torznab (Jackett/Prowlarr). */
    TORZNAB,
}

/** Пользовательские настройки приложения (хранятся в DataStore Preferences). */
data class AppSettings(
    val tmdbApiKey: String = DEFAULT_TMDB_API_KEY,
    /** Пусто — стандартный прокси-воркер (см. TmdbEndpoints.DEFAULT_API_BASE). */
    val tmdbApiUrl: String = "",
    /** Пусто — стандартный прокси-воркер (см. TmdbEndpoints.DEFAULT_IMAGE_BASE). */
    val tmdbImageUrl: String = "",
    val torznabUrl: String = "",
    val torznabApiKey: String = "",
    val preferredPlayer: PlayerType = PlayerType.EXOPLAYER,
    val torrentEngine: TorrentEngineType = TorrentEngineType.EXTERNAL,
    val torrServerUrl: String = DEFAULT_TORRSERVER_URL,
    val torrentSearchMode: TorrentSearchMode = TorrentSearchMode.BUILTIN,
    val interfaceMode: InterfaceMode = InterfaceMode.PERFORMANCE,
    /** Масштаб интерфейса в процентах (100 — как есть). */
    val uiScalePercent: Int = DEFAULT_UI_SCALE,
) {
    val isTmdbConfigured: Boolean get() = tmdbApiKey.isNotBlank()

    val isTorznabConfigured: Boolean get() = torznabUrl.isNotBlank()

    val useBuiltinSearch: Boolean
        get() = torrentSearchMode == TorrentSearchMode.BUILTIN || !isTorznabConfigured

    /** Выбран внешний TorrServer вместо встроенного libtorrent4j. */
    val isExternalEngine: Boolean get() = torrentEngine == TorrentEngineType.EXTERNAL

    val isTorrServerConfigured: Boolean get() = torrServerUrl.isNotBlank()

    companion object {
        const val DEFAULT_TORRSERVER_URL = "http://127.0.0.1:8091"

        /** Доступные ступени масштаба интерфейса (в процентах). */
        val UI_SCALE_OPTIONS = listOf(80, 90, 100, 110, 125)

        const val DEFAULT_UI_SCALE = 100

        /** Ближайшее допустимое значение масштаба (защита от мусора в хранилище). */
        fun sanitizeUiScale(percent: Int): Int =
            UI_SCALE_OPTIONS.minByOrNull { kotlin.math.abs(it - percent) } ?: DEFAULT_UI_SCALE

        /** Встроенный ключ TMDB, чтобы каталог и новинки работали сразу после установки. */
        val DEFAULT_TMDB_API_KEY: String = sanitizeTmdbApiKey(BuildConfig.TMDB_API_KEY)

        /** Убирает пробелы, переносы строк и прочие whitespace-символы из TMDB API key. */
        fun sanitizeTmdbApiKey(raw: String): String = raw.filterNot { it.isWhitespace() }
    }
}
