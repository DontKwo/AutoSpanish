package com.autospanish.app.grammar

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.io.InputStreamReader
import java.lang.reflect.Type
import java.nio.ByteBuffer

/** Strips a leading "to " infinitive marker, e.g. "to eat" -> "eat"; otherwise returns the input unchanged. */
fun stripToPrefix(gloss: String): String {
    val trimmed = gloss.trim()
    return if (trimmed.startsWith("to ", ignoreCase = true)) trimmed.substring(3) else trimmed
}

/** Strips trailing question marks, exclamation marks, or periods. */
private fun stripTrailingPunctuation(gloss: String): String = gloss.trim().trimEnd('?', '!', '.').trim()

private val ALTERNATIVE_SEPARATOR = Regex("""\s+/\s+|\s+\bor\b\s+""")

/** Expands a dictionary gloss into lowercase forms for matching. */
fun glossVariants(gloss: String): Set<String> {
    val trimmed = gloss.trim()
    val parts = trimmed.split(ALTERNATIVE_SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }
    return (listOf(trimmed) + parts)
        .flatMap { listOf(it, stripToPrefix(it), stripTrailingPunctuation(it)) }
        .map { it.lowercase() }
        .toSet()
}

/** Strips a Spanish reflexive infinitive suffix, e.g. "casarse" -> "casar"; otherwise null. */
private fun stripReflexiveSuffix(word: String): String? {
    if (!word.endsWith("se") || word.length <= 4) return null
    val base = word.substring(0, word.length - 2)
    return base.takeIf { it.endsWith("ar") || it.endsWith("er") || it.endsWith("ir") }
}

private const val DICTIONARY_ASSET = "dictionary.db"
private const val SQLITE_HEADER_MIN_BYTES = 64
private const val SQLITE_USER_VERSION_OFFSET = 60

private const val ENTRY_SELECT_COLUMNS =
    "e.spanish, e.english_json, e.pos, e.profession, e.feminine_form, e.masculine_form, " +
        "e.invariable, e.gender, e.plural_form, e.conjugation_json, e.examples_json, " +
        "e.synonyms_json, e.antonyms_json"

class AssetDictionaries private constructor(context: Context) {
    private val gson = Gson()
    private val appContext = context.applicationContext
    private val dbPath: String = appContext.getDatabasePath(DICTIONARY_ASSET).path
    private val stringListType: Type = object : TypeToken<List<String>>() {}.type
    private val conjugationType: Type = object : TypeToken<Map<String, List<String>>>() {}.type

    /** Times the bundled dictionary SQLite database was opened; a test asserts it stays at 1. */
    @Volatile internal var dictionaryParseCount: Int = 0

    private val database: SQLiteDatabase by lazy { openDictionaryDatabase() }

    private fun readHeaderVersion(bytes: ByteArray): Int =
        if (bytes.size >= SQLITE_HEADER_MIN_BYTES) ByteBuffer.wrap(bytes).getInt(SQLITE_USER_VERSION_OFFSET) else 0

    private fun readAssetVersion(): Int {
        val header = ByteArray(SQLITE_HEADER_MIN_BYTES)
        appContext.assets.open(DICTIONARY_ASSET).use { stream ->
            var offset = 0
            while (offset < header.size) {
                val read = stream.read(header, offset, header.size - offset)
                if (read <= 0) break
                offset += read
            }
            return if (offset == header.size) readHeaderVersion(header) else 0
        }
    }

    private fun readFileVersion(file: File): Int {
        if (!file.exists() || file.length() < SQLITE_HEADER_MIN_BYTES) return -1
        val header = ByteArray(SQLITE_HEADER_MIN_BYTES)
        file.inputStream().use { stream ->
            val read = stream.read(header)
            return if (read == header.size) readHeaderVersion(header) else -1
        }
    }

