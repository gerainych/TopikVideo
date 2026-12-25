package com.topikvideo.app.di

import android.content.Context
import android.util.Log
import com.topikvideo.app.data.playback.ExternalTorrServerClient
import com.topikvideo.app.data.playback.ReadyStream
import com.topikvideo.app.data.playback.StreamRegistry
import com.topikvideo.app.service.TorrentForegroundService
import com.topikvideo.app.stream.FileStreamSource
import com.topikvideo.app.stream.LocalStreamServer
import com.topikvideo.app.stream.StreamDescriptor
import com.topikvideo.app.torrent.TorrentEngineManager
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Жизненный цикл потоков воспроизведения. Встроенный движок создаётся только из
 * [ensureInternalStreaming]; пока он не нужен, libtorrent4j не загружается.
 */
class PlaybackSessions(
    private val scope: CoroutineScope,
    private val engine: Lazy<TorrentEngineManager>,
    private val server: LocalStreamServer,
    private val streams: StreamRegistry,
    private val torrServer: ExternalTorrServerClient,
    private val temporaryDirs: List<File>,
) {
    /** info-hash'и раздач, активных на TorrServer (для очистки при выходе). */
    private val externalHashes = ConcurrentHashMap.newKeySet<String>()

    /** Запускает локальный HTTP-сервер и libtorrent4j. */
    suspend fun ensureInternalStreaming(): TorrentEngineManager = withContext(Dispatchers.IO) {
        if (!server.isRunning) server.start()
        engine.value.also { it.start().getOrThrow() }
    }

    /** Регистрирует основной файл готового торрента в локальном HTTP-сервере. */
    fun registerStream(descriptor: StreamDescriptor) {
        runCatching {
            val source = FileStreamSource(
                file = descriptor.file,
                mimeType = descriptor.mimeType,
                declaredLength = descriptor.length,
            )
            val url = server.register(source, descriptor.id)
            streams.put(descriptor.id, ReadyStream(url, descriptor.displayName))
            Log.i(TAG, "Поток доступен: ${descriptor.displayName} → $url")
        }.onFailure { error -> Log.w(TAG, "Не удалось зарегистрировать поток", error) }
    }

    /** Останавливает торрент и снимает его поток; скачанные файлы остаются. */
    fun releaseStream(infoHash: String) {
        if (engine.isInitialized()) engine.value.remove(infoHash)
        server.unregister(infoHash)
        streams.remove(infoHash)
    }

    fun trackExternalStream(hash: String) {
        externalHashes.add(hash)
    }

    fun releaseExternalStream(hash: String) {
        externalHashes.remove(hash)
        scope.launch { torrServer.remove(hash) }
    }

    /** Плеер закрыт: останавливает сервис (если запускался) и чистит раздачи TorrServer. */
    fun endPlayback(context: Context) {
        TorrentForegroundService.stop(context)
        scope.launch { removeExternalStreams() }
    }

    /** Полное завершение сеанса: раздачи, сервер, движок и временные файлы. */
    suspend fun shutdown() {
        removeExternalStreams()
        if (engine.isInitialized()) {
            engine.value.activeInfoHashes().forEach(::releaseStream)
            server.stop()
            engine.value.shutdown()
        }
        temporaryDirs.forEach(::clearDirectory)
        Log.i(TAG, "Сеанс просмотра завершён, временный кэш очищен")
    }

    private suspend fun removeExternalStreams() {
        externalHashes.toList().forEach { hash ->
            if (externalHashes.remove(hash)) torrServer.remove(hash)
        }
    }

    private fun clearDirectory(directory: File) {
        runCatching { directory.listFiles()?.forEach { it.deleteRecursively() } }
            .onFailure { error -> Log.w(TAG, "Не удалось очистить кэш: ${directory.absolutePath}", error) }
    }

    private companion object {
        const val TAG = "PlaybackSessions"
    }
}
