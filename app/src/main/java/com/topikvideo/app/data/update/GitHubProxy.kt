package com.topikvideo.app.data.update

/**
 * Прокси-воркер Cloudflare для запросов к GitHub (обход блокировок).
 *
 * `/gh-api/...` проксирует `https://api.github.com/...`,
 * `/gh-dl/...` — скачивание файлов `https://github.com/...`.
 */
object GitHubProxy {

    const val BASE = "https://round-mouse-5b42.gerainych.workers.dev"

    /** URL GitHub API через воркер. [path] — без ведущего слэша, напр. `repos/owner/repo/releases/latest`. */
    fun api(path: String): String = "$BASE/gh-api/${path.trimStart('/')}"

    /** Прямая ссылка на релизный файл GitHub, пропущенная через воркер. */
    fun download(url: String): String = url
        .replace("https://github.com/", "$BASE/gh-dl/")
        .replace("http://github.com/", "$BASE/gh-dl/")
}
