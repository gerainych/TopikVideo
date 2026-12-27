package com.topikvideo.app.log

import android.content.Context
import android.util.Log
import com.topikvideo.app.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Накопительный файл сбора ошибок (filesDir/ToViRep.txt).
 *
 * Сюда попадают сетевые сбои, ошибки плееров, SpeechRecognizer и необработанные
 * исключения. Размер ограничен 100 КБ: при переполнении старые записи отбрасываются.
 * Старое имя error_log.txt автоматически переносится в ToViRep.txt при старте.
 */
object ErrorLogManager {

    private const val FILE_NAME = "ToViRep.txt"

    /** Прежнее имя накопительного файла: переносится в [FILE_NAME] при старте. */
    private const val LEGACY_FILE_NAME = "error_log.txt"

    private const val MAX_BYTES = 100 * 1024

    @Volatile
    private var appContext: Context? = null

    private val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    fun install(context: Context) {
        appContext = context.applicationContext
        migrateLegacyFile(context.applicationContext)
    }

    /** Переносит содержимое старого error_log.txt в ToViRep.txt и удаляет прежний файл. */
    private fun migrateLegacyFile(context: Context) {
        runCatching {
            val legacy = File(context.filesDir, LEGACY_FILE_NAME)
            if (!legacy.exists()) return
            val target = File(context.filesDir, FILE_NAME)
            val legacyText = legacy.readText()
            if (target.exists()) {
                target.appendText(legacyText)
            } else {
                target.writeText(legacyText)
            }
            legacy.delete()
        }
    }

    /** Добавляет запись с меткой времени и версией приложения. */
    @Synchronized
    fun log(tag: String, message: String, error: Throwable? = null) {
        val context = appContext ?: return
        runCatching {
            val entry = buildString {
                append("[")
                append(stamp.format(Date()))
                append("] [")
                append(tag)
                append("] v")
                append(BuildConfig.VERSION_NAME)
                append(" ")
                append(message)
                if (error != null) append('\n').append(Log.getStackTraceString(error))
                append('\n')
            }
            val file = File(context.filesDir, FILE_NAME)
            if (file.length() + entry.toByteArray().size > MAX_BYTES) {
                // Оставляем только вторую половину прежнего лога — старейшие записи уходят.
                val tail = runCatching { file.readText().takeLast(MAX_BYTES / 2) }.getOrDefault("")
                file.writeText(tail)
            }
            file.appendText(entry)
        }
    }

    /** Полное содержимое лога или null, если записей нет. */
    fun read(): String? {
        val context = appContext ?: return null
        return runCatching {
            File(context.filesDir, FILE_NAME).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun clear() {
        val context = appContext ?: return
        runCatching { File(context.filesDir, FILE_NAME).writeText("") }
    }
}
