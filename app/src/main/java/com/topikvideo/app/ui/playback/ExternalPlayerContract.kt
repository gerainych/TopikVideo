package com.topikvideo.app.ui.playback

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract

/** Позиция, которую внешний плеер вернул при закрытии. */
data class ExternalResult(val positionMs: Long, val durationMs: Long, val endBy: String? = null)

/**
 * Запуск потока во внешнем плеере с продолжением с сохранённой позиции
 * и обработкой позиции, возвращённой плеером при закрытии.
 */
class ExternalPlayerContract : ActivityResultContract<ActivePlayback, ExternalResult?>() {

    override fun createIntent(context: Context, input: ActivePlayback): Intent =
        ExternalPlayerLauncher.buildIntent(context, input)
            ?: Intent(Intent.ACTION_VIEW).setData(android.net.Uri.parse(input.url))

    override fun parseResult(resultCode: Int, intent: Intent?): ExternalResult? {
        val extras = intent?.extras ?: return null
        // Разные плееры кладут позицию в "position", "last_position" или "time" (Int/Long).
        val position = extras.numberOf("position")
            ?: extras.numberOf("last_position")
            ?: extras.numberOf("time")
            ?: return null
        val duration = extras.numberOf("duration") ?: 0L
        // Just/Vimu сообщают причину завершения: "playback_completion" при досмотре до конца.
        val endBy = extras.getString("end_by")
        return ExternalResult(position, duration, endBy)
    }

    /** Плееры отдают время то как Int, то как Long. */
    @Suppress("DEPRECATION")
    private fun android.os.Bundle.numberOf(name: String): Long? = (get(name) as? Number)?.toLong()
}
