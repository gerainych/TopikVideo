package com.topikvideo.app.data.torznab

import com.topikvideo.app.data.DataError
import com.topikvideo.app.domain.model.MediaType
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Один открытый источник торрент-раздач (зеркало Rutor, публичный JSON API и т.п.).
 * Источники опрашиваются параллельно, поэтому у каждого короткий таймаут.
 */
abstract class TorrentSearchSource(
    httpClient: OkHttpClient,
    val name: String,
) {
    protected val client: OkHttpClient = httpClient.newBuilder()
        .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    /** Умеет ли источник искать по этой строке (англоязычные API — только латиница). */
    open fun accepts(query: String): Boolean = true

    /** Запрос закрывает соединение заголовком `Connection: close` (часть зеркал иначе рвёт поток). */
    protected open val closeConnection: Boolean get() = false

    /**
     * Не писать обрыв соединения в ToViRep.txt на уровне [RetryInterceptor].
     * Нужно источникам с кластером зеркал: неудача одного зеркала не является ошибкой,
     * если другое вернуло результаты.
     */
    protected open val suppressNetworkErrorLog: Boolean get() = false

    abstract suspend fun search(query: String, year: Int?, type: MediaType): List<TorznabItem>

    protected suspend fun <T> fetch(url: HttpUrl, parse: (String) -> List<T>): List<T> =
        runInterruptible(Dispatchers.IO) {
            client.newCall(request(url)).execute().use { response ->
                if (!response.isSuccessful) throw DataError.Torznab("HTTP ${response.code}")
                val body = response.body?.string() ?: throw DataError.Torznab("пустой ответ")
                parse(body)
            }
        }

    private fun request(url: HttpUrl): Request = Request.Builder()
        .url(url)
        .header("User-Agent", USER_AGENT)
        .header("Accept", "application/json, text/html;q=0.9, */*;q=0.8")
        .apply {
            if (closeConnection) header("Connection", "close")
            if (suppressNetworkErrorLog) header(NO_ERROR_LOG_HEADER, "1")
        }
        .build()

    companion object {
        /** Служебный заголовок: RetryInterceptor не пишет такие сбои в ToViRep.txt. */
        const val NO_ERROR_LOG_HEADER = "X-TopikVideo-No-Error-Log"

        private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 12) TopikVideo/1.0"
        private const val READ_TIMEOUT_SECONDS = 12L
        private const val CALL_TIMEOUT_SECONDS = 15L
    }
}
