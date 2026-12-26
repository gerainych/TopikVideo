package com.topikvideo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.topikvideo.app.ui.theme.TopikColors
import com.topikvideo.app.ui.theme.tvClickable

/**
 * Расширяющийся список для пульта D-Pad: заголовок показывает текущее значение,
 * по нажатию список раскрывается, каждое значение — отдельная фокусируемая строка.
 */
@Composable
fun <T> ExpandingList(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TopikColors.TextPrimary,
            fontWeight = FontWeight.SemiBold,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .tvClickable(shape, onClick = { expanded = !expanded })
                .background(TopikColors.FieldBackground)
                .border(2.dp, TopikColors.Outline, shape)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label(selected),
                style = MaterialTheme.typography.bodyLarge,
                color = TopikColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(12.dp))
            Arrow(up = expanded)
        }
        if (expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { option ->
                    val isSelected = option == selected
                    TvButton(
                        text = if (isSelected) "✓ ${label(option)}" else label(option),
                        primary = isSelected,
                        onClick = {
                            onSelect(option)
                            expanded = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** Треугольник вниз/вверх, нарисованный без material-icons. */
@Composable
private fun Arrow(up: Boolean) {
    Box(modifier = Modifier.size(18.dp)) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxWidth().size(18.dp)) {
            val w = size.width
            val h = size.height
            val path = androidx.compose.ui.graphics.Path().apply {
                if (up) {
                    moveTo(w * 0.2f, h * 0.65f)
                    lineTo(w * 0.5f, h * 0.32f)
                    lineTo(w * 0.8f, h * 0.65f)
                } else {
                    moveTo(w * 0.2f, h * 0.35f)
                    lineTo(w * 0.5f, h * 0.68f)
                    lineTo(w * 0.8f, h * 0.35f)
                }
                close()
            }
            drawPath(path, color = TopikColors.TextSecondary)
        }
    }
}
