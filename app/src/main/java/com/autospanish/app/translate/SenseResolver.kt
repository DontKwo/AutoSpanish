package com.autospanish.app.translate

import com.autospanish.app.grammar.DictionaryEntry
import com.autospanish.app.grammar.toFfi
import uniffi.spanish_uniffi.uniffiResolveSense

data class SenseResolution(val entry: DictionaryEntry, val extraSynonyms: List<String>)

/** Picks the Spanish dictionary entry that best matches an English query via spanish-uniffi. */
object SenseResolver {
    fun resolve(raw: String, candidates: List<DictionaryEntry>): SenseResolution {
        val resolution = uniffiResolveSense(raw, candidates.map { it.toFfi() })
            ?: return SenseResolution(candidates.first(), emptyList())
        val chosen = candidates.getOrElse(resolution.chosenIndex.toInt()) { candidates.first() }
        return SenseResolution(chosen, resolution.extraSynonyms)
    }
}
