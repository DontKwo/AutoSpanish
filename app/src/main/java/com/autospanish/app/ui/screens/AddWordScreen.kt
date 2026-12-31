package com.autospanish.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.autospanish.app.DistributionInfo
import com.autospanish.app.R
import com.autospanish.app.ui.theme.FocusStageScrim
import com.autospanish.app.ui.theme.Dim
import com.autospanish.app.ui.theme.Sizes
import com.autospanish.app.data.TranslationDirection
import com.autospanish.app.translate.rememberIsOnline
import com.autospanish.app.ui.AppViewModel
import com.autospanish.app.ui.components.PickerDialog
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddWordScreen(
    viewModel: AppViewModel,
    initialTargetListId: Long,
    onBack: () -> Unit,
    onOcrCapture: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val online by rememberIsOnline()
    val onlineLookupEnabled by viewModel.onlineLookupEnabled.collectAsState()
    val canUseOnline = online && onlineLookupEnabled
    val lists by viewModel.lists.collectAsState()
    var tabIndex by rememberSaveable { mutableStateOf(0) }
    var direction by remember { mutableStateOf(TranslationDirection.AUTO) }
    var targetListId by remember { mutableStateOf(initialTargetListId) }
    var showTargetPicker by remember { mutableStateOf(false) }
    var pendingAmbiguousWord by remember { mutableStateOf<String?>(null) }

    var manualInput by rememberSaveable { mutableStateOf("") }
    var lastSubmittedInput by remember { mutableStateOf("") }
    var paragraphInput by remember { mutableStateOf("") }
    var candidateWords by remember { mutableStateOf(listOf<String>()) }
    var selectedWords by remember { mutableStateOf(setOf<String>()) }
    var isSubmitting by remember { mutableStateOf(false) }
    var isBulkAdding by remember { mutableStateOf(false) }

    val lastAddResult by viewModel.lastAddResult.collectAsState()
    val targetListName = lists.find { it.id == targetListId }?.name ?: stringResource(R.string.all_words_list_name)

    LaunchedEffect(lastAddResult) {
        lastAddResult?.let { result ->
            val message = when (result) {
                is com.autospanish.app.data.AddWordResult.Added -> context.getString(R.string.add_word_added, lastSubmittedInput)
                is com.autospanish.app.data.AddWordResult.AlreadyExists -> context.getString(R.string.add_word_already_exists, lastSubmittedInput)
                is com.autospanish.app.data.AddWordResult.TranslationFailed -> context.getString(R.string.add_word_not_found)
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.clearLastAddResult()
            isSubmitting = false
            if (result is com.autospanish.app.data.AddWordResult.Added || result is com.autospanish.app.data.AddWordResult.AlreadyExists) {
                manualInput = ""
            }
        }
    }

    fun submitManualInput() {
        val input = manualInput.trim()
        if (input.isEmpty()) return
        lastSubmittedInput = input
        isSubmitting = true
        if (direction == TranslationDirection.AUTO && !input.contains(" ")) {
            scope.launch {
                val resolved = viewModel.resolveDirection(input)
                if (resolved == null) {
                    pendingAmbiguousWord = input
                    isSubmitting = false
                } else {
                    viewModel.addWord(input, resolved, canUseOnline, targetListId)
                }
            }
        } else {
            viewModel.addWord(input, direction, canUseOnline, targetListId)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.add_word_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (DistributionInfo.HAS_ML_KIT) {
                        IconButton(onClick = onOcrCapture) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = stringResource(R.string.add_word_scan_text))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = Sizes.contentMaxWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(Dim.d16),
                verticalArrangement = Arrangement.spacedBy(Dim.d14),
            ) {
                if (!online) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.WifiOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = Dim.d6),
                        )
                        Text(
                            stringResource(R.string.add_word_offline_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = Dim.d0),
            ) {
                Column(modifier = Modifier.padding(Dim.d14), verticalArrangement = Arrangement.spacedBy(Dim.d10)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.add_word_target_prefix, targetListName),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { showTargetPicker = true }) { Text(stringResource(R.string.action_change)) }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(Dim.d8)) {
                        DirectionOption(stringResource(R.string.direction_auto), direction == TranslationDirection.AUTO) { direction = TranslationDirection.AUTO }
                        DirectionOption(stringResource(R.string.direction_es_to_en), direction == TranslationDirection.ES_TO_EN) { direction = TranslationDirection.ES_TO_EN }
                        DirectionOption(stringResource(R.string.direction_en_to_es), direction == TranslationDirection.EN_TO_ES) { direction = TranslationDirection.EN_TO_ES }
                    }
                }
            }

            PrimaryTabRow(selectedTabIndex = tabIndex) {
                Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text(stringResource(R.string.add_word_tab_manual)) })
                Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text(stringResource(R.string.add_word_tab_paragraph)) })
            }

            if (tabIndex == 0) {
                Column(verticalArrangement = Arrangement.spacedBy(Dim.d12)) {
                    OutlinedTextField(
                        value = manualInput,
                        onValueChange = { manualInput = it },
                        label = { Text(stringResource(R.string.add_word_input_label)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    Button(
                        onClick = { submitManualInput() },
                        enabled = manualInput.isNotBlank() && !isSubmitting,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(Dim.d18).padding(end = Dim.d8),
                                strokeWidth = Dim.d2,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Text(stringResource(R.string.add_word_translating))
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.padding(end = Dim.d8))
                            Text(stringResource(R.string.add_word_translate_and_add))
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(Dim.d12)) {
                    OutlinedTextField(
                        value = paragraphInput,
                        onValueChange = { paragraphInput = it },
                        label = { Text(stringResource(R.string.add_word_paste_label)) },
                        modifier = Modifier.fillMaxWidth().height(Dim.d140),
                    )
                    OutlinedButton(
                        onClick = {
                            candidateWords = tokenize(paragraphInput)
                            selectedWords = emptySet()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.add_word_extract_words)) }

                    if (candidateWords.isNotEmpty()) {
                        Text(stringResource(R.string.add_word_tap_to_add), style = MaterialTheme.typography.bodyMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(Dim.d8)) {
                            items(candidateWords) { word ->
                                FilterChip(
                                    selected = word in selectedWords,
                                    onClick = {
                                        selectedWords = if (word in selectedWords) selectedWords - word else selectedWords + word
                                    },
                                    label = { Text(word) },
                                )
                            }
                        }
                        Button(
                            onClick = {
                                isBulkAdding = true
                                viewModel.addWords(selectedWords.toList(), direction, canUseOnline, targetListId) { added, dup, failed ->
                                    isBulkAdding = false
                                    candidateWords = emptyList()
                                    selectedWords = emptySet()
                                    paragraphInput = ""
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.add_word_bulk_result, added, dup, failed),
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                            },
                            enabled = selectedWords.isNotEmpty() && !isBulkAdding,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (isBulkAdding) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(Dim.d18).padding(end = Dim.d8),
                                    strokeWidth = Dim.d2,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Text(stringResource(R.string.add_word_adding))
                            } else {
                                Text(stringResource(R.string.add_word_add_selected_count, selectedWords.size))
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showTargetPicker) {
        PickerDialog(
            title = stringResource(R.string.add_word_pick_list),
            options = lists.map { it.id to it.name },
            onDismiss = { showTargetPicker = false },
            onPick = { id -> targetListId = id; showTargetPicker = false },
            onCreateNew = { name ->
                viewModel.createList(name) { newId -> targetListId = newId }
                showTargetPicker = false
            },
        )
    }

    pendingAmbiguousWord?.let { word ->
        FocusStageScrim(visible = true, scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.52f), onDismiss = { pendingAmbiguousWord = null }) {}
        AlertDialog(
            onDismissRequest = { pendingAmbiguousWord = null },
            title = { Text(stringResource(R.string.add_word_ambiguous_title)) },
            text = { Text(stringResource(R.string.add_word_ambiguous_body, word)) },
            confirmButton = {
                Button(onClick = {
                    viewModel.addWord(word, TranslationDirection.ES_TO_EN, canUseOnline, targetListId)
                    pendingAmbiguousWord = null
                }) { Text(stringResource(R.string.language_spanish)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.addWord(word, TranslationDirection.EN_TO_ES, canUseOnline, targetListId)
                    pendingAmbiguousWord = null
                }) { Text(stringResource(R.string.language_english)) }
            },
        )
    }
}

@Composable
private fun DirectionOption(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

private fun tokenize(paragraph: String): List<String> =
    Regex("[\\p{L}]+").findAll(paragraph)
        .map { it.value }
        .filter { it.length > 1 }
        .distinctBy { it.lowercase() }
        .toList()
