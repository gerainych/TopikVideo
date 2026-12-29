package com.topikvideo.app.torrent

import android.content.Context
import android.os.Build
import android.util.Log
import com.topikvideo.app.data.update.GitHubProxy
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Встроенный торрент-движок из чистого бинарника TorrServer.
 *
 * Если локальный сервер на `127.0.0.1:8091` не отвечает, бинарник скачивается через
 * прокси-воркер в `filesDir/torrserver_bin`, получает права на выполнение
 * ([File.setExecutable]) и запускается в фоне на порту 8091 ([ProcessBuilder]).
 * Готовность подтверждается запросом `/echo` — поток отдаётся в ExoPlayer только после
 * этого, что устраняет `UnrecognizedInputFormatException`.
 */
object TorrServerBinaryManager {

    private const val TAG = "TorrServerBinary"
    private const val BINARY_NAME = "torrserver_bin"
    private const val PORT = 8091
    private const val READY_TIMEOUT_MS = 30_000L
    private const val POLL_INTERVAL_MS = 500L

    private val lock = Mutex()

    @Volatile
    private var process: Process? = null

    /** Гарантирует запущенный TorrServer на 127.0.0.1:8091 (скачивает и стартует при необходимости). */
    suspend fun ensureRunning(context: Context, client: OkHttpClient): Result<Unit> = lock.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                if (isAlive(client)) return@runCatching
                val binary = ensureBinary(context, client)
                binary.setExecutable(true, false)
                startProcess(binary)
                if (!waitUntilReady(client)) {
                    throw IllegalStateException("TorrServer не запустился на 127.0.0.1:$PORT")
                }
            }
        }
    }

    /** Скачивает бинарник TorrServer под архитектуру устройства (arm64 / arm7). */
    private suspend fun ensureBinary(context: Context, client: OkHttpClient): File {
        val file = File(context.filesDir, BINARY_NAME)
        if (file.exists() && file.length() > 0L) return file
        val abi = if (Build.SUPPORTED_ABIS.any { it.contains("arm64", true) }) "arm64" else "arm7"
        val url = GitHubProxy.download(
            "https://github.com/YouROK/TorrServer/releases/latest/download/TorrServer-android-$abi",
        )
        Log.i(TAG, "Загрузка бинарника TorrServer: $url")
        val request = Request.Builder().url(url).header("User-Agent", "TopikVideo").get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Бинарник не скачан (HTTP ${response.code})")
            val body = response.body ?: throw IOException("Пустой ответ при загрузке бинарника")
            file.outputStream().use { out -> body.byteStream().copyTo(out) }
        }
        return file
    }

    /** Запускает бинарник на порту 8091 и читает его вывод в фоне, чтобы буфер не переполнялся. */
    private fun startProcess(binary: File) {
        process?.takeIf { it.isAlive }?.destroy()
        val started = ProcessBuilder(binary.absolutePath, "-p", PORT.toString())
            .directory(binary.parentFile)
            .redirectErrorStream(true)
            .start()
        process = started
        Thread {
            runCatching { started.inputStream.bufferedReader().forEachLine { Log.d(TAG, it) } }
        }.apply { isDaemon = true }.start()
        Log.i(TAG, "TorrServer-бинарник запущен")
    }

    private suspend fun waitUntilReady(client: OkHttpClient): Boolean {
        val deadline = System.currentTimeMillis() + READY_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            if (isAlive(client)) return true
            delay(POLL_INTERVAL_MS)
        }
        return false
    }

    /** GET /echo: сервер поднялся и готов принимать раздачи. */
    private fun isAlive(client: OkHttpClient): Boolean = runCatching {
        val request = Request.Builder().url("http://127.0.0.1:$PORT/echo").get().build()
        client.newCall(request).execute().use { it.isSuccessful }
    }.getOrDefault(false)

    /** Останавливает запущенный бинарник (например, при завершении сеанса). */
    fun stop() {
        runCatching { process?.takeIf { it.isAlive }?.destroy() }
        process = null
    }
}
