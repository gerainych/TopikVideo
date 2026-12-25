package com.topikvideo.app.data.trackers

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** Отдельное DataStore-хранилище кэша трекеров. */
private val Context.trackersDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "topik_trackers",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/**
 * Загружает публичный список трекеров при старте приложения и кэширует его в DataStore.
 *
 * Источник: https://raw.githubusercontent.com/ngosang/trackerslist (хост githubusercontent.com).
 * Если сеть недоступна, используется кэш, а при его отсутствии — встроенный список [DEFAULT_TRACKERS].
 */
class TrackersRepository(
    context: Context,
    private val httpClient: OkHttpClient,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val appContext = context.applicationContext

    /** Поток закэшированных трекеров (для UI и диагностики). */
    val trackers: Flow<List<String>> = appContext.trackersDataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs -> prefs.decodeTrackers() }

    /** Возвращает кэш, а при его отсутствии — встроенный список. Никогда не бросает исключений. */
    suspend fun cachedOrDefaults(): List<String> =
        appContext.trackersDataStore.data.first().decodeTrackers().ifEmpty { DEFAULT_TRACKERS }

    /**
     * Возвращает актуальный список трекеров.
     * Если кэш свежий (моложе [CACHE_TTL_MS]) и [force] = false — сеть не используется.
     */
    suspend fun refreshIfNeeded(force: Boolean = false): List<String> = withContext(Dispatchers.IO) {
        val prefs = appContext.trackersDataStore.data.first()
        val cached = prefs.decodeTrackers()
        val updatedAt = prefs[Keys.UPDATED_AT] ?: 0L
        val age = clock() - updatedAt
        val cacheIsFresh = cached.isNotEmpty() && age in 0 until CACHE_TTL_MS
        if (!force && cacheIsFresh) return@withContext cached

        runCatching { fetchRemote() }.fold(
            onSuccess = { fetched ->
                save(fetched)
                Log.i(TAG, "Список трекеров обновлён: ${fetched.size}")
                fetched
            },
            onFailure = { error ->
                Log.w(TAG, "Не удалось загрузить трекеры, используем кэш", error)
                cached.ifEmpty { DEFAULT_TRACKERS }
            },
        )
    }

    private fun fetchRemote(): List<String> {
        val request = Request.Builder()
            .url(TRACKERS_LIST_URL)
            .header("Accept", "text/plain")
            .header("User-Agent", "TopikVideo/1.0")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            val parsed = body.lineSequence()
                .map { it.trim() }
                .filter { line -> line.isNotEmpty() && TRACKER_SCHEME.containsMatchIn(line) }
                .distinct()
                .take(MAX_TRACKERS)
                .toList()
            if (parsed.isEmpty()) error("Пустой список трекеров")
            return parsed
        }
    }

    private suspend fun save(list: List<String>) {
        val updatedAt = clock()
        appContext.trackersDataStore.edit { prefs ->
            prefs[Keys.TRACKERS] = list.joinToString(separator = "\n")
            prefs[Keys.UPDATED_AT] = updatedAt
        }
    }

    private fun Preferences.decodeTrackers(): List<String> =
        this[Keys.TRACKERS]
            ?.split('\n')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

    private object Keys {
        val TRACKERS = stringPreferencesKey("trackers")
        val UPDATED_AT = longPreferencesKey("updated_at")
    }

    companion object {
        private const val TAG = "TrackersRepository"

        /** Публичный список трекеров (хост githubusercontent.com). */
        const val TRACKERS_LIST_URL =
            "https://raw.githubusercontent.com/ngosang/trackerslist/master/trackers_all.txt"

        private val CACHE_TTL_MS = TimeUnit.HOURS.toMillis(24)
        private const val MAX_TRACKERS = 60
        private val TRACKER_SCHEME = Regex("^(https?|udp|wss?)://", RegexOption.IGNORE_CASE)

        /** Резервный список на случай первого запуска без интернета. */
        val DEFAULT_TRACKERS: List<String> = listOf(
            "udp://tracker.opentrackr.org:1337/announce",
            "udp://open.stealth.si:80/announce",
            "udp://tracker.torrent.eu.org:451/announce",
            "udp://exodus.desync.com:6969/announce",
            "udp://tracker.openbittorrent.com:6969/announce",
            "udp://open.demonii.com:1337/announce",
            "udp://tracker.dler.org:6969/announce",
            "https://tracker2.ctix.cn:443/announce",
            "https://tracker.tamersunion.org:443/announce",
            "http://tracker.openbittorrent.com:80/announce",
        )
    }
}
