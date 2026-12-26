package com.topikvideo.app.ui.details

import com.topikvideo.app.domain.model.ReleaseCatalog
import com.topikvideo.app.domain.model.ReleaseLanguage
import com.topikvideo.app.domain.model.ReleaseOption

/**
 * Предупреждение о чужом языке показывается ТОЛЬКО если среди всех найденных раздач
 * нет ни одного варианта с русской озвучкой (например, доступны только ENG/Original
 * или UKR без RUS). Для раздач без явных маркеров используется оригинальный язык TMDB.
 */
object LanguageWarning {

    /** Предупреждение по всему каталогу раздач; null — предупреждать не о чем. */
    fun forCatalog(catalog: ReleaseCatalog?, targetCode: String, tmdbOriginal: String?): String? {
        val options = catalog?.groups.orEmpty()
            .flatMap { group -> group.voiceovers.flatMap { it.options } }
            .distinctBy { it.id }
        if (options.isEmpty()) return null
        if (targetCode == "ru") {
            if (options.any { it.hasRussianAudio }) return null
            return warning(options.firstNotNullOfOrNull { it.foreignCode() } ?: tmdbOriginal)
        }
        if (options.any { it.language.code.equals(targetCode, ignoreCase = true) }) return null
        return warning(options.firstNotNullOfOrNull { it.foreignCode() } ?: tmdbOriginal)
    }

    /** Предупреждение для одной раздачи (используется в списке раздач). */
    fun forOption(option: ReleaseOption, targetCode: String, tmdbOriginal: String?): String? {
        if (targetCode == "ru") {
            return if (option.hasRussianAudio) null else warning(option.foreignCode() ?: tmdbOriginal)
        }
        if (option.language.code.equals(targetCode, ignoreCase = true)) return null
        if (option.language == ReleaseLanguage.UNKNOWN) {
            val original = tmdbOriginal?.trim()?.takeIf { it.isNotBlank() } ?: return null
            if (original.equals(targetCode, ignoreCase = true)) return null
            return warning(original)
        }
        return warning(option.language.code)
    }

    /** Код фактического языка раздачи, если он явно определён и не «оригинал». */
    private fun ReleaseOption.foreignCode(): String? =
        language.takeUnless { it == ReleaseLanguage.UNKNOWN }?.code

    private fun warning(code: String?): String =
        "Внимание: видео на другом языке (${displayName(code)})"

    private fun displayName(code: String?): String = when (code?.lowercase()) {
        "ru" -> "Русский"
        "uk" -> "Украинский"
        "be" -> "Беларуская"
        "en" -> "Английский / оригинал"
        null -> "оригинал"
        else -> code
    }
}
