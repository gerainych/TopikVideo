package com.topikvideo.app.ui.search

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.view.KeyEvent as AndroidKeyEvent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.topikvideo.app.domain.model.MediaSummary
import com.topikvideo.app.ui.components.LoadingView
import com.topikvideo.app.ui.components.MediaPosterCard
import com.topikvideo.app.ui.components.MessageView
import com.topikvideo.app.ui.components.PosterWidth
import com.topikvideo.app.ui.components.TopikTextField
import com.topikvideo.app.ui.components.TvButton
import com.topikvideo.app.ui.components.TvChip
import com.topikvideo.app.ui.components.caption
import com.topikvideo.app.ui.theme.TopikColors
import com.topikvideo.app.ui.theme.screenPadding
import com.topikvideo.app.ui.theme.tvClickable

@Composable
fun SearchScreen(onOpenMedia: (MediaSummary) -> Unit, viewModel: SearchViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val recent by viewModel.recentQueries.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    val context = LocalContext.current
    val side = screenPadding()

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) viewModel.onVoiceResult(spoken)
        }
    }

    fun startVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Название фильма или сериала")
        runCatching { voiceLauncher.launch(intent) }
            .onFailure { Toast.makeText(context, "Голосовой поиск недоступен", Toast.LENGTH_SHORT).show() }
    }

    // Фокус на поле только до первого поиска, иначе при возврате всплывает клавиатура.
    LaunchedEffect(Unit) { if (state.results == null) runCatching { focus.requestFocus() } }

    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 24.dp)
            // Аппаратные кнопки пульта «Поиск» и «Голос» запускают распознавание речи.
            .onPreviewKeyEvent { event ->
                val code = event.nativeKeyEvent.keyCode
                val voiceKey = code == AndroidKeyEvent.KEYCODE_SEARCH ||
                    code == AndroidKeyEvent.KEYCODE_VOICE_ASSIST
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
            modifier = Modifier.padding(horizontal = side),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopikTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = "Название фильма или сериала",
                imeAction = ImeAction.Search,
                onSubmit = { viewModel.search() },
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
            MicButton(onClick = ::startVoiceSearch)
            TvButton("Найти", { viewModel.search() }, primary = true)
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
private fun MicButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(56.dp)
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
