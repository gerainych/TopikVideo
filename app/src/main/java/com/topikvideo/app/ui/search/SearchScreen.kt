package com.topikvideo.app.ui.search

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.topikvideo.app.domain.model.MediaSummary
import com.topikvideo.app.ui.components.LoadingView
import com.topikvideo.app.ui.components.MediaPosterCard
import com.topikvideo.app.ui.components.MessageView
import com.topikvideo.app.ui.components.PosterWidth
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.components.TvChip
import com.topikvideo.app.ui.components.caption
import com.topikvideo.app.ui.theme.TopikColors
import com.topikvideo.app.ui.theme.screenPadding
import com.topikvideo.app.ui.theme.tvClickable
import com.topikvideo.app.ui.voice.rememberVoiceInput

@Composable
fun SearchScreen(onOpenMedia: (MediaSummary) -> Unit, viewModel: SearchViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recent by viewModel.recentQueries.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    val side = screenPadding()

    // Прямое распознавание речи через SpeechRecognizer (ru-RU, partialResults).
    val voice = rememberVoiceInput { spoken -> viewModel.onVoiceResult(spoken) }

    fun startVoiceSearch() {
        voice.start()
    }

    // Фокус на поле только до первого поиска, иначе при возврате всплывает клавиатура.
    LaunchedEffect(Unit) {
        if (state.results == null) runCatching { focus.requestFocus() }
        // Запрос, распознанный на главном экране, сразу уходит в поиск.
        com.topikvideo.app.ui.voice.VoiceQueryBus.consume()?.let(viewModel::onVoiceResult)
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 24.dp)
            // Аппаратные кнопки пульта «Поиск» и «Голос» запускают распознавание речи.
            .onPreviewKeyEvent { event ->
                val code = event.nativeKeyEvent.keyCode
                val voiceKey = code == AndroidKeyEvent.KEYCODE_SEARCH ||
                    code == AndroidKeyEvent.KEYCODE_VOICE_ASSIST ||
                    code == AndroidKeyEvent.KEYCODE_ASSIST
                if (voiceKey && event.type == KeyEventType.KeyDown) {
                    startVoiceSearch()
                    true
                } else {
                    false
                }
            },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Поле ввода: всегда широкое (weight), фиксированная высота — текст не «схлопывается».
            SearchInputField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = "Введите название фильма или сериала...",
                onSubmit = { viewModel.search() },
                modifier = Modifier.fillMaxWidth(0.75f).focusRequester(focus),
            )
            MicButton(onClick = ::startVoiceSearch, modifier = Modifier.size(54.dp))
            TvButton(
                text = "Найти",
                onClick = { viewModel.search() },
                primary = true,
                modifier = Modifier.wrapContentWidth().height(54.dp),
                fillWidth = false,
            )
        }

        when {
            state.loading -> LoadingView()
            state.error != null -> MessageView(
                text = state.error.orEmpty(),
                actionLabel = "Повторить",
                onAction = { viewModel.search() },
            )
            state.results != null && state.results.orEmpty().isEmpty() -> MessageView("Ничего не найдено")
            state.results != null -> PosterGrid(state.results.orEmpty(), side, onOpenMedia)
            state.query.isBlank() -> SearchHistory(recent, side, onPick = viewModel::search, onClear = viewModel::clearHistory)
            !state.preview.isNullOrEmpty() -> PosterGrid(state.preview.orEmpty(), side, onOpenMedia)
        }
    }
}

/**
 * Поле поиска: строго горизонтальный однострочный BasicTextField фиксированной
 * высоты. Placeholder намеренно однострочный (maxLines = 1, softWrap = false),
 * чтобы текст не выводился вертикальным столбиком.
 */
@Composable
private fun SearchInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .fillMaxWidth(0.75f)
            .height(54.dp)
            .background(Color(0xFF1A2234), shape)
            .border(2.dp, Color.White, shape)
            .padding(horizontal = 16.dp)
            .onPreviewKeyEvent { event ->
                val direction = when (event.key) {
                    Key.DirectionUp -> FocusDirection.Up
                    Key.DirectionDown -> FocusDirection.Down
                    else -> return@onPreviewKeyEvent false
                }
                if (event.type == KeyEventType.KeyDown) focusManager.moveFocus(direction)
                true
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                maxLines = 1,
                softWrap = false,
                color = Color(0xFFB0BEC5),
                fontSize = 18.sp,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(Color.White),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }, onGo = { onSubmit() }),
        )
    }
}

/** Список прошлых запросов с выбором по клику пультом и кнопкой очистки. */
@Composable
private fun SearchHistory(
    queries: List<String>,
    side: androidx.compose.ui.unit.Dp,
    onPick: (String) -> Unit,
    onClear: () -> Unit,
) {
    if (queries.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "История поиска",
            modifier = Modifier.padding(horizontal = side),
            style = MaterialTheme.typography.titleMedium,
            color = TopikColors.TextSecondary,
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = side, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(queries) { query -> TvChip(query, selected = false, onClick = { onPick(query) }) }
            item { TvButton("Очистить историю", onClear) }
        }
    }
}

@Composable
private fun PosterGrid(items: List<MediaSummary>, side: androidx.compose.ui.unit.Dp, onOpenMedia: (MediaSummary) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(PosterWidth),
        contentPadding = PaddingValues(horizontal = side, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        items(items, key = { "${it.type}:${it.id}" }) { media ->
            MediaPosterCard(
                title = media.title,
                posterUrl = media.posterUrl,
                subtitle = media.caption(),
                onClick = { onOpenMedia(media) },
            )
        }
    }
}

/** Кнопка голосового поиска с нарисованной иконкой микрофона. */
@Composable
private fun MicButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(52.dp)
            .tvClickable(RoundedCornerShape(14.dp), onClick = onClick)
            .background(TopikColors.FieldBackground)
            .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
        MicIcon(Modifier.fillMaxWidth())
    }
}

@Composable
private fun MicIcon(modifier: Modifier = Modifier, tint: Color = TopikColors.TextPrimary) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.37f, h * 0.08f),
            size = Size(w * 0.26f, h * 0.48f),
            cornerRadius = CornerRadius(w * 0.13f, w * 0.13f),
        )
        drawArc(
            color = tint,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.24f, h * 0.34f),
            size = Size(w * 0.52f, h * 0.44f),
            style = Stroke(width = stroke),
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.5f, h * 0.78f),
            end = Offset(w * 0.5f, h * 0.92f),
            strokeWidth = stroke,
        )
    }
}
