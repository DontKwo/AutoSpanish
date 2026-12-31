package com.autospanish.app.export

import com.autospanish.app.data.WordEntity
import java.io.OutputStream
import uniffi.spanish_uniffi.FfiExportWord
import uniffi.spanish_uniffi.uniffiExportCsv

internal fun List<WordEntity>.toFfiExportWords(): List<FfiExportWord> =
    map { FfiExportWord(spanish = it.spanish, englishMeanings = it.englishMeanings) }

object CsvExporter {
    fun export(words: List<WordEntity>, output: OutputStream) {
        val bytes = uniffiExportCsv(words.toFfiExportWords())
        output.use { it.write(bytes) }
    }
}
