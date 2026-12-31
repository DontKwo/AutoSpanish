package com.autospanish.app.export

import java.io.InputStream
import uniffi.spanish_uniffi.uniffiParseCsvRows

object CsvImporter {
    /** Parses CSV or tab-separated two-column rows via spanish-uniffi. */
    fun parseRows(input: InputStream): List<Pair<String, String>> {
        val bytes = input.use { it.readBytes() }
        return uniffiParseCsvRows(bytes).map { it.col1 to it.col2 }
    }
}
