package com.autospanish.app.settings

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], application = Application::class)
class SettingsDataStoreTest {

    @Test
    fun `online lookup defaults to false and persists true`() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val store = SettingsDataStore(context)
        assertFalse(store.onlineLookupEnabled.first())
        store.setOnlineLookupEnabled(true)
        assertTrue(store.onlineLookupEnabled.first())
        store.setOnlineLookupEnabled(false)
    }
}
