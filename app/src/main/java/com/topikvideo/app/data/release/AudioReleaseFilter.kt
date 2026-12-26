package com.topikvideo.app.data.release

import com.topikvideo.app.data.torznab.TorznabItem

/** Группа раздачи относительно выбранного языка озвучки. */
enum class LanguageGroup { TARGET, NEUTRAL, FOREIGN }

/**
 * Мягкая сортировка раздач по выбранному языку озвучки. Ничего не скрывается.
 *
 * Группа A (TARGET): явные маркеры выбранного языка — поднимаются наверх.
 * Группа B (NEUTRAL): без явных языковых маркеров в названии.
 * Группа C (FOREIGN): явные маркеры другого языка — остаются в списке внизу.
 *
 * Все найденные раздачи сохраняются, поэтому при наличии хотя бы одной раздачи
 * всегда формируются карточки качества и работает кнопка «Смотреть».
 */
object AudioReleaseFilter {

    private val FULL_HD = Regex("(?i)(?:1080p?|FHD|Full[ ._-]?HD)")

    fun hasRussian(title: String): Boolean = LanguageMarkers.hasRussian(title)

    fun hasUkrainian(title: String): Boolean = LanguageMarkers.hasUkrainian(title)

    fun hasBelarusian(title: String): Boolean = LanguageMarkers.hasBelarusian(title)

    fun isFullHd(title: String): Boolean = FULL_HD.containsMatchIn(title)

    /** Относит раздачу к группе A/B/C относительно языка [targetCode] (ISO 639-1). */
    fun group(title: String, targetCode: String): LanguageGroup {
        if (LanguageMarkers.targetMarkers(targetCode).any { it.containsMatchIn(title) }) return LanguageGroup.TARGET
        if (LanguageMarkers.foreignMarkers(targetCode).any { it.containsMatchIn(title) }) return LanguageGroup.FOREIGN
        return LanguageGroup.NEUTRAL
    }

    /** Мягко упорядочивает раздачи под выбранный язык [targetCode] (ISO 639-1), ничего не удаляя. */
    fun apply(items: List<TorznabItem>, targetCode: String): List<TorznabItem> =
        items.sortedWith(
            compareBy<TorznabItem> { group(it.title, targetCode).ordinal }
                .thenByDescending { isFullHd(it.title) }
                .thenByDescending { it.seeders ?: 0 },
        )
}
