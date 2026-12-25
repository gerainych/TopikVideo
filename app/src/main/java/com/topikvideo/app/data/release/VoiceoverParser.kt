package com.topikvideo.app.data.release

import com.topikvideo.app.domain.model.Voiceover

/** Извлекает озвучки и студии из названия раздачи. */
object VoiceoverParser {

    private val studios: List<Pair<Voiceover, Regex>> = listOf(
        Voiceover.HDREZKA to tokenRegex("(?:HD[ ._-]?)?Rezka(?:[ ._-]?Studio)?"),
        Voiceover.LOSTFILM to tokenRegex("Lost[ ._-]?Film(?:\\.TV)?"),
        Voiceover.KUBIK to tokenRegex("Кубик[ ._-]?в[ ._-]?Кубе|Kubik[ ._-]?v[ ._-]?Kube|Cube[ ._-]?in[ ._-]?Cube"),
        Voiceover.NEWSTUDIO to tokenRegex("New[ ._-]?Studio"),
        Voiceover.BAIBAKO to tokenRegex("Bai?ba[ ._-]?Ko"),
        Voiceover.ALEXFILM to tokenRegex("Alex[ ._-]?Film"),
        Voiceover.JASKIER to tokenRegex("Jaskier"),
        Voiceover.NEWCOMERS to tokenRegex("New[ ._-]?Comers"),
        Voiceover.AMEDIA to tokenRegex("Amedia|Амедиа"),
        Voiceover.COLDFILM to tokenRegex("Cold[ ._-]?Film"),
        Voiceover.TVSHOWS to tokenRegex("TV[ ._-]?Shows"),
        Voiceover.KURAZH to tokenRegex("Кураж[ ._-]?Бамбей|Kuraj[ ._-]?Bambey"),
        Voiceover.VIRUSEPROJECT to tokenRegex("Viruse[ ._-]?Project"),
        Voiceover.IDEAFILM to tokenRegex("Idea[ ._-]?Film"),
        Voiceover.ANILIBRIA to tokenRegex("Ani[ ._-]?Libria(?:\\.TV)?"),
    )

    private val DUB = tokenRegex("Дубляж|Дублир(?:ованный|\\.)?|Dub(?:bed)?|Лицензия|iTunes")
    private val MULTI = tokenRegex("MVO|Многоголос(?:ый|ая)?")
    private val DUAL = tokenRegex("DVO|Двухголос(?:ый|ая)?")
    private val AUTHOR = tokenRegex("AVO|Авторск(?:ий|ая)")
    private val ORIGINAL = tokenRegex("Original(?![ ._-]?Soundtrack)|Оригинал(?:ьная)?")

    /** Краткие метки после «|»: D — дубляж, P — многоголосый, L — двухголосый, A — авторский. */
    private val SHORT_MARKS = Regex("\\|\\s*((?:[DPLA][12]?)(?:\\s*[,+]\\s*(?:[DPLA][12]?))*)\\s*(?=\\||$)")

    private val CYRILLIC = Regex("\\p{IsCyrillic}")

    fun parse(title: String): Set<Voiceover> {
        val found = mutableSetOf<Voiceover>()
        studios.forEach { (voiceover, regex) -> if (regex.containsMatchIn(title)) found += voiceover }
        val hasStudio = found.isNotEmpty()

        val marks = SHORT_MARKS.findAll(title)
            .flatMap { it.groupValues[1].split(',', '+') }
            .mapNotNull { it.trim().firstOrNull() }
            .toSet()

        if (DUB.containsMatchIn(title) || 'D' in marks) found += Voiceover.DUB
        // Тип перевода не уточняет ничего, если студия уже известна.
        if (!hasStudio) {
            if (MULTI.containsMatchIn(title) || 'P' in marks) found += Voiceover.MULTI
            if (DUAL.containsMatchIn(title) || 'L' in marks) found += Voiceover.DUAL
            if (AUTHOR.containsMatchIn(title) || 'A' in marks) found += Voiceover.AUTHOR
        }
        if (ORIGINAL.containsMatchIn(title)) found += Voiceover.ORIGINAL

        if (found.isEmpty()) {
            // Название целиком на латинице без пометок — как правило, релиз без перевода.
            found += if (CYRILLIC.containsMatchIn(title)) Voiceover.UNKNOWN else Voiceover.ORIGINAL
        }
        return found
    }
}
