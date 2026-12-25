package com.topikvideo.app.data.release

/** Сезоны и серии, указанные в названии раздачи (null — не указано). */
data class EpisodeInfo(val seasons: IntRange?, val episodes: IntRange?)

object EpisodeParser {

    private const val DASH = "\\s*[-–—]\\s*"

    private val SXXEXX = tokenRegex("S(\\d{1,2})[ ._]?E(\\d{1,3})(?:$DASH(?:E)?(\\d{1,3}))?")
    private val CROSS = tokenRegex("(\\d{1,2})x(\\d{2})")
    private val SEASON_CODE = tokenRegex("S(\\d{1,2})(?:${DASH}S?(\\d{1,2}))?")
    private val SEASON_WORD = tokenRegex("(?:Сезоны?|Seasons?)\\s*:?\\s*(\\d{1,2})(?:$DASH(\\d{1,2}))?")
    private val SEASON_SUFFIX = tokenRegex("(\\d{1,2})(?:$DASH(\\d{1,2}))?(?:-?й)?\\s+сезоны?")
    private val EPISODE_WORD =
        tokenRegex("(?:Серии|Серия|Эпизоды?|Episodes?)\\s*:?\\s*(\\d{1,3})(?:$DASH(\\d{1,3}))?")
    private val EPISODE_SUFFIX = tokenRegex("(\\d{1,3})(?:$DASH(\\d{1,3}))?\\s+(?:серии|серия)")

    fun parse(title: String): EpisodeInfo {
        SXXEXX.find(title)?.let { match ->
            val (season, from, to) = match.destructured
            return EpisodeInfo(range(season, ""), range(from, to))
        }
        CROSS.find(title)?.let { match ->
            val (season, episode) = match.destructured
            return EpisodeInfo(range(season, ""), range(episode, ""))
        }
        // «2 сезон: 1-10 серии»: число перед словом «сезон» важнее числа после него.
        val season = SEASON_CODE.find(title) ?: SEASON_SUFFIX.find(title) ?: SEASON_WORD.find(title)
        val episode = EPISODE_WORD.find(title) ?: EPISODE_SUFFIX.find(title)
        return EpisodeInfo(
            seasons = season?.let { range(it.groupValues[1], it.groupValues[2]) },
            episodes = episode?.let { range(it.groupValues[1], it.groupValues[2]) },
        )
    }

    private fun range(from: String, to: String): IntRange? {
        val start = from.toIntOrNull() ?: return null
        val end = to.toIntOrNull() ?: start
        return start..maxOf(start, end)
    }
}
