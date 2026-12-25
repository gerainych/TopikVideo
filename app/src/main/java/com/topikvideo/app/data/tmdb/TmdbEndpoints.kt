package com.topikvideo.app.data.tmdb

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Преобразует серверы TMDB из настроек в рабочие базовые URL.
 *
 * Все запросы TMDB идут через прокси-воркер Cloudflare Workers
 * (https://round-mouse-5b42.gerainych.workers.dev): Bearer-авторизация уже вшита
 * внутрь воркера, поэтому приложению не нужен API-ключ. Для официальных доменов
 * TMDB подставляется адрес воркера; для произвольного прокси-домена путь /3/ либо
 * /t/p/ добавляется автоматически, если его ещё нет.
 *
 * ВАЖНО: базовый URL для Retrofit ВСЕГДА заканчивается на «/3/», поэтому все пути
 * в [TmdbApi] пишутся без ведущего слэша («movie/now_playing», а не «/movie/now_playing»).
 * Ведущий слэш заставил бы Retrofit отбросить /3/ и получить 404.
 */
object TmdbEndpoints {

    /** Стандартный прокси-воркер Cloudflare: база API уже содержит путь /3/. */
    const val DEFAULT_API_BASE = "https://round-mouse-5b42.gerainych.workers.dev/3/"

    /** Стандартный прокси-воркер Cloudflare: база картинок уже содержит путь /t/p/. */
    const val DEFAULT_IMAGE_BASE = "https://round-mouse-5b42.gerainych.workers.dev/t/p/"

    private const val API_PATH = "3"
    private const val IMAGE_PATH = "t/p"

    /** Пустой адрес — стандартный прокси-воркер; свой адрес используется как есть. */
    fun apiBase(server: String): String {
        if (server.isBlank()) return DEFAULT_API_BASE
        val url = server.trim().toHttpUrlOrNull() ?: return DEFAULT_API_BASE
        return when (url.host.lowercase()) {
            "themoviedb.org", "www.themoviedb.org", "api.themoviedb.org" -> DEFAULT_API_BASE
            else -> url.withPathSuffix(API_PATH)
        }
    }

    fun imageBase(server: String): String {
        if (server.isBlank()) return DEFAULT_IMAGE_BASE
        val url = server.trim().toHttpUrlOrNull() ?: return DEFAULT_IMAGE_BASE
        return when (url.host.lowercase()) {
            "tmdb.org", "www.tmdb.org", "image.tmdb.org" -> DEFAULT_IMAGE_BASE
            else -> url.withPathSuffix(IMAGE_PATH)
        }
    }

    /**
     * Нормализация базового URL перед передачей в Retrofit.Builder(): гарантирует,
     * что адрес всегда заканчивается на «/3/». Благодаря этому пути в [TmdbApi]
     * можно писать без начального слэша и без «3/».
     */
    fun normalizeApiBase(baseUrl: String): String {
        if (baseUrl.isBlank()) return DEFAULT_API_BASE
        val url = baseUrl.trim().toHttpUrlOrNull() ?: return DEFAULT_API_BASE
        return url.withPathSuffix(API_PATH)
    }

    private fun HttpUrl.withPathSuffix(suffix: String): String {
        val current = encodedPath.trimEnd('/')
        val suffixPath = "/" + suffix.trim('/')
        val path = if (current.endsWith(suffixPath)) "$current/" else "$current$suffixPath/"
        return newBuilder()
            .encodedPath(path)
            .query(null)
            .fragment(null)
            .build()
            .toString()
    }
}
