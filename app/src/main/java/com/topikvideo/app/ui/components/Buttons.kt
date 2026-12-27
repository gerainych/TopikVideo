package com.topikvideo.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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

/** Объёмная «клавиатурная» кнопка: 3D-кейкап с бликом, нижней гранью и утапливанием при нажатии. */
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
    val offsetY by animateFloatAsState(if (pressed) 3f else 0f, label = "keyPress")
    val shape = RoundedCornerShape(6.dp)
    val keyColor = when {
        !enabled -> TopikColors.Outline
        primary -> TopikColors.Accent
        else -> TopikColors.FieldBackground
    }
    val baseColor = when {
        !enabled -> TopikColors.Outline
        primary -> Color(0xFFB85710)
        else -> Color(0xFF0C0E12)
    }
    Box(modifier = modifier) {
        // Объёмное тёмное основание-грань толщиной 4 dp.
        Box(
            Modifier
                .matchParentSize()
                .offset(y = 4.dp)
                .clip(shape)
                .background(baseColor),
        )
        Box(
            modifier = Modifier
                .graphicsLayer { translationY = offsetY }
                .onFocusChanged { focused = it.isFocused }
                .clip(shape)
                .background(keyColor)
                .then(
                    if (focused) {
                        Modifier.border(2.dp, Color.White, shape)
                    } else {
                        Modifier.border(1.dp, Color.White.copy(alpha = 0.08f), shape)
                    },
                )
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = 18.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Верхний светлый блик кейкапа.
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.22f)),
            )
            ButtonText(text, primary && enabled, enabled)
        }
    }
}

/** Классическое меню: строгая строка на всю ширину с разделителем и полоской-индикатором слева. */
@Composable
private fun MenuButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    primary: Boolean,
    enabled: Boolean,
) {
    var focused by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(if (focused) TopikColors.FieldBackground.copy(alpha = 0.7f) else Color.Transparent)
                .onFocusChanged { focused = it.isFocused }
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .width(4.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (focused) TopikColors.Accent else Color.Transparent),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                color = when {
                    !enabled -> TopikColors.TextSecondary
                    focused -> TopikColors.TextPrimary
                    primary -> TopikColors.Accent
                    else -> TopikColors.TextPrimary
                },
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
        }
        HorizontalDivider(color = TopikColors.Outline.copy(alpha = 0.5f))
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
            Box(modifier = modifier) {
                Box(
                    Modifier
                        .matchParentSize()
                        .offset(y = 4.dp)
                        .clip(shape)
                        .background(if (selected) Color(0xFFB85710) else Color(0xFF0C0E12)),
                )
                Box(
                    modifier = Modifier
                        .onFocusChanged { focused = it.isFocused }
                        .clip(shape)
                        .background(if (selected) TopikColors.Accent else TopikColors.FieldBackground)
                        .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Color.White.copy(alpha = 0.08f), shape)
                        .clickable(role = Role.Button, onClick = onClick)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    ChipText(text, selected)
                }
            }
        }
        ButtonStyle.MENU -> {
            var focused by remember { mutableStateOf(false) }
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .background(if (focused || selected) TopikColors.FieldBackground.copy(alpha = 0.7f) else Color.Transparent)
                    .onFocusChanged { focused = it.isFocused }
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier
                        .width(4.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (focused || selected) TopikColors.Accent else Color.Transparent),
                )
                ChipText(text, focused || selected)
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
