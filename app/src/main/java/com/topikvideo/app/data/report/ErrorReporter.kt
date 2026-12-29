package com.topikvideo.app.data.report

import android.content.Context
import android.os.Build
import com.topikvideo.app.BuildConfig
import com.topikvideo.app.crash.CrashReporter
import com.topikvideo.app.data.settings.AppSettings
import com.topikvideo.app.di.NetworkErrorLog
import com.topikvideo.app.di.NetworkModule
import com.topikvideo.app.log.ErrorLogManager
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Скрытая отправка отчёта об ошибках разработчику.
 *
 * Приложение отправляет JSON на эндпоинт воркера; сам адрес получателя нигде
 * в UI, ресурсах или на экране не отображается.
 */
object ErrorReporter {

    private const val ENDPOINT = "https://round-mouse-5b42.gerainych.workers.dev/report"

    /** Имя накопительного файла ошибок, которое указывается в отчёте. */
    private const val LOG_FILE_NAME = "ToViRep.log"

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    suspend fun send(
        context: Context,
        client: OkHttpClient,
        settings: AppSettings,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = Report(
                appVersion = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE,
                deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                interfaceMode = settings.interfaceMode.name,
                engine = settings.torrentEngine.name,
                player = settings.preferredPlayer.name,
                networkErrors = NetworkErrorLog.snapshot(),
                crash = CrashReporter.read(context),
                // Данные накопительного лога ошибок ToViRep.log + имя файла для разработчика.
                errorLog = ErrorLogManager.read(),
                logFileName = LOG_FILE_NAME,
            )
            val body = NetworkModule.json.encodeToString(Report.serializer(), payload).toRequestBody(JSON_MEDIA)
            val request = Request.Builder()
                .url(ENDPOINT)
                .header("User-Agent", "TopikVideo")
                .post(body)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Сервер ответил HTTP ${response.code}")
            }
            // Успешная отправка — очищаем накопительный лог и отчёт о падении.
            ErrorLogManager.clear()
            CrashReporter.clear(context)
        }
    }

    @Serializable
    private data class Report(
        val appVersion: String,
        val versionCode: Int,
        val deviceModel: String,
        val androidVersion: String,
        val interfaceMode: String,
        val engine: String,
        val player: String,
        val networkErrors: List<String>,
        val crash: String?,
        val errorLog: String? = null,
        /** Имя файла накопительного лога ошибок (ToViRep.log). */
        val logFileName: String = "ToViRep.log",
    )
}
