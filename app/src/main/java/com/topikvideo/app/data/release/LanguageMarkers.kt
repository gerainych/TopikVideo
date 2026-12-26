package com.topikvideo.app.data.release

import com.topikvideo.app.domain.model.ReleaseLanguage

/**
 * Явные маркеры языка в названии раздачи. Используются и фильтром озвучки,
 * и определением фактического языка раздачи (для предупреждающего бейджа).
 */
object LanguageMarkers {

    /** Русская озвучка/студии: дубляж, лицензия, многоголосые студии и т.п. */
    val RUSSIAN = listOf(
        tokenRegex("RUS"), tokenRegex("Rus"), tokenRegex("Рус"), tokenRegex("RHS"),
        tokenRegex("Дубляж|Дублир|Дублирован"), tokenRegex("Лицензия"),
        tokenRegex("MVO"), tokenRegex("DVO"), tokenRegex("Lost[ ._-]?Film"),
        tokenRegex("(?:HD[ ._-]?)?Rezka"), tokenRegex("Многоголос"), tokenRegex("Двухголос"),
        tokenRegex("Авторск"), tokenRegex("AVO"), tokenRegex("Кубик"), tokenRegex("New[ ._-]?Studio"),
        tokenRegex("Bai?ba[ ._-]?Ko"), tokenRegex("Alex[ ._-]?Film"), tokenRegex("Jaskier"),
        tokenRegex("Amedia|Амедиа"), tokenRegex("Cold[ ._-]?Film"), tokenRegex("TV[ ._-]?Shows"),
        tokenRegex("Кураж"), tokenRegex("Viruse[ ._-]?Project"), tokenRegex("Idea[ ._-]?Film"),
        tokenRegex("Ani[ ._-]?Libria"), tokenRegex("New[ ._-]?Comers"),
        tokenRegex("Red[ ._-]?Head[ ._-]?Sound"), tokenRegex("Octopus"),
        tokenRegex("Пифагор"), tokenRegex("Мост[ ._-]?Фильм"), tokenRegex("СНГ"),
    )

    val UKRAINIAN = listOf(
        tokenRegex("Ukr"), tokenRegex("Укр"), tokenRegex("Україн"), tokenRegex("Украин"),
        tokenRegex("Ukrain"), tokenRegex("UA", ignoreCase = false),
        tokenRegex("Toloka"), tokenRegex("Hurtom"), tokenRegex("DniproFilm"),
        tokenRegex("Цікава[ ._-]?Ідея"),
    )

    val BELARUSIAN = listOf(
        tokenRegex("BEL"), tokenRegex("Бел"), tokenRegex("Мова"), tokenRegex("Беларус"),
        tokenRegex("Belarus"),
    )

    /** Английский язык / оригинальная дорожка. */
    val ENGLISH = listOf(
        tokenRegex("Eng"), tokenRegex("English"),
        tokenRegex("Original(?![ ._-]?Soundtrack)"), tokenRegex("Оригинал(?:ьная)?"),
    )

    fun hasRussian(title: String): Boolean = RUSSIAN.any { it.containsMatchIn(title) }

    fun hasUkrainian(title: String): Boolean = UKRAINIAN.any { it.containsMatchIn(title) }

    fun hasBelarusian(title: String): Boolean = BELARUSIAN.any { it.containsMatchIn(title) }

    fun hasEnglish(title: String): Boolean = ENGLISH.any { it.containsMatchIn(title) }

    /** Маркеры выбранного языка озвучки (группа A). */
    fun targetMarkers(code: String): List<Regex> = when (code) {
        "ru" -> RUSSIAN
        "uk" -> UKRAINIAN
        "be" -> BELARUSIAN
        "en" -> ENGLISH
        else -> emptyList()
    }

    /** Явные маркеры другого языка относительно выбранного (группа C). */
    fun foreignMarkers(code: String): List<Regex> = when (code) {
        "ru" -> UKRAINIAN + BELARUSIAN + ENGLISH
        "uk" -> RUSSIAN + BELARUSIAN + ENGLISH
        "en" -> RUSSIAN + UKRAINIAN + BELARUSIAN
        "be" -> UKRAINIAN + ENGLISH
        else -> emptyList()
    }

    /** Фактический язык раздачи по маркерам названия. */
    fun detect(title: String): ReleaseLanguage = when {
        hasRussian(title) -> ReleaseLanguage.RUSSIAN
        hasUkrainian(title) -> ReleaseLanguage.UKRAINIAN
        hasBelarusian(title) -> ReleaseLanguage.BELARUSIAN
        hasEnglish(title) -> ReleaseLanguage.ENGLISH
        else -> ReleaseLanguage.UNKNOWN
    }
}
