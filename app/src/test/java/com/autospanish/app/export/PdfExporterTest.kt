package com.autospanish.app.export

import com.autospanish.app.data.PartOfSpeech
import com.autospanish.app.data.WordEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfExporterTest {
    private data class Line(val text: String, val page: Int, val y: Float)

    private fun layout(meaning: String, preceding: Int = 0): List<Line> {
        val word = WordEntity(spanish = listOf("hola"), englishMeanings = listOf(meaning), partOfSpeech = PartOfSpeech.OTHER)
        val words = List(preceding) { word.copy(englishMeanings = listOf("hello")) } + word
        val lines = mutableListOf<Line>()
        PdfExporter.layoutWords(words, { text, start, width ->
            assertEquals(515f, width, 0f)
            minOf(text.length - start, (width / 10).toInt())
        }) { text, page, y -> lines.add(Line(text, page, y)) }
        return lines
    }

    @Test
    fun `200 character meaning wraps at spaces inside both margins`() {
        val meaning = "long word ".repeat(20)
        val lines = layout(meaning)
        assertEquals("hola: $meaning", lines.joinToString("") { it.text })
        assertTrue(lines.all { it.text.length <= 51 })
        assertTrue(lines.dropLast(1).all { it.text.endsWith(" ") })
    }

    @Test
    fun `short entries and explicit blank lines keep their spacing`() {
        assertEquals(
            listOf(Line("hola: hello", 1, 96f), Line("", 1, 120f), Line("hi", 1, 144f)),
            layout("hello\r\n\nhi"),
        )
    }

    @Test
    fun `oversized token splits without breaking surrogate pairs`() {
        val token = "\uD801\uDC00".repeat(70)
        val lines = layout(token)
        assertEquals("hola: $token", lines.joinToString("") { it.text })
        assertTrue(lines.all { it.text.length <= 51 && !it.text.last().isHighSurrogate() })
    }

    @Test
    fun `continuation moves to the next page after the last available baseline`() {
        val lines = layout("long word ".repeat(20), preceding = 29)
        assertEquals(792f, lines[29].y, 0f)
        assertEquals(1, lines[29].page)
        assertEquals(2, lines[30].page)
        assertEquals(40f, lines[30].y, 0f)
    }
}
