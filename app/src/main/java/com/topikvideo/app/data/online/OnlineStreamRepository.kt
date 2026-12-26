package com.topikvideo.app.data.online

import android.content.Context
import com.topikvideo.app.data.settings.JsParserConfig
import com.topikvideo.app.domain.model.OnlineStream
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

/**
 * Параллельный запуск всех активных внешних JS-парсеров.
 *
 * Каждый парсер выполняется в отдельном скрытом WebView со своим таймаутом; упавший или
 * медленный плагин молча отсекается и не мешает остальным.
 */
class OnlineStreamRepository(
    context: Context,
    httpClient: OkHttpClient,
    json: Json,
) {
    private val engine = JsParserEngine(context, httpClient, json)

    suspend fun search(configs: List<JsParserConfig>, payload: JsParserPayload): List<OnlineStream> =
        supervisorScope {
            configs
                .filter { it.enabled && it.url.startsWith("http", ignoreCase = true) }
                .map { config ->
                    async { runCatching { engine.parse(config, payload) }.getOrDefault(emptyList()) }
                }
                .awaitAll()
                .flatten()
                .distinctBy { it.url }
        }
}
