package com.autospanish.app.ocr

import android.app.Application
import android.content.Context
import android.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], application = Application::class)
class OcrBitmapHelperTest {

    @Test
    fun `orientationTransform maps portrait exif tags to rotation degrees`() {
        assertEquals(90f to false, OcrBitmapHelper.orientationTransform(ExifInterface.ORIENTATION_ROTATE_90))
        assertEquals(180f to false, OcrBitmapHelper.orientationTransform(ExifInterface.ORIENTATION_ROTATE_180))
        assertEquals(270f to false, OcrBitmapHelper.orientationTransform(ExifInterface.ORIENTATION_ROTATE_270))
        assertEquals(0f to false, OcrBitmapHelper.orientationTransform(ExifInterface.ORIENTATION_NORMAL))
    }

    @Test
    fun `computeSampleSize halves dimensions until under cap`() {
        assertEquals(1, OcrBitmapHelper.computeSampleSize(800, 600, maxDim = 1600))
        assertEquals(4, OcrBitmapHelper.computeSampleSize(4000, 3000, maxDim = 1600))
    }

    @Test
    fun `cleanupOcrCache removes temporary capture files`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val ocrDir = File(context.cacheDir, "ocr").apply { mkdirs() }
        val tempFile = File(ocrDir, "capture_12345.jpg").apply { writeText("stub") }
        assertTrue(tempFile.exists())
        OcrBitmapHelper.cleanupOcrCache(context)
        assertFalse(tempFile.exists())
    }
}
