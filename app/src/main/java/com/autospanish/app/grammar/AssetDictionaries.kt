package com.autospanish.app.grammar

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.InputStreamReader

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

class AssetDictionaries private constructor(context: Context) {
    private val gson = Gson()
    private val appContext = context.applicationContext

    private fun <T> load(fileName: String, type: java.lang.reflect.Type): T {
        appContext.assets.open(fileName).use { stream ->
            InputStreamReader(stream, Charsets.UTF_8).use { reader ->
                return gson.fromJson(reader, type)
            }
        }
    }

    /** Times the dictionary assets were parsed; a test asserts it stays at 1. */
    @Volatile internal var dictionaryParseCount: Int = 0

    private val dictionaryEntries: List<DictionaryEntry> by lazy {
        val type = object : TypeToken<List<DictionaryEntry>>() {}.type
        val base: List<DictionaryEntry> = load("dictionary.json", type)
        val core: List<DictionaryEntry> = load("core_words.json", type)
        val known = base.mapTo(HashSet()) { it.spanish.lowercase() }
        dictionaryParseCount += 1
        base + core.filter { it.spanish.lowercase() !in known }
    }

    /** Builds every index; call from a background thread at app start. */
    fun warmUp(): Unit {
        dictionaryBySpanish.size
        dictionaryByEnglish.size
        resolveSpanish("warmup")
    }

    val dictionaryBySpanish: Map<String, DictionaryEntry> by lazy {
        dictionaryEntries.associateBy { it.spanish.lowercase() }
    }

    /** Map of lowercase unaccented headwords to entries for accent-insensitive search. */
    val dictionaryByUnaccentedSpanish: Map<String, DictionaryEntry> by lazy {
        val map = mutableMapOf<String, DictionaryEntry>()
        for (entry in dictionaryEntries) {
            map.putIfAbsent(stripAccents(entry.spanish.lowercase()), entry)
        }
        map
    }

    /** Feminine/masculine/plural inflected spellings the source only recorded as a field on the base entry. */
    private val dictionaryByInflectedForm: Map<String, DictionaryEntry> by lazy {
        val map = mutableMapOf<String, DictionaryEntry>()
        for (entry in dictionaryEntries) {
            entry.feminineForm?.let { map.putIfAbsent(it.lowercase(), entry) }
            entry.masculineForm?.let { map.putIfAbsent(it.lowercase(), entry) }
            entry.pluralForm?.let { map.putIfAbsent(it.lowercase(), entry) }
        }
        map
    }

    /** Map of lowercase unaccented inflected forms to entries for accent-insensitive search. */
    private val dictionaryByUnaccentedInflected: Map<String, DictionaryEntry> by lazy {
        val map = mutableMapOf<String, DictionaryEntry>()
        for (entry in dictionaryEntries) {
            entry.feminineForm?.let { map.putIfAbsent(stripAccents(it.lowercase()), entry) }
            entry.masculineForm?.let { map.putIfAbsent(stripAccents(it.lowercase()), entry) }
            entry.pluralForm?.let { map.putIfAbsent(stripAccents(it.lowercase()), entry) }
        }
        map
    }

    /** Looks up a typed Spanish word, falling back to stored inflections, reflexive and plural bases. */
    fun resolveSpanish(raw: String): DictionaryEntry? {
        val lower = raw.lowercase()
        dictionaryBySpanish[lower]?.let { return it }
        dictionaryByInflectedForm[lower]?.let { return it }
        stripReflexiveSuffix(lower)?.let { base -> dictionaryBySpanish[base]?.let { return it } }
        if (lower.endsWith("s")) {
            val singular = lower.dropLast(1)
            dictionaryBySpanish[singular]?.let { return it }
            dictionaryByInflectedForm[singular]?.let { return it }
        }
        val unaccented = stripAccents(lower)
        dictionaryByUnaccentedSpanish[unaccented]?.let { return it }
        dictionaryByUnaccentedInflected[unaccented]?.let { return it }
        stripReflexiveSuffix(unaccented)?.let { base -> dictionaryByUnaccentedSpanish[base]?.let { return it } }
        if (unaccented.endsWith("s")) {
            val singular = unaccented.dropLast(1)
            dictionaryByUnaccentedSpanish[singular]?.let { return it }
            dictionaryByUnaccentedInflected[singular]?.let { return it }
        }
        return null
    }

    val dictionaryByEnglish: Map<String, List<DictionaryEntry>> by lazy {
        val map = mutableMapOf<String, MutableList<DictionaryEntry>>()
        for (entry in dictionaryEntries) {
            for (meaning in entry.english) {
                for (key in glossVariants(meaning)) {
                    map.getOrPut(key) { mutableListOf() }.add(entry)
                }
            }
        }
        map.mapValues { it.value.distinct() }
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

    companion object {
        @Volatile private var instance: AssetDictionaries? = null

        fun getInstance(context: Context): AssetDictionaries =
            instance ?: synchronized(this) {
                instance ?: AssetDictionaries(context).also { instance = it }
            }
    }
}
