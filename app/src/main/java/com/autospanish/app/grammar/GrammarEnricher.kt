package com.autospanish.app.grammar

import com.autospanish.app.data.Gender
import com.autospanish.app.data.PartOfSpeech
import uniffi.spanish_uniffi.FfiDictionaryEntry
import uniffi.spanish_uniffi.FfiGender
import uniffi.spanish_uniffi.FfiPartOfSpeech
import uniffi.spanish_uniffi.uniffiEnrichGrammar

data class EnrichedGrammar(
    val gender: Gender = Gender.NONE,
    val article: String? = null,
    val plural: String? = null,
    val counterpartForm: String? = null,
    val isReflexive: Boolean = false,
    val irregularityType: String? = null,
    val conjugations: Map<String, List<String>> = emptyMap(),
    val serEstarHint: String? = null,
    val falseFriendWarning: String? = null,
    val synonyms: List<String> = emptyList(),
    val regionalNote: String? = null,
    val prepositionPairing: String? = null,
)

internal fun DictionaryEntry.toFfi(): FfiDictionaryEntry = FfiDictionaryEntry(
    spanish = spanish,
    english = english,
    pos = pos,
    profession = profession,
    feminineForm = feminineForm,
    masculineForm = masculineForm,
    invariable = invariable,
    gender = gender,
    pluralForm = pluralForm,
    conjugationTable = conjugationTable,
    exampleSentences = exampleSentences,
    synonyms = synonyms,
    antonyms = antonyms,
)

internal fun PartOfSpeech.toFfi(): FfiPartOfSpeech = when (this) {
    PartOfSpeech.NOUN -> FfiPartOfSpeech.NOUN
    PartOfSpeech.VERB -> FfiPartOfSpeech.VERB
    PartOfSpeech.ADJECTIVE -> FfiPartOfSpeech.ADJECTIVE
    PartOfSpeech.ADVERB -> FfiPartOfSpeech.ADVERB
    PartOfSpeech.OTHER -> FfiPartOfSpeech.OTHER
}

object GrammarEnricher {

    fun enrich(
        spanish: String,
        englishMeanings: List<String>,
        pos: PartOfSpeech,
        dictionaries: AssetDictionaries,
        professionEntry: DictionaryEntry?,
    ): EnrichedGrammar {
        val reverseSynonyms = if (professionEntry?.synonyms.isNullOrEmpty()) {
            findSynonyms(spanish, englishMeanings, pos, dictionaries)
        } else {
            emptyList()
        }
        val res = uniffiEnrichGrammar(
            spanish = spanish,
            englishMeanings = englishMeanings,
            pos = pos.toFfi(),
            dictEntry = professionEntry?.toFfi(),
            reverseSynonyms = reverseSynonyms,
        )
        val mappedGender = when (res.gender) {
            FfiGender.MASCULINE -> Gender.MASCULINE
            FfiGender.FEMININE -> Gender.FEMININE
            FfiGender.NONE -> Gender.NONE
        }
        return EnrichedGrammar(
            gender = mappedGender,
            article = res.article,
            plural = res.plural,
            counterpartForm = res.counterpartForm,
            isReflexive = res.isReflexive,
            irregularityType = res.irregularityType,
            conjugations = res.conjugations,
            serEstarHint = res.serEstarHint,
            falseFriendWarning = res.falseFriendWarning,
            synonyms = res.synonyms,
            regionalNote = res.regionalNote,
            prepositionPairing = res.prepositionPairing,
        )
    }

    private fun findSynonyms(
        spanish: String,
        englishMeanings: List<String>,
        pos: PartOfSpeech,
        dictionaries: AssetDictionaries,
    ): List<String> {
        val results = mutableSetOf<String>()
        for (meaning in englishMeanings) {
            val candidates = dictionaries.findByEnglish(meaning)
            if (candidates.isEmpty()) continue
            for (candidate in candidates) {
                if (candidate.pos == pos.name && !candidate.spanish.equals(spanish, ignoreCase = true)) {
                    results.add(candidate.spanish)
                    if (results.size >= 5) return results.toList()
                }
            }
        }
        return results.take(5).toList()
    }
}
