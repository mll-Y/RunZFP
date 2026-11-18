package com.runz.privacy

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A fake [ConsentStore]: keeps consent in memory only, so it's gone when the app closes.
 * The real one keeps it on the phone (Divs, in data/). Nothing in the app uses either yet.
 */
class InMemoryConsentStore : ConsentStore {
    private val current = MutableStateFlow(Consent())

    override val consent: Flow<Consent> = current.asStateFlow()

    override suspend fun save(consent: Consent) {
        current.value = consent
    }
}
