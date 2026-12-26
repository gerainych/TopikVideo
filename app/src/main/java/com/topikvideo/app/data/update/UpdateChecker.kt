package com.topikvideo.app.data.update

import com.topikvideo.app.BuildConfig
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Проверка новой версии через GitHub Releases API.
 *
 * Сравнивает `tag_name` последнего релиза с [BuildConfig.VERSION_NAME].
 * Если репозиторий не настроен (пустой или неверный [BuildConfig.UPDATE_REPO_URL]),
 * возвращает [UpdateStatus.NotConfigured].
 */
object UpdateChecker {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    /** Репозиторий обновлений зафиксирован, чтобы запрос всегда шёл через воркер. */
    private const val UPDATE_REPO = "gerainych/TopikVideo"

    /** Найденный релиз для отката: версия и ссылка на APK (через прокси-воркер). */
    data class RollbackRelease(val version: String, val apkUrl: String?)

    suspend fun check(client: OkHttpClient): UpdateStatus = withContext(Dispatchers.IO) {
        val repo = repositoryPath() ?: UPDATE_REPO
        val request = Request.Builder()
            .url(GitHubProxy.api("repos/$repo/releases/latest"))
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "TopikVideo")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("GitHub ответил HTTP ${response.code}")
            val release = json.decodeFromString<GitHubRelease>(response.body?.string().orEmpty())
            val remote = release.tagName.removePrefix("v").removePrefix("V")
            val current = BuildConfig.VERSION_NAME
            if (isNewer(remote, current)) {
                val apk = release.assets
                    .firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                    ?.browserDownloadUrl
                    ?.takeIf { it.isNotBlank() }
                    ?.let(GitHubProxy::download)
                UpdateStatus.Available(remote, apk)
            } else {
                UpdateStatus.UpToDate(current)
            }
        }
    }

    /**
     * Самый свежий релиз строго ниже [current] (для отката). null — подходящих релизов нет.
     * APK берётся из assets релиза и пропускается через прокси-воркер.
     */
    suspend fun previousRelease(client: OkHttpClient, current: String): RollbackRelease? =
        withContext(Dispatchers.IO) {
            val repo = repositoryPath() ?: UPDATE_REPO
            val request = Request.Builder()
                .url(GitHubProxy.api("repos/$repo/releases?per_page=100"))
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "TopikVideo")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("GitHub ответил HTTP ${response.code}")
                val releases = json.decodeFromString<List<GitHubRelease>>(response.body?.string().orEmpty())
                releases
                    .filter { !it.draft && !it.prerelease }
                    .mapNotNull { release ->
                        val version = release.tagName.removePrefix("v").removePrefix("V").trim()
                        if (version.isBlank() || !isNewer(current, version)) return@mapNotNull null
                        val apk = release.assets
                            .firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                            ?.browserDownloadUrl
                            ?.takeIf { it.isNotBlank() }
                            ?.let(GitHubProxy::download)
                        RollbackRelease(version, apk)
                    }
                    .maxWithOrNull { a, b -> compareVersions(a.version, b.version) }
            }
        }

    /** «https://github.com/owner/repo» → «owner/repo»; null, если адрес не задан или не распознан. */
    private fun repositoryPath(): String? {
        val raw = BuildConfig.UPDATE_REPO_URL.trim()
        if (raw.isEmpty()) return null
        val path = raw
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .removePrefix("github.com/")
            .removeSuffix(".git")
            .trim('/')
        return path.takeIf { it.isNotBlank() && it.count { char -> char == '/' } == 1 }
    }

    /** true, если [remote] новее [local]; сравнение по числовым сегментам версии. */
    fun isNewer(remote: String, local: String): Boolean {
        val remoteParts = versionParts(remote)
        val localParts = versionParts(local)
        for (index in 0 until maxOf(remoteParts.size, localParts.size)) {
            val diff = remoteParts.getOrElse(index) { 0 } - localParts.getOrElse(index) { 0 }
            if (diff != 0) return diff > 0
        }
        return false
    }

    private fun versionParts(value: String): List<Int> =
        value.split('.').map { part -> part.filter { it.isDigit() }.toIntOrNull() ?: 0 }

    /** Сравнение версий по числовым сегментам: <0, 0 или >0. */
    private fun compareVersions(a: String, b: String): Int {
        val partsA = versionParts(a)
        val partsB = versionParts(b)
        for (index in 0 until maxOf(partsA.size, partsB.size)) {
            val diff = partsA.getOrElse(index) { 0 } - partsB.getOrElse(index) { 0 }
            if (diff != 0) return diff
        }
        return 0
    }

    @Serializable
    private data class GitHubRelease(
        @SerialName("tag_name") val tagName: String = "",
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val assets: List<GitHubAsset> = emptyList(),
    )

    @Serializable
    private data class GitHubAsset(
        val name: String = "",
        @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    )
}
