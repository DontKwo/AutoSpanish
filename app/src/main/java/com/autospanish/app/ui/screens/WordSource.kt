package com.autospanish.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.autospanish.app.R
import com.autospanish.app.data.SortMode
import com.autospanish.app.data.WordEntity
import com.autospanish.app.data.WordListEntity
import com.autospanish.app.ui.AppViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

fun resolveWordSource(viewModel: AppViewModel, source: String): Flow<List<WordEntity>> = when {
    source == "due" -> viewModel.dueWords()
    source == "smart" -> combine(viewModel.dueWords(), viewModel.weakestWords(), viewModel.newWords()) { due, weakest, fresh ->
        (due + weakest + fresh).distinctBy { it.id }
    }
    source.startsWith("list_") -> viewModel.wordsForList(source.removePrefix("list_").toLong())
    else -> viewModel.wordsForList(source.toLongOrNull() ?: 1L)
}

@Composable
fun sourceTitle(source: String, lists: List<WordListEntity>): String = when {
    source == "due" -> stringResource(R.string.home_due_review)
    source == "smart" -> stringResource(R.string.home_smart_review)
    source.startsWith("list_") -> {
        val id = source.removePrefix("list_").toLongOrNull()
        lists.find { it.id == id }?.name ?: stringResource(R.string.list_default_name)
    }
    else -> lists.find { it.id == source.toLongOrNull() }?.name ?: stringResource(R.string.list_default_name)
}

fun sortWords(words: List<WordEntity>, mode: SortMode): List<WordEntity> = when (mode) {
    SortMode.RECENT -> words.sortedByDescending { it.dateAdded }
    SortMode.OLDEST -> words.sortedBy { it.dateAdded }
    SortMode.RANDOM -> words.shuffled()
    SortMode.ALPHABETICAL_ES -> words.sortedBy { it.spanish.firstOrNull()?.lowercase() ?: "" }
    SortMode.ALPHABETICAL_EN -> words.sortedBy { it.englishMeanings.firstOrNull()?.lowercase() ?: "" }
}
