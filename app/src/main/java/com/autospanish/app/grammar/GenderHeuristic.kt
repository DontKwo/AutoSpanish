package com.autospanish.app.grammar

import com.autospanish.app.data.Gender
import uniffi.spanish_uniffi.FfiGender
import uniffi.spanish_uniffi.uniffiPluralize
import uniffi.spanish_uniffi.uniffiResolveGender
import uniffi.spanish_uniffi.uniffiToPluralArticle

data class GenderResult(val gender: Gender, val article: String)

object GenderHeuristic {

    fun resolve(nounSingular: String): GenderResult {
        val res = uniffiResolveGender(nounSingular)
        val mappedGender = when (res.gender) {
            FfiGender.MASCULINE -> Gender.MASCULINE
            FfiGender.FEMININE -> Gender.FEMININE
            FfiGender.NONE -> Gender.NONE
        }
        return GenderResult(mappedGender, res.article)
    }

    fun pluralize(nounSingular: String): String = uniffiPluralize(nounSingular)

    fun toPlural(article: String): String = uniffiToPluralArticle(article)
}
