package com.autospanish.app

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], application = Application::class)
class LocalizationTest {

    private fun localizedContext(language: String): Context {
        val base: Context = ApplicationProvider.getApplicationContext()
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(language))
        return base.createConfigurationContext(config)
    }

    @Test
    fun `spanish locale translates primary UI labels and formatted strings`() {
        val en = localizedContext("en")
        val es = localizedContext("es")

        assertEquals("Smart Review", en.getString(R.string.home_smart_review))
        assertEquals("Repaso inteligente", es.getString(R.string.home_smart_review))
        assertNotEquals(en.getString(R.string.settings_title), es.getString(R.string.settings_title))
        assertEquals("Ajustes", es.getString(R.string.settings_title))

        assertEquals("Add 3 selected", en.getString(R.string.add_word_add_selected_count, 3))
        assertEquals("Añadir 3 seleccionadas", es.getString(R.string.add_word_add_selected_count, 3))

        assertEquals(
            "1 tarjeta pendiente de repaso",
            es.resources.getQuantityString(R.plurals.reminder_cards_due, 1, 1),
        )
        assertEquals(
            "4 tarjetas pendientes de repaso",
            es.resources.getQuantityString(R.plurals.reminder_cards_due, 4, 4),
        )
        assertEquals("1 palabra", es.resources.getQuantityString(R.plurals.word_count, 1, 1))
        assertEquals("8 palabras", es.resources.getQuantityString(R.plurals.word_count, 8, 8))
    }
}
