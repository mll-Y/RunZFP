package com.runz.privacy

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A fake [ConsentStore] for tests. The app uses the on-device PreferencesConsentStore in data/.
 */
class InMemoryConsentStore : ConsentStore {
    private val current = MutableStateFlow(Consent())

    override val consent: StateFlow<Consent> = current.asStateFlow()

    override suspend fun save(consent: Consent) {
        current.value = consent
    }
}
