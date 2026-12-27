package com.topikvideo.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.topikvideo.app.data.settings.ButtonStyle
import com.topikvideo.app.ui.theme.LocalButtonStyle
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
    when (LocalButtonStyle.current) {
        ButtonStyle.MODERN -> ModernButton(text, onClick, modifier, primary, enabled)
        ButtonStyle.KEYBOARD -> KeyboardButton(text, onClick, modifier, primary, enabled)
        ButtonStyle.MENU -> MenuButton(text, onClick, modifier, primary, enabled)
    }
}

@Composable
private fun ModernButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    primary: Boolean,
    enabled: Boolean,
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
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        ButtonText(text, primary && enabled, enabled)
    }
}

/** Строгая «клавиатурная» кнопка: тонкая обводка, малое скругление, объёмная тень. */
@Composable
private fun KeyboardButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    primary: Boolean,
    enabled: Boolean,
) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val offsetY by animateFloatAsState(if (pressed) 2f else 0f, label = "keyPress")
    val shape = RoundedCornerShape(6.dp)
    val background = when {
        !enabled -> TopikColors.Outline
        primary -> TopikColors.Accent
        else -> TopikColors.FieldBackground
    }
    Surface(
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .graphicsLayer { translationY = offsetY }
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        shape = shape,
        color = background,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, if (focused) TopikColors.FocusBorder else TopikColors.Outline),
    ) {
        Box(Modifier.padding(horizontal = 18.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            ButtonText(text, primary && enabled, enabled)
        }
    }
}

/** Классическое меню: строгий пункт без рамки в покое, заливка при фокусе D-Pad. */
@Composable
private fun MenuButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    primary: Boolean,
    enabled: Boolean,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(4.dp)
    val highlight = primary || focused
    val background = when {
        !enabled -> Color.Transparent
        highlight -> TopikColors.Accent
        else -> TopikColors.FieldBackground.copy(alpha = 0.35f)
    }
    Box(
        modifier = modifier
            .shadow(if (focused) 6.dp else 0.dp, shape)
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(background)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = when {
                !enabled -> TopikColors.TextSecondary
                highlight -> TopikColors.AccentOn
                else -> TopikColors.TextPrimary
            },
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun ButtonText(text: String, primary: Boolean, enabled: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = when {
            !enabled -> TopikColors.TextSecondary
            primary -> TopikColors.AccentOn
            else -> TopikColors.TextPrimary
        },
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
    )
}

@Composable
fun TvChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    when (LocalButtonStyle.current) {
        ButtonStyle.MODERN -> {
            val shape = RoundedCornerShape(50)
            Box(
                modifier = modifier
                    .tvClickable(shape, onClick = onClick)
                    .background(if (selected) TopikColors.Accent else TopikColors.FieldBackground)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                ChipText(text, selected)
            }
        }
        ButtonStyle.KEYBOARD -> {
            var focused by remember { mutableStateOf(false) }
            val shape = RoundedCornerShape(6.dp)
            Surface(
                modifier = modifier.onFocusChanged { focused = it.isFocused },
                shape = shape,
                color = if (selected) TopikColors.Accent else TopikColors.FieldBackground,
                shadowElevation = 3.dp,
                border = BorderStroke(1.dp, if (focused) TopikColors.FocusBorder else TopikColors.Outline),
            ) {
                Box(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) { ChipText(text, selected) }
            }
        }
        ButtonStyle.MENU -> {
            var focused by remember { mutableStateOf(false) }
            val shape = RoundedCornerShape(4.dp)
            val highlight = selected || focused
            Box(
                modifier = modifier
                    .onFocusChanged { focused = it.isFocused }
                    .clip(shape)
                    .background(if (highlight) TopikColors.Accent else TopikColors.FieldBackground.copy(alpha = 0.35f))
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                ChipText(text, highlight)
            }
        }
    }
}

@Composable
private fun ChipText(text: String, selected: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = if (selected) TopikColors.AccentOn else TopikColors.TextPrimary,
        maxLines = 1,
    )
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
