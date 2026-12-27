package com.topikvideo.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.topikvideo.app.data.settings.ButtonStyle
import com.topikvideo.app.ui.theme.LocalButtonStyle
import com.topikvideo.app.ui.theme.TopikColors
import com.topikvideo.app.ui.theme.tvClickable

/**
 * Карточка выбора варианта настройки. Внешний вид зависит от выбранного стиля кнопок:
 * «Современный» — карточка с обводкой, «Клавиатурный» — 3D-кейкап, «Классическое меню» — строка.
 */
@Composable
fun PlayerOptionCard(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (LocalButtonStyle.current) {
        ButtonStyle.MODERN -> ModernOption(title, description, selected, onClick, modifier)
        ButtonStyle.CLASSIC -> MenuOption(title, description, selected, onClick, modifier)
    }
}

@Composable
private fun ModernOption(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .tvClickable(shape, focusedScale = 1.04f, onClick = onClick)
            .background(TopikColors.FieldBackground)
            .padding(2.dp)
            .border(2.dp, if (selected) TopikColors.Accent else TopikColors.Outline, shape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SelectionMark(selected = selected)
        Spacer(Modifier.width(10.dp))
        OptionTexts(title, description)
    }
}

@Composable
private fun KeyboardOption(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(6.dp)
    Box(modifier = modifier) {
        Box(
            Modifier
                .matchParentSize()
                .offset(y = 4.dp)
                .clip(shape)
                .background(Color(0xFF0C0E12)),
        )
        Row(
            modifier = Modifier
                .onFocusChanged { focused = it.isFocused }
                .clip(shape)
                .background(TopikColors.FieldBackground)
                .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else TopikColors.Outline, shape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SelectionMark(selected = selected)
            Spacer(Modifier.width(10.dp))
            OptionTexts(title, description)
        }
    }
}

@Composable
private fun MenuOption(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (focused) TopikColors.FieldBackground.copy(alpha = 0.7f) else Color.Transparent)
                .onFocusChanged { focused = it.isFocused }
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .width(4.dp)
                    .height(24.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (focused) TopikColors.Accent else Color.Transparent),
            )
            Spacer(Modifier.width(12.dp))
            SelectionMark(selected = selected)
            Spacer(Modifier.width(10.dp))
            OptionTexts(title, description)
        }
        HorizontalDivider(color = TopikColors.Outline.copy(alpha = 0.5f))
    }
}

@Composable
private fun RowScope.OptionTexts(title: String, description: String) {
    // В «Классическом меню» базовый шрифт описаний ограничен 13–14 sp: текст свободно
    // переносится и не обрезается при любом выбранном масштабе интерфейса.
    val classic = LocalButtonStyle.current == ButtonStyle.CLASSIC
    Column(modifier = Modifier.weight(1f)) {
        Text(
            text = title,
            style = if (classic) {
                MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp)
            } else {
                MaterialTheme.typography.titleMedium
            },
            color = TopikColors.TextPrimary,
            fontWeight = FontWeight.SemiBold,
            softWrap = true,
        )
        Text(
            text = description,
            style = if (classic) {
                MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp)
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = TopikColors.TextSecondary,
            softWrap = true,
        )
    }
}

@Composable
private fun SelectionMark(selected: Boolean) {
    val ringColor = if (selected) TopikColors.Accent else TopikColors.OutlineFocused
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .border(2.dp, ringColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(TopikColors.Accent),
            )
        }
    }
}

/** Основная кнопка действия с подсветкой фокуса для D-Pad. */
@Composable
fun PrimaryActionButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val background = if (enabled) TopikColors.Accent else TopikColors.Outline
    Box(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(width = 2.dp, color = if (focused) Color.White else Color.Transparent, shape = shape)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 32.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = TopikColors.AccentOn,
            fontWeight = FontWeight.Bold,
            softWrap = true,
        )
    }
}
