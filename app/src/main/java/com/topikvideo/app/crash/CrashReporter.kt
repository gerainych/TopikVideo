package com.topikvideo.app.crash

import android.content.Context
import android.os.Build
import android.util.Log
import java.util.Date

/** Сохраняет текст критической ошибки, чтобы показать его при следующем запуске. */
object CrashReporter {

    private const val PREFS = "topik_crash"
    private const val KEY_REPORT = "report"
    private const val MAX_LENGTH = 8_000

    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            save(appContext, error, thread.name)
            // Системный обработчик завершает процесс: продолжать в повреждённом состоянии нельзя.
            previous?.uncaughtException(thread, error)
        }
    }

    fun save(context: Context, error: Throwable, threadName: String = Thread.currentThread().name) {
        runCatching {
            val report = buildString {
                appendLine("${Date()} · поток $threadName")
                appendLine("${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}")
                append(Log.getStackTraceString(error).ifBlank { error.toString() })
            }.take(MAX_LENGTH)
            // commit(), а не apply(): процесс сейчас будет убит.
            prefs(context).edit().putString(KEY_REPORT, report).commit()
            com.topikvideo.app.log.ErrorLogManager.log("crash", "Необработанное исключение (поток $threadName)", error)
        }
    }

    fun read(context: Context): String? = runCatching { prefs(context).getString(KEY_REPORT, null) }.getOrNull()

    fun clear(context: Context) {
        runCatching { prefs(context).edit().remove(KEY_REPORT).apply() }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
