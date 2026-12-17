package com.autospanish.app.export

import java.io.InputStream

object CsvImporter {
    private val formulaStarts = setOf('=', '+', '-', '@')

    /** Parses CSV or tab-separated two-column rows matching [CsvExporter.export], skipping optional headers. */
    fun parseRows(input: InputStream): List<Pair<String, String>> {
        val rawText = input.bufferedReader(Charsets.UTF_8).readText().removePrefix("\uFEFF")
        val lines = rawText.replace("\r\n", "\n").replace("\r", "\n").split('\n')
        val rows = mutableListOf<Pair<String, String>>()
        for ((index, line) in lines.withIndex()) {
            if (line.isBlank()) continue
            val cols = parseLine(line)
            val col1 = unguardFormula(cols.getOrNull(0)?.trim().orEmpty())
            val col2 = unguardFormula(cols.getOrNull(1)?.trim().orEmpty())
            if (index == 0 && col1.equals("spanish", ignoreCase = true) && (col2.isEmpty() || col2.equals("english", ignoreCase = true))) {
                continue
            }
            if (col1.isNotEmpty() || col2.isNotEmpty()) {
                rows.add(col1 to col2)
            }
        }
        return rows
    }

    private fun parseLine(line: String): List<String> {
        if ('\t' in line && !line.startsWith("\"")) {
            return line.split('\t')
        }
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (inQuotes) {
                if (c == '"' && i + 1 < line.length && line[i + 1] == '"') {
                    current.append('"')
                    i += 2
                    continue
                } else if (c == '"') {
                    inQuotes = false
                } else {
                    current.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        fields.add(current.toString())
                        current.clear()
                    }
                    else -> current.append(c)
                }
            }
            i++
        }
        fields.add(current.toString())
        return fields
    }

    private fun unguardFormula(value: String): String =
        if (value.length >= 2 && value[0] == '\'' && value[1] in formulaStarts) value.substring(1) else value
}
