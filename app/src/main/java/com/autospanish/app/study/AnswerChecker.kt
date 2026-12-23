package com.autospanish.app.study

import uniffi.spanish_uniffi.uniffiIsAnswerCorrect
import uniffi.spanish_uniffi.uniffiNormalizeAnswer

/** Decides whether a typed answer matches any accepted meaning via spanish-uniffi. */
object AnswerChecker {

    fun normalize(text: String): String = uniffiNormalizeAnswer(text)

    fun isCorrect(given: String, accepted: List<String>): Boolean =
        uniffiIsAnswerCorrect(given, accepted)
}
