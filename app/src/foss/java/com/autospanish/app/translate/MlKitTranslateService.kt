package com.autospanish.app.translate

/** No-op translation stub for the de-Googled FOSS flavor without ML Kit. */
@Suppress("UNUSED_PARAMETER")
class MlKitTranslateService {
    suspend fun downloadModels(): Boolean = false

    suspend fun areModelsDownloaded(): Boolean = false

    suspend fun translateEsToEn(text: String): String? = null

    suspend fun translateEnToEs(text: String): String? = null

    suspend fun identifyLanguage(text: String): String? = null

    fun close(): Unit = Unit
}
