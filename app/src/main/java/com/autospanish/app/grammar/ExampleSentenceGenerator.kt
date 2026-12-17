package com.autospanish.app.grammar

object ExampleSentenceGenerator {
    private val LABEL_FRAGMENT_REGEX = Regex(
        "^(?:Near-synonyms?|Coordinate terms?|Synonyms?|Antonyms?|Hyponyms?|Hypernyms?|Meronyms?|Holonyms?|Troponyms?|Derived terms?|Related terms?|Translations?|See also)\\s*:",
        RegexOption.IGNORE_CASE,
    )

    /** Returns sourced example sentences, dropping Wiktionary thesaurus/label fragments. */
    fun generate(dictEntry: DictionaryEntry?): List<String> = filterSentences(dictEntry?.exampleSentences.orEmpty())

    internal fun filterSentences(raw: List<String>): List<String> =
        raw.map { it.trim() }.filter { it.isNotEmpty() && !LABEL_FRAGMENT_REGEX.containsMatchIn(it) }
}
