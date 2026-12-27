package com.topikvideo.app.data.report

import android.os.Build
import com.topikvideo.app.BuildConfig
import com.topikvideo.app.di.NetworkModule
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Скрытая отправка сообщения разработчику («Написать разработчику»).
 *
 * Адрес получателя нигде в UI, ресурсах или на экране не отображается: письмо
 * уходит фоновым POST-запросом на воркер в формате JSON.
 */
object FeedbackReporter {

    private const val ENDPOINT = "https://round-mouse-5b42.gerainych.workers.dev/report"
    private const val SUBJECT = "[Сообщение разработчику]"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    suspend fun send(client: OkHttpClient, text: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val payload = Feedback(
                subject = SUBJECT,
                message = text,
                appVersion = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE,
                deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            )
            val body = NetworkModule.json.encodeToString(Feedback.serializer(), payload).toRequestBody(JSON_MEDIA)
            val request = Request.Builder()
                .url(ENDPOINT)
                .header("User-Agent", "TopikVideo")
                .post(body)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Сервер ответил HTTP ${response.code}")
            }
        }.isSuccess
    }

    @Serializable
    private data class Feedback(
        val subject: String,
        val message: String,
        val appVersion: String,
        val versionCode: Int,
        val deviceModel: String,
        val androidVersion: String,
    )
}
