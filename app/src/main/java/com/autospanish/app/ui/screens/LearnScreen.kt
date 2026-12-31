package com.autospanish.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.autospanish.app.R
import com.autospanish.app.data.WordEntity
import com.autospanish.app.study.AnswerChecker
import com.autospanish.app.ui.AppViewModel
import com.autospanish.app.ui.components.WordDetailMenu
import com.autospanish.app.ui.theme.Dim
import com.autospanish.app.ui.theme.Sizes

private enum class QuizStage { MULTIPLE_CHOICE, TYPED }

private const val BATCH_SIZE = 7

/** Per-word progress within a single Learn session. */
private class WordProgress(val word: WordEntity) {
    var streak = 0
    var needed = 1
    var stage = QuizStage.MULTIPLE_CHOICE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnScreen(viewModel: AppViewModel, source: String, onBack: () -> Unit) {
    val wordsFlow = remember(source) { resolveWordSource(viewModel, source) }
    var sessionWords by remember(source) { mutableStateOf<List<WordEntity>?>(null) }
    LaunchedEffect(source) {
        wordsFlow.collect { emitted ->
            if (sessionWords == null) sessionWords = emitted
        }
    }
    val words = sessionWords
    val spanishFirst by viewModel.spanishFirst.collectAsState()
    val lists by viewModel.lists.collectAsState()

    var progressList by remember(source) { mutableStateOf<List<WordProgress>?>(null) }
    var queue by rememberSaveable(source) { mutableStateOf<IntArray?>(null) }
    var pool by rememberSaveable(source) { mutableStateOf<IntArray?>(null) }
    var stages by rememberSaveable(source) { mutableStateOf<IntArray?>(null) }
    var streaks by rememberSaveable(source) { mutableStateOf<IntArray?>(null) }
    var neededs by rememberSaveable(source) { mutableStateOf<IntArray?>(null) }

    LaunchedEffect(words) {
        words?.let { list ->
            val created = list.mapIndexed { idx, w ->
                WordProgress(w).apply {
                    stages?.getOrNull(idx)?.let { stage = QuizStage.entries[it] }
                    streaks?.getOrNull(idx)?.let { streak = it }
                    neededs?.getOrNull(idx)?.let { needed = it }
                }
            }
            progressList = created
            if (queue == null) {
                val shuffled = list.indices.shuffled()
                queue = shuffled.take(BATCH_SIZE).toIntArray()
                pool = shuffled.drop(BATCH_SIZE).toIntArray()
                stages = IntArray(list.size) { QuizStage.MULTIPLE_CHOICE.ordinal }
                streaks = IntArray(list.size) { 0 }
                neededs = IntArray(list.size) { 1 }
            }
        }
    }

    var correctCount by rememberSaveable(source) { mutableStateOf(0) }
    var totalCount by rememberSaveable(source) { mutableStateOf(0) }
    var feedback by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    var pendingCorrect by remember { mutableStateOf(false) }
    var typedAnswer by rememberSaveable(source) { mutableStateOf("") }
    var mcOptions by remember { mutableStateOf(listOf<String>()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(sourceTitle(source, lists)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        val progress = progressList
        val currentQueue = queue?.toList()
        val currentPool = pool?.toList() ?: emptyList()
        if (words != null && progress != null && currentQueue != null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                val currentIdx = currentQueue.firstOrNull()
                when {
                    words.isEmpty() -> {
                        Column(
                            modifier = Modifier.widthIn(max = Sizes.contentMaxWidth).fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(stringResource(R.string.learn_empty), modifier = Modifier.fillMaxWidth().padding(Dim.d24))
                        }
                    }
                    currentIdx == null -> {
                        Column(
                            modifier = Modifier.widthIn(max = Sizes.contentMaxWidth).fillMaxSize().padding(Dim.d24),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(stringResource(R.string.study_session_complete), style = MaterialTheme.typography.titleLarge)
                            Text(
                                stringResource(R.string.learn_score, correctCount, totalCount),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(top = Dim.d8),
                            )
                            Button(onClick = onBack, modifier = Modifier.padding(top = Dim.d16)) { Text(stringResource(R.string.action_done)) }
                        }
                    }
                    else -> {
                        val wordProgress = progress[currentIdx]
                        val word = wordProgress.word
                        val format = wordProgress.stage
                        val prompt = if (spanishFirst) word.spanish.firstOrNull() ?: "" else word.englishMeanings.firstOrNull() ?: ""
                        val requiredAnswers = if (spanishFirst) word.englishMeanings else word.spanish
                        val expectedAnswer = requiredAnswers.joinToString(" / ")

                        fun finalizeTurn(correct: Boolean) {
                            viewModel.recordAnswer(word, correct)
                            totalCount++
                            if (correct) correctCount++
                            if (!correct) {
                                wordProgress.stage = QuizStage.MULTIPLE_CHOICE
                                wordProgress.needed = 2
                                wordProgress.streak = 0
                            } else if (wordProgress.stage == QuizStage.MULTIPLE_CHOICE) {
                                wordProgress.stage = QuizStage.TYPED
                            } else {
                                wordProgress.streak++
                            }
                            stages = stages?.also { it[currentIdx] = wordProgress.stage.ordinal }
                            streaks = streaks?.also { it[currentIdx] = wordProgress.streak }
                            neededs = neededs?.also { it[currentIdx] = wordProgress.needed }

                            val rest = currentQueue.drop(1)
                            if (wordProgress.streak >= wordProgress.needed) {
                                if (currentPool.isNotEmpty()) {
                                    val next = currentPool.first()
                                    pool = currentPool.drop(1).toIntArray()
                                    queue = (rest + next).toIntArray()
                                } else {
                                    queue = rest.toIntArray()
                                }
                            } else {
                                queue = (rest + currentIdx).toIntArray()
                            }
                            feedback = null
                            pendingCorrect = false
                            typedAnswer = ""
                        }

                        LaunchedEffect(currentIdx, format) {
                            mcOptions = buildOptions(word, words, spanishFirst)
                            feedback = null
                            typedAnswer = ""
                        }

                        Column(modifier = Modifier.widthIn(max = Sizes.contentMaxWidth).fillMaxSize().padding(Dim.d20)) {
                            val remaining = currentQueue.size + currentPool.size
                            LinearProgressIndicator(
                                progress = { 1f - remaining.toFloat() / words.size },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                stringResource(if (format == QuizStage.MULTIPLE_CHOICE) R.string.learn_multiple_choice else R.string.learn_type_translation),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = Dim.d12),
                            )
                            Text(
                                text = if (spanishFirst && word.article != null) "${word.article} $prompt" else prompt,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(vertical = Dim.d16),
                            )
                            WordDetailMenu(word, modifier = Modifier.padding(bottom = Dim.d8))

                            if (feedback == null) {
                                if (format == QuizStage.MULTIPLE_CHOICE) {
                                    mcOptions.forEach { option ->
                                        OutlinedButton(
                                            onClick = {
                                                val correct = AnswerChecker.isCorrect(option, requiredAnswers)
                                                feedback = if (correct) {
                                                    context.getString(R.string.learn_correct)
                                                } else {
                                                    context.getString(R.string.learn_incorrect, expectedAnswer)
                                                }
                                                pendingCorrect = correct
                                            },
                                            modifier = Modifier.fillMaxWidth().padding(vertical = Dim.d4),
                                        ) { Text(option) }
                                    }
                                } else {
                                    OutlinedTextField(
                                        value = typedAnswer,
                                        onValueChange = { typedAnswer = it },
                                        label = { Text(stringResource(R.string.learn_translation_label)) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Button(
                                        onClick = {
                                            val correct = AnswerChecker.isCorrect(typedAnswer, requiredAnswers)
                                            feedback = if (correct) {
                                                context.getString(R.string.learn_correct)
                                            } else {
                                                context.getString(R.string.learn_incorrect, expectedAnswer)
                                            }
                                            pendingCorrect = correct
                                        },
                                        modifier = Modifier.padding(top = Dim.d12),
                                        enabled = typedAnswer.isNotBlank(),
                                    ) { Text(stringResource(R.string.action_submit)) }
                                }
                            }

                            feedback?.let {
                                Text(
                                    text = it,
                                    modifier = Modifier.padding(top = Dim.d12),
                                    color = if (pendingCorrect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(Dim.d12), modifier = Modifier.padding(top = Dim.d12)) {
                                    if (!pendingCorrect && format == QuizStage.TYPED) {
                                        OutlinedButton(onClick = {
                                            feedback = context.getString(R.string.learn_correct)
                                            pendingCorrect = true
                                        }) { Text(stringResource(R.string.learn_i_was_right)) }
                                    }
                                    Button(onClick = { finalizeTurn(pendingCorrect) }) { Text(stringResource(R.string.action_continue)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildOptions(word: WordEntity, allWords: List<WordEntity>, spanishFirst: Boolean): List<String> {
    val correct = if (spanishFirst) word.englishMeanings.firstOrNull() ?: "" else word.spanish.firstOrNull() ?: ""
    val others = allWords.filter { it.id != word.id }
    val samePos = others.filter { it.partOfSpeech == word.partOfSpeech }
    val orderedPool = samePos.shuffled() + (others - samePos.toSet()).shuffled()
    val distractors = orderedPool
        .mapNotNull { if (spanishFirst) it.englishMeanings.firstOrNull() else it.spanish.firstOrNull() }
        .filter { it.isNotBlank() && it != correct }
        .distinct()
        .take(3)
    return (listOf(correct) + distractors).filter { it.isNotBlank() }.shuffled()
}
