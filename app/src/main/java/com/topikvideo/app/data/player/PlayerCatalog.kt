package com.topikvideo.app.data.player

import android.content.Context
import com.topikvideo.app.data.settings.PlayerType

/** Описание поддерживаемого внешнего плеера: человекочитаемое имя и пакеты. */
data class ExternalPlayerInfo(
    val type: PlayerType,
    val displayName: String,
    val packages: List<String>,
) {
    /** Пакет, который реально установлен на устройстве (или null). */
    fun installedPackage(context: Context): String? = packages.firstOrNull { pkg ->
        runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess
    }
}

/** Каталог поддерживаемых внешних плееров и проверка их установки. */
object PlayerCatalog {

    val externalPlayers: List<ExternalPlayerInfo> = listOf(
        ExternalPlayerInfo(
            type = PlayerType.VIMU,
            displayName = "Vimu Player",
            packages = listOf("app.vimu.media", "net.gtvbox.vimuhd", "net.gtvbox.videoplayer"),
        ),
        ExternalPlayerInfo(
            type = PlayerType.JUST_PLAYER,
            displayName = "Just (Video) Player",
            packages = listOf("com.brouken.player"),
        ),
        ExternalPlayerInfo(
            type = PlayerType.KODI,
            displayName = "Kodi",
            packages = listOf("org.xbmc.kodi"),
        ),
        ExternalPlayerInfo(
            type = PlayerType.MX_PLAYER,
            displayName = "MX Player",
            packages = listOf("com.mxtech.videoplayer.ad", "com.mxtech.videoplayer.pro"),
        ),
        ExternalPlayerInfo(
            type = PlayerType.VLC,
            displayName = "VLC",
            packages = listOf("org.videolan.vlc"),
        ),
    )

    fun info(type: PlayerType): ExternalPlayerInfo? = externalPlayers.firstOrNull { it.type == type }

    fun displayName(type: PlayerType): String = when (type) {
        PlayerType.ASK -> "Спрашивать каждый раз"
        PlayerType.EXOPLAYER -> "Встроенный ExoPlayer"
        else -> info(type)?.displayName ?: type.name
    }

    fun isInstalled(context: Context, type: PlayerType): Boolean =
        info(type)?.installedPackage(context) != null

    /** Установленные на устройстве внешние плееры (в порядке каталога). */
    fun installed(context: Context): List<ExternalPlayerInfo> =
        externalPlayers.filter { it.installedPackage(context) != null }
}
