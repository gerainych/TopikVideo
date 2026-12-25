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
    val tmdbApiUrl: String = DEFAULT_TMDB_API_URL,
    val tmdbImageUrl: String = DEFAULT_TMDB_IMAGE_URL,
    val torznabUrl: String = "",
    val torznabApiKey: String = "",
    val preferredPlayer: PlayerType = PlayerType.EXOPLAYER,
    val torrentEngine: TorrentEngineType = TorrentEngineType.EXTERNAL,
    val torrServerUrl: String = DEFAULT_TORRSERVER_URL,
    val torrentSearchMode: TorrentSearchMode = TorrentSearchMode.BUILTIN,
    val interfaceMode: InterfaceMode = InterfaceMode.PERFORMANCE,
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

        /** Встроенный ключ TMDB, чтобы каталог и новинки работали сразу после установки. */
        val DEFAULT_TMDB_API_KEY: String = sanitizeTmdbApiKey(BuildConfig.TMDB_API_KEY)

        /** Убирает пробелы, переносы строк и прочие whitespace-символы из TMDB API key. */
        fun sanitizeTmdbApiKey(raw: String): String = raw.filterNot { it.isWhitespace() }

        /** Сервер TMDB API по умолчанию: прокси-воркер Cloudflare. */
        const val DEFAULT_TMDB_API_URL = "https://round-mouse-5b42.gerainych.workers.dev/"

        /** Сервер картинок TMDB по умолчанию: прокси-воркер Cloudflare. */
        const val DEFAULT_TMDB_IMAGE_URL = "https://round-mouse-5b42.gerainych.workers.dev"
    }
}
