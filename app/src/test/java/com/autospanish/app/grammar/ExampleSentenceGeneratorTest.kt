package com.autospanish.app.grammar

import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleSentenceGeneratorTest {

    @Test
    fun `generate filters source label fragments while keeping real example sentences`() {
        val entry = DictionaryEntry(
            spanish = "correr",
            english = listOf("to run"),
            pos = "VERB",
            exampleSentences = listOf(
                "Near-synonyms: trotar, caminar",
                "Coordinate term: saltar",
                "Derived terms: corredor, corrida",
                "Corro todos los días en el parque: I run every day in the park.",
            ),
        )
        val result = ExampleSentenceGenerator.generate(entry)
        assertEquals(
            listOf("Corro todos los días en el parque: I run every day in the park."),
            result,
        )
    }
}
