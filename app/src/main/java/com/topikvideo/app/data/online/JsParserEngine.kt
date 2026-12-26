package com.topikvideo.app.data.online

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import com.topikvideo.app.data.settings.JsParserConfig
import com.topikvideo.app.domain.model.OnlineStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

/** Данные, передаваемые внешнему JS-парсеру. */
@Serializable
data class JsParserPayload(
    @SerialName("tmdb_id") val tmdbId: Int,
    @SerialName("imdb_id") val imdbId: String? = null,
    val title: String,
    @SerialName("original_title") val originalTitle: String,
    val year: Int? = null,
    val season: Int? = null,
    val episode: Int? = null,
)

@Serializable
private data class RawOnlineStream(
    val title: String = "",
    val quality: String = "",
    val voice: String = "",
    val url: String = "",
    val headers: Map<String, String> = emptyMap(),
)

/**
 * Выполняет активные внешние JS-парсеры в скрытом фоновом WebView.
 *
 * Плагин загружается по URL, ему передаётся JSON запроса, а ожидаемый ответ — массив
 * прямых потоков { title, quality, voice, url, headers }. Жёсткий таймаут — [TIMEOUT_MS].
 */
class JsParserEngine(
    private val context: Context,
    private val httpClient: OkHttpClient,
    private val json: Json,
) {
    private val client = httpClient.newBuilder()
        .readTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .callTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .build()

    suspend fun parse(config: JsParserConfig, payload: JsParserPayload): List<OnlineStream> {
        val script = fetchScript(config.url) ?: return emptyList()
        return withContext(Dispatchers.Main) { runWebView(config.url, script, payload) }
    }

    private suspend fun fetchScript(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                response.body?.string()?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Suppress("DEPRECATION")
    private suspend fun runWebView(
        baseUrl: String,
        script: String,
        payload: JsParserPayload,
    ): List<OnlineStream> {
        val result = CompletableDeferred<List<OnlineStream>>()
        val webView = WebView(context.applicationContext)
        return try {
            webView.settings.javaScriptEnabled = true
            webView.settings.domStorageEnabled = true
            webView.addJavascriptInterface(Bridge(json, result), "TopikBridge")
            val payloadJson = json.encodeToString(payload)
            webView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    view?.evaluateJavascript("__topikRun($payloadJson)", null)
                }
            }
            webView.loadDataWithBaseURL(baseUrl, html(script), "text/html", "utf-8", null)
            withTimeoutOrNull(TIMEOUT_MS) { result.await() } ?: emptyList()
        } catch (error: Exception) {
            emptyList()
        } finally {
            runCatching { webView.destroy() }
        }
    }

    private fun html(script: String): String {
        val safeScript = script.replace("</script>", "<\\/script>", ignoreCase = true)
        return """<!doctype html><html><head><meta charset="utf-8"></head><body>
<script>$safeScript</script>
<script>
window.__topikDone = false;
function __topikFinish(v){
  if (window.__topikDone) return; window.__topikDone = true;
  var text = (typeof v === 'string') ? v : JSON.stringify(v || []);
  try { TopikBridge.onStreams(text); } catch (e) {}
}
function __topikRun(input){
  try {
    var fn = (typeof search === 'function' && search) || (typeof parse === 'function' && parse)
          || (typeof getStreams === 'function' && getStreams) || (typeof topikSearch === 'function' && topikSearch);
    if (!fn) { __topikFinish([]); return; }
    var r = fn(input);
    if (r && typeof r.then === 'function') {
      r.then(function(x){ __topikFinish(x); }, function(){ __topikFinish([]); });
    } else {
      __topikFinish(r);
    }
  } catch (e) { __topikFinish([]); }
}
</script></body></html>"""
    }

    private class Bridge(
        private val json: Json,
        private val result: CompletableDeferred<List<OnlineStream>>,
    ) {
        @JavascriptInterface
        fun onStreams(text: String) {
            val streams = runCatching { json.decodeFromString<List<RawOnlineStream>>(text) }
                .getOrDefault(emptyList())
                .filter { it.url.startsWith("http", ignoreCase = true) }
                .map { OnlineStream(it.title, it.quality, it.voice, it.url, it.headers) }
            result.complete(streams)
        }
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android 12) TopikVideo/1.3"
    }
}
