package com.topikvideo.app.data.playback

import android.util.Base64
import com.topikvideo.app.data.DataError
import com.topikvideo.app.data.resultOf
import com.topikvideo.app.data.settings.AppSettings
import com.topikvideo.app.di.LocalAddress
import com.topikvideo.app.domain.model.EpisodeRef
import com.topikvideo.app.stream.MimeTypes
import com.topikvideo.app.torrent.EpisodeFilePicker
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/**
 * Клиент внешнего TorrServer (HTTP API, по умолчанию http://127.0.0.1:8091).
 *
 * Заменяет встроенный libtorrent4j на уже запущенный TorrServer:
 * - [echo] — проверка доступности сервера (GET /echo);
 * - [addMagnet] / [addTorrentFile] — добавление раздачи (POST /torrents, action=add, save_to_db=true);
 * - [resolveStream] — метаданные (POST /torrents, action=get), выбор видеофайла и ссылка
 *   /stream?link=<hash>&index=<id>&play;
 * - [remove] — очистка раздачи (POST /torrents, action=drop + action=rem).
 *
 * Если сервер не отвечает, методы возвращают [DataError.ExternalTorrServerUnavailable]
 * с адресом вида «127.0.0.1:8091».
 */
class ExternalTorrServerClient(
    private val httpClient: OkHttpClient,
    private val localHttpClient: OkHttpClient = httpClient,
    private val baseUrlProvider: suspend () -> String,
    private val json: Json,
) {

    /** Готовый к воспроизведению поток от внешнего сервера. */
    data class ExternalStream(val url: String, val hash: String, val fileName: String)

    private data class RemoteFile(val index: Int, val path: String, val size: Long)

    /** Проверка доступности сервера (GET /echo). [url] — адрес, введённый в настройках. */
    suspend fun echo(url: String): Result<Unit> = withContext(Dispatchers.IO) {
        resultOf {
            val base = normalize(url)
            execute(Request.Builder().url("$base/echo").get().build(), base).use { response ->
                if (!response.isSuccessful) throw DataError.ExternalTorrServerUnavailable(base)
            }
        }
    }

    /** Добавляет magnet-ссылку: POST /torrents {"action":"add","link":…,"title":…,"save_to_db":true}. */
    suspend fun addMagnet(magnet: String, title: String? = null): Result<String> = withContext(Dispatchers.IO) {
        resultOf {
            addBody(
                buildJsonObject {
                    put("action", "add")
                    put("link", magnet.trim())
                    title?.takeIf { it.isNotBlank() }?.let { put("title", it) }
                    put("save_to_db", true)
                },
            )
        }
    }

    /** Добавляет .torrent из файла (base64-поле data) с тем же телом action=add. */
    suspend fun addTorrentFile(file: File, title: String? = null): Result<String> = withContext(Dispatchers.IO) {
        resultOf {
            val encoded = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
            addBody(
                buildJsonObject {
                    put("action", "add")
                    put("data", encoded)
                    title?.takeIf { it.isNotBlank() }?.let { put("title", it) }
                    put("save_to_db", true)
                },
            )
        }
    }

    /**
     * Дожидается метаданных, выбирает нужный видеофайл и собирает прямую ссылку на стриминг.
     * Для серии берётся файл по [episode], иначе — самый большой видеофайл раздачи.
     */
    suspend fun resolveStream(hash: String, episode: EpisodeRef? = null): Result<ExternalStream> =
        withContext(Dispatchers.IO) {
            resultOf {
                val base = baseUrl()
                val deadline = System.currentTimeMillis() + METADATA_TIMEOUT_MS
                var files = emptyList<RemoteFile>()
                while (System.currentTimeMillis() < deadline) {
                    files = fetchFiles(base, hash)
                    if (files.isNotEmpty()) break
                    delay(POLL_INTERVAL_MS)
                }
                if (files.isEmpty()) {
                    throw DataError.ExternalTorrServer("раздача не отдала список файлов — проверьте, что magnet добавлен и есть сеть")
                }
                val index = pickFileIndex(files, episode)
                    ?: throw DataError.ExternalTorrServer("в раздаче нет видеофайлов")
                ExternalStream(
                    url = streamUrl(base, hash, index),
                    hash = hash,
                    fileName = files.first { it.index == index }.path.substringAfterLast('/').substringAfterLast('\\'),
                )
            }
        }

    /**
     * Возвращает пути файлов раздачи через TorrServer (опрос метаданных до [timeoutMs]).
     * Пустой список — метаданные не появились вовремя.
     */
    suspend fun listFilePaths(hash: String, timeoutMs: Long = PROBE_TIMEOUT_MS): Result<List<String>> =
        withContext(Dispatchers.IO) {
            resultOf {
                val base = baseUrl()
                val deadline = System.currentTimeMillis() + timeoutMs
                var paths: List<String> = emptyList()
                while (true) {
                    val files = fetchFiles(base, hash)
                    if (files.isNotEmpty()) {
                        paths = files.map { it.path }
                        break
                    }
                    if (System.currentTimeMillis() >= deadline) break
                    delay(POLL_INTERVAL_MS)
                }
                paths
            }
        }

    /** Полностью очищает раздачу в памяти TorrServer: сначала drop (остановка), затем rem (удаление). */
    suspend fun remove(hash: String): Result<Unit> = withContext(Dispatchers.IO) {
        resultOf {
            val base = baseUrl()
            postAction(base, "drop", hash)
            postAction(base, "rem", hash)
        }
    }

    // ---------------------------------------------------------------- internals

    private suspend fun addBody(body: JsonObject): String {
        val base = baseUrl()
        val request = Request.Builder()
            .url("$base/torrents")
            .post(body.toString().toRequestBody(JSON_MEDIA))
            .build()
        execute(request, base).use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw DataError.ExternalTorrServer("не удалось добавить раздачу (HTTP ${response.code})")
            }
            return extractHash(text) ?: throw DataError.ExternalTorrServer("сервер не вернул hash раздачи")
        }
    }

    /** Метаданные раздачи: POST /torrents {"action":"get","hash":…}. */
    private fun fetchFiles(base: String, hash: String): List<RemoteFile> {
        val body = buildJsonObject {
            put("action", "get")
            put("hash", hash)
        }
        val request = Request.Builder()
            .url("$base/torrents")
            .post(body.toString().toRequestBody(JSON_MEDIA))
            .build()
        execute(request, base).use { response ->
            if (!response.isSuccessful) {
                throw DataError.ExternalTorrServer("не удалось получить метаданные раздачи (HTTP ${response.code})")
            }
            return parseFiles(response.body?.string().orEmpty())
        }
    }

    private fun postAction(base: String, action: String, hash: String) {
        val body = buildJsonObject {
            put("action", action)
            put("hash", hash)
        }
        val request = Request.Builder()
            .url("$base/torrents")
            .post(body.toString().toRequestBody(JSON_MEDIA))
            .build()
        execute(request, base).use { response ->
            if (!response.isSuccessful) {
                throw DataError.ExternalTorrServer("не удалось очистить раздачу ($action, HTTP ${response.code})")
            }
        }
    }

    /** Сетевые сбои (connection refused, timeout) превращаем в понятную ошибку с адресом. */
    private fun execute(request: Request, base: String): Response = try {
        clientFor(base).newCall(request).execute()
    } catch (error: IOException) {
        throw DataError.ExternalTorrServerUnavailable(base)
    }

    /** Локальный TorrServer — через HTTP/1.1 без retry и Expect; удалённый — обычный клиент. */
    private fun clientFor(base: String): OkHttpClient =
        if (LocalAddress.isLocalUrl(base)) localHttpClient else httpClient

    private fun extractHash(text: String): String? {
        val root = runCatching { json.parseToJsonElement(text) }.getOrNull() ?: return null
        val obj = when (root) {
            is JsonArray -> root.firstOrNull() as? JsonObject
            is JsonObject -> root
            else -> null
        }
        return (obj?.get("hash") as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
    }

    /** TorrServer отдаёт файлы как file_stats (статус) или files (метаданные) — поддерживаем оба. */
    private fun parseFiles(text: String): List<RemoteFile> {
        val root = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return emptyList()
        val array = (root["file_stats"] as? JsonArray) ?: (root["files"] as? JsonArray) ?: return emptyList()
        return array.mapIndexedNotNull { fallbackIndex, element ->
            val obj = element as? JsonObject ?: return@mapIndexedNotNull null
            val path = (obj["path"] as? JsonPrimitive)?.content ?: return@mapIndexedNotNull null
            val index = (obj["id"] as? JsonPrimitive)?.content?.toIntOrNull() ?: fallbackIndex
            val size = (obj["length"] as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L
            RemoteFile(index, path, size)
        }
    }

    private fun pickFileIndex(files: List<RemoteFile>, episode: EpisodeRef?): Int? {
        val videos = files
            .filter { MimeTypes.isVideo(it.path) }
            .map { EpisodeFilePicker.VideoFile(it.index, it.path, it.size) }
        return EpisodeFilePicker.pick(videos, episode).takeIf { it >= 0 }
    }

    private fun streamUrl(base: String, hash: String, index: Int): String =
        "$base/stream?link=$hash&index=$index&play"

    private suspend fun baseUrl(): String = normalize(baseUrlProvider())

    private fun normalize(url: String): String {
        val trimmed = url.trim().trimEnd('/')
        return trimmed.ifBlank { AppSettings.DEFAULT_TORRSERVER_URL }
    }

    private companion object {
        val JSON_MEDIA = "application/json".toMediaType()
        const val METADATA_TIMEOUT_MS = 60_000L
        const val PROBE_TIMEOUT_MS = 12_000L
        const val POLL_INTERVAL_MS = 700L
    }
}
