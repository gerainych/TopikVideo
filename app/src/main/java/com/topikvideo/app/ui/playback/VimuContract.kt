package com.topikvideo.app.ui.playback

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.activity.result.contract.ActivityResultContract

/** Позиция, которую внешний плеер вернул при закрытии. */
data class ExternalResult(val positionMs: Long, val durationMs: Long)

/**
 * Запуск потока в Vimu Player (или другом внешнем плеере) с продолжением
 * с сохранённой позиции.
 *
 * Vimu выпускается под разными package name (обычный и HD), поэтому выбираем тот,
 * что реально установлен. Тип данных подбирается перебором (video, любой, без типа):
 * некоторые версии плеера не принимают generic video-тип и тогда интент «не резолвится»,
 * из-за чего раньше запускался встроенный плеер.
 */
class VimuContract : ActivityResultContract<ActivePlayback, ExternalResult?>() {

    override fun createIntent(context: Context, input: ActivePlayback): Intent =
        buildLaunchIntent(context, input) ?: canonicalIntent(input, installedPackage(context))

    override fun parseResult(resultCode: Int, intent: Intent?): ExternalResult? {
        val extras = intent?.extras ?: return null
        // Разные версии Vimu кладут позицию в "position" или "end_by" (Int/Long).
        val position = extras.numberOf("position") ?: extras.numberOf("end_by") ?: return null
        val duration = extras.numberOf("duration") ?: 0L
        return ExternalResult(position, duration)
    }

    /** Плееры отдают время то как Int, то как Long. */
    @Suppress("DEPRECATION")
    private fun android.os.Bundle.numberOf(name: String): Long? = (get(name) as? Number)?.toLong()

    companion object {
        private const val TAG = "VimuContract"

        /** Vimu Player, Vimu Media Player HD и старый Vimu Video Player. */
        private val PACKAGES = listOf("app.vimu.media", "net.gtvbox.vimuhd", "net.gtvbox.videoplayer")

        /** Порядок подбора типа: сначала точный, затем универсальный, затем без типа. */
        private val MIME_CANDIDATES = listOf<String?>("video/*", "*/*", null)

        private fun installedPackage(context: Context): String? = PACKAGES.firstOrNull { pkg ->
            runCatching {
                context.packageManager.getPackageInfo(pkg, 0)
            }.isSuccess
        }

        /** Установлен ли внешний плеер (иначе вызывающий код открывает встроенный). */
        fun isInstalled(context: Context): Boolean = installedPackage(context) != null

        /**
         * Интент, который реально сможет обработать внешний плеер, либо null,
         * если ни один из вариантов не резолвится. Публичный — чтобы вызывающий код
         * мог заранее проверить и показать понятное сообщение вместо «тихого» отката.
         */
        fun buildLaunchIntent(context: Context, input: ActivePlayback): Intent? {
            val pkg = installedPackage(context)
            for (type in MIME_CANDIDATES) {
                val intent = intentFor(input, type, pkg)
                val resolved = if (pkg != null) {
                    context.packageManager.resolveActivity(intent, 0)
                } else {
                    context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                }
                if (resolved != null) {
                    Log.i(TAG, "Плеер найден: pkg=$pkg mime=${type ?: "<none>"} activity=${resolved.activityInfo?.name}")
                    return intent
                }
            }
            Log.w(TAG, "Ни один внешний плеер не смог обработать ссылку: ${input.url}")
            return null
        }

        private fun canonicalIntent(input: ActivePlayback, pkg: String?): Intent =
            intentFor(input, "video/*", pkg)

        private fun intentFor(input: ActivePlayback, type: String?, pkg: String?): Intent {
            val uri = Uri.parse(input.url)
            val positionMs = input.startPositionMs.coerceAtLeast(0L).toInt()
            val intent = Intent(Intent.ACTION_VIEW)
                // Разные версии Vimu понимают разные ключи — дублируем для совместимости.
                .putExtra("forcename", input.title)
                .putExtra("position", positionMs)
                .putExtra("start_from", positionMs)
            if (type == null) intent.setData(uri) else intent.setDataAndType(uri, type)
            pkg?.let(intent::setPackage)
            return intent
        }
    }
}
