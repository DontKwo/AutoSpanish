package com.autospanish.app.export

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.autospanish.app.data.WordEntity
import java.io.OutputStream

object PdfExporter {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f
    private const val LINE_HEIGHT = 24f

    fun export(title: String, words: List<WordEntity>, output: OutputStream) {
        val document = PdfDocument()
        val titlePaint = Paint().apply { textSize = 18f; isFakeBoldText = true }
        val bodyPaint = Paint().apply { textSize = 13f }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        page.canvas.drawText(title, MARGIN, MARGIN + 20f, titlePaint)

        layoutWords(words, { text, start, width ->
            bodyPaint.breakText(text, start, text.length, true, width, null)
        }) { line, number, y ->
            if (number != pageNumber) {
                document.finishPage(page)
                pageNumber = number
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            }
            page.canvas.drawText(line, MARGIN, y, bodyPaint)
        }
        document.finishPage(page)
        document.writeTo(output)
        document.close()
    }

    internal fun layoutWords(
        words: List<WordEntity>,
        charsThatFit: (String, Int, Float) -> Int,
        drawLine: (String, Int, Float) -> Unit,
    ) {
        var pageNumber = 1
        var y = MARGIN + 20f + LINE_HEIGHT * 1.5f
        for (word in words) {
            val entry = "${word.spanish.joinToString(", ")}: ${word.englishMeanings.joinToString("; ")}"
            for (text in entry.lineSequence()) {
                var start = 0
                do {
                    val count = charsThatFit(text, start, PAGE_WIDTH - 2 * MARGIN)
                    val end = lineEnd(text, start, count)
                    if (y > PAGE_HEIGHT - MARGIN) {
                        pageNumber++
                        y = MARGIN
                    }
                    drawLine(text.substring(start, end), pageNumber, y)
                    y += LINE_HEIGHT
                    start = end
                } while (start < text.length)
            }
        }
    }

    private fun lineEnd(text: String, start: Int, count: Int): Int {
        val limit = start + count
        if (limit == text.length) return limit
        for (index in limit - 1 downTo start) {
            if (text[index].isWhitespace()) return index + 1
        }

        // A single long token may need to break between code points.
        val end = if (limit > start && text[limit - 1].isHighSurrogate()) limit - 1 else limit
        return if (end > start) end else start + Character.charCount(text.codePointAt(start))
    }
}
