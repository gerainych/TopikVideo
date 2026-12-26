package com.topikvideo.app.data.release

import com.topikvideo.app.data.torznab.TorznabItem

/** Группа раздачи относительно выбранного языка озвучки. */
enum class LanguageGroup { TARGET, NEUTRAL, FOREIGN }

/**
 * Умный фильтр раздач по выбранному языку озвучки с безопасным откатом.
 *
 * Группа A (TARGET): явные маркеры выбранного языка.
 * Группа B (NEUTRAL): без явных языковых маркеров в названии.
 * Группа C (FOREIGN): явные маркеры другого языка.
 *
 * Выдача: если есть A — показываем A + B (C скрыта); иначе B; иначе C.
 * Благодаря откату главная кнопка «Смотреть» не блокируется, пока раздачи есть.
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

    /** Фильтрует и упорядочивает раздачи под выбранный язык [targetCode] (ISO 639-1). */
    fun apply(items: List<TorznabItem>, targetCode: String): List<TorznabItem> {
        val target = items.filter { group(it.title, targetCode) == LanguageGroup.TARGET }
        val neutral = items.filter { group(it.title, targetCode) == LanguageGroup.NEUTRAL }
        val foreign = items.filter { group(it.title, targetCode) == LanguageGroup.FOREIGN }
        return when {
            target.isNotEmpty() -> target.sortedWith(bestFirst) + neutral.sortedWith(bestFirst)
            neutral.isNotEmpty() -> neutral.sortedWith(bestFirst)
            else -> foreign.sortedWith(bestFirst)
        }
    }

    private val bestFirst = compareByDescending<TorznabItem> { isFullHd(it.title) }
        .thenByDescending { it.seeders ?: 0 }
}
