package com.autospanish.app.grammar

import uniffi.spanish_uniffi.uniffiFilterExampleSentences

object ExampleSentenceGenerator {

    /** Returns sourced example sentences, dropping Wiktionary thesaurus/label fragments. */
    fun generate(dictEntry: DictionaryEntry?): List<String> =
        filterSentences(dictEntry?.exampleSentences.orEmpty())

    internal fun filterSentences(raw: List<String>): List<String> =
        uniffiFilterExampleSentences(raw)
}
