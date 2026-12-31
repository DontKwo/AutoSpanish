package com.autospanish.app.export

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvImporterTest {

    @Test
    fun `parseRows parses csv with bom quotes and formula guards`() {
        val csv = "\uFEFFSpanish,English\r\n" +
            "\"correr\",\"to run; jog\"\r\n" +
            "'=SUM(1),formula\r\n" +
            "\r\n" +
            "perro,dog\r\n"
        val rows = CsvImporter.parseRows(ByteArrayInputStream(csv.toByteArray(Charsets.UTF_8)))
        assertEquals(
            listOf(
                "correr" to "to run; jog",
                "=SUM(1)" to "formula",
                "perro" to "dog",
            ),
            rows,
        )
    }

    @Test
    fun `parseRows parses tab-separated rows`() {
        val tsv = "Spanish\tEnglish\ncasa\thouse\nlibro\tbook\n"
        val rows = CsvImporter.parseRows(ByteArrayInputStream(tsv.toByteArray(Charsets.UTF_8)))
        assertEquals(listOf("casa" to "house", "libro" to "book"), rows)
    }
}
