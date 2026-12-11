package com.example.services

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ConsentManager {

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _isPrivacyOptionsRequired = MutableStateFlow(false)
    val isPrivacyOptionsRequired: StateFlow<Boolean> = _isPrivacyOptionsRequired.asStateFlow()

    @Volatile
    private var consentGatherStarted = false

    fun refreshStatus(context: Context) {
        try {
            val info = UserMessagingPlatform.getConsentInformation(context.applicationContext)
            syncFromConsentInfo(info)
        } catch (t: Throwable) {
            Log.d("ConsentManager", "UMP status unavailable: ${t.message}")
        }
    }

    fun gatherConsent(
        activity: Activity,
        onComplete: (canRequestAds: Boolean) -> Unit = {}
    ) {
        try {
            val consentInformation = UserMessagingPlatform.getConsentInformation(activity)
            syncFromConsentInfo(consentInformation)

            if (consentGatherStarted && consentInformation.canRequestAds()) {
                onComplete(true)
                return
            }
            consentGatherStarted = true

            val params = ConsentRequestParameters.Builder()
                .setTagForUnderAgeOfConsent(false)
                .build()

            consentInformation.requestConsentInfoUpdate(
                activity,
                params,
                {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { loadAndShowError ->
                        if (loadAndShowError != null) {
                            Log.w(
                                "ConsentManager",
                                "Consent form error (${loadAndShowError.errorCode}): ${loadAndShowError.message}"
                            )
                        }
                        syncFromConsentInfo(consentInformation)
                        onComplete(consentInformation.canRequestAds())
                    }
                },
                { requestConsentError ->
                    Log.w(
                        "ConsentManager",
                        "Consent info update error (${requestConsentError.errorCode}): ${requestConsentError.message}"
                    )
                    syncFromConsentInfo(consentInformation)
                    onComplete(consentInformation.canRequestAds())
                }
            )
        } catch (t: Throwable) {
            Log.d("ConsentManager", "UMP gather skipped: ${t.message}")
            onComplete(_canRequestAds.value)
        }
    }

    fun showPrivacyOptionsForm(
        activity: Activity,
        onDismissed: (errorMessage: String?) -> Unit = {}
    ) {
        try {
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
                refreshStatus(activity)
                onDismissed(formError?.message)
            }
        } catch (t: Throwable) {
            onDismissed(t.message ?: "Privacy options form is not available right now.")
        }
    }

    private fun syncFromConsentInfo(info: ConsentInformation) {
        _canRequestAds.value = info.canRequestAds()
        _isPrivacyOptionsRequired.value =
            info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }
}
