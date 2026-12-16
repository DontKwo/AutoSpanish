package com.autospanish.app.ocr

import android.graphics.Bitmap

/** No-op OCR extractor for the FOSS flavor without ML Kit text recognition. */
@Suppress("UNUSED_PARAMETER")
object OcrTextExtractor {
    suspend fun extractWords(bitmap: Bitmap): List<String> = emptyList()
}
