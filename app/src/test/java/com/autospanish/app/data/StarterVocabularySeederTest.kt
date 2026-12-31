package com.autospanish.app.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.autospanish.app.settings.SettingsDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], application = Application::class)
class StarterVocabularySeederTest {

    private lateinit var database: AppDatabase
    private lateinit var settingsDataStore: SettingsDataStore

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settingsDataStore = SettingsDataStore(context)
        runBlocking {
            settingsDataStore.setStarterPackSeeded(false)
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `fresh launch seeds 50 unique words into Starter Essentials and All Words`() = runBlocking {
        val seeded = StarterVocabularySeeder.seedIfNeeded(database, settingsDataStore)
        assertTrue(seeded)
        assertTrue(settingsDataStore.isStarterPackSeeded())

        val wordDao = database.wordDao()
        val listDao = database.listDao()

        val allWords = wordDao.getAllWords().first()
        assertEquals(50, allWords.size)
        assertEquals(50, allWords.map { it.spanish.first().lowercase() }.distinct().size)

        val allLists = listDao.getAllListsOnce()
        val globalList = allLists.find { it.id == GLOBAL_LIST_ID }
        val starterList = allLists.find { it.name == StarterVocabularyCatalog.STARTER_LIST_NAME }
        assertNotNull(globalList)
        assertNotNull(starterList)
        assertEquals(1, starterList!!.sortOrder)

        val globalWordIds = wordDao.getWordIdsForListOnce(GLOBAL_LIST_ID)
        val starterWordIds = wordDao.getWordIdsForListOnce(starterList.id)
        assertEquals(50, globalWordIds.size)
        assertEquals(50, starterWordIds.size)

        // Verify descending dateAdded order matches catalog ordering.
        for (idx in 0 until allWords.size - 1) {
            assertTrue(allWords[idx].dateAdded > allWords[idx + 1].dateAdded)
        }
    }

    @Test
    fun `second invocation is idempotent and creates no duplicates`() = runBlocking {
        assertTrue(StarterVocabularySeeder.seedIfNeeded(database, settingsDataStore))
        assertFalse(StarterVocabularySeeder.seedIfNeeded(database, settingsDataStore))

        assertEquals(50, database.wordDao().getAllWordsOnce().size)
        val starterLists = database.listDao().getAllListsOnce().filter {
            it.name == StarterVocabularyCatalog.STARTER_LIST_NAME
        }
        assertEquals(1, starterLists.size)
    }

    @Test
    fun `cleared database does not re-seed once flagged`() = runBlocking {
        assertTrue(StarterVocabularySeeder.seedIfNeeded(database, settingsDataStore))
        database.wordDao().deleteAllListCrossRefs()
        database.wordDao().deleteAllWords()
        assertEquals(0, database.wordDao().getAllWordsOnce().size)

        assertFalse(StarterVocabularySeeder.seedIfNeeded(database, settingsDataStore))
        assertEquals(0, database.wordDao().getAllWordsOnce().size)
    }

    @Test
    fun `pre-populated database is skipped and marked seeded`() = runBlocking {
        val listDao = database.listDao()
        val wordDao = database.wordDao()
        listDao.insert(WordListEntity(id = GLOBAL_LIST_ID, name = "All Words", isGlobal = true))
        val existingId = wordDao.insert(
            WordEntity(
                spanish = listOf("ventana"),
                englishMeanings = listOf("window"),
                partOfSpeech = PartOfSpeech.NOUN,
                gender = Gender.FEMININE,
                article = "la",
                plural = "ventanas",
            )
        )
        wordDao.insertListCrossRef(ListWordCrossRef(GLOBAL_LIST_ID, existingId))

        assertFalse(StarterVocabularySeeder.seedIfNeeded(database, settingsDataStore))
        assertTrue(settingsDataStore.isStarterPackSeeded())
        assertEquals(1, wordDao.getAllWordsOnce().size)
        assertNull(listDao.getAllListsOnce().find { it.name == StarterVocabularyCatalog.STARTER_LIST_NAME })
    }
}
