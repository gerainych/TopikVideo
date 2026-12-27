package com.topikvideo.app.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** Единое хранилище настроек приложения. */
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "topik_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/**
 * Репозиторий настроек поверх DataStore Preferences.
 *
 * Хранит: TMDB API Key и серверы TMDB, режим и параметры поиска раздач,
 * движок стриминга и плеер по умолчанию.
 * Все изменения атомарны, поток [settings] обновляется автоматически.
 */
class SettingsRepository(context: Context) {

    private val appContext = context.applicationContext

    val settings: Flow<AppSettings> = appContext.settingsDataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs -> prefs.toAppSettings() }

    suspend fun updateTmdbApiKey(value: String) {
        val normalized = AppSettings.sanitizeTmdbApiKey(value)
        edit { prefs -> prefs[Keys.TMDB_API_KEY] = normalized }
    }

    suspend fun updateTmdbApiUrl(value: String) {
        val normalized = value.trim()
        edit { prefs -> prefs[Keys.TMDB_API_URL] = normalized }
    }

    suspend fun updateTmdbImageUrl(value: String) {
        val normalized = value.trim()
        edit { prefs -> prefs[Keys.TMDB_IMAGE_URL] = normalized }
    }

    suspend fun updateTorznabUrl(value: String) {
        val normalized = value.trim()
        edit { prefs -> prefs[Keys.TORZNAB_URL] = normalized }
    }

    suspend fun updateTorznabApiKey(value: String) {
        val normalized = value.trim()
        edit { prefs -> prefs[Keys.TORZNAB_API_KEY] = normalized }
    }

    suspend fun setPreferredPlayer(player: PlayerType) {
        edit { prefs -> prefs[Keys.PREFERRED_PLAYER] = player.name }
    }

    suspend fun setTorrentEngine(engine: TorrentEngineType) {
        edit { prefs -> prefs[Keys.TORRENT_ENGINE] = engine.name }
    }

    suspend fun updateTorrServerUrl(value: String) {
        edit { prefs -> prefs[Keys.TORRSERVER_URL] = value.trim() }
    }

    /** Порт/параметры встроенного торрент-движка. */
    suspend fun setBuiltinEnginePort(value: String) {
        edit { prefs -> prefs[Keys.BUILTIN_ENGINE_PORT] = value.trim() }
    }

    suspend fun setInterfaceMode(mode: InterfaceMode) {
        edit { prefs -> prefs[Keys.INTERFACE_MODE] = mode.name }
    }

    suspend fun setTorrentSearchMode(mode: TorrentSearchMode) {
        edit { prefs -> prefs[Keys.TORRENT_SEARCH_MODE] = mode.name }
    }

    /** Масштаб интерфейса в процентах; применяется мгновенно. */
    suspend fun setUiScale(percent: Int) {
        edit { prefs -> prefs[Keys.UI_SCALE_PERCENT] = AppSettings.sanitizeUiScale(percent) }
    }

    /** Язык интерфейса и запросов TMDB. */
    suspend fun setUiLanguage(language: AppLanguage) {
        edit { prefs -> prefs[Keys.UI_LANGUAGE] = language.code }
    }

    /** Язык звуковых дорожек по умолчанию (ключ из Languages.audioOptions). */
    suspend fun setAudioLanguage(key: String) {
        edit { prefs -> prefs[Keys.AUDIO_LANGUAGE] = key }
    }

    /** Страна по IP, определённая фоном при старте. */
    suspend fun setRegionCountry(code: String) {
        edit { prefs -> prefs[Keys.REGION_COUNTRY] = code.trim().uppercase() }
    }

    /** Автозапуск следующей серии. */
    suspend fun setAutoplayNextEpisode(enabled: Boolean) {
        edit { prefs -> prefs[Keys.AUTOPLAY_NEXT] = enabled }
    }

    /** Ссылка на APK Vimu Player (пусто — открывать Play Store). */
    suspend fun setVimuApkUrl(value: String) {
        edit { prefs -> prefs[Keys.VIMU_APK_URL] = value.trim() }
    }

    /** Сохраняет список внешних JS-парсеров целиком. */
    suspend fun updateJsParsers(parsers: List<JsParserConfig>) {
        edit { prefs -> prefs[Keys.JS_PARSERS] = JsParsersCodec.encode(parsers) }
    }

    /** Визуальный стиль кнопок; применяется мгновенно. */
    suspend fun setButtonStyle(style: ButtonStyle) {
        edit { prefs -> prefs[Keys.BUTTON_STYLE] = style.name }
    }

    /** Скин оверлея встроенного плеера. */
    suspend fun setPlayerSkin(skin: PlayerSkin) {
        edit { prefs -> prefs[Keys.PLAYER_SKIN] = skin.name }
    }

    /** Сохраняет все текстовые поля одним атомарным изменением. */
    suspend fun updateTextSettings(
        tmdbApiKey: String,
        tmdbApiUrl: String,
        tmdbImageUrl: String,
        torznabUrl: String,
        torznabApiKey: String,
        torrServerUrl: String,
    ) {
        edit { prefs ->
            prefs[Keys.TMDB_API_KEY] = AppSettings.sanitizeTmdbApiKey(tmdbApiKey)
            prefs[Keys.TMDB_API_URL] = tmdbApiUrl.trim()
            prefs[Keys.TMDB_IMAGE_URL] = tmdbImageUrl.trim()
            prefs[Keys.TORZNAB_URL] = torznabUrl.trim()
            prefs[Keys.TORZNAB_API_KEY] = torznabApiKey.trim()
            prefs[Keys.TORRSERVER_URL] = torrServerUrl.trim()
        }
    }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        appContext.settingsDataStore.edit { prefs -> block(prefs) }
    }

    private fun Preferences.toAppSettings(): AppSettings = AppSettings(
        // Пустой или ещё не сохранённый ключ заменяется встроенным ключом по умолчанию.
        tmdbApiKey = AppSettings.sanitizeTmdbApiKey(this[Keys.TMDB_API_KEY].orEmpty())
            .takeIf { it.isNotBlank() }
            ?: AppSettings.DEFAULT_TMDB_API_KEY,
        tmdbApiUrl = cleanServer(this[Keys.TMDB_API_URL]),
        tmdbImageUrl = cleanServer(this[Keys.TMDB_IMAGE_URL]),
        torznabUrl = this[Keys.TORZNAB_URL].orEmpty(),
        torznabApiKey = this[Keys.TORZNAB_API_KEY].orEmpty(),
        preferredPlayer = parsePlayer(this[Keys.PREFERRED_PLAYER]),
        torrentEngine = parseEngine(this[Keys.TORRENT_ENGINE]),
        torrServerUrl = this[Keys.TORRSERVER_URL]
            ?.takeIf { it.isNotBlank() }
            ?: AppSettings.DEFAULT_TORRSERVER_URL,
        builtinEnginePort = this[Keys.BUILTIN_ENGINE_PORT]
            ?.takeIf { it.isNotBlank() }
            ?: AppSettings.DEFAULT_BUILTIN_PORT,
        torrentSearchMode = parseSearchMode(this[Keys.TORRENT_SEARCH_MODE]),
        interfaceMode = InterfaceMode.entries.firstOrNull { it.name == this[Keys.INTERFACE_MODE] }
            ?: InterfaceMode.PERFORMANCE,
        uiScalePercent = AppSettings.sanitizeUiScale(
            this[Keys.UI_SCALE_PERCENT] ?: AppSettings.DEFAULT_UI_SCALE,
        ),
        uiLanguage = AppLanguage.fromCode(this[Keys.UI_LANGUAGE]),
        regionCountry = this[Keys.REGION_COUNTRY].orEmpty().trim().uppercase(),
        audioLanguage = Languages.sanitizeAudioKey(
            this[Keys.AUDIO_LANGUAGE],
            this[Keys.REGION_COUNTRY].orEmpty().trim().uppercase(),
        ),
        autoplayNextEpisode = this[Keys.AUTOPLAY_NEXT] ?: true,
        vimuApkUrl = this[Keys.VIMU_APK_URL].orEmpty(),
        jsParsers = JsParsersCodec.decode(this[Keys.JS_PARSERS]),
        buttonStyle = ButtonStyle.entries.firstOrNull { it.name == this[Keys.BUTTON_STYLE] }
            ?: ButtonStyle.MODERN,
        playerSkin = PlayerSkin.entries.firstOrNull { it.name == this[Keys.PLAYER_SKIN] }
            ?: PlayerSkin.MODERN,
    )

    private fun parsePlayer(raw: String?): PlayerType =
        PlayerType.entries.firstOrNull { it.name == raw } ?: PlayerType.ASK

    private fun parseEngine(raw: String?): TorrentEngineType =
        TorrentEngineType.entries.firstOrNull { it.name == raw } ?: TorrentEngineType.EXTERNAL

    private fun parseSearchMode(raw: String?): TorrentSearchMode =
        TorrentSearchMode.entries.firstOrNull { it.name == raw } ?: TorrentSearchMode.BUILTIN

    /**
     * Пустое значение — стандартный прокси-воркер (решается в TmdbEndpoints).
     * Старый сохранённый адрес воркера по умолчанию тоже считаем пустым, чтобы
     * поле в UI оставалось пустым с подсказкой.
     */
    private fun cleanServer(raw: String?): String {
        val value = raw.orEmpty().trim()
        return if (value.trimEnd('/') == LEGACY_PROXY_SERVER) "" else value
    }

    private companion object {
        const val LEGACY_PROXY_SERVER = "https://round-mouse-5b42.gerainych.workers.dev"
    }

    private object Keys {
        val TMDB_API_KEY = stringPreferencesKey("tmdb_api_key")
        val TMDB_API_URL = stringPreferencesKey("tmdb_api_url")
        val TMDB_IMAGE_URL = stringPreferencesKey("tmdb_image_url")
        val TORZNAB_URL = stringPreferencesKey("torznab_url")
        val TORZNAB_API_KEY = stringPreferencesKey("torznab_api_key")
        val PREFERRED_PLAYER = stringPreferencesKey("preferred_player")
        val TORRENT_ENGINE = stringPreferencesKey("torrent_engine")
        val TORRSERVER_URL = stringPreferencesKey("torrserver_url")
        val BUILTIN_ENGINE_PORT = stringPreferencesKey("builtin_engine_port")
        val TORRENT_SEARCH_MODE = stringPreferencesKey("torrent_search_mode")
        val INTERFACE_MODE = stringPreferencesKey("interface_mode")
        val UI_SCALE_PERCENT = intPreferencesKey("ui_scale_percent")
        val UI_LANGUAGE = stringPreferencesKey("ui_language")
        val AUDIO_LANGUAGE = stringPreferencesKey("audio_language")
        val REGION_COUNTRY = stringPreferencesKey("region_country")
        val AUTOPLAY_NEXT = booleanPreferencesKey("autoplay_next")
        val VIMU_APK_URL = stringPreferencesKey("vimu_apk_url")
        val JS_PARSERS = stringPreferencesKey("js_parsers")
        val BUTTON_STYLE = stringPreferencesKey("button_style")
        val PLAYER_SKIN = stringPreferencesKey("player_skin")
    }
}
