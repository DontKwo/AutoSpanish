package com.autospanish.app.export

import androidx.room.withTransaction
import com.autospanish.app.data.AppDatabase
import com.autospanish.app.data.GLOBAL_LIST_ID
import com.autospanish.app.data.Gender
import com.autospanish.app.data.ListWordCrossRef
import com.autospanish.app.data.PartOfSpeech
import com.autospanish.app.data.WordEntity
import com.autospanish.app.data.WordListEntity
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream

const val BACKUP_FORMAT_VERSION: Int = 1

data class BackupPayload(
    val formatVersion: Int,
    val words: List<WordEntity>,
    val lists: List<WordListEntity>,
    val listWordRefs: List<ListWordCrossRef>,
)

sealed interface RestoreResult {
    data class Restored(val words: Int, val lists: Int) : RestoreResult
    data object Rejected : RestoreResult
}

class BackupManager(
    private val database: AppDatabase,
    private val safetyBackupFile: File? = null,
) {
    private val wordDao = database.wordDao()
    private val listDao = database.listDao()
    @Volatile private var lastPreReplaceSnapshot: ByteArray? = null
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val wordDefaults: JsonObject = gson.toJsonTree(
        WordEntity(spanish = emptyList(), englishMeanings = emptyList(), partOfSpeech = PartOfSpeech.OTHER),
    ).asJsonObject

    suspend fun exportBackup(output: OutputStream) {
        wordDao.deleteOrphanCrossRefs()
        val payload = BackupPayload(
            formatVersion = BACKUP_FORMAT_VERSION,
            words = wordDao.getAllWordsOnce(),
            lists = listDao.getAllListsOnce(),
            listWordRefs = wordDao.getAllListCrossRefsOnce(),
        )
        output.bufferedWriter().use { it.write(gson.toJson(payload)) }
    }

    suspend fun restoreReplacingAll(input: InputStream): RestoreResult {
        val payload = readPayload(input) ?: return RestoreResult.Rejected
        val safetyStream = ByteArrayOutputStream()
        exportBackup(safetyStream)
        val safetyBytes = safetyStream.toByteArray()
        lastPreReplaceSnapshot = safetyBytes
        safetyBackupFile?.let { file ->
            file.parentFile?.mkdirs()
            file.writeBytes(safetyBytes)
        }
        applyReplacePayload(payload)
        return RestoreResult.Restored(payload.words.size, payload.lists.count { !it.isGlobal })
    }

    fun hasSafetyBackup(): Boolean = lastPreReplaceSnapshot != null || (safetyBackupFile?.isFile == true)

    suspend fun undoLastReplace(): RestoreResult {
        val bytes = lastPreReplaceSnapshot ?: safetyBackupFile?.takeIf { it.isFile }?.readBytes() ?: return RestoreResult.Rejected
        val payload = readPayload(ByteArrayInputStream(bytes)) ?: return RestoreResult.Rejected
        applyReplacePayload(payload)
        lastPreReplaceSnapshot = null
        safetyBackupFile?.delete()
        return RestoreResult.Restored(payload.words.size, payload.lists.count { !it.isGlobal })
    }

    private suspend fun applyReplacePayload(payload: BackupPayload) {
        val wordIds = payload.words.mapTo(HashSet()) { it.id }
        val listIds = payload.lists.mapTo(HashSet()) { it.id } + GLOBAL_LIST_ID
        database.withTransaction {
            wordDao.deleteAllListCrossRefs()
            wordDao.deleteAllWords()
            listDao.deleteAllNonGlobal()
            payload.words.forEach { wordDao.insert(it) }
            payload.lists.filterNot { it.isGlobal }.forEach { listDao.insert(it) }
            payload.words.forEach { wordDao.insertListCrossRef(ListWordCrossRef(GLOBAL_LIST_ID, it.id)) }
            payload.listWordRefs
                .filter { it.wordId in wordIds && it.listId in listIds }
                .forEach { wordDao.insertListCrossRef(it) }
        }
    }

    suspend fun restoreMerging(input: InputStream): RestoreResult {
        val payload = readPayload(input) ?: return RestoreResult.Rejected
        database.withTransaction {
            val wordIdMap = mutableMapOf<Long, Long>()
            for (word in payload.words) {
                val existing = wordDao.findByAnySpanishForm(word.spanish)
                wordIdMap[word.id] = existing?.id ?: wordDao.insert(word.copy(id = 0))
            }
            val listIdMap = mutableMapOf(GLOBAL_LIST_ID to GLOBAL_LIST_ID)
            val existingLists = listDao.getAllListsOnce()
            for (list in payload.lists.filterNot { it.isGlobal }) {
                val match = existingLists.find { it.name == list.name }
                listIdMap[list.id] = match?.id ?: listDao.insert(list.copy(id = 0))
            }
            wordIdMap.values.forEach { wordDao.insertListCrossRef(ListWordCrossRef(GLOBAL_LIST_ID, it)) }
            for (ref in payload.listWordRefs) {
                val listId = listIdMap[ref.listId] ?: continue
                val wordId = wordIdMap[ref.wordId] ?: continue
                wordDao.insertListCrossRef(ListWordCrossRef(listId, wordId))
            }
        }
        return RestoreResult.Restored(payload.words.size, payload.lists.count { !it.isGlobal })
    }

    // Returns null for anything that is not a complete AutoSpanish backup.
    private fun readPayload(input: InputStream): BackupPayload? = try {
        val root = input.bufferedReader().use { JsonParser.parseReader(it) }.asJsonObject
        val version = root.get("formatVersion")?.asInt ?: 0
        val words = root.getAsJsonArray("words")
        val lists = root.getAsJsonArray("lists")
        val refs = root.getAsJsonArray("listWordRefs")
        if (version > BACKUP_FORMAT_VERSION || words == null || lists == null || refs == null) {
            null
        } else {
            BackupPayload(
                formatVersion = version,
                words = words.map { parseWord(it.asJsonObject) },
                lists = lists.map { parseList(it.asJsonObject) },
                listWordRefs = refs.map {
                    val ref = it.asJsonObject
                    ListWordCrossRef(ref.get("listId").asLong, ref.get("wordId").asLong)
                },
            )
        }
    } catch (e: Exception) {
        null
    }

    // Fills fields missing from older backups with the entity defaults.
    private fun parseWord(source: JsonObject): WordEntity {
        val merged = wordDefaults.deepCopy()
        for ((key, value) in source.entrySet()) {
            if (!value.isJsonNull) merged.add(key, value)
        }
        require(merged.getAsJsonArray("spanish").size() > 0)
        require(merged.get("partOfSpeech").asString in PartOfSpeech.values().map { it.name })
        require(merged.get("gender").asString in Gender.values().map { it.name })
        return gson.fromJson(merged, WordEntity::class.java)
    }

    private fun parseList(source: JsonObject): WordListEntity = WordListEntity(
        id = source.get("id").asLong,
        name = source.get("name").asString,
        dateCreated = source.get("dateCreated")?.asLong ?: System.currentTimeMillis(),
        sortOrder = source.get("sortOrder")?.asInt ?: 0,
        isGlobal = source.get("isGlobal")?.asBoolean ?: false,
    )
}
