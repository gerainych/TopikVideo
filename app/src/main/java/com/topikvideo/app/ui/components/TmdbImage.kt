package com.topikvideo.app.ui.components

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import coil.request.ImageRequest
import coil.size.Size
import coil.transform.Transformation
import com.topikvideo.app.data.settings.InterfaceMode
import com.topikvideo.app.ui.theme.LocalInterfaceMode

/** Картинка TMDB с размером и эффектами под выбранный режим интерфейса. */
@Composable
fun rememberTmdbImage(url: String?, backdrop: Boolean = false): ImageRequest {
    val context = LocalContext.current
    val mode = LocalInterfaceMode.current
    return remember(url, mode, backdrop) {
        val quality = mode == InterfaceMode.QUALITY
        val size = when {
            backdrop -> if (quality) "w1280" else "w780"
            else -> if (quality) "w500" else "w342"
        }
        ImageRequest.Builder(context)
            .data(url?.replace(TMDB_SIZE, "/t/p/$size/"))
            .crossfade(quality)
            .apply { if (quality && backdrop) transformations(BlurTransformation) }
            .build()
    }
}

private val TMDB_SIZE = Regex("/t/p/(w\\d+|original)/")

/**
 * Дешёвое размытие уменьшением картинки: один раз при загрузке и на всех версиях Android
 * (Modifier.blur работает только с Android 12).
 */
private object BlurTransformation : Transformation {
    override val cacheKey: String = "topik-blur"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val small = Bitmap.createScaledBitmap(input, scaled(input.width, 8), scaled(input.height, 8), true)
        return Bitmap.createScaledBitmap(small, scaled(input.width, 3), scaled(input.height, 3), true)
    }

    private fun scaled(value: Int, divider: Int) = (value / divider).coerceAtLeast(1)
}
