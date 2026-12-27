package com.topikvideo.app.data.update

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Поиск последней стабильной версии TopikVideo.
 *
 * Теги релизов парсятся со страницы `.../gh-dl/gerainych/TopikVideo/releases`.
 * Стабильным считается финальный релиз с пометкой Stable либо с номером вида X.Y.0.
 * APK скачивается через прокси-воркер `/gh-dl/`.
 */
object StableReleaseFinder {

    private const val REPO = "gerainych/TopikVideo"
    private const val RELEASES_PAGE = "https://github.com/$REPO/releases"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** Тег вида v1.3.0: встречается в ссылках дерева, страницы релиза и фрагмента assets. */
    private val tagRegex = Regex("(?:expanded_assets/|/tree/|releases/tag/)(v?\\d+\\.\\d+\\.\\d+)")

    /** Найденный стабильный релиз и ссылка на APK (через прокси-воркер). */
    data class StableRelease(val version: String, val apkUrl: String?)

    suspend fun find(client: OkHttpClient): StableRelease? = withContext(Dispatchers.IO) {
        val html = fetch(client, GitHubProxy.download(RELEASES_PAGE))
        val version = pickStableVersion(html) ?: return@withContext null
        val apk = findApk(client, version)
        StableRelease(version, apk)
    }

    /** Выбирает максимальную стабильную версию из HTML списка релизов (чистая функция). */
    fun pickStableVersion(html: String): String? {
        val versions = tagRegex.findAll(html).mapNotNull { match ->
            val version = match.groupValues[1].removePrefix("v")
            val patch = version.split('.').getOrNull(2)?.toIntOrNull()
            val window = html.substring(
                match.range.last,
                (match.range.last + 600).coerceAtMost(html.length),
            )
            val stable = patch == 0 || window.contains("Stable", ignoreCase = true)
            version.takeIf { stable }
        }.distinct().toList()
        return versions.reduceOrNull { best, next ->
            if (UpdateChecker.isNewer(next, best)) next else best
        }
    }

    private suspend fun findApk(client: OkHttpClient, version: String): String? =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(GitHubProxy.api("repos/$REPO/releases/tags/v$version"))
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "TopikVideo")
                .get()
                .build()
            runCatching {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val release = json.decodeFromString<GitHubRelease>(response.body?.string().orEmpty())
                    release.assets
                        .firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                        ?.browserDownloadUrl
                        ?.takeIf { it.isNotBlank() }
                        ?.let(GitHubProxy::download)
                }
            }.getOrNull()
        }

    private fun fetch(client: OkHttpClient, url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "TopikVideo")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Список релизов не получен (HTTP ${response.code})")
            return response.body?.string().orEmpty()
        }
    }

    @Serializable
    private data class GitHubRelease(
        val assets: List<GitHubAsset> = emptyList(),
    )

    @Serializable
    private data class GitHubAsset(
        val name: String = "",
        @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    )
}
