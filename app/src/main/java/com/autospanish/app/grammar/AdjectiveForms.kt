package com.autospanish.app.grammar

import uniffi.spanish_uniffi.uniffiResolveAdjectiveFeminine

data class AdjectiveForms(val masculine: String, val feminine: String)

/** Suffix-based feminine-form resolver delegating to spanish-uniffi. */
object AdjectiveFormGenerator {

    fun resolve(masculineBase: String): AdjectiveForms =
        AdjectiveForms(masculineBase, uniffiResolveAdjectiveFeminine(masculineBase))
}
