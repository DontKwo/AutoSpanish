package com.autospanish.app.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.autospanish.app.R
import com.autospanish.app.ui.theme.Dim
import com.autospanish.app.ui.theme.Sizes
import com.autospanish.app.data.WordListEntity
import com.autospanish.app.ui.AppViewModel
import com.autospanish.app.ui.components.PickerDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: AppViewModel,
    onOpenList: (Long) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onQuickAdd: () -> Unit,
    onStudySmart: () -> Unit,
    onLearnSmart: () -> Unit,
) {
    val lists by viewModel.lists.collectAsState()
    val dueCount by remember { viewModel.dueCount() }.collectAsState(initial = 0)
    val newCount by remember { viewModel.newCount() }.collectAsState(initial = 0)
    var showNewListDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall) },
                actions = {
                    IconButton(onClick = onOpenSearch) { Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.action_search)) }
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.action_settings)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onQuickAdd,
                icon = { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.action_add)) },
                text = { Text(stringResource(R.string.home_add_word)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = Sizes.contentMaxWidth).fillMaxWidth().fillMaxSize(),
                contentPadding = PaddingValues(start = Dim.d16, end = Dim.d16, top = Dim.d16, bottom = Sizes.fabClearance),
                verticalArrangement = Arrangement.spacedBy(Dim.d14),
            ) {
                item { SmartReviewCard(dueCount, newCount, onStudySmart, onLearnSmart) }

            item {
                SectionHeader(title = stringResource(R.string.home_lists), onAddClick = { showNewListDialog = true })
            }

            if (lists.isEmpty()) {
                item { EmptyListsState() }
            } else {
                itemsIndexed(lists, key = { _, list -> list.id }) { index, list ->
                    ListCard(
                        list = list,
                        viewModel = viewModel,
                        onClick = { onOpenList(list.id) },
                        onMoveUp = if (!list.isGlobal && index > 1) {
                            { viewModel.reorderLists(lists.swapped(index, index - 1)) }
                        } else null,
                        onMoveDown = if (!list.isGlobal && index < lists.size - 1) {
                            { viewModel.reorderLists(lists.swapped(index, index + 1)) }
                        } else null,
                    )
                }
            }
        }
        }
    }

    if (showNewListDialog) {
        PickerDialog(
            title = stringResource(R.string.home_new_list),
            options = emptyList(),
            onDismiss = { showNewListDialog = false },
            onPick = {},
            onCreateNew = { name -> viewModel.createList(name); showNewListDialog = false },
        )
    }
}

@Composable
private fun SmartReviewCard(due: Int, fresh: Int, onStudySmart: () -> Unit, onLearnSmart: () -> Unit) {
    val subtitle = when {
        due > 0 -> stringResource(R.string.home_due_today, due)
        fresh > 0 -> stringResource(R.string.home_new_to_learn, fresh)
        else -> stringResource(R.string.home_all_caught_up)
    }
    Card(
        onClick = onLearnSmart,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = Dim.d0),
    ) {
        Row(modifier = Modifier.padding(Dim.d16), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(Dim.d44)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
            }
            Column(modifier = Modifier.padding(start = Dim.d14).weight(1f)) {
                Text(
                    stringResource(R.string.home_smart_review),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
                Row(modifier = Modifier.padding(top = Dim.d10), horizontalArrangement = Arrangement.spacedBy(Dim.d8)) {
                    TextButton(onClick = onStudySmart) {
                        Icon(Icons.Filled.Style, contentDescription = null, modifier = Modifier.size(Dim.d18))
                        Text(" ${stringResource(R.string.action_study)}", modifier = Modifier.padding(start = Dim.d4))
                    }
                    TextButton(onClick = onLearnSmart) {
                        Text(stringResource(R.string.action_learn))
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(Dim.d18).padding(start = Dim.d4),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, onAddClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        IconButton(onClick = onAddClick) { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.home_new_section, title)) }
    }
}

@Composable
private fun EmptyListsState() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = Dim.d24),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.home_no_lists),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.home_no_lists_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Dim.d4),
        )
    }
}

private fun List<WordListEntity>.swapped(i: Int, j: Int): List<WordListEntity> {
    val mutable = toMutableList()
    val tmp = mutable[i]
    mutable[i] = mutable[j]
    mutable[j] = tmp
    return mutable
}

@Composable
private fun ListCard(
    list: WordListEntity,
    viewModel: AppViewModel,
    onClick: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
) {
    val wordCount by remember(list.id) { viewModel.wordCountForList(list.id) }.collectAsState(initial = null)
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = Dim.d1),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = Dim.d16, end = Dim.d4, top = Dim.d16, bottom = Dim.d16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dim.d10),
        ) {
            if (list.isGlobal) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(Dim.d20),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = list.name, style = MaterialTheme.typography.bodyLarge)
                wordCount?.let { count ->
                    Text(
                        text = pluralStringResource(R.plurals.word_count, count, count),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (onMoveUp != null || onMoveDown != null) {
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.home_reorder_list))
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.home_move_up)) },
                            onClick = { onMoveUp?.invoke(); menuExpanded = false },
                            enabled = onMoveUp != null,
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.home_move_down)) },
                            onClick = { onMoveDown?.invoke(); menuExpanded = false },
                            enabled = onMoveDown != null,
                        )
                    }
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(Dim.d18),
            )
        }
    }
}
