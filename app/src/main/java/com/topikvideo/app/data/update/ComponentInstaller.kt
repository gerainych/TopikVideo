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

    private const val TORRSERVER_REPO = "YouROK/TorrServer_android"
    private const val JUST_PLAYER_REPO = "Moneytoo/Player"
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
            InstallableComponent.TORRSERVER -> latestTorrServerApk(client)
            InstallableComponent.JUST_PLAYER -> latestGitHubApk(client, JUST_PLAYER_REPO) { assets ->
                assets.firstOrNull { it.name.endsWith(".apk", true) }
            }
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

    /**
     * Выбирает APK TorrServer под архитектуру устройства ([Build.SUPPORTED_ABIS]).
     * Сначала ищет имя с нужным ABI и расширением `.apk`, затем — просто с нужным ABI
     * (часть релизов TorrServer отдаёт файлы без расширения).
     */
    private fun pickTorrServer(assets: List<Asset>): Asset? {
        val arm64 = Build.SUPPORTED_ABIS.any { it.contains("arm64", true) }
        val androidAssets = assets.filter { it.name.contains("android", true) }
        if (androidAssets.isEmpty()) {
            return assets.firstOrNull { it.name.endsWith(".apk", true) } ?: assets.firstOrNull()
        }
        val primary = if (arm64) listOf("arm64") else listOf("arm7", "armeabi")
        val secondary = if (arm64) listOf("arm7", "armeabi") else listOf("arm64")
        return pickByTokens(androidAssets, primary)
            ?: pickByTokens(androidAssets, secondary)
            ?: androidAssets.firstOrNull { it.name.endsWith(".apk", true) }
            ?: androidAssets.firstOrNull()
    }

    /** APK с любым из [tokens] в имени: приоритет — файл с расширением `.apk`. */
    private fun pickByTokens(assets: List<Asset>, tokens: List<String>): Asset? {
        val matched = assets.filter { asset -> tokens.any { asset.name.contains(it, true) } }
        return matched.firstOrNull { it.name.endsWith(".apk", true) } ?: matched.firstOrNull()
    }

    /**
     * Скачивает APK TorrServer: сначала пробует assets последнего релиза,
     * при пустом/недоступном списке — запасной прямой URL через воркер.
     */
    private suspend fun latestTorrServerApk(client: OkHttpClient): ComponentDownload =
        runCatching { latestGitHubApk(client, TORRSERVER_REPO, ::pickTorrServer) }
            .getOrElse { fallbackTorrServerApk() }

    /** Запасной прямой URL: релиз `latest` через прокси-воркер `/gh-dl/`. */
    private fun fallbackTorrServerApk(): ComponentDownload {
        val arm64 = Build.SUPPORTED_ABIS.any { it.contains("arm64", true) }
        val abi = if (arm64) "arm64" else "arm7"
        val name = "TorrServer-android-$abi.apk"
        val url = GitHubProxy.download(
            "https://github.com/$TORRSERVER_REPO/releases/latest/download/$name",
        )
        return ComponentDownload(url, name)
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

    @Serializable
    private data class GitHubRelease(val assets: List<Asset> = emptyList())

    @Serializable
    private data class Asset(
        val name: String = "",
        @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    )
}
