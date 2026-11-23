package com.runz.data

import android.content.Context
import com.runz.privacy.Consent
import com.runz.privacy.ConsentStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Stores consent choices on this phone only. No date of birth or location is written. */
class PreferencesConsentStore(context: Context) : ConsentStore {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private val current = MutableStateFlow(
        Consent(
            oldEnough = preferences.getBoolean(AGE_CONFIRMED, false),
            agreed = preferences.getBoolean(LOCATION_CONSENT, false),
            saveRunHistory = preferences.getBoolean(SAVE_HISTORY, false),
            useOpenFreeMap = preferences.getBoolean(MAP_CONSENT, false),
            onboardingComplete = preferences.getBoolean(ONBOARDING_COMPLETE, false),
        ),
    )

    override val consent: StateFlow<Consent> = current.asStateFlow()

    override suspend fun save(consent: Consent) {
        preferences.edit()
            .putBoolean(AGE_CONFIRMED, consent.oldEnough)
            .putBoolean(LOCATION_CONSENT, consent.agreed)
            .putBoolean(SAVE_HISTORY, consent.saveRunHistory)
            .putBoolean(MAP_CONSENT, consent.useOpenFreeMap)
            .putBoolean(ONBOARDING_COMPLETE, consent.onboardingComplete)
            .apply()
        current.value = consent
    }

    private companion object {
        const val PREFERENCES = "runner_choices"
        const val AGE_CONFIRMED = "age_confirmed"
        const val LOCATION_CONSENT = "location_consent"
        const val SAVE_HISTORY = "save_run_history"
        const val MAP_CONSENT = "openfreemap_consent"
        const val ONBOARDING_COMPLETE = "consent_page_reviewed"
    }
}
