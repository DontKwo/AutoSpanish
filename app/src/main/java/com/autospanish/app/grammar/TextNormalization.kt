package com.autospanish.app.grammar

import uniffi.spanish_uniffi.uniffiStripAccents

/** Strips combining diacritical marks from text via spanish-uniffi. */
fun stripAccents(text: String): String = uniffiStripAccents(text)
