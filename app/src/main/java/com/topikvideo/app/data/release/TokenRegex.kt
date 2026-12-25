package com.topikvideo.app.data.release

/**
 * Регулярное выражение, совпадающее только с отдельным «словом».
 * Стандартный \b по-разному работает с кириллицей на JVM и Android, поэтому границы заданы явно.
 */
internal fun tokenRegex(pattern: String, ignoreCase: Boolean = true): Regex {
    val bounded = "(?<![\\p{L}\\p{N}])(?:$pattern)(?![\\p{L}\\p{N}])"
    return if (ignoreCase) Regex(bounded, RegexOption.IGNORE_CASE) else Regex(bounded)
}
