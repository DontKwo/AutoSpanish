package com.autospanish.app.export

import com.autospanish.app.data.WordEntity
import java.io.OutputStream
import uniffi.spanish_uniffi.uniffiExportQuizletTsv

object QuizletExporter {
    fun export(words: List<WordEntity>, output: OutputStream) {
        val bytes = uniffiExportQuizletTsv(words.toFfiExportWords())
        output.use { it.write(bytes) }
    }
}
