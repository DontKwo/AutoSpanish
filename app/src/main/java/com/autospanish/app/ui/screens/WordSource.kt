package com.autospanish.app.ui.screens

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

fun sourceTitle(source: String, lists: List<WordListEntity>): String = when {
    source == "due" -> "Due for Review"
    source == "smart" -> "Smart Review"
    source.startsWith("list_") -> {
        val id = source.removePrefix("list_").toLongOrNull()
        lists.find { it.id == id }?.name ?: "List"
    }
    else -> lists.find { it.id == source.toLongOrNull() }?.name ?: "List"
}

fun sortWords(words: List<WordEntity>, mode: SortMode): List<WordEntity> = when (mode) {
    SortMode.RECENT -> words.sortedByDescending { it.dateAdded }
    SortMode.OLDEST -> words.sortedBy { it.dateAdded }
    SortMode.RANDOM -> words.shuffled()
    SortMode.ALPHABETICAL_ES -> words.sortedBy { it.spanish.firstOrNull()?.lowercase() ?: "" }
    SortMode.ALPHABETICAL_EN -> words.sortedBy { it.englishMeanings.firstOrNull()?.lowercase() ?: "" }
}
