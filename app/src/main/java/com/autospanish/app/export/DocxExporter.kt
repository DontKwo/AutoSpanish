package com.autospanish.app.export

import com.autospanish.app.data.WordEntity
import java.io.OutputStream
import uniffi.spanish_uniffi.uniffiExportDocx

object DocxExporter {
    fun export(title: String, words: List<WordEntity>, output: OutputStream) {
        val bytes = uniffiExportDocx(title, words.toFfiExportWords())
        output.use { it.write(bytes) }
    }
}
