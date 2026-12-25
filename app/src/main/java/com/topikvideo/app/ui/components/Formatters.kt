package com.topikvideo.app.ui.components

import com.topikvideo.app.domain.model.MediaSummary
import com.topikvideo.app.domain.model.MediaType
import java.util.Locale

/** «ММ:СС», для длинных — «Ч:ММ:СС». */
fun formatTime(millis: Long): String {
    val total = millis / 1000
    val hours = total / 3600
    val minutes = total % 3600 / 60
    val seconds = total % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(Locale.ROOT, hours, minutes, seconds)
    } else {
        "%02d:%02d".format(Locale.ROOT, minutes, seconds)
    }
}

fun formatSize(bytes: Long): String = "%.1f ГБ".format(Locale("ru"), bytes / 1_073_741_824.0)

fun formatRating(rating: Double): String = "★ %.1f".format(Locale.ROOT, rating)

fun MediaSummary.caption(): String = listOfNotNull(
    year?.toString(),
    if (type == MediaType.TV) "сериал" else null,
    rating?.let(::formatRating),
).joinToString(" · ")
