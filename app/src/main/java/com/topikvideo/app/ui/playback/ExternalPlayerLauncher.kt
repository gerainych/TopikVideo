package com.topikvideo.app.ui.playback

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import com.topikvideo.app.data.player.PlayerCatalog
import com.topikvideo.app.data.settings.PlayerType

/**
 * Сборка и проверка Intent'ов для всех поддерживаемых внешних плееров.
 *
 * Позиция продолжения всегда передаётся в миллисекундах (Int) — это общий формат
 * для Vimu, Just Player, Kodi, MX Player и VLC.
 */
object ExternalPlayerLauncher {

    private const val TAG = "ExternalPlayerLauncher"

    /** Порядок подбора MIME: точный, универсальный, без типа. */
    private val MIME_CANDIDATES = listOf<String?>("video/*", "*/*", null)

    /** Интент, который реально резолвится установленным плеером, либо null. */
    fun buildIntent(context: Context, playback: ActivePlayback): Intent? {
        val info = PlayerCatalog.info(playback.player) ?: return null
        val pkg = info.installedPackage(context)
        for (type in MIME_CANDIDATES) {
            val intent = intentFor(playback, type, pkg)
            val resolved = if (pkg != null) {
                context.packageManager.resolveActivity(intent, 0)
            } else {
                context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            if (resolved != null) {
                Log.i(TAG, "Плеер найден: pkg=$pkg mime=${type ?: "<none>"}")
                return intent
            }
        }
        Log.w(TAG, "Плеер ${playback.player} не смог обработать ссылку: ${playback.url}")
        return null
    }

    private fun intentFor(playback: ActivePlayback, type: String?, pkg: String?): Intent {
        val uri = Uri.parse(playback.url)
        val positionMs = playback.startPositionMs.coerceAtLeast(0L).toInt()
        val intent = Intent(Intent.ACTION_VIEW)
        when (playback.player) {
            // Vimu API: только forcename и (при продолжении) position — без forcedirect/start_from.
            PlayerType.VIMU -> {
                intent.putExtra("forcename", playback.title)
                if (positionMs > 0) intent.putExtra("position", positionMs)
            }
            // Just Player и MX Player умеют возвращать новую позицию при закрытии.
            PlayerType.JUST_PLAYER, PlayerType.MX_PLAYER -> {
                intent.putExtra("position", positionMs)
                intent.putExtra("return_result", true)
            }
            PlayerType.KODI -> {
                // Kodi ожидает позицию и заголовок как extras поверх URI.
                intent.putExtra("position", positionMs)
                intent.putExtra("title", playback.title)
                intent.putExtra("from_start", false)
            }
            else -> if (positionMs > 0) intent.putExtra("position", positionMs)
        }
        if (type == null) intent.setData(uri) else intent.setDataAndType(uri, type)
        pkg?.let(intent::setPackage)
        return intent
    }
}
