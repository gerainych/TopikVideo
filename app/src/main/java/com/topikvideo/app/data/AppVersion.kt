package com.topikvideo.app.data

import com.topikvideo.app.BuildConfig

/** Единое отображение версии приложения с каналом сборки (Stable / Beta). */
object AppVersion {

    /** «Stable» или «Beta» — по флагу сборки. */
    val channel: String get() = if (BuildConfig.IS_STABLE) "Stable" else "Beta"

    /** «1.3.3 (Beta)». */
    val short: String get() = "${BuildConfig.VERSION_NAME} ($channel)"

    /** «Версия 1.3.3 (Beta) • 27.12.2026». */
    val full: String get() = "Версия $short • ${BuildConfig.BUILD_DATE}"
}
