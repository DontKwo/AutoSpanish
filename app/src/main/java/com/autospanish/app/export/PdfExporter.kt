package com.autospanish.app.export

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.autospanish.app.data.WordEntity
import java.io.OutputStream

object PdfExporter {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f
    private const val LINE_HEIGHT = 20f

    internal fun wrapLine(text: String, maxWidthPx: Float, measureText: (String) -> Float): List<String> {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return emptyList()
        if (measureText(cleaned) <= maxWidthPx) return listOf(cleaned)

        val result = mutableListOf<String>()
        var current = StringBuilder()
        val words = cleaned.split(Regex("\\s+"))
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "${current} $word"
            if (measureText(candidate) <= maxWidthPx) {
                current.clear()
                current.append(candidate)
            } else {
                if (current.isNotEmpty()) {
                    result.add(current.toString())
                    current.clear()
                }
                if (measureText(word) <= maxWidthPx) {
                    current.append(word)
                } else {
                    for (ch in word) {
                        val next = current.toString() + ch
                        if (current.isNotEmpty() && measureText(next) > maxWidthPx) {
                            result.add(current.toString())
                            current.clear()
                        }
                        current.append(ch)
                    }
                }
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }

    internal data class PdfDrawLine(
        val pageNumber: Int,
        val text: String,
        val y: Float,
        val isTitle: Boolean,
    )

    internal fun layoutLines(
        title: String,
        words: List<WordEntity>,
        measureTitle: (String) -> Float,
        measureBody: (String) -> Float,
    ): List<PdfDrawLine> {
        val maxTextWidth = PAGE_WIDTH - 2f * MARGIN
        val out = mutableListOf<PdfDrawLine>()
        var pageNumber = 1
        var y = MARGIN + 20f
        for (titleLine in wrapLine(title, maxTextWidth, measureTitle)) {
            out.add(PdfDrawLine(pageNumber, titleLine, y, isTitle = true))
            y += LINE_HEIGHT * 1.3f
        }
        y += LINE_HEIGHT * 0.4f

        for (word in words) {
            val rawLine = "${word.spanish.joinToString(", ")}: ${word.englishMeanings.joinToString("; ")}"
            for (segment in wrapLine(rawLine, maxTextWidth, measureBody)) {
                if (y > PAGE_HEIGHT - MARGIN) {
                    pageNumber++
                    y = MARGIN
                }
                out.add(PdfDrawLine(pageNumber, segment, y, isTitle = false))
                y += LINE_HEIGHT
            }
        }
        return out
    }

    fun export(title: String, words: List<WordEntity>, output: OutputStream) {
        val document = PdfDocument()
        val titlePaint = Paint().apply { textSize = 18f; isFakeBoldText = true }
        val bodyPaint = Paint().apply { textSize = 13f }
        val drawLines = layoutLines(
            title = title,
            words = words,
            measureTitle = { titlePaint.measureText(it) },
            measureBody = { bodyPaint.measureText(it) },
        )

        var currentPageNum = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, currentPageNum).create())
        for (item in drawLines) {
            if (item.pageNumber != currentPageNum) {
                document.finishPage(page)
                currentPageNum = item.pageNumber
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, currentPageNum).create())
            }
            page.canvas.drawText(item.text, MARGIN, item.y, if (item.isTitle) titlePaint else bodyPaint)
        }
        document.finishPage(page)
        document.writeTo(output)
        document.close()
    }
}
