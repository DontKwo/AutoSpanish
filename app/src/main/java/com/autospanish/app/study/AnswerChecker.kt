package com.autospanish.app.study

import com.autospanish.app.grammar.stripAccents

/** Decides whether a typed answer matches any accepted meaning, ignoring case, accents, punctuation and a leading article or "to". */
object AnswerChecker {
    private val parenthetical = Regex("\\([^)]*\\)")
    private val punctuation = Regex("[^\\p{L}\\p{N} ]")
    private val spaces = Regex("\\s+")
    private val leadIns = listOf("to ", "the ", "a ", "an ", "el ", "la ", "los ", "las ", "un ", "una ")

    fun normalize(text: String): String {
        val base = stripAccents(text.lowercase())
            .replace(parenthetical, " ")
            .replace(punctuation, " ")
            .replace(spaces, " ")
            .trim()
        val leadIn = leadIns.firstOrNull { base.startsWith(it) && base.length > it.length }
        return if (leadIn != null) base.removePrefix(leadIn) else base
    }

    fun isCorrect(given: String, accepted: List<String>): Boolean {
        val candidates = given.split(",", ";").map { normalize(it) }.filter { it.isNotEmpty() }
        val targets = accepted.flatMap { it.split(";") }.map { normalize(it) }.filter { it.isNotEmpty() }.toSet()
        return candidates.isNotEmpty() && candidates.all { it in targets }
    }
}
