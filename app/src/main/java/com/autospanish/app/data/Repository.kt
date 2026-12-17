package com.autospanish.app.data

import com.autospanish.app.grammar.stripAccents
import com.autospanish.app.study.ReviewRating
import com.autospanish.app.study.SpacedRepetition
import com.autospanish.app.translate.GeneratedWord
import com.autospanish.app.translate.TranslationOutcome
import com.autospanish.app.translate.WordGenerationPipeline
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

import com.autospanish.app.export.CsvImporter
import java.io.InputStream

sealed class AddWordResult {
    data class Added(val word: WordEntity) : AddWordResult()
    data class AlreadyExists(val word: WordEntity) : AddWordResult()
    object TranslationFailed : AddWordResult()
}

data class ImportSummary(val added: Int, val linked: Int, val skipped: Int)

class Repository(
    private val wordDao: WordDao,
    private val listDao: ListDao,
    private val pipeline: WordGenerationPipeline,
) {
    val allWords: Flow<List<WordEntity>> = wordDao.getAllWords()
    val allLists: Flow<List<WordListEntity>> = listDao.getAllLists()

    fun wordsForList(listId: Long): Flow<List<WordEntity>> = wordDao.getWordsForList(listId)

    fun search(query: String): Flow<List<WordEntity>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return kotlinx.coroutines.flow.flowOf(emptyList())
        val normalizedQuery = stripAccents(trimmed.lowercase())
        return wordDao.getAllWords().map { words ->
            words.filter { word ->
                word.spanish.any { stripAccents(it.lowercase()).contains(normalizedQuery) } ||
                    word.englishMeanings.any { stripAccents(it.lowercase()).contains(normalizedQuery) }
            }
        }
    }

    fun weakestWords(limit: Int = 20): Flow<List<WordEntity>> = wordDao.getWeakestWords(limit)

    fun getDueWords(limit: Int = 30): Flow<List<WordEntity>> =
        wordDao.getDueWords(System.currentTimeMillis(), limit)

    fun newWords(limit: Int = 10): Flow<List<WordEntity>> = wordDao.getNewWords(limit)

    fun dueCount(): Flow<Int> = wordDao.countDue(System.currentTimeMillis())

    fun newCount(): Flow<Int> = wordDao.countNew()

    fun wordCountForList(listId: Long): Flow<Int> = wordDao.countForList(listId)

    suspend fun resolveDirection(rawInput: String): TranslationDirection? = pipeline.resolveDirectionOrNull(rawInput)

    suspend fun addWordFromInput(
        rawInput: String,
        direction: TranslationDirection,
        allowOnline: Boolean,
        targetListId: Long?,
    ): AddWordResult {
        val generated: GeneratedWord = when (val outcome = pipeline.generate(rawInput, direction, allowOnline)) {
            is TranslationOutcome.Success -> outcome.word
            TranslationOutcome.Failed -> return AddWordResult.TranslationFailed
        }
        return finalizeAdd(generated, targetListId)
    }

    private suspend fun finalizeAdd(generated: GeneratedWord, targetListId: Long?): AddWordResult {
        val existing = wordDao.findByAnySpanishForm(listOf(generated.spanish))
        if (existing != null) {
            targetListId?.let { linkWordToList(existing.id, it) }
            linkWordToList(existing.id, GLOBAL_LIST_ID)
            return AddWordResult.AlreadyExists(existing)
        }

        val entity = WordEntity(
            spanish = listOf(generated.spanish),
            englishMeanings = generated.englishMeanings,
            partOfSpeech = generated.partOfSpeech,
            gender = generated.gender,
            article = generated.article,
            plural = generated.plural,
            isReflexive = generated.isReflexive,
            counterpartForm = generated.counterpartForm,
            irregularityType = generated.irregularityType,
            conjugations = generated.conjugations,
            serEstarHint = generated.serEstarHint,
            falseFriendWarning = generated.falseFriendWarning,
            synonyms = generated.synonyms,
            regionalNote = generated.regionalNote,
            exampleSentences = generated.exampleSentences,
            prepositionPairing = generated.prepositionPairing,
        )
        val id = wordDao.insert(entity)
        linkWordToList(id, GLOBAL_LIST_ID)
        targetListId?.let { if (it != GLOBAL_LIST_ID) linkWordToList(id, it) }
        return AddWordResult.Added(entity.copy(id = id))
    }

    suspend fun linkWordToList(wordId: Long, listId: Long) = wordDao.insertListCrossRef(ListWordCrossRef(listId, wordId))
    suspend fun unlinkWordFromList(wordId: Long, listId: Long) = wordDao.removeFromList(listId, wordId)

    suspend fun deleteWordGlobally(word: WordEntity) {
        wordDao.deleteCrossRefsForWord(word.id)
        wordDao.delete(word)
    }
    suspend fun updateWord(word: WordEntity) = wordDao.update(word)
    suspend fun restoreWord(word: WordEntity, listIds: List<Long> = emptyList()) {
        val id = wordDao.insert(word)
        linkWordToList(id, GLOBAL_LIST_ID)
        listIds.filter { it != GLOBAL_LIST_ID }.forEach { linkWordToList(id, it) }
    }

    suspend fun listIdsForWord(wordId: Long): List<Long> = wordDao.getListIdsForWordOnce(wordId)

    suspend fun createList(name: String): Long = listDao.insert(WordListEntity(name = name))
    suspend fun renameList(list: WordListEntity, newName: String) {
        if (list.isGlobal) return
        listDao.update(list.copy(name = newName))
    }
    suspend fun deleteList(list: WordListEntity) {
        if (list.isGlobal) return
        wordDao.deleteCrossRefsForList(list.id)
        listDao.delete(list)
    }
    suspend fun reorderLists(lists: List<WordListEntity>) {
        lists.forEachIndexed { index, list -> listDao.update(list.copy(sortOrder = index)) }
    }

    suspend fun mergeListIntoList(sourceListId: Long, targetListId: Long) {
        wordDao.getWordIdsForListOnce(sourceListId).forEach { linkWordToList(it, targetListId) }
    }

    suspend fun recordAnswer(word: WordEntity, correct: Boolean) {
        val rating = if (correct) ReviewRating.GOOD else ReviewRating.AGAIN
        recordReview(word, rating)
    }

    suspend fun recordReview(word: WordEntity, rating: ReviewRating) {
        val current = wordDao.getById(word.id) ?: return
        wordDao.update(SpacedRepetition.applyReview(current, rating))
    }

    suspend fun getWordIdsForList(listId: Long): List<Long> = wordDao.getWordIdsForListOnce(listId)

    suspend fun importCsvOrTsv(input: InputStream, allowOnline: Boolean, targetListId: Long?): ImportSummary {
        val rows = CsvImporter.parseRows(input)
        var added = 0
        var linked = 0
        var skipped = 0
        for ((col1, col2) in rows) {
            val lookup = col1.ifBlank { col2 }
            if (lookup.isBlank()) {
                skipped++
                continue
            }
            when (addWordFromInput(lookup, TranslationDirection.AUTO, allowOnline, targetListId)) {
                is AddWordResult.Added -> added++
                is AddWordResult.AlreadyExists -> linked++
                is AddWordResult.TranslationFailed -> skipped++
            }
        }
        return ImportSummary(added = added, linked = linked, skipped = skipped)
    }
}