    private fun copyAssetDatabase(target: File): Unit {
        val parent = target.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        val temp = File(parent, "$DICTIONARY_ASSET.tmp")
        appContext.assets.open(DICTIONARY_ASSET).use { input ->
            temp.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
    }

    private fun openDictionaryDatabase(): SQLiteDatabase {
        val target = File(dbPath)
        val bundledVersion = readAssetVersion()
        if (!target.exists() || (bundledVersion > 0 && readFileVersion(target) != bundledVersion)) {
            copyAssetDatabase(target)
        }
        dictionaryParseCount += 1
        return SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READONLY)
    }

    private fun <T> load(fileName: String, type: Type): T {
        appContext.assets.open(fileName).use { stream ->
            InputStreamReader(stream, Charsets.UTF_8).use { reader ->
                return gson.fromJson(reader, type)
            }
        }
    }

    /** Opens the read-only dictionary database and primes the query cache on a background thread. */
    fun warmUp(): Unit {
        entryCount()
        resolveSpanish("warmup")
    }

    fun entryCount(): Int =
        database.rawQuery("SELECT COUNT(*) FROM entries", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }

    fun hasSpanish(raw: String): Boolean =
        database.rawQuery(
            "SELECT 1 FROM entries WHERE spanish_lower = ? LIMIT 1",
            arrayOf(raw.lowercase()),
        ).use { it.moveToFirst() }

    fun hasEnglish(raw: String): Boolean =
        database.rawQuery(
            "SELECT 1 FROM english_index WHERE gloss_key = ? LIMIT 1",
            arrayOf(raw.lowercase()),
        ).use { it.moveToFirst() }

    fun findBySpanish(raw: String): DictionaryEntry? = findExactSpanish(raw.lowercase())

    fun findByEnglish(raw: String): List<DictionaryEntry> {
        val sql =
            "SELECT $ENTRY_SELECT_COLUMNS FROM entries e " +
                "JOIN english_index ei ON ei.entry_id = e.id " +
                "WHERE ei.gloss_key = ? " +
                "GROUP BY e.id ORDER BY e.id ASC"
        return queryEntries(sql, raw.lowercase())
    }

    /** Looks up a typed Spanish word via indexed SQLite queries, falling back to stored inflections and stems. */
    fun resolveSpanish(raw: String): DictionaryEntry? {
        val lower = raw.lowercase()
        findExactSpanish(lower)?.let { return it }
        findInflectedSpanish(lower)?.let { return it }
        stripReflexiveSuffix(lower)?.let { base -> findExactSpanish(base)?.let { return it } }
        if (lower.endsWith("s")) {
            val singular = lower.dropLast(1)
            findExactSpanish(singular)?.let { return it }
            findInflectedSpanish(singular)?.let { return it }
        }
        val unaccented = stripAccents(lower)
        findUnaccentedSpanish(unaccented)?.let { return it }
        findUnaccentedInflected(unaccented)?.let { return it }
        stripReflexiveSuffix(unaccented)?.let { base -> findUnaccentedSpanish(base)?.let { return it } }
        if (unaccented.endsWith("s")) {
            val singular = unaccented.dropLast(1)
            findUnaccentedSpanish(singular)?.let { return it }
            findUnaccentedInflected(singular)?.let { return it }
        }
        return null
    }

    private fun findExactSpanish(lower: String): DictionaryEntry? =
        querySingleEntry(
            "SELECT $ENTRY_SELECT_COLUMNS FROM entries e WHERE e.spanish_lower = ? LIMIT 1",
            lower,
        )

    private fun findUnaccentedSpanish(unaccented: String): DictionaryEntry? =
        querySingleEntry(
            "SELECT $ENTRY_SELECT_COLUMNS FROM entries e WHERE e.unaccented_spanish = ? ORDER BY e.id ASC LIMIT 1",
            unaccented,
        )

    private fun findInflectedSpanish(lower: String): DictionaryEntry? =
        querySingleEntry(
            "SELECT $ENTRY_SELECT_COLUMNS FROM inflections i " +
                "JOIN entries e ON e.id = i.entry_id " +
                "WHERE i.form_lower = ? ORDER BY e.id ASC LIMIT 1",
            lower,
        )

