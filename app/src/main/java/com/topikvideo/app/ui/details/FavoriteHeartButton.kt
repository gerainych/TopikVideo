package com.topikvideo.app.ui.details

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas

private val HEART_RED = Color(0xFFE53935)
private val HEART_ORANGE = Color(0xFFFF9800)

/**
 * Кнопка-значок «В избранное» рядом с «Смотреть». Прозрачный фон, оранжевая рамка,
 * векторное сердечко с чёрной окантовкой; в избранном заливается насыщенным красным.
 * При фокусе D-Pad добавляется белая/оранжевая подсветка контура.
 */
@Composable
fun FavoriteHeartButton(
    favorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, label = "heartScale")
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .size(56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(if (focused) Color(0x22FFFFFF) else Color.Transparent)
            .border(2.dp, if (focused) Color.White else HEART_ORANGE, shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().padding(13.dp)) {
            val path = heartPath(size)
            if (focused) {
                drawPath(path, color = HEART_ORANGE.copy(alpha = 0.6f), style = Stroke(width = 7.dp.toPx()))
            }
            if (favorite) {
                drawPath(path, color = HEART_RED, style = Fill)
            }
            drawPath(path, color = Color.Black, style = Stroke(width = 3.dp.toPx()))
        }
    }
}

/** Векторный контур сердца, вписанный в заданный размер. */
private fun heartPath(size: androidx.compose.ui.geometry.Size): Path {
    val w = size.width
    val h = size.height
    return Path().apply {
        moveTo(w * 0.5f, h * 0.30f)
        cubicTo(w * 0.40f, h * 0.06f, w * 0.06f, h * 0.12f, w * 0.06f, h * 0.42f)
        cubicTo(w * 0.06f, h * 0.68f, w * 0.36f, h * 0.82f, w * 0.5f, h * 0.95f)
        cubicTo(w * 0.64f, h * 0.82f, w * 0.94f, h * 0.68f, w * 0.94f, h * 0.42f)
        cubicTo(w * 0.94f, h * 0.12f, w * 0.60f, h * 0.06f, w * 0.5f, h * 0.30f)
        close()
    }
}
