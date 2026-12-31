package com.autospanish.app.translate

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.autospanish.app.data.TranslationDirection
import com.autospanish.app.grammar.AssetDictionaries
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], application = Application::class)
class CoreWordPipelineTest {

    private fun buildPipeline(): WordGenerationPipeline {
        val context: Context = ApplicationProvider.getApplicationContext()
        return WordGenerationPipeline(AssetDictionaries.getInstance(context), MlKitTranslateService())
    }

    @Test
    fun `core spanish function words and phrases resolve offline`() = runBlocking {
        val pipeline = buildPipeline()
        val cases = listOf(
            "muy" to "very",
            "yo" to "I",
            "por favor" to "please",
            "lo siento" to "I'm sorry",
        )
        for ((spanish, expectedMeaning) in cases) {
            val outcome = pipeline.generate(spanish, TranslationDirection.ES_TO_EN, allowOnline = false)
            assertTrue("Expected Success for $spanish, got $outcome", outcome is TranslationOutcome.Success)
            val generated = (outcome as TranslationOutcome.Success).word
            assertTrue(
                "Expected '$expectedMeaning' in ${generated.englishMeanings}",
                generated.englishMeanings.any { it.contains(expectedMeaning, ignoreCase = true) },
            )
        }
    }

    @Test
    fun `english adverb very resolves to muy offline`() = runBlocking {
        val pipeline = buildPipeline()
        val outcome = pipeline.generate("very", TranslationDirection.EN_TO_ES, allowOnline = false)
        assertTrue("Expected Success for 'very', got $outcome", outcome is TranslationOutcome.Success)
        val generated = (outcome as TranslationOutcome.Success).word
        assertTrue(generated.spanish.equals("muy", ignoreCase = true))
    }
}
