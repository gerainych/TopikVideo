package com.topikvideo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.topikvideo.app.ui.theme.TopikColors
import com.topikvideo.app.ui.theme.tvClickable

@Composable
fun TvButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(14.dp)
    val background = when {
        !enabled -> TopikColors.Outline
        primary -> TopikColors.Accent
        else -> TopikColors.FieldBackground
    }
    Box(
        modifier = modifier
            .tvClickable(shape, enabled = enabled, onClick = onClick)
            .background(background)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = if (primary && enabled) TopikColors.AccentOn else TopikColors.TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
fun TvChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .tvClickable(shape, onClick = onClick)
            .background(if (selected) TopikColors.Accent else TopikColors.FieldBackground)
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) TopikColors.AccentOn else TopikColors.TextPrimary,
            maxLines = 1,
        )
    }
}

/** Квадратный чекбокс, удобный для пульта: фокус — белая рамка, отметка — галочка. */
@Composable
fun TvCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .size(40.dp)
            .tvClickable(shape, focusedScale = 1.1f, onClick = { onCheckedChange(!checked) })
            .background(if (checked) TopikColors.Accent else TopikColors.FieldBackground)
            .border(2.dp, if (checked) TopikColors.Accent else TopikColors.Outline, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Text(
                text = "✓",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = TopikColors.AccentOn,
            )
        }
    }
}
