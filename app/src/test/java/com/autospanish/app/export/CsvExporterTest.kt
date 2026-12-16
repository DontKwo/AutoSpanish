package com.autospanish.app.export

import com.autospanish.app.data.PartOfSpeech
import com.autospanish.app.data.WordEntity
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExporterTest {

    private fun exportText(words: List<WordEntity>): Pair<ByteArray, String> {
        val out = ByteArrayOutputStream()
        CsvExporter.export(words, out)
        val raw = out.toByteArray()
        return raw to raw.toString(Charsets.UTF_8)
    }

    @Test
    fun `csv starts with utf8 bom`() {
        val (bytes, _) = exportText(emptyList())
        assertTrue(bytes.size >= 3)
        assertEquals(0xEF.toByte(), bytes[0])
        assertEquals(0xBB.toByte(), bytes[1])
        assertEquals(0xBF.toByte(), bytes[2])
    }

    @Test
    fun `csv prefixes formula cells with single quote`() {
        val word = WordEntity(spanish = listOf("=SUM(1)"), englishMeanings = listOf("formula"), partOfSpeech = PartOfSpeech.OTHER)
        val (_, text) = exportText(listOf(word))
        assertTrue(text.contains("'=SUM(1),formula\r\n"))
    }

    @Test
    fun `csv quotes cells containing commas`() {
        val word = WordEntity(spanish = listOf("a,b"), englishMeanings = listOf("test"), partOfSpeech = PartOfSpeech.OTHER)
        val (_, text) = exportText(listOf(word))
        assertTrue(text.contains("\"a,b\",test\r\n"))
    }

    @Test
    fun `csv preserves accented utf8 characters`() {
        val word = WordEntity(spanish = listOf("año"), englishMeanings = listOf("year"), partOfSpeech = PartOfSpeech.NOUN)
        val (_, text) = exportText(listOf(word))
        assertTrue(text.contains("año,year\r\n"))
    }
}
