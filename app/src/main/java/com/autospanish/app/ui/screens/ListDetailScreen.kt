package com.autospanish.app.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import com.autospanish.app.DistributionInfo
import com.autospanish.app.R
import androidx.compose.ui.res.stringResource
import com.autospanish.app.translate.rememberIsOnline
import com.autospanish.app.ui.theme.Dim
import com.autospanish.app.ui.theme.Sizes
import com.autospanish.app.data.SortMode
import com.autospanish.app.data.WordEntity
import com.autospanish.app.ui.AppViewModel
import com.autospanish.app.ui.components.AddToListDialog
import com.autospanish.app.ui.components.ConfirmDialog
import com.autospanish.app.ui.components.PickerDialog
import com.autospanish.app.ui.components.WordCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListDetailScreen(
    viewModel: AppViewModel,
    listId: Long,
    onBack: () -> Unit,
    onAddWord: () -> Unit,
    onOcrCapture: () -> Unit,
    onExport: () -> Unit,
    onStudy: () -> Unit,
    onLearn: () -> Unit,
) {
    val lists by viewModel.lists.collectAsState()
    val allWords by viewModel.allWords.collectAsState()
    val spanishFirst by viewModel.spanishFirst.collectAsState()
    val list = lists.find { it.id == listId }
    val rawWords by remember(listId) { viewModel.wordsForList(listId) }.collectAsState(initial = emptyList())

    var sortMode by rememberSaveable(listId) { mutableStateOf(SortMode.RECENT) }
    val words = remember(rawWords, sortMode) { sortWords(rawWords, sortMode) }
    var filterQuery by rememberSaveable(listId) { mutableStateOf("") }
    val displayedWords = remember(words, filterQuery) {
        if (filterQuery.isBlank()) {
            words
        } else {
            words.filter {
                it.spanish.any { s -> s.contains(filterQuery, ignoreCase = true) } ||
                    it.englishMeanings.any { m -> m.contains(filterQuery, ignoreCase = true) }
            }
        }
    }

    var menuExpanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val online by rememberIsOnline()
    val onlineLookupEnabled by viewModel.onlineLookupEnabled.collectAsState()
    val canUseOnline = online && onlineLookupEnabled
    val csvImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bytes = stream.readBytes()
                viewModel.importCsvOrTsv(java.io.ByteArrayInputStream(bytes), canUseOnline, listId) { summary ->
                    Toast.makeText(
                        context,
                        context.getString(R.string.list_import_summary, summary.added, summary.linked, summary.skipped),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showAddToListDialog by remember { mutableStateOf(false) }
    var wordPendingListPick by remember { mutableStateOf<WordEntity?>(null) }
    var selectionMode by remember(listId) { mutableStateOf(false) }
    var selectedIds by remember(listId) { mutableStateOf(setOf<Long>()) }
    var showBulkListPicker by remember { mutableStateOf(false) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    fun exitSelectionMode() {
        selectionMode = false
        selectedIds = emptySet()
    }

    Scaffold(
        topBar = {
            if (selectionMode) {
                TopAppBar(
                    title = { Text(stringResource(R.string.selected_count, selectedIds.size)) },
                    navigationIcon = {
                        IconButton(onClick = ::exitSelectionMode) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_exit_selection))
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                selectedIds = if (selectedIds.size == displayedWords.size) {
                                    emptySet()
                                } else {
                                    displayedWords.map { it.id }.toSet()
                                }
                            },
                        ) { Icon(Icons.Filled.SelectAll, contentDescription = stringResource(R.string.action_select_all)) }
                        IconButton(
                            onClick = { showBulkListPicker = true },
                            enabled = selectedIds.isNotEmpty(),
                        ) { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = stringResource(R.string.list_add_to_another)) }
                        if (list?.isGlobal == false) {
                            IconButton(
                                onClick = {
                                    selectedIds.forEach { viewModel.unlinkWordFromList(it, listId) }
                                    exitSelectionMode()
                                },
                                enabled = selectedIds.isNotEmpty(),
                            ) { Icon(Icons.Filled.RemoveCircleOutline, contentDescription = stringResource(R.string.list_remove_from_here)) }
                        }
                        IconButton(enabled = selectedIds.isNotEmpty(), onClick = { showBulkDeleteConfirm = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete_permanently)) // noqa: 67
                        }
                    },
                )
            } else {
                TopAppBar(
                    title = { Text(list?.name ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                            DropdownMenuItem(text = { Text(stringResource(R.string.sort_recent)) }, onClick = { sortMode = SortMode.RECENT; sortMenuExpanded = false })
                            DropdownMenuItem(text = { Text(stringResource(R.string.sort_oldest)) }, onClick = { sortMode = SortMode.OLDEST; sortMenuExpanded = false })
                            DropdownMenuItem(text = { Text(stringResource(R.string.sort_random)) }, onClick = { sortMode = SortMode.RANDOM; sortMenuExpanded = false })
                            DropdownMenuItem(text = { Text(stringResource(R.string.sort_alpha_es)) }, onClick = { sortMode = SortMode.ALPHABETICAL_ES; sortMenuExpanded = false })
                            DropdownMenuItem(text = { Text(stringResource(R.string.sort_alpha_en)) }, onClick = { sortMode = SortMode.ALPHABETICAL_EN; sortMenuExpanded = false })
                        }
                        IconButton(onClick = onAddWord) { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_word_title)) }
                        IconButton(onClick = { menuExpanded = true }) { Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.action_more)) }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            if (words.isNotEmpty()) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.list_select_words)) }, onClick = { selectionMode = true; menuExpanded = false })
                            }
                            if (DistributionInfo.HAS_ML_KIT) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.list_scan_camera)) }, onClick = { onOcrCapture(); menuExpanded = false })
                            }
                            if (list?.isGlobal == false) {
                                DropdownMenuItem(text = { Text(stringResource(R.string.list_rename)) }, onClick = { showRenameDialog = true; menuExpanded = false })
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.list_delete)) },
                                    onClick = { list.let { viewModel.deleteList(it) }; menuExpanded = false; onBack() },
                                )
                            }
                            DropdownMenuItem(text = { Text(stringResource(R.string.list_add_to_this)) }, onClick = {
                                showAddToListDialog = true; menuExpanded = false
                            })
                            DropdownMenuItem(text = { Text(stringResource(R.string.list_import_csv)) }, onClick = {
                                menuExpanded = false
                                csvImportLauncher.launch(arrayOf("text/*", "text/csv", "text/tab-separated-values", "application/vnd.ms-excel"))
                            })
                            DropdownMenuItem(text = { Text(stringResource(R.string.action_export)) }, onClick = { onExport(); menuExpanded = false })
                        }
                    },
                )
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(modifier = Modifier.widthIn(max = Sizes.contentMaxWidth).fillMaxSize()) {
            if (words.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(Dim.d16),
                    horizontalArrangement = Arrangement.spacedBy(Dim.d12),
                ) {
                    Button(onClick = onStudy, modifier = Modifier.fillMaxWidth().weight(1f)) {
                        Icon(Icons.Filled.Style, contentDescription = null, modifier = Modifier.padding(end = Dim.d8))
                        Text(stringResource(R.string.action_study))
                    }
                    OutlinedButton(onClick = onLearn, modifier = Modifier.fillMaxWidth().weight(1f)) {
                        Icon(Icons.Filled.School, contentDescription = null, modifier = Modifier.padding(end = Dim.d8))
                        Text(stringResource(R.string.action_learn))
                    }
                }
            }

            if (words.size > 8) {
                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = { Text(stringResource(R.string.list_filter_hint)) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Dim.d16),
                    singleLine = true,
                    trailingIcon = {
                        if (filterQuery.isNotEmpty()) {
                            IconButton(onClick = { filterQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.list_clear_filter))
                            }
                        }
                    },
                )
            }

            if (words.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                ) {
                    Text(
                        stringResource(R.string.list_empty),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(if (DistributionInfo.HAS_ML_KIT) R.string.list_empty_camera_hint else R.string.list_empty_tap_hint),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = Dim.d24).padding(top = Dim.d4),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            } else if (displayedWords.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                ) {
                    Text(
                        stringResource(R.string.no_words_match, filterQuery),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(Dim.d16),
                    verticalArrangement = Arrangement.spacedBy(Dim.d10),
                ) {
                    items(displayedWords, key = { it.id }) { word ->
                        WordCard(
                            word = word,
                            onAddToList = { wordPendingListPick = word },
                            onRemoveFromHere = if (list?.isGlobal == false) {
                                { viewModel.unlinkWordFromList(word.id, listId) }
                            } else null,
                            onDeleteGlobally = { viewModel.deleteWordGlobally(word) },
                            onEdit = { viewModel.updateWord(it) },
                            spanishFirst = spanishFirst,
                            selectionMode = selectionMode,
                            selected = word.id in selectedIds,
                            onToggleSelect = {
                                selectedIds = if (word.id in selectedIds) selectedIds - word.id else selectedIds + word.id
                            },
                        )
                    }
                }
            }
            }
        }
    }

    if (showRenameDialog && list != null) {
        RenameDialog(
            currentName = list.name,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName -> viewModel.renameList(list, newName); showRenameDialog = false },
        )
    }

    if (showAddToListDialog) {
        AddToListDialog(
            currentListId = listId,
            words = allWords,
            lists = lists,
            onDismiss = { showAddToListDialog = false },
            onConfirm = { selectedWordIds, selectedListIds ->
                selectedWordIds.forEach { viewModel.linkWordToList(it, listId) }
                selectedListIds.forEach { viewModel.mergeListIntoList(it, listId) }
                showAddToListDialog = false
            },
        )
    }

    wordPendingListPick?.let { word ->
        PickerDialog(
            title = "Add to list",
            options = lists.map { it.id to it.name },
            onDismiss = { wordPendingListPick = null },
            onPick = { id -> viewModel.linkWordToList(word.id, id); wordPendingListPick = null },
            onCreateNew = { name ->
                viewModel.createList(name) { newId -> viewModel.linkWordToList(word.id, newId) }
                wordPendingListPick = null
            },
        )
    }

    if (showBulkListPicker) {
        PickerDialog(
            title = stringResource(R.string.add_n_words_to_list, selectedIds.size),
            options = lists.map { it.id to it.name },
            onDismiss = { showBulkListPicker = false },
            onPick = { id ->
                selectedIds.forEach { viewModel.linkWordToList(it, id) }
                showBulkListPicker = false
                exitSelectionMode()
            },
            onCreateNew = { name ->
                viewModel.createList(name) { newId -> selectedIds.forEach { viewModel.linkWordToList(it, newId) } }
                showBulkListPicker = false
                exitSelectionMode()
            },
        )
    }

    if (showBulkDeleteConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.delete_n_words_title, selectedIds.size),
            text = stringResource(R.string.delete_n_words_body),
            onDismiss = { showBulkDeleteConfirm = false },
            onConfirm = {
                selectedIds.forEach { id -> words.find { it.id == id }?.let(viewModel::deleteWordGlobally) }
                exitSelectionMode()
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RenameDialog(currentName: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(currentName) }
    com.autospanish.app.ui.theme.FocusStageScrim(
        visible = true,
        scrimColor = androidx.compose.material3.MaterialTheme.colorScheme.scrim.copy(alpha = 0.52f),
        onDismiss = onDismiss,
    ) {}
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_dialog_title)) },
        text = {
            androidx.compose.material3.OutlinedTextField(value = text, onValueChange = { text = it })
        },
        confirmButton = {
            androidx.compose.material3.Button(onClick = { onConfirm(text.trim()) }, enabled = text.isNotBlank()) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
