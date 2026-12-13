package com.genoma.mines

import android.app.Application
import com.genoma.mines.ads.AdConsentManager
import com.genoma.mines.ads.RewardedAdsManager
import com.genoma.mines.billing.GemBillingManager
import com.genoma.mines.core.remoteconfig.RemoteConfigManager
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class MinesApplication : Application() {

    lateinit var remoteConfigManager: RemoteConfigManager
        private set

    lateinit var rewardedAdsManager: RewardedAdsManager
        private set

    lateinit var winBonusAdsManager: RewardedAdsManager
        private set

    lateinit var adConsentManager: AdConsentManager
        private set

    /** One Google Play Billing connection for the whole app; connects on first use. */
    val gemBillingManager: GemBillingManager by lazy { GemBillingManager(this) }

    private val applicationScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val adsInitializationStarted = AtomicBoolean(false)

    override fun onCreate() {
        super.onCreate()

        // Before any Firebase request, so every call carries an App Check token.
        AppCheckInstaller.install()

        remoteConfigManager = RemoteConfigManager()
        remoteConfigManager.initialize()

        rewardedAdsManager = RewardedAdsManager(BuildConfig.ADMOB_REWARDED_AD_UNIT_ID)
        val winBonusUnit = BuildConfig.ADMOB_WIN_BONUS_AD_UNIT_ID
        winBonusAdsManager = if (winBonusUnit.isBlank() || winBonusUnit == BuildConfig.ADMOB_REWARDED_AD_UNIT_ID) {
            rewardedAdsManager
        } else {
            RewardedAdsManager(winBonusUnit)
        }
        adConsentManager = AdConsentManager(this)

        // Consent from a previous session is enough to start straight away;
        // otherwise MainActivity starts ads once the consent flow completes.
        if (adConsentManager.canRequestAds.value) {
            initializeMobileAds()
        }
    }

    /**
     * Initializes the Google Mobile Ads SDK once, and only after UMP says ads
     * may be requested. Safe to call repeatedly.
     */
    fun initializeMobileAds() {
        if (!adConsentManager.canRequestAds.value) return
        if (!adsInitializationStarted.compareAndSet(false, true)) return

        applicationScope.launch {
            try {
                MobileAds.initialize(
                    this@MinesApplication,
                    InitializationConfig.Builder(
                        BuildConfig.ADMOB_APP_ID
                    ).build()
                ) {
                    rewardedAdsManager.onSdkInitialized()
                    if (winBonusAdsManager !== rewardedAdsManager) {
                        winBonusAdsManager.onSdkInitialized()
                    }
                }
            } catch (exception: Exception) {
                adsInitializationStarted.set(false)
                val reason = exception.message ?: "Google Mobile Ads initialization failed"
                rewardedAdsManager.onSdkInitializationFailed(reason)
                if (winBonusAdsManager !== rewardedAdsManager) {
                    winBonusAdsManager.onSdkInitializationFailed(reason)
                }
            }
        }
    }
}
