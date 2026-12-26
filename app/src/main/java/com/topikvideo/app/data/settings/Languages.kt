package com.topikvideo.app.data.settings

/** Язык интерфейса приложения и соответствующий язык запросов TMDB. */
enum class AppLanguage(val code: String, val tmdbLanguage: String, val label: String) {
    RUSSIAN("ru", "ru-RU", "Русский"),
    ENGLISH("en", "en-US", "English"),
    UKRAINIAN("uk", "uk-UA", "Українська"),
    ;

    companion object {
        val DEFAULT = RUSSIAN

        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: DEFAULT
    }
}

/** Вариант языка звуковых дорожек в настройках плеера. */
data class AudioLanguageOption(val key: String, val label: String)

/**
 * Языки интерфейса, региональные языки озвучки и их связь со страной по IP.
 *
 * Беларусь (BY) — особый регион: доступны только «Русский» и «Беларуская»,
 * украинский язык исключён из выбора и автоподбора.
 */
object Languages {

    /** «Как язык интерфейса» — подставляется язык, выбранный для интерфейса. */
    const val AUTO = "auto"

    /** Человекочитаемые названия языков по коду ISO 639-1. */
    private val LABELS = linkedMapOf(
        "ru" to "Русский",
        "en" to "English",
        "uk" to "Українська",
        "be" to "Беларуская",
        "kk" to "Қазақша",
        "de" to "Deutsch",
        "fr" to "Français",
        "es" to "Español",
        "it" to "Italiano",
        "tr" to "Türkçe",
        "pl" to "Polski",
        "pt" to "Português",
        "ja" to "日本語",
        "ko" to "한국어",
        "zh" to "中文",
        "ar" to "العربية",
        "hy" to "Հայերեն",
        "ka" to "ქართული",
        "az" to "Azərbaycan",
        "uz" to "Oʻzbek",
        "ro" to "Română",
        "bg" to "Български",
        "sr" to "Српски",
        "el" to "Ελληνικά",
        "nl" to "Nederlands",
        "sv" to "Svenska",
        "cs" to "Čeština",
        "he" to "עברית",
        "hi" to "हिन्दी",
        "lv" to "Latviešu",
        "lt" to "Lietuvių",
        "et" to "Eesti",
        "fi" to "Suomi",
        "no" to "Norsk",
        "da" to "Dansk",
        "hu" to "Magyar",
        "vi" to "Tiếng Việt",
        "th" to "ไทย",
        "fa" to "فارسی",
    )

    /** Государственный/основной язык страны по коду ISO 3166-1 alpha-2. */
    private val COUNTRY_LANGUAGE = mapOf(
        "BY" to "be", "UA" to "uk", "KZ" to "kk", "RU" to "ru", "US" to "en",
        "GB" to "en", "DE" to "de", "FR" to "fr", "ES" to "es", "IT" to "it",
        "TR" to "tr", "PL" to "pl", "PT" to "pt", "BR" to "pt", "JP" to "ja",
        "KR" to "ko", "CN" to "zh", "TW" to "zh", "AR" to "ar", "EG" to "ar",
        "AM" to "hy", "GE" to "ka", "AZ" to "az", "UZ" to "uz", "RO" to "ro",
        "MD" to "ro", "BG" to "bg", "RS" to "sr", "GR" to "el", "NL" to "nl",
        "SE" to "sv", "CZ" to "cs", "IL" to "he", "IN" to "hi", "LV" to "lv",
        "LT" to "lt", "EE" to "et", "FI" to "fi", "NO" to "no", "DK" to "da",
        "HU" to "hu", "VN" to "vi", "TH" to "th", "IR" to "fa",
    )

    fun isBelarus(regionCountry: String?): Boolean =
        regionCountry?.equals("BY", ignoreCase = true) == true

    /** Список вариантов «Язык звуковых дорожек» для региона. */
    fun audioOptions(regionCountry: String?): List<AudioLanguageOption> {
        if (isBelarus(regionCountry)) {
            return listOf(
                AudioLanguageOption("ru", "Русский"),
                AudioLanguageOption("be", "Беларуская"),
            )
        }
        val options = mutableListOf(
            AudioLanguageOption(AUTO, "Как язык интерфейса"),
            AudioLanguageOption("ru", "Русский"),
            AudioLanguageOption("en", "English"),
            AudioLanguageOption("uk", "Українська"),
        )
        val countryLang = regionCountry?.let { COUNTRY_LANGUAGE[it.trim().uppercase()] }
        if (countryLang != null && options.none { it.key == countryLang }) {
            val label = LABELS[countryLang]
            if (label != null) options.add(AudioLanguageOption(countryLang, label))
        }
        return options
    }

    /** Язык по умолчанию для региона: BY — русский, иначе «как язык интерфейса». */
    fun defaultAudioKey(regionCountry: String?): String =
        if (isBelarus(regionCountry)) "ru" else AUTO

    /** Приводит сохранённое значение к допустимому для текущего региона. */
    fun sanitizeAudioKey(key: String?, regionCountry: String?): String =
        key?.takeIf { candidate -> audioOptions(regionCountry).any { it.key == candidate } }
            ?: defaultAudioKey(regionCountry)

    fun labelForKey(key: String): String = if (key == AUTO) "Как язык интерфейса" else LABELS[key] ?: key

    /** Реальный код языка для фильтра раздач и выбора аудиодорожки. */
    fun resolveAudioCode(key: String, uiLanguage: AppLanguage): String =
        if (key == AUTO) uiLanguage.code else key
}
