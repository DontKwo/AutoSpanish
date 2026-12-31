package com.autospanish.app.translate

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Tests that ambiguous words resolve to one sense and keep others as synonyms. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], application = Application::class)
class AmbiguousWordTest {

    @Test
    fun `orange resolves to one sense and keeps the other as a synonym`() {
        val matches = DictionaryTestFixture.findByEnglish("orange")
        assertTrue("expected dictionary entries for \"orange\"", matches.isNotEmpty())
        val resolution = SenseResolver.resolve("orange", matches)
        assertTrue("expected the other sense to survive as a synonym, got $resolution", resolution.extraSynonyms.isNotEmpty())
    }
}
