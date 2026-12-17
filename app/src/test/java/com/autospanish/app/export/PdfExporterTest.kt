package com.autospanish.app.export

import com.autospanish.app.data.PartOfSpeech
import com.autospanish.app.data.WordEntity
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfExporterTest {

    @Test
    fun `wrapLine splits 200-character meaning within A4 usable width`() {
        val longMeaning = "a very detailed engineering definition covering propulsion aerospace materials " +
            "and orbital mechanics calculations spanning well past two hundred characters in total length " +
            "to guarantee line wrapping occurs cleanly"
        assertTrue(longMeaning.length > 200)
        val wrapped = PdfExporter.wrapLine(longMeaning, maxWidthPx = 180f) { it.length * 7f }
        assertTrue("Expected multi-line wrap, got ${wrapped.size}", wrapped.size > 1)
        assertTrue("Each line must fit maxWidthPx", wrapped.all { it.length * 7f <= 180f })
        assertTrue("Every word must be preserved", wrapped.joinToString(" ").contains("guarantee"))
    }

    @Test
    fun `layoutLines wraps 200-character meaning and paginates across A4 pages`() {
        val longMeaning = List(32) { "meaning$it" }.joinToString(" ")
        assertTrue(longMeaning.length > 200)
        val words = List(30) { idx ->
            WordEntity(
                spanish = listOf("palabra$idx"),
                englishMeanings = listOf(longMeaning),
                partOfSpeech = PartOfSpeech.NOUN,
            )
        }
        val lines = PdfExporter.layoutLines(
            title = "Aerospace List",
            words = words,
            measureTitle = { it.length * 10f },
            measureBody = { it.length * 7f },
        )
        val bodyLines = lines.filterNot { it.isTitle }
        assertTrue("Expected wrapped lines per word", bodyLines.size > words.size)
        assertTrue("All body lines must fit A4 usable width (515pt)", bodyLines.all { it.text.length * 7f <= 515f })
        assertTrue("Expected multi-page pagination", lines.maxOf { it.pageNumber } >= 2)
    }
}
