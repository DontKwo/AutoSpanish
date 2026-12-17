package com.autospanish.app.translate

import androidx.test.core.app.ApplicationProvider
import com.autospanish.app.grammar.AssetDictionaries
import com.autospanish.app.grammar.DictionaryEntry

/** Exposes real SQLite-backed dictionary lookups for Robolectric test suites. */
internal object DictionaryTestFixture {

    private fun dictionaries(): AssetDictionaries =
        AssetDictionaries.getInstance(ApplicationProvider.getApplicationContext())

    fun findByEnglish(raw: String): List<DictionaryEntry> = dictionaries().findByEnglish(raw)

    fun resolveSpanish(raw: String): DictionaryEntry? = dictionaries().resolveSpanish(raw)
}
