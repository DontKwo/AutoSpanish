package com.autospanish.app.grammar

import uniffi.spanish_uniffi.FfiIrregularVerbData
import uniffi.spanish_uniffi.uniffiConjugate
import uniffi.spanish_uniffi.uniffiGenerateRegular

data class ConjugationResult(
    val isReflexive: Boolean,
    val irregularityType: String?,
    val conjugations: Map<String, List<String>>,
)

object ConjugationEngine {

    fun conjugate(infinitive: String, @Suppress("UNUSED_PARAMETER") dictionaries: AssetDictionaries): ConjugationResult {
        val res = uniffiConjugate(infinitive, null)
        return ConjugationResult(res.isReflexive, res.irregularityType, res.conjugations)
    }

    fun conjugate(infinitive: String, irregularVerbs: Map<String, IrregularVerbData>): ConjugationResult {
        val ffiOverrides = irregularVerbs.mapValues { (_, data) ->
            FfiIrregularVerbData(
                kind = data.type,
                tenses = data.tenses,
                present = data.present,
                preterite = data.preterite,
                imperfect = data.imperfect,
                future = data.future,
                english = data.english,
            )
        }
        val res = uniffiConjugate(infinitive, ffiOverrides)
        return ConjugationResult(res.isReflexive, res.irregularityType, res.conjugations)
    }

    internal fun generateRegular(infinitive: String): Map<String, List<String>> =
        uniffiGenerateRegular(infinitive)
}
