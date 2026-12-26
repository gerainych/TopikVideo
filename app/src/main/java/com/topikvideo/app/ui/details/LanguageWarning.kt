package com.topikvideo.app.ui.details

import com.topikvideo.app.domain.model.ReleaseLanguage
import com.topikvideo.app.domain.model.ReleaseOption

/**
 * Предупреждение, если фактический язык раздачи не совпадает с выбранным языком озвучки.
 * Для раздач без явных маркеров используется оригинальный язык TMDB.
 */
object LanguageWarning {

    fun forOption(option: ReleaseOption, targetCode: String, tmdbOriginal: String?): String? {
        val language = option.language
        if (language == ReleaseLanguage.UNKNOWN) {
            val original = tmdbOriginal?.trim()?.takeIf { it.isNotBlank() } ?: return null
            if (original.equals(targetCode, ignoreCase = true)) return null
            return "Внимание: видео на другом языке (${displayName(original)})"
        }
        if (language.code.equals(targetCode, ignoreCase = true)) return null
        return "Внимание: видео на другом языке (${displayName(language.code)})"
    }

    private fun displayName(code: String?): String = when (code) {
        "ru" -> "Русский"
        "uk" -> "Украинский"
        "be" -> "Беларуская"
        "en" -> "Английский / оригинал"
        null -> "оригинал"
        else -> code
    }
}
