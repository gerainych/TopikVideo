package com.topikvideo.app.domain.model

/** Разрешение видео; порядок объявления — порядок показа зрителю. */
enum class VideoQuality(val label: String) {
    UHD_4K("4K"),
    FULL_HD("1080p"),
    HD("720p"),
    OTHER("Другое качество"),
}

/** Озвучка / студия; порядок объявления — порядок показа зрителю. */
enum class Voiceover(val label: String) {
    DUB("Дубляж"),
    HDREZKA("HDRezka"),
    LOSTFILM("LostFilm"),
    KUBIK("Кубик в кубе"),
    NEWSTUDIO("NewStudio"),
    BAIBAKO("BaibaKo"),
    ALEXFILM("AlexFilm"),
    JASKIER("Jaskier"),
    NEWCOMERS("NewComers"),
    AMEDIA("Amedia"),
    COLDFILM("ColdFilm"),
    TVSHOWS("TVShows"),
    KURAZH("Кураж-Бамбей"),
    VIRUSEPROJECT("ViruseProject"),
    IDEAFILM("IdeaFilm"),
    ANILIBRIA("AniLibria"),
    MULTI("Многоголосый"),
    DUAL("Двухголосый"),
    AUTHOR("Авторский"),
    ORIGINAL("Оригинал"),
    UNKNOWN("Озвучка не указана"),
}

/** Фактический язык раздачи, определённый по маркерам в названии. */
enum class ReleaseLanguage(val label: String, val code: String?) {
    RUSSIAN("Русский", "ru"),
    UKRAINIAN("Украинский", "uk"),
    BELARUSIAN("Беларуская", "be"),
    ENGLISH("Английский", "en"),
    UNKNOWN("Не указан / оригинал", null),
}

/** Откуда запускать воспроизведение. Зрителю не показывается. */
sealed class PlaybackSource {
    class Magnet(val uri: String) : PlaybackSource()

    /** Ссылка индексатора на .torrent (может перенаправлять на magnet). */
    class TorrentUrl(val url: String) : PlaybackSource()

    /** Прямой онлайн-поток (.m3u8/.mp4) от внешнего JS-парсера — минуя TorrServer. */
    class Online(val url: String, val headers: Map<String, String> = emptyMap()) : PlaybackSource()
}

/** Прямой онлайн-поток, найденный внешним JS-парсером. */
data class OnlineStream(
    val title: String,
    val quality: String,
    val voice: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
)

/** Вариант просмотра без технических P2P-метрик. */
class ReleaseOption(
    val id: String,
    val quality: VideoQuality,
    val hdr: Boolean,
    val dolbyVision: Boolean,
    val voiceovers: Set<Voiceover>,
    val sizeBytes: Long?,
    /** true — раздача содержит несколько серий (сезон или его часть). */
    val isSeasonPack: Boolean,
    val source: PlaybackSource,
    /** Количество сидов на момент поиска — для «Быстрого просмотра». */
    val seeders: Int = 0,
    /** Экранка (CAMRip/TS и т.п.) — не годится для быстрого просмотра. */
    val camrip: Boolean = false,
    /** Фактический язык раздачи по маркерам названия (для предупреждения о языке). */
    val language: ReleaseLanguage = ReleaseLanguage.UNKNOWN,
    /** Исходное название раздачи с индексатора — показывается в полном списке. */
    val title: String = "",
    /** true — прямой онлайн-поток от внешнего JS-парсера (бейдж «[Онлайн]»). */
    val online: Boolean = false,
) {
    /** Есть ли в раздаче русская озвучка/студия. */
    val hasRussian: Boolean get() = voiceovers.any { it.isRussian }

    /**
     * Русская озвучка/аудиодорожка: явный русский язык в заголовке, известная русская
     * студия/тип перевода или кириллический релиз без иных языковых маркеров.
     * Оригинал и явно чужой язык русским не считаются.
     */
    val hasRussianAudio: Boolean
        get() = language == ReleaseLanguage.RUSSIAN ||
            voiceovers.any { it in RUSSIAN_AUDIO_VOICEOVERS } ||
            (language == ReleaseLanguage.UNKNOWN && Voiceover.UNKNOWN in voiceovers)
}

/** Русская озвучка/студия; оригинал без перевода русским не считается. */
val Voiceover.isRussian: Boolean get() = this != Voiceover.ORIGINAL

/** Явные русские студии и типы перевода (без «оригинала» и «не указано»). */
private val RUSSIAN_AUDIO_VOICEOVERS = setOf(
    Voiceover.DUB,
    Voiceover.HDREZKA,
    Voiceover.LOSTFILM,
    Voiceover.KUBIK,
    Voiceover.NEWSTUDIO,
    Voiceover.BAIBAKO,
    Voiceover.ALEXFILM,
    Voiceover.JASKIER,
    Voiceover.NEWCOMERS,
    Voiceover.AMEDIA,
    Voiceover.COLDFILM,
    Voiceover.TVSHOWS,
    Voiceover.KURAZH,
    Voiceover.VIRUSEPROJECT,
    Voiceover.IDEAFILM,
    Voiceover.ANILIBRIA,
    Voiceover.MULTI,
    Voiceover.DUAL,
    Voiceover.AUTHOR,
)

data class VoiceoverGroup(val voiceover: Voiceover, val options: List<ReleaseOption>)

data class QualityGroup(val quality: VideoQuality, val voiceovers: List<VoiceoverGroup>)

data class ReleaseCatalog(val groups: List<QualityGroup>) {
    val isEmpty: Boolean get() = groups.isEmpty()
}

/** Данные TMDB вместе с раздачами: ошибка поиска раздач не мешает показать карточку. */
data class MediaWithReleases(
    val details: MediaDetails,
    val releases: Result<ReleaseCatalog>,
)
