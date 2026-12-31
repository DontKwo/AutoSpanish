package com.autospanish.app.grammar

import uniffi.spanish_uniffi.uniffiCommonSpanishWords

/** High-frequency Spanish words supplied by spanish-uniffi for dictionary ranking. */
val COMMON_SPANISH_WORDS: Set<String> by lazy {
    uniffiCommonSpanishWords().toSet()
}
