package com.topikvideo.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color

/**
 * Рисует QR-код [text] на Compose Canvas: белый квадрат с чёрными модулями.
 * Матрица строится [QrEncoder] без сторонних библиотек; [quietZone] — белое поле в модулях.
 */
@Composable
fun QrCodeImage(
    text: String,
    modifier: Modifier = Modifier,
    quietZone: Int = 2,
) {
    val matrix = remember(text) { runCatching { QrEncoder.encode(text) }.getOrNull() }
    Canvas(modifier = modifier) {
        drawRect(Color.White)
        if (matrix == null) return@Canvas
        val modules = matrix.size + quietZone * 2
        val cell = size.minDimension / modules
        for (row in 0 until matrix.size) {
            for (col in 0 until matrix.size) {
                if (matrix.isDark(row, col)) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset((col + quietZone) * cell, (row + quietZone) * cell),
                        size = Size(cell, cell),
                    )
                }
            }
        }
    }
}
