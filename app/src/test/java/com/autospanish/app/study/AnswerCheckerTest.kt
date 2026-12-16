package com.autospanish.app.study

import org.junit.Assert.assertEquals
import org.junit.Test

class AnswerCheckerTest {

    @Test
    fun `table driven typed answer matching`() {
        val cases = listOf(
            Triple("house", listOf("house"), true),
            Triple(" House. ", listOf("house"), true),
            Triple("be", listOf("to be (permanent)", "to exist"), true),
            Triple("to exist", listOf("to be (permanent)", "to exist"), true),
            Triple("dawn, early morning", listOf("early morning", "dawn"), true),
            Triple("luggage", listOf("luggage", "baggage"), true),
            Triple("nino", listOf("niño"), true),
            Triple("el niño", listOf("niño"), true),
            Triple("cat", listOf("house"), false),
            Triple("", listOf("house"), false),
            Triple("house, cat", listOf("house"), false),
        )
        for ((given, accepted, expected) in cases) {
            assertEquals("Failed for given='$given' accepted=$accepted", expected, AnswerChecker.isCorrect(given, accepted))
        }
    }
}
