package com.autospanish.app.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.autospanish.app.export.BackupManager
import com.autospanish.app.grammar.AssetDictionaries
import com.autospanish.app.settings.SettingsDataStore
import com.autospanish.app.translate.MlKitTranslateService
import com.autospanish.app.translate.WordGenerationPipeline
import com.autospanish.app.ui.AppViewModel
import com.autospanish.app.ui.screens.resolveWordSource
import kotlinx.coroutines.flow.first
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
class RepositoryTest {

    private lateinit var database: AppDatabase
    private lateinit var repository: Repository
    private lateinit var viewModel: AppViewModel

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            database.listDao().insert(WordListEntity(id = GLOBAL_LIST_ID, name = "All Words", isGlobal = true))
        }
        val pipeline = WordGenerationPipeline(AssetDictionaries.getInstance(context), MlKitTranslateService())
        repository = Repository(database.wordDao(), database.listDao(), pipeline)
        viewModel = AppViewModel(repository, BackupManager(database), SettingsDataStore(context), MlKitTranslateService())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `recordAnswer using stale entity preserves sequential review counts`() = runBlocking {
        val id = database.wordDao().insert(
            WordEntity(spanish = listOf("casa"), englishMeanings = listOf("house"), partOfSpeech = PartOfSpeech.NOUN),
        )
        val stale = database.wordDao().getById(id)!!
        repository.recordAnswer(stale, false)
        repository.recordAnswer(stale, true)
        repository.recordAnswer(stale, true)
        val updated = database.wordDao().getById(id)!!
        assertEquals(3, updated.timesTried)
        assertEquals(2, updated.timesCorrect)
    }

    @Test
    fun `deleting word removes list cross refs and updates countForList`() = runBlocking {
        val listId = repository.createList("Travel")
        val w1 = database.wordDao().insert(WordEntity(spanish = listOf("tren"), englishMeanings = listOf("train"), partOfSpeech = PartOfSpeech.NOUN))
        val w2 = database.wordDao().insert(WordEntity(spanish = listOf("avion"), englishMeanings = listOf("plane"), partOfSpeech = PartOfSpeech.NOUN))
        repository.linkWordToList(w1, listId)
        repository.linkWordToList(w2, listId)

        val entity1 = database.wordDao().getById(w1)!!
        repository.deleteWordGlobally(entity1)

        assertEquals(1, repository.wordCountForList(listId).first())
        assertTrue(database.wordDao().getAllListCrossRefsOnce().none { it.wordId == w1 })
    }

    @Test
    fun `deleting list removes all list cross refs`() = runBlocking {
        val listId = repository.createList("Food")
        val w1 = database.wordDao().insert(WordEntity(spanish = listOf("pan"), englishMeanings = listOf("bread"), partOfSpeech = PartOfSpeech.NOUN))
        repository.linkWordToList(w1, listId)

        val listEntity = database.listDao().getById(listId)!!
        repository.deleteList(listEntity)

        assertTrue(database.wordDao().getAllListCrossRefsOnce().none { it.listId == listId })
    }

    @Test
    fun `restoreWord reattaches previous custom list membership`() = runBlocking {
        val listId = repository.createList("Travel")
        val w1 = database.wordDao().insert(WordEntity(spanish = listOf("mapa"), englishMeanings = listOf("map"), partOfSpeech = PartOfSpeech.NOUN))
        repository.linkWordToList(w1, GLOBAL_LIST_ID)
        repository.linkWordToList(w1, listId)

        val savedIds = repository.listIdsForWord(w1)
        val entity = database.wordDao().getById(w1)!!
        repository.deleteWordGlobally(entity)
        repository.restoreWord(entity, savedIds)

        assertTrue(w1 in repository.getWordIdsForList(listId))
        assertTrue(w1 in repository.getWordIdsForList(GLOBAL_LIST_ID))
    }

    @Test
    fun `smart source and countNew include unreviewed words`() = runBlocking {
        val w1 = database.wordDao().insert(WordEntity(spanish = listOf("uno"), englishMeanings = listOf("one"), partOfSpeech = PartOfSpeech.NOUN))
        database.wordDao().insert(WordEntity(spanish = listOf("dos"), englishMeanings = listOf("two"), partOfSpeech = PartOfSpeech.NOUN))
        database.wordDao().insert(WordEntity(spanish = listOf("tres"), englishMeanings = listOf("three"), partOfSpeech = PartOfSpeech.NOUN))

        assertEquals(3, resolveWordSource(viewModel, "smart").first().size)
        assertEquals(3, repository.newCount().first())

        val entity1 = database.wordDao().getById(w1)!!
        repository.recordAnswer(entity1, true)
        assertEquals(2, repository.newCount().first())
    }
}
