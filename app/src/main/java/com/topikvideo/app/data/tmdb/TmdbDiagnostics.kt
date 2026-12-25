package com.topikvideo.app.data.tmdb

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * Диагностика обращений к TMDB.
 *
 * 1. [describe] формирует полный дамп реально отправленного OkHttp-запроса
 *    (метод/URL, заголовки запроса, заголовки ответа сервера) — его подставляет
 *    [TmdbDataSource] в текст ошибки.
 * 2. [runStartupProbe] при старте приложения выполняет «эталонный» запрос к
 *    тому же эндпоинту, что открывается в браузере (`movie/550`), без лишних
 *    параметров, и публикует результат в [dump]. Экран ошибки показывает его
 *    рядом с сообщением об ошибке.
 */
object TmdbDiagnostics {

    private const val TAG = "TmdbDiagnostics"

    /** Точная копия рабочей ссылки: тот же путь, что открывается в браузере. */
    private const val TEST_URL =
        "https://round-mouse-5b42.gerainych.workers.dev/3/movie/550"

    private val _dump = MutableStateFlow("Тестовый запрос TMDB ещё не выполнялся")
    val dump: StateFlow<String> = _dump.asStateFlow()

    /** Полный дамп запроса/ответа для показа на экране ошибки. */
    fun describe(request: Request, response: Response?, title: String = "Реальный запрос"): String =
        buildString {
            appendLine("=== $title ===")
            appendLine("Метод и URL: ${request.method} ${request.url}")
            appendHeaders("Заголовки запроса (response.request.headers):", request.headers)
            appendLine("Заголовки ответа сервера (response.headers):")
            if (response == null) {
                appendLine("  <ответ не получен>")
            } else {
                appendLine("  HTTP ${response.code} ${response.message}")
                response.headers.toString().lineSequence().forEach { line -> appendLine("  $line") }
            }
        }

    /**
     * Тестовый запрос при старте. Использует «чистый» клиент без интерсепторов
     * авторизации, поэтому отправляет ровно тот URL, что указан в [TEST_URL].
     */
    suspend fun runStartupProbe(client: OkHttpClient) = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(TEST_URL).build()
        val text = try {
            client.newCall(request).execute().use { response ->
                describe(request, response, "Тестовый запрос при старте: movie/550")
            }
        } catch (error: Exception) {
            describe(request, null, "Тестовый запрос при старте: movie/550") +
                "Исключение: ${error.javaClass.simpleName}: ${error.message}"
        }
        // Ключ в URL больше не передаётся — авторизацию подставляет воркер.
        Log.i(TAG, text)
        _dump.value = text
    }

    private fun StringBuilder.appendHeaders(label: String, headers: Headers) {
        appendLine(label)
        headers.toString().lineSequence().forEach { line -> appendLine("  $line") }
    }
}
