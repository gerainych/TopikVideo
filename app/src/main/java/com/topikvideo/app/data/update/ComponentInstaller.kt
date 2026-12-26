package com.topikvideo.app.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

/** Компоненты, которые можно установить прямо из настроек. */
enum class InstallableComponent(val title: String) {
    TORRSERVER("TorrServer"),
    JUST_PLAYER("Just (Video) Player"),
    KODI("Kodi"),
    VIMU("Vimu Player"),
}

/** Ссылка на скачивание APK и имя файла в кэше. */
data class ComponentDownload(val url: String, val fileName: String)

/**
 * Установка внешних компонентов из настроек.
 *
 * Ссылки на релизы GitHub берутся через прокси-воркер, чтобы обойти блокировки.
 */
object ComponentInstaller {

    private const val TORRSERVER_REPO = "YouROK/TorrServer"
    private const val JUST_PLAYER_REPO = "Moneytoo/Player"
    private const val KODI_MIRROR_BASE = "https://mirrors.kodi.tv/releases/android/"
    private const val VIMU_PACKAGE = "app.vimu.media"

    /** Пакеты Vimu: старый (net.gtvbox.videoplayer) и новый (app.vimu.media). */
    private val VIMU_PACKAGES = listOf("app.vimu.media", "net.gtvbox.videoplayer")

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** Установлен ли компонент на устройстве. */
    fun isInstalled(context: Context, component: InstallableComponent): Boolean {
        if (component == InstallableComponent.VIMU) {
            return VIMU_PACKAGES.any { installed(context, it) }
        }
        val pkg = when (component) {
            InstallableComponent.TORRSERVER -> "ru.yourok.torrserver"
            InstallableComponent.JUST_PLAYER -> "com.brouken.player"
            InstallableComponent.KODI -> "org.xbmc.kodi"
            InstallableComponent.VIMU -> VIMU_PACKAGE
        }
        return installed(context, pkg)
    }

    private fun installed(context: Context, pkg: String): Boolean =
        runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess

    /** Скачивает и запускает установщик. [onProgress] — проценты (0..100).
     *  @return true, если системный установщик открыт; false — нужно разрешение на установку. */
    suspend fun install(
        context: Context,
        client: OkHttpClient,
        component: InstallableComponent,
        vimuApkUrl: String = "",
        onProgress: (Int) -> Unit,
    ): Boolean {
        val download = when (component) {
            InstallableComponent.TORRSERVER -> latestGitHubApk(client, TORRSERVER_REPO, ::pickTorrServer)
            InstallableComponent.JUST_PLAYER -> latestGitHubApk(client, JUST_PLAYER_REPO) { assets ->
                assets.firstOrNull { it.name.endsWith(".apk", true) }
            }
            InstallableComponent.KODI -> resolveKodi(client)
            InstallableComponent.VIMU -> {
                if (vimuApkUrl.isNotBlank()) {
                    ComponentDownload(vimuApkUrl, "vimu.apk")
                } else {
                    openVimu(context)
                    return true
                }
            }
        }
        val apk = ApkInstaller.download(client, context, download.url, download.fileName, onProgress)
        return ApkInstaller.install(context, apk)
    }

    private fun pickTorrServer(assets: List<Asset>): Asset? {
        val apks = assets.filter { it.name.endsWith(".apk", true) }
        return apks.firstOrNull { it.name.contains("arm64", true) }
            ?: apks.firstOrNull { it.name.contains("arm", true) && !it.name.contains("x86", true) }
            ?: apks.firstOrNull()
    }

    private suspend fun latestGitHubApk(
        client: OkHttpClient,
        repo: String,
        pick: (List<Asset>) -> Asset?,
    ): ComponentDownload = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(GitHubProxy.api("repos/$repo/releases/latest"))
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "TopikVideo")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Релиз не получен (HTTP ${response.code})")
            val release = json.decodeFromString<GitHubRelease>(response.body?.string().orEmpty())
            val asset = pick(release.assets) ?: throw IOException("В релизе нет подходящего APK")
            ComponentDownload(GitHubProxy.download(asset.browserDownloadUrl), asset.name.substringAfterLast('/'))
        }
    }

    /** Определяет последний APK Kodi для архитектуры устройства по листингу зеркала. */
    private suspend fun resolveKodi(client: OkHttpClient): ComponentDownload = withContext(Dispatchers.IO) {
        // arm64-v8a -> "arm64-v8a/", иначе (armv7a и прочее) -> "arm/".
        val arch = if (Build.SUPPORTED_ABIS.any { it.equals("arm64-v8a", true) }) "arm64-v8a" else "arm"
        val mirror = "$KODI_MIRROR_BASE$arch/"
        val request = Request.Builder().url(mirror).header("User-Agent", "TopikVideo").get().build()
        val html = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Зеркало Kodi недоступно (HTTP ${response.code})")
            response.body?.string().orEmpty()
        }
        // Первый в листинге (сортировка по дате) актуальный APK без debug/symbols.
        val apk = KODI_APK.findAll(html)
            .map { it.groupValues[1] }
            .firstOrNull { !it.contains("debug", true) && !it.contains("symbols", true) }
            ?: throw IOException("Не удалось найти APK Kodi")
        ComponentDownload(mirror + apk, apk)
    }

    /** Открывает страницу установки Vimu: Google Play, затем сайт vimu.tv (без 404). */
    private fun openVimu(context: Context) {
        val candidates = listOf(
            "market://details?id=$VIMU_PACKAGE",
            "https://vimu.tv",
            "https://play.google.com/store/apps/details?id=$VIMU_PACKAGE",
        )
        for (url in candidates) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
    }

    private val KODI_APK = Regex("""href="([^"]+\.apk)"""")

    @Serializable
    private data class GitHubRelease(val assets: List<Asset> = emptyList())

    @Serializable
    private data class Asset(
        val name: String = "",
        @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    )
}
