package com.topikvideo.app.data.settings

import com.topikvideo.app.BuildConfig

/** Плеер, которым по умолчанию открывается поток. */
enum class PlayerType {
    /** Спрашивать каждый раз при первом запуске видео. */
    ASK,

    /** Встроенный Media3 ExoPlayer. */
    EXOPLAYER,

    /** Внешний Vimu Player (app.vimu.media) через Intent.ACTION_VIEW. */
    VIMU,

    /** Just (Video) Player (com.brouken.player). */
    JUST_PLAYER,

    /** MX Player. */
    MX_PLAYER,

    /** VLC for Android. */
    VLC,
    ;

    /** Внешний плеер (запускается отдельным приложением через Intent). */
    val isExternal: Boolean get() = this != ASK && this != EXOPLAYER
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

/** Вид меню настроек: современные вкладки или классическое двухпанельное меню. */
enum class ButtonStyle {
    /** Современный: три верхние вкладки и карточки-секции. */
    MODERN,

    /** Классическое меню в стиле BSPlayer: две панели, дерево разделов слева. */
    CLASSIC,
}

/** Скин оверлея встроенного плеера. */
enum class PlayerSkin {
    /** Современный: прозрачный заголовок и полупрозрачные круглые кнопки. */
    MODERN,

    /** Ретро BS.Player: голубая глянцевая консоль управления. */
    RETRO,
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
    val preferredPlayer: PlayerType = PlayerType.ASK,
    val torrentEngine: TorrentEngineType = TorrentEngineType.EXTERNAL,
    val torrServerUrl: String = DEFAULT_TORRSERVER_URL,
    /** Порт/параметры встроенного торрент-движка (локальный HTTP-сервер). */
    val builtinEnginePort: String = DEFAULT_BUILTIN_PORT,
    val torrentSearchMode: TorrentSearchMode = TorrentSearchMode.BUILTIN,
    val interfaceMode: InterfaceMode = InterfaceMode.PERFORMANCE,
    /** Масштаб интерфейса в процентах (100 — как есть). */
    val uiScalePercent: Int = DEFAULT_UI_SCALE,
    /** Язык интерфейса и запросов TMDB. */
    val uiLanguage: AppLanguage = AppLanguage.DEFAULT,
    /** Язык звуковых дорожек по умолчанию (ключ из Languages.audioOptions). */
    val audioLanguage: String = Languages.AUTO,
    /** Страна по IP (ISO 3166-1 alpha-2), пусто — ещё не определена. */
    val regionCountry: String = "",
    /** Автоматический запуск следующей серии по окончании текущей. */
    val autoplayNextEpisode: Boolean = true,
    /** Ссылка на APK Vimu Player для установки в обход Play Store (пусто — открыть Play Store). */
    val vimuApkUrl: String = "",
    /** Подключённые внешние JS-парсеры онлайн-источников (.m3u8 / .mp4). */
    val jsParsers: List<JsParserConfig> = emptyList(),
    /** Визуальный стиль основных кнопок интерфейса. */
    val buttonStyle: ButtonStyle = ButtonStyle.MODERN,
    /** Скин оверлея встроенного плеера. */
    val playerSkin: PlayerSkin = PlayerSkin.MODERN,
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

        /** Порт встроенного движка по умолчанию (локальный HTTP-сервер). */
        const val DEFAULT_BUILTIN_PORT = "8090"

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
