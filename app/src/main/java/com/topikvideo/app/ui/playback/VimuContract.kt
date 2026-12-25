package com.topikvideo.app.ui.playback

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract

/** Позиция, которую внешний плеер вернул при закрытии. */
data class ExternalResult(val positionMs: Long, val durationMs: Long)

/**
 * Запуск потока в Vimu Player с продолжением с сохранённой позиции.
 *
 * Vimu выпускается под разными package name (обычный и HD), поэтому выбираем
 * тот, что реально установлен; если ни одного нет — возвращаем false из [isInstalled].
 */
class VimuContract : ActivityResultContract<ActivePlayback, ExternalResult?>() {

    override fun createIntent(context: Context, input: ActivePlayback): Intent {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.parse(input.url), "video/*")
            .putExtra("forcename", input.title)
            .putExtra("position", input.startPositionMs)
        installedPackage(context)?.let(intent::setPackage)
        return intent
    }

    override fun parseResult(resultCode: Int, intent: Intent?): ExternalResult? {
        val position = intent?.longOf("position") ?: return null
        val duration = intent.longOf("duration") ?: return null
        return ExternalResult(position, duration)
    }

    /** Плееры отдают время то как Int, то как Long. */
    @Suppress("DEPRECATION")
    private fun Intent.longOf(name: String): Long? = (extras?.get(name) as? Number)?.toLong()

    companion object {
        /** Vimu Player и Vimu Media Player HD. */
        private val PACKAGES = listOf("app.vimu.media", "net.gtvbox.vimuhd")

        private fun installedPackage(context: Context): String? = PACKAGES.firstOrNull { pkg ->
            runCatching {
                context.packageManager.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES)
            }.isSuccess
        }

        /** Установлен ли внешний плеер (иначе вызывающий код открывает встроенный). */
        fun isInstalled(context: Context): Boolean = installedPackage(context) != null
    }
}
