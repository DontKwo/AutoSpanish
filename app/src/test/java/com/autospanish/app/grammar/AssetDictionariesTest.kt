package com.autospanish.app.grammar

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], application = Application::class)
class AssetDictionariesTest {

    @Test
    fun `warmUp parses dictionary once and resolves unaccented entry`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val dict = AssetDictionaries.getInstance(context)
        dict.warmUp()
        assertEquals(1, dict.dictionaryParseCount)
        assertEquals("niño", dict.resolveSpanish("ninos")?.spanish)
        assertTrue(dict.dictionaryBySpanish.size >= 78943)
    }
}
