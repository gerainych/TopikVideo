package com.topikvideo.app.data.update

/** Результат проверки свежего релиза через GitHub Releases API. */
sealed interface UpdateStatus {

    /** В BuildConfig не задан корректный URL репозитория. */
    data object NotConfigured : UpdateStatus

    /** Установлена последняя версия. */
    data class UpToDate(val current: String) : UpdateStatus

    /** Доступна новая версия; [apkUrl] — ссылка на APK из assets релиза (может быть null). */
    data class Available(val version: String, val apkUrl: String?) : UpdateStatus
}
