package com.autospanish.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WordDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(word: WordEntity): Long

    @Update
    suspend fun update(word: WordEntity)

    @Delete
    suspend fun delete(word: WordEntity)

    @Query("SELECT * FROM words WHERE id = :id")
    suspend fun getById(id: Long): WordEntity?

    /** Matches when any candidate form equals a stored Spanish form. */
    suspend fun findByAnySpanishForm(forms: List<String>): WordEntity? =
        getAllWordsOnce().firstOrNull { entity -> entity.spanish.any { s -> forms.any { it.equals(s, ignoreCase = true) } } }

    @Query("SELECT * FROM words ORDER BY dateAdded DESC")
    fun getAllWords(): Flow<List<WordEntity>>

    @Query(
        """
        SELECT words.* FROM words
        INNER JOIN list_word_cross_ref ON words.id = list_word_cross_ref.wordId
        WHERE list_word_cross_ref.listId = :listId
        ORDER BY words.dateAdded DESC
        """
    )
    fun getWordsForList(listId: Long): Flow<List<WordEntity>>

    @Query(
        """
        SELECT * FROM words
        WHERE LOWER(spanish) LIKE '%' || LOWER(:query) || '%'
           OR LOWER(englishMeanings) LIKE '%' || LOWER(:query) || '%'
        ORDER BY dateAdded DESC
        """
    )
    fun search(query: String): Flow<List<WordEntity>>

    @Query("SELECT * FROM words WHERE timesTried > 0 ORDER BY (CAST(timesCorrect AS FLOAT) / timesTried) ASC LIMIT :limit")
    fun getWeakestWords(limit: Int): Flow<List<WordEntity>>

    @Query("SELECT * FROM words WHERE timesTried > 0 AND nextReviewDate > 0 AND nextReviewDate <= :currentTime ORDER BY nextReviewDate ASC LIMIT :limit")
    fun getDueWords(currentTime: Long, limit: Int = 30): Flow<List<WordEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertListCrossRef(ref: ListWordCrossRef)

    @Query("DELETE FROM list_word_cross_ref WHERE listId = :listId AND wordId = :wordId")
    suspend fun removeFromList(listId: Long, wordId: Long)

    @Query("SELECT wordId FROM list_word_cross_ref WHERE listId = :listId")
    suspend fun getWordIdsForListOnce(listId: Long): List<Long>

    @Query("SELECT COUNT(*) FROM list_word_cross_ref INNER JOIN words ON words.id = list_word_cross_ref.wordId WHERE list_word_cross_ref.listId = :listId")
    fun countForList(listId: Long): Flow<Int>

    @Query("SELECT * FROM words")
    suspend fun getAllWordsOnce(): List<WordEntity>

    @Query("SELECT * FROM list_word_cross_ref")
    suspend fun getAllListCrossRefsOnce(): List<ListWordCrossRef>

    @Query("DELETE FROM list_word_cross_ref WHERE wordId = :wordId")
    suspend fun deleteCrossRefsForWord(wordId: Long)

    @Query("DELETE FROM list_word_cross_ref WHERE listId = :listId")
    suspend fun deleteCrossRefsForList(listId: Long)

    @Query("DELETE FROM list_word_cross_ref WHERE wordId NOT IN (SELECT id FROM words)")
    suspend fun deleteOrphanCrossRefs()

    @Query("SELECT listId FROM list_word_cross_ref WHERE wordId = :wordId")
    suspend fun getListIdsForWordOnce(wordId: Long): List<Long>

    @Query("SELECT * FROM words WHERE timesTried = 0 ORDER BY dateAdded ASC LIMIT :limit")
    fun getNewWords(limit: Int): Flow<List<WordEntity>>

    @Query("SELECT COUNT(*) FROM words WHERE timesTried > 0 AND nextReviewDate > 0 AND nextReviewDate <= :currentTime")
    fun countDue(currentTime: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM words WHERE timesTried > 0 AND nextReviewDate > 0 AND nextReviewDate <= :currentTime")
    suspend fun countDueOnce(currentTime: Long): Int

    @Query("SELECT COUNT(*) FROM words WHERE timesTried = 0")
    fun countNew(): Flow<Int>

    @Query("DELETE FROM words")
    suspend fun deleteAllWords()

    @Query("DELETE FROM list_word_cross_ref")
    suspend fun deleteAllListCrossRefs()
}
