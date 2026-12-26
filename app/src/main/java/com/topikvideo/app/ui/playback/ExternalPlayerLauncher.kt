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
 * Позиция продолжения всегда передаётся в миллисекундах (Int). Для Vimu Player
 * используется «чистая» передача параметров как в Just Player: сначала
 * setDataAndType(uri, mime), затем position, start_from и forcename.
 */
object ExternalPlayerLauncher {

    private const val TAG = "ExternalPlayerLauncher"

    /** Порядок подбора MIME: MIME по расширению, универсальный, без типа. */
    private fun mimeCandidates(url: String): List<String?> {
        val byExtension = mimeFor(url)
        return listOf(byExtension, "video/*", "*/*", null).distinct()
    }

    /** MIME по расширению файла: .mkv → video/x-matroska, .mp4 → video/mp4, иначе универсальный «видео». */
    private fun mimeFor(url: String): String {
        val path = url.substringBefore('?').lowercase()
        return when {
            path.endsWith(".mkv") -> "video/x-matroska"
            path.endsWith(".mp4") || path.endsWith(".m4v") -> "video/mp4"
            path.endsWith(".webm") -> "video/webm"
            path.endsWith(".avi") -> "video/x-msvideo"
            else -> "video/*"
        }
    }

    /** Интент, который реально резолвится установленным плеером, либо null. */
    fun buildIntent(context: Context, playback: ActivePlayback): Intent? {
        val info = PlayerCatalog.info(playback.player) ?: return null
        val pkg = info.installedPackage(context)
        for (type in mimeCandidates(playback.url)) {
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
            // Vimu API: position + start_from для перехода на тайм-код, forcename — заголовок.
            PlayerType.VIMU -> {
                intent.putExtra("forcename", playback.title)
                if (positionMs > 0) {
                    intent.putExtra("position", positionMs)
                    intent.putExtra("start_from", positionMs)
                }
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            // Just Player и MX Player умеют возвращать новую позицию при закрытии.
            PlayerType.JUST_PLAYER, PlayerType.MX_PLAYER -> {
                intent.putExtra("position", positionMs)
                intent.putExtra("return_result", true)
            }
            else -> if (positionMs > 0) {
                intent.putExtra("position", positionMs)
                intent.putExtra("start_from", positionMs)
            }
        }
        if (type == null) intent.setData(uri) else intent.setDataAndType(uri, type)
        pkg?.let(intent::setPackage)
        return intent
    }
}
