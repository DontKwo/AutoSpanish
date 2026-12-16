package com.autospanish.app.export

import com.autospanish.app.data.WordEntity
import java.io.OutputStream

object CsvExporter {
    private const val UTF8_BOM = "\uFEFF"
    private val formulaStarts = setOf('=', '+', '-', '@')

    fun export(words: List<WordEntity>, output: OutputStream) {
        output.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write(UTF8_BOM)
            writer.write("Spanish,English\r\n")
            words.forEach { word ->
                val spanish = escape(word.spanish.joinToString(", "))
                val english = escape(word.englishMeanings.joinToString("; "))
                writer.write("$spanish,$english\r\n")
            }
        }
    }

    private fun escape(value: String): String {
        val guarded = if (value.isNotEmpty() && value[0] in formulaStarts) "'$value" else value
        val needsQuotes = guarded.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        val escaped = guarded.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }
}
