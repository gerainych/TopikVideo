package com.topikvideo.app.stream

import android.util.Log
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Легковесный HTTP-сервер для локальной раздачи видео.
 *
 * - Слушает только loopback `127.0.0.1`; порт по умолчанию 8090,
 *   при занятости — первый свободный из диапазона [FALLBACK_PORT_RANGE].
 * - Поддерживает GET/HEAD и заголовок `Range` (206 Partial Content / 416).
 * - Один поток на соединение (кэширующий пул), соединение закрывается после ответа.
 */
class LocalStreamServer(
    private val preferredPort: Int = DEFAULT_PORT,
    private val fallbackRange: IntRange = FALLBACK_PORT_RANGE,
) {
    private val sources = ConcurrentHashMap<String, StreamSource>()
    private val running = AtomicBoolean(false)

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var acceptThread: Thread? = null

    @Volatile
    private var workers: ExecutorService? = null

    /** Фактический порт или -1, если сервер не запущен. */
    val port: Int get() = serverSocket?.localPort ?: -1

    val isRunning: Boolean get() = running.get()

    val baseUrl: String get() = "http://$HOST:$port"

    /** Запускает сервер и возвращает фактический порт. Повторный вызов безопасен. */
    @Synchronized
    fun start(): Int {
        if (running.get()) return port
        val socket = bindFirstAvailable()
        val executor = Executors.newCachedThreadPool { runnable ->
            Thread(runnable, "topik-http-worker").apply { isDaemon = true }
        }
        serverSocket = socket
        workers = executor
        running.set(true)
        acceptThread = Thread({ acceptLoop(socket, executor) }, "topik-http-accept").apply {
            isDaemon = true
            start()
        }
        return socket.localPort
    }

    @Synchronized
    fun stop() {
        if (!running.getAndSet(false)) return
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptThread?.interrupt()
        acceptThread = null
        workers?.shutdownNow()
        workers = null
        sources.values.forEach { source -> runCatching { source.close() } }
        sources.clear()
    }

    /**
     * Регистрирует источник и возвращает URL вида `http://127.0.0.1:8090/stream/<id>`.
     * [id] можно задать явно (например, info-hash торрента).
     */
    fun register(source: StreamSource, id: String = UUID.randomUUID().toString().replace("-", "")): String {
        check(running.get()) { "LocalStreamServer не запущен" }
        sources[id] = source
        return "$baseUrl$STREAM_PREFIX$id"
    }

    fun unregister(id: String) {
        sources.remove(id)?.let { source -> runCatching { source.close() } }
    }

    fun hasSource(id: String): Boolean = sources.containsKey(id)

    // ---------------------------------------------------------------- sockets

    private fun bindFirstAvailable(): ServerSocket {
        // Порт 8091 зарезервирован под внешний TorrServer и в автоподборе не участвует.
        val candidates = listOf(preferredPort) +
            fallbackRange.filter { it != preferredPort && it != TORRSERVER_PORT }
        var lastError: IOException? = null
        val loopback = InetAddress.getByName(HOST)
        for (candidate in candidates) {
            val socket = ServerSocket()
            try {
                socket.reuseAddress = true
                socket.bind(InetSocketAddress(loopback, candidate), BACKLOG)
                return socket
            } catch (error: IOException) {
                lastError = error
                runCatching { socket.close() }
            }
        }
        throw IOException("Нет свободного порта: предпочтительный $preferredPort, диапазон $fallbackRange", lastError)
    }

    private fun acceptLoop(socket: ServerSocket, executor: ExecutorService) {
        while (running.get() && !socket.isClosed) {
            val client = try {
                socket.accept()
            } catch (error: IOException) {
                if (running.get()) continue else break
            }
            try {
                executor.execute { handleClient(client) }
            } catch (_: Exception) {
                runCatching { client.close() }
            }
        }
    }

    private fun handleClient(client: Socket) {
        try {
            client.use { socket ->
                socket.soTimeout = CLIENT_TIMEOUT_MS
                val input = BufferedInputStream(socket.getInputStream())
                val output = BufferedOutputStream(socket.getOutputStream())
                val writer = HttpResponseWriter(output)
                val request = HttpRequestReader.read(input)
                when {
                    request == null -> writer.writeSimple(400, "Bad Request")
                    request.method == "GET" || request.method == "HEAD" -> serve(request, writer)
                    else -> writer.writeSimple(405, "Method Not Allowed", "Allow: GET, HEAD")
                }
            }
        } catch (error: IOException) {
            // Обрыв соединения клиентом (перемотка, закрытие плеера) — штатная ситуация.
            if (running.get()) Log.d(TAG, "Соединение закрыто: ${error.message}")
        } catch (error: Exception) {
            Log.w(TAG, "Ошибка обработки запроса", error)
        }
    }

    // ---------------------------------------------------------------- serving

    private fun serve(request: HttpRequest, writer: HttpResponseWriter) {
        val source = streamIdFromPath(request.path)?.let { sources[it] }
        if (source == null) {
            writer.writeSimple(404, "Not Found")
            return
        }
        val totalLength = source.length
        if (totalLength <= 0L) {
            // Файл ещё не создан/не готов — плеер повторит запрос.
            writer.writeSimple(503, "Service Unavailable", "Retry-After: 1")
            return
        }

        val status: String
        val start: Long
        val endInclusive: Long
        val contentRange: String?
        when (val parsed = HttpRangeParser.parse(request.header("range"), totalLength)) {
            is HttpRangeParser.Result.Unsatisfiable -> {
                writer.writeSimple(416, "Range Not Satisfiable", "Content-Range: bytes */$totalLength")
                return
            }
            HttpRangeParser.Result.Full -> {
                status = "200 OK"
                start = 0L
                endInclusive = totalLength - 1L
                contentRange = null
            }
            is HttpRangeParser.Result.Partial -> {
                status = "206 Partial Content"
                start = parsed.range.start
                endInclusive = parsed.range.endInclusive
                contentRange = "bytes $start-$endInclusive/$totalLength"
            }
        }

        val contentLength = endInclusive - start + 1L
        writer.writeStreamResponse(
            status = status,
            mimeType = source.mimeType,
            contentLength = contentLength,
            contentRange = contentRange,
            sendBody = request.method != "HEAD",
            openBody = { source.openRange(start, contentLength) },
        )
    }

    private fun streamIdFromPath(path: String): String? {
        val clean = path.substringBefore('?')
        if (!clean.startsWith(STREAM_PREFIX)) return null
        val id = clean.removePrefix(STREAM_PREFIX)
        return id.takeIf { it.isNotEmpty() && '/' !in it }
    }

    companion object {
        private const val TAG = "LocalStreamServer"

        const val HOST = "127.0.0.1"
        const val DEFAULT_PORT = 8090
        val FALLBACK_PORT_RANGE = 8080..8099

        /** Порт внешнего TorrServer: из автоподбора локального сервера исключается. */
        const val TORRSERVER_PORT = 8091
        const val STREAM_PREFIX = "/stream/"

        private const val BACKLOG = 64
        private const val CLIENT_TIMEOUT_MS = 15_000
    }
}
