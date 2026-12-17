package com.autospanish.app.export

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.autospanish.app.data.AppDatabase
import com.autospanish.app.data.GLOBAL_LIST_ID
import com.autospanish.app.data.Gender
import com.autospanish.app.data.ListWordCrossRef
import com.autospanish.app.data.PartOfSpeech
import com.autospanish.app.data.WordEntity
import com.autospanish.app.data.WordListEntity
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], application = Application::class)
class BackupManagerTest {

    private lateinit var database: AppDatabase
    private lateinit var manager: BackupManager

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            database.listDao().insert(WordListEntity(id = GLOBAL_LIST_ID, name = "All Words", isGlobal = true))
            val id1 = database.wordDao().insert(
                WordEntity(spanish = listOf("casa"), englishMeanings = listOf("house"), partOfSpeech = PartOfSpeech.NOUN),
            )
            val id2 = database.wordDao().insert(
                WordEntity(spanish = listOf("perro"), englishMeanings = listOf("dog"), partOfSpeech = PartOfSpeech.NOUN),
            )
            database.wordDao().insertListCrossRef(ListWordCrossRef(GLOBAL_LIST_ID, id1))
            database.wordDao().insertListCrossRef(ListWordCrossRef(GLOBAL_LIST_ID, id2))
        }
        manager = BackupManager(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun bytesOf(text: String): ByteArrayInputStream = ByteArrayInputStream(text.toByteArray(Charsets.UTF_8))

    @Test
    fun `restoreReplacingAll rejects empty object and keeps words`() = runBlocking {
        val result = manager.restoreReplacingAll(bytesOf("{}"))
        assertEquals(RestoreResult.Rejected, result)
        assertEquals(2, database.wordDao().getAllWordsOnce().size)
    }

    @Test
    fun `restoreReplacingAll rejects plain text and keeps words`() = runBlocking {
        val result = manager.restoreReplacingAll(bytesOf("hello world"))
        assertEquals(RestoreResult.Rejected, result)
        assertEquals(2, database.wordDao().getAllWordsOnce().size)
    }

    @Test
    fun `restoreReplacingAll rejects empty string and keeps words`() = runBlocking {
        val result = manager.restoreReplacingAll(bytesOf(""))
        assertEquals(RestoreResult.Rejected, result)
        assertEquals(2, database.wordDao().getAllWordsOnce().size)
    }

    @Test
    fun `restoreReplacingAll rejects unsupported formatVersion and keeps words`() = runBlocking {
        val json = """{"formatVersion":99,"words":[],"lists":[],"listWordRefs":[]}"""
        val result = manager.restoreReplacingAll(bytesOf(json))
        assertEquals(RestoreResult.Rejected, result)
        assertEquals(2, database.wordDao().getAllWordsOnce().size)
    }

    @Test
    fun `restoreReplacingAll fills defaults for partial word object`() = runBlocking {
        val json = """{"words":[{"id":9,"spanish":["gato"],"englishMeanings":["cat"],"partOfSpeech":"NOUN"}],"lists":[],"listWordRefs":[]}"""
        val result = manager.restoreReplacingAll(bytesOf(json))
        assertEquals(RestoreResult.Restored(1, 0), result)
        val restored = database.wordDao().getAllWordsOnce().single()
        assertEquals(2.5f, restored.easeFactor)
        assertEquals(Gender.NONE, restored.gender)
        assertTrue(restored.synonyms.isEmpty())
        assertEquals(listOf(9L), database.wordDao().getWordIdsForListOnce(GLOBAL_LIST_ID))
    }

    @Test
    fun `restoreReplacingAll rejects unknown enum value and keeps existing words`() = runBlocking {
        val json = """{"words":[{"id":9,"spanish":["gato"],"englishMeanings":["cat"],"partOfSpeech":"BOGUS"}],"lists":[],"listWordRefs":[]}"""
        val result = manager.restoreReplacingAll(bytesOf(json))
        assertEquals(RestoreResult.Rejected, result)
        assertEquals(2, database.wordDao().getAllWordsOnce().size)
    }

    @Test
    fun `exportBackup and restoreReplacingAll round-trip custom list and words`() = runBlocking {
        val customListId = database.listDao().insert(WordListEntity(name = """Viaje ñ "x""""))
        val wordIds = database.wordDao().getAllWordsOnce().map { it.id }
        wordIds.forEach { database.wordDao().insertListCrossRef(ListWordCrossRef(customListId, it)) }

        val out = ByteArrayOutputStream()
        manager.exportBackup(out)

        val result = manager.restoreReplacingAll(ByteArrayInputStream(out.toByteArray()))
        assertEquals(RestoreResult.Restored(2, 1), result)
        val restoredLists = database.listDao().getAllListsOnce()
        assertTrue(restoredLists.any { it.name == """Viaje ñ "x"""" })
        assertEquals(4, database.wordDao().getAllListCrossRefsOnce().size)
    }

    @Test
    fun `restoreMerging rejects empty object without throwing`() = runBlocking {
        val result = manager.restoreMerging(bytesOf("{}"))
        assertEquals(RestoreResult.Rejected, result)
        assertEquals(2, database.wordDao().getAllWordsOnce().size)
    }

    @Test
    fun `restoreReplacingAll keeps safety backup and undoLastReplace restores previous words`() = runBlocking {
        val replacement = """{"formatVersion":1,"words":[{"id":99,"spanish":["libro"],"englishMeanings":["book"],"partOfSpeech":"NOUN"}],"lists":[],"listWordRefs":[]}"""
        val res = manager.restoreReplacingAll(bytesOf(replacement))
        assertEquals(RestoreResult.Restored(1, 0), res)
        assertEquals(listOf("libro"), database.wordDao().getAllWordsOnce().flatMap { it.spanish })
        assertTrue(manager.hasSafetyBackup())

        val undoRes = manager.undoLastReplace()
        assertEquals(RestoreResult.Restored(2, 0), undoRes)
        val restoredSpanish = database.wordDao().getAllWordsOnce().flatMap { it.spanish }.toSet()
        assertEquals(setOf("casa", "perro"), restoredSpanish)
    }
}
