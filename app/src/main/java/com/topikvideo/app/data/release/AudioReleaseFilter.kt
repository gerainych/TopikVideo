package com.topikvideo.app.data.release

import com.topikvideo.app.data.torznab.TorznabItem

/**
 * Строгая фильтрация раздач по выбранному языку озвучки.
 *
 * Русский: украинские раздачи без русского перевода жёстко отбрасываются,
 * а релизы с явными русскими маркерами и 1080p поднимаются в начало выдачи.
 * Беларуская: сначала ищем белорусские раздачи (BEL/Бел/Мова), при отсутствии
 * используем русские. Украинский и прочие языки обрабатываются по тому же принципу.
 */
object AudioReleaseFilter {

    private val RUS_MARKERS = listOf(
        tokenRegex("RUS"), tokenRegex("Rus"), tokenRegex("Рус"), tokenRegex("RHS"),
        tokenRegex("Дубляж|Дублир"), tokenRegex("Лицензия"),
        tokenRegex("MVO"), tokenRegex("DVO"), tokenRegex("Lost[ ._-]?Film"),
        tokenRegex("(?:HD[ ._-]?)?Rezka"), tokenRegex("Многоголос"), tokenRegex("Двухголос"),
        tokenRegex("Авторск"), tokenRegex("AVO"), tokenRegex("Кубик"), tokenRegex("New[ ._-]?Studio"),
        tokenRegex("Bai?ba[ ._-]?Ko"), tokenRegex("Alex[ ._-]?Film"), tokenRegex("Jaskier"),
        tokenRegex("Amedia|Амедиа"), tokenRegex("Cold[ ._-]?Film"), tokenRegex("TV[ ._-]?Shows"),
        tokenRegex("Кураж"), tokenRegex("Viruse[ ._-]?Project"), tokenRegex("Idea[ ._-]?Film"),
        tokenRegex("Ani[ ._-]?Libria"), tokenRegex("New[ ._-]?Comers"),
    )

    private val UKR_MARKERS = listOf(
        tokenRegex("Ukr"), tokenRegex("Укр"), tokenRegex("Україн"), tokenRegex("Украин"),
        tokenRegex("Ukrain"), tokenRegex("UA", ignoreCase = false),
        tokenRegex("Toloka"), tokenRegex("Hurtom"), tokenRegex("DniproFilm"),
        tokenRegex("Цікава[ ._-]?Ідея"),
    )

    private val BEL_MARKERS = listOf(
        tokenRegex("BEL"), tokenRegex("Бел"), tokenRegex("Мова"), tokenRegex("Беларус"),
        tokenRegex("Belarus"),
    )

    private val FULL_HD = Regex("(?i)(?:1080p?|FHD|Full[ ._-]?HD)")

    fun hasRussian(title: String): Boolean = RUS_MARKERS.any { it.containsMatchIn(title) }

    fun hasUkrainian(title: String): Boolean = UKR_MARKERS.any { it.containsMatchIn(title) }

    fun hasBelarusian(title: String): Boolean = BEL_MARKERS.any { it.containsMatchIn(title) }

    fun isFullHd(title: String): Boolean = FULL_HD.containsMatchIn(title)

    /** Иностранная (укр./бел.) раздача без русского перевода — подлежит исключению. */
    private fun isForeignWithoutRussian(title: String): Boolean =
        (hasUkrainian(title) || hasBelarusian(title)) && !hasRussian(title)

    /** Фильтрует и упорядочивает раздачи под выбранный язык [targetCode] (ISO 639-1). */
    fun apply(items: List<TorznabItem>, targetCode: String): List<TorznabItem> = when (targetCode) {
        "ru" -> items.filterNot { isForeignWithoutRussian(it.title) }
            .sortedWith(
                compareByDescending<TorznabItem> { hasRussian(it.title) }
                    .thenByDescending { isFullHd(it.title) }
                    .thenByDescending { it.seeders ?: 0 },
            )

        "be" -> items.filter { hasBelarusian(it.title) }
            .ifEmpty { items.filterNot { isForeignWithoutRussian(it.title) } }

        "uk" -> items.filter { hasUkrainian(it.title) }
            .ifEmpty { items }

        else -> items
    }
}
