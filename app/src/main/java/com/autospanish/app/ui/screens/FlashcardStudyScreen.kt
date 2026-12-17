package com.autospanish.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.stringResource
import com.autospanish.app.R
import com.autospanish.app.data.SortMode
import com.autospanish.app.data.WordEntity
import com.autospanish.app.study.ReviewRating
import com.autospanish.app.ui.AppViewModel
import com.autospanish.app.ui.components.WordDetailMenu
import com.autospanish.app.ui.theme.Dim
import com.autospanish.app.ui.theme.Sizes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlashcardStudyScreen(viewModel: AppViewModel, source: String, onBack: () -> Unit) {
    val rawWords by remember(source) { resolveWordSource(viewModel, source) }.collectAsState(initial = emptyList())
    val spanishFirst by viewModel.spanishFirst.collectAsState()
    val lists by viewModel.lists.collectAsState()
    var sortMode by rememberSaveable(source) { mutableStateOf(SortMode.RECENT) }

    val seen = remember(source) { mutableStateMapOf<Long, WordEntity>() }
    LaunchedEffect(rawWords) { rawWords.forEach { seen[it.id] = it } }
    var sessionIds by rememberSaveable(source) { mutableStateOf<LongArray?>(null) }
    LaunchedEffect(rawWords, sortMode) {
        if (sessionIds == null && rawWords.isNotEmpty()) {
            sessionIds = sortWords(rawWords, sortMode).map { it.id }.toLongArray()
        }
    }
    val words = sessionIds?.toList()?.mapNotNull { seen[it] }.orEmpty()
    var index by rememberSaveable(source) { mutableStateOf(0) }
    var flipped by rememberSaveable(source) { mutableStateOf(false) }
    var reviewed by rememberSaveable(source) { mutableStateOf(0) }
    var finished by rememberSaveable(source) { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    fun resetSort(mode: SortMode) {
        sortMode = mode
        sessionIds = null
        index = 0
        flipped = false
        finished = false
        sortMenuExpanded = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(sourceTitle(source, lists)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = { sortMenuExpanded = true }) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.action_sort))
                    }
                    DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.sort_recent)) }, onClick = { resetSort(SortMode.RECENT) })
                        DropdownMenuItem(text = { Text(stringResource(R.string.sort_oldest)) }, onClick = { resetSort(SortMode.OLDEST) })
                        DropdownMenuItem(text = { Text(stringResource(R.string.sort_random)) }, onClick = { resetSort(SortMode.RANDOM) })
                        DropdownMenuItem(text = { Text(stringResource(R.string.sort_alpha_es)) }, onClick = { resetSort(SortMode.ALPHABETICAL_ES) })
                        DropdownMenuItem(text = { Text(stringResource(R.string.sort_alpha_en)) }, onClick = { resetSort(SortMode.ALPHABETICAL_EN) })
                    }
                },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            when {
                words.isEmpty() -> {
                    Column(
                        modifier = Modifier.widthIn(max = Sizes.contentMaxWidth).fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            stringResource(R.string.study_empty),
                            modifier = Modifier.fillMaxWidth().padding(Dim.d24),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                finished -> {
                    Column(
                        modifier = Modifier.widthIn(max = Sizes.contentMaxWidth).fillMaxSize().padding(Dim.d24),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(stringResource(R.string.study_session_complete), style = MaterialTheme.typography.titleLarge)
                        Text(
                            stringResource(R.string.study_cards_reviewed, reviewed, words.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = Dim.d8, bottom = Dim.d16),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(Dim.d12)) {
                            Button(onClick = {
                                sessionIds = null
                                index = 0
                                reviewed = 0
                                finished = false
                                flipped = false
                            }) { Text(stringResource(R.string.study_again)) }
                            OutlinedButton(onClick = onBack) { Text(stringResource(R.string.action_done)) }
                        }
                    }
                }
                else -> {
                    val word = words[index.coerceIn(0, words.size - 1)]
                    val rotation by animateFloatAsState(targetValue = if (flipped) 180f else 0f, label = "flip")

                    fun advance() {
                        flipped = false
                        if (index >= words.lastIndex) {
                            finished = true
                        } else {
                            index += 1
                        }
                    }

                    fun rate(rating: ReviewRating) {
                        viewModel.recordReview(word, rating)
                        reviewed += 1
                        advance()
                    }

                    Column(
                        modifier = Modifier.widthIn(max = Sizes.contentMaxWidth).fillMaxSize().padding(Dim.d20),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        LinearProgressIndicator(
                            progress = { (index + 1).toFloat() / words.size },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            "${index + 1} / ${words.size}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = Dim.d8),
                        )
                        Spacer(Modifier.height(Dim.d12))

                        val cardFlip = Modifier.fillMaxWidth().weight(1f).graphicsLayer { rotationY = rotation; cameraDistance = 12f * density }
                        val cardTint = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                        val clickLabel = if (flipped) "Show question" else "Show answer"
                        Box(
                            modifier = cardFlip
                                .background(cardTint, MaterialTheme.shapes.large)
                                .clickable(onClickLabel = clickLabel, role = Role.Button) { flipped = !flipped },
                            contentAlignment = Alignment.Center,
                        ) {
                            val spanishJoined = word.spanish.joinToString(", ")
                            val spanishText = if (word.article != null) "${word.article} $spanishJoined" else spanishJoined
                            val englishText = word.englishMeanings.joinToString("; ")
                            val front = if (spanishFirst) spanishText else englishText
                            val back = if (spanishFirst) englishText else spanishText
                            if (rotation <= 90f) {
                                Column(
                                    modifier = Modifier.padding(horizontal = Dim.d16),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(Dim.d8),
                                ) {
                                    Text(text = front, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                                    Text(
                                        text = stringResource(R.string.study_tap_for_answer),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            } else {
                                Column(
                                    modifier = Modifier.padding(horizontal = Dim.d16).graphicsLayer { rotationY = 180f },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(Dim.d8),
                                ) {
                                    Text(
                                        text = front,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(text = back, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                                    word.exampleSentences.firstOrNull()?.let { example ->
                                        Text(
                                            text = example,
                                            style = MaterialTheme.typography.bodyMedium,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(Dim.d12))
                        WordDetailMenu(word)
                        Spacer(Modifier.height(Dim.d8))

                        if (flipped) {
                            FlashcardRatingBar(onRate = ::rate)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Dim.d12),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    flipped = false
                                    if (index > 0) index -= 1
                                },
                                enabled = index > 0,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.padding(end = Dim.d8))
                                Text(stringResource(R.string.action_previous))
                            }
                            OutlinedButton(
                                onClick = ::advance,
                                modifier = Modifier.weight(1f),
                            ) { Text(stringResource(R.string.action_skip)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlashcardRatingBar(onRate: (ReviewRating) -> Unit) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(bottom = Dim.d8)) {
        val twoRows = maxWidth < Sizes.narrowScreen || fontScale > 1.3f
        if (twoRows) {
            Column(verticalArrangement = Arrangement.spacedBy(Dim.d6)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dim.d6)) {
                    RatingButton(stringResource(R.string.rating_again), outlined = true, modifier = Modifier.weight(1f)) { onRate(ReviewRating.AGAIN) }
                    RatingButton(stringResource(R.string.rating_hard), outlined = true, modifier = Modifier.weight(1f)) { onRate(ReviewRating.HARD) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dim.d6)) {
                    RatingButton(stringResource(R.string.rating_good), outlined = false, modifier = Modifier.weight(1f)) { onRate(ReviewRating.GOOD) }
                    RatingButton(stringResource(R.string.rating_easy), outlined = false, modifier = Modifier.weight(1f)) { onRate(ReviewRating.EASY) }
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dim.d6)) {
                RatingButton(stringResource(R.string.rating_again), outlined = true, modifier = Modifier.weight(1f)) { onRate(ReviewRating.AGAIN) }
                RatingButton(stringResource(R.string.rating_hard), outlined = true, modifier = Modifier.weight(1f)) { onRate(ReviewRating.HARD) }
                RatingButton(stringResource(R.string.rating_good), outlined = false, modifier = Modifier.weight(1f)) { onRate(ReviewRating.GOOD) }
                RatingButton(stringResource(R.string.rating_easy), outlined = false, modifier = Modifier.weight(1f)) { onRate(ReviewRating.EASY) }
            }
        }
    }
}

@Composable
private fun RatingButton(label: String, outlined: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    if (outlined) {
        OutlinedButton(onClick = onClick, modifier = modifier) { Text(label, maxLines = 1, softWrap = false) }
    } else {
        Button(onClick = onClick, modifier = modifier) { Text(label, maxLines = 1, softWrap = false) }
    }
}
