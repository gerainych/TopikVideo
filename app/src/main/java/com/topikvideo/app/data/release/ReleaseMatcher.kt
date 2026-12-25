package com.topikvideo.app.data.release

/** Что именно ищет зритель. */
data class ReleaseRequest(
    val titles: List<String>,
    val year: Int?,
    val isShow: Boolean,
    val season: Int? = null,
    val episode: Int? = null,
    val totalSeasons: Int = 0,
)

/** Отсеивает чужие фильмы, другие годы, сезоны и серии. */
object ReleaseMatcher {

    private val SEPARATORS = Regex("[^\\p{L}\\p{N}]+")
    private val SEGMENTS = Regex("[/|]")
    private val LEADING_TAGS = Regex("^\\s*(?:\\[[^\\]]*]\\s*)+")
    private val YEAR = tokenRegex("(?:19|20)\\d{2}")

    fun matches(releaseTitle: String, request: ReleaseRequest): Boolean =
        matchesName(releaseTitle, request.titles) &&
            if (request.isShow) matchesEpisode(releaseTitle, request) else matchesMovie(releaseTitle, request)

    /** Название должно начинать одну из частей заголовка («Русское / Original (2024)»). */
    private fun matchesName(releaseTitle: String, titles: List<String>): Boolean {
        val segments = releaseTitle.replace(LEADING_TAGS, "").split(SEGMENTS).map(::normalize)
        return titles.map(::normalize).filter { it.isNotBlank() }.any { name ->
            segments.any { it.startsWith(name) }
        }
    }

    private fun matchesMovie(title: String, request: ReleaseRequest): Boolean {
        val info = EpisodeParser.parse(title)
        if (info.seasons != null || info.episodes != null) return false
        val year = request.year ?: return true
        val years = YEAR.findAll(title).map { it.value.toInt() }.toList()
        return years.isEmpty() || years.any { it in year - 1..year + 1 }
    }

    private fun matchesEpisode(title: String, request: ReleaseRequest): Boolean {
        val season = request.season ?: return true
        val info = EpisodeParser.parse(title)
        // Без номера сезона раздачу можно принять, только если сезон у сериала один.
        val seasons = info.seasons ?: if (request.totalSeasons <= 1) 1..1 else return false
        if (season !in seasons) return false
        val episode = request.episode ?: return true
        return info.episodes?.contains(episode) ?: true
    }

    /** Нижний регистр, «ё» → «е», вместо знаков — пробелы; пробел в конце исключает частичные слова. */
    private fun normalize(value: String): String =
        value.lowercase().replace('ё', 'е').replace(SEPARATORS, " ").trim() + " "
}