    private fun findUnaccentedInflected(unaccented: String): DictionaryEntry? =
        querySingleEntry(
            "SELECT $ENTRY_SELECT_COLUMNS FROM inflections i " +
                "JOIN entries e ON e.id = i.entry_id " +
                "WHERE i.unaccented_form = ? ORDER BY e.id ASC LIMIT 1",
            unaccented,
        )

    private fun querySingleEntry(sql: String, arg: String): DictionaryEntry? =
        database.rawQuery(sql, arrayOf(arg)).use { cursor ->
            if (cursor.moveToFirst()) readEntry(cursor) else null
        }

    private fun queryEntries(sql: String, arg: String): List<DictionaryEntry> =
        database.rawQuery(sql, arrayOf(arg)).use { cursor ->
            val items = mutableListOf<DictionaryEntry>()
            while (cursor.moveToNext()) {
                items.add(readEntry(cursor))
            }
            items
        }

    private fun readEntry(cursor: Cursor): DictionaryEntry {
        val english: List<String> = gson.fromJson(cursor.getString(1), stringListType)
        val conjugation: Map<String, List<String>>? =
            if (cursor.isNull(9)) null else gson.fromJson(cursor.getString(9), conjugationType)
        val examples: List<String>? =
            if (cursor.isNull(10)) null else gson.fromJson(cursor.getString(10), stringListType)
        val synonyms: List<String>? =
            if (cursor.isNull(11)) null else gson.fromJson(cursor.getString(11), stringListType)
        val antonyms: List<String>? =
            if (cursor.isNull(12)) null else gson.fromJson(cursor.getString(12), stringListType)
        return DictionaryEntry(
            spanish = cursor.getString(0),
            english = english,
            pos = cursor.getString(2),
            profession = cursor.getInt(3) != 0,
            feminineForm = if (cursor.isNull(4)) null else cursor.getString(4),
            masculineForm = if (cursor.isNull(5)) null else cursor.getString(5),
            invariable = cursor.getInt(6) != 0,
            gender = if (cursor.isNull(7)) null else cursor.getString(7),
            pluralForm = if (cursor.isNull(8)) null else cursor.getString(8),
            conjugationTable = conjugation,
            exampleSentences = examples,
            synonyms = synonyms,
            antonyms = antonyms,
        )
    }

    val irregularVerbs: Map<String, IrregularVerbData> by lazy {
        load("irregular_verbs.json", object : TypeToken<Map<String, IrregularVerbData>>() {}.type)
    }

    val serEstarAdjectives: Map<String, SerEstarEntry> by lazy {
        val list: List<SerEstarEntry> = load("ser_estar_adjectives.json", object : TypeToken<List<SerEstarEntry>>() {}.type)
        list.associateBy { it.word.lowercase() }
    }

    val falseFriends: Map<String, FalseFriendEntry> by lazy {
        val list: List<FalseFriendEntry> = load("false_friends.json", object : TypeToken<List<FalseFriendEntry>>() {}.type)
        list.associateBy { it.spanish.lowercase() }
    }

    val prepositionPairings: Map<String, PrepositionPairingEntry> by lazy {
        val list: List<PrepositionPairingEntry> = load("preposition_pairings.json", object : TypeToken<List<PrepositionPairingEntry>>() {}.type)
        list.associateBy { it.verb.lowercase() }
    }

    val regionalVariants: Map<String, RegionalVariantEntry> by lazy {
        val list: List<RegionalVariantEntry> = load("regional_variants.json", object : TypeToken<List<RegionalVariantEntry>>() {}.type)
        list.associateBy { it.latam.lowercase() }
    }

    private fun isValidFor(context: Context): Boolean {
        val expectedPath = context.applicationContext.getDatabasePath(DICTIONARY_ASSET).path
        return dbPath == expectedPath && File(dbPath).exists()
    }

    companion object {
        @Volatile private var instance: AssetDictionaries? = null

        fun getInstance(context: Context): AssetDictionaries {
            val current = instance
            if (current != null && current.isValidFor(context)) return current
            return synchronized(this) {
                val synced = instance
                if (synced != null && synced.isValidFor(context)) synced
                else AssetDictionaries(context).also { instance = it }
            }
        }
    }
}
