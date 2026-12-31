package com.autospanish.app.data

import androidx.room.withTransaction
import com.autospanish.app.settings.SettingsDataStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Populates the first-launch starter vocabulary list once for empty databases. */
object StarterVocabularySeeder {
    private val seedMutex = Mutex()

    suspend fun seedIfNeeded(database: AppDatabase, settingsDataStore: SettingsDataStore): Boolean =
        seedMutex.withLock {
            if (settingsDataStore.isStarterPackSeeded()) {
                return@withLock false
            }
            val wordDao = database.wordDao()
            val listDao = database.listDao()

            val seeded = database.withTransaction {
                if (listDao.getById(GLOBAL_LIST_ID) == null) {
                    listDao.insert(
                        WordListEntity(id = GLOBAL_LIST_ID, name = "All Words", sortOrder = 0, isGlobal = true)
                    )
                }
                if (wordDao.getAllWordsOnce().isNotEmpty()) {
                    return@withTransaction false
                }
                val baseTs = System.currentTimeMillis()
                val starterListId = listDao.insert(
                    WordListEntity(
                        name = StarterVocabularyCatalog.STARTER_LIST_NAME,
                        dateCreated = baseTs,
                        sortOrder = 1,
                        isGlobal = false,
                    )
                )
                StarterVocabularyCatalog.entries.forEachIndexed { idx, entry ->
                    val wordId = wordDao.insert(entry.copy(dateAdded = baseTs - idx * 1000L))
                    wordDao.insertListCrossRef(ListWordCrossRef(GLOBAL_LIST_ID, wordId))
                    wordDao.insertListCrossRef(ListWordCrossRef(starterListId, wordId))
                }
                true
            }
            settingsDataStore.setStarterPackSeeded(true)
            seeded
        }
}
