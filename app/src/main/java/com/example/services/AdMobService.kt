package com.example.services

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.example.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

object AdMobService {
    val BANNER_AD_UNIT_ID: String
        get() = BuildConfig.ADMOB_BANNER_ID
    private val INTERSTITIAL_AD_UNIT_ID: String
        get() = BuildConfig.ADMOB_INTERSTITIAL_ID
    private val REWARDED_AD_UNIT_ID: String
        get() = BuildConfig.ADMOB_REWARDED_ID

    private var interstitialAd: InterstitialAd? = null
    private var rewardedAd: RewardedAd? = null
    private var isLoadingRewarded = false
    private var isMobileAdsInitialized = false
    private var sessionInterstitialShown = false
    private var hasRecordedProcessLaunch = false

    private const val PREFS_ADMOB = "AegisAdPrefs"
    private const val KEY_LAUNCH_COUNT = "app_launch_count"
    private const val KEY_LAST_INTERSTITIAL_MS = "last_interstitial_time_ms"
    private const val INTERSTITIAL_COOLDOWN_MS = 240_000L // 4 minutes
    private const val MIN_LAUNCHES_BEFORE_INTERSTITIAL = 4 // Never during first 3 app launches

    fun recordAppLaunch(context: Context): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_ADMOB, Context.MODE_PRIVATE)
        if (!hasRecordedProcessLaunch) {
            hasRecordedProcessLaunch = true
            val updated = prefs.getInt(KEY_LAUNCH_COUNT, 0) + 1
            prefs.edit().putInt(KEY_LAUNCH_COUNT, updated).apply()
            return updated
        }
        return prefs.getInt(KEY_LAUNCH_COUNT, 0)
    }

    fun getAppLaunchCount(context: Context): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_ADMOB, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_LAUNCH_COUNT, 0)
    }

    fun initializeIfAllowed(
        context: Context,
        isPro: Boolean,
        canRequestAds: Boolean
    ) {
        if (isPro || !canRequestAds) return
        if (!isMobileAdsInitialized) {
            try {
                MobileAds.initialize(context.applicationContext) {}
                isMobileAdsInitialized = true
            } catch (t: Throwable) {
                Log.w("AdMobService", "MobileAds init skipped: ${t.message}")
            }
        }
        preloadAds(context, isPro = isPro, canRequestAds = canRequestAds)
    }

    fun preloadAds(
        context: Context,
        isPro: Boolean = false,
        canRequestAds: Boolean = ConsentManager.canRequestAds.value
    ) {
        if (isPro || !canRequestAds) return
        if (!sessionInterstitialShown && getAppLaunchCount(context) >= MIN_LAUNCHES_BEFORE_INTERSTITIAL) {
            preloadInterstitial(context)
        }
        preloadRewarded(context)
    }

    fun preloadInterstitial(context: Context) {
        if (interstitialAd != null || sessionInterstitialShown || !isNetworkAvailable(context)) return
        if (!ConsentManager.canRequestAds.value) return
        try {
            val adRequest = AdRequest.Builder().build()
            InterstitialAd.load(
                context.applicationContext,
                INTERSTITIAL_AD_UNIT_ID,
                adRequest,
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        interstitialAd = ad
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        interstitialAd = null
                    }
                }
            )
        } catch (t: Throwable) {
            Log.d("AdMobService", "Interstitial preload skipped: ${t.message}")
        }
    }

    fun preloadRewarded(context: Context) {
        if (rewardedAd != null || isLoadingRewarded || !isNetworkAvailable(context)) return
        if (!ConsentManager.canRequestAds.value) return
        isLoadingRewarded = true
        try {
            val adRequest = AdRequest.Builder().build()
            RewardedAd.load(
                context.applicationContext,
                REWARDED_AD_UNIT_ID,
                adRequest,
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        rewardedAd = ad
                        isLoadingRewarded = false
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        rewardedAd = null
                        isLoadingRewarded = false
                    }
                }
            )
        } catch (t: Throwable) {
            isLoadingRewarded = false
            Log.d("AdMobService", "Rewarded preload skipped: ${t.message}")
        }
    }

    fun canShowSessionInterstitial(
        context: Context,
        isPro: Boolean,
        canRequestAds: Boolean,
        hasViewedResults: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (isPro || !canRequestAds || !hasViewedResults || sessionInterstitialShown) return false
        val prefs = context.applicationContext.getSharedPreferences(PREFS_ADMOB, Context.MODE_PRIVATE)
        val launchCount = prefs.getInt(KEY_LAUNCH_COUNT, 0)
        if (launchCount < MIN_LAUNCHES_BEFORE_INTERSTITIAL) return false
        val lastShownMs = prefs.getLong(KEY_LAST_INTERSTITIAL_MS, 0L)
        if (lastShownMs > 0L && (nowMs - lastShownMs) < INTERSTITIAL_COOLDOWN_MS) return false
        return true
    }

    fun maybeShowRoadmapExitInterstitial(
        context: Context,
        isPro: Boolean,
        canRequestAds: Boolean,
        hasViewedResults: Boolean,
        onComplete: () -> Unit = {}
    ) {
        val now = System.currentTimeMillis()
        if (!canShowSessionInterstitial(context, isPro, canRequestAds, hasViewedResults, now)) {
            onComplete()
            return
        }
        val activity = context.findActivity()
        val loadedAd = interstitialAd
        if (loadedAd == null || activity == null) {
            onComplete()
            return
        }

        val prefs = context.applicationContext.getSharedPreferences(PREFS_ADMOB, Context.MODE_PRIVATE)
        loadedAd.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                sessionInterstitialShown = true
                prefs.edit().putLong(KEY_LAST_INTERSTITIAL_MS, System.currentTimeMillis()).apply()
                onComplete()
            }

            override fun onAdFailedToShowFullScreenContent(p0: AdError) {
                interstitialAd = null
                onComplete()
            }
        }
        loadedAd.show(activity)
    }

    fun showRewardedWithFallback(
        context: Context,
        onLoadingChanged: (Boolean) -> Unit = {},
        onReward: () -> Unit
    ) {
        val activity = context.findActivity()
        if (activity == null || !isNetworkAvailable(context) || !ConsentManager.canRequestAds.value) {
            Log.d("AdMobService", "Offline, unconsented, or no activity, granting action via fallback")
            onReward()
            return
        }

        // Fast path: if already preloaded, show immediately with zero wait
        val preloaded = rewardedAd
        if (preloaded != null) {
            rewardedAd = null
            showLoadedRewarded(activity, preloaded, onReward)
            preloadRewarded(context)
            return
        }

        var isHandled = false
        val handler = Handler(Looper.getMainLooper())
        onLoadingChanged(true)

        val timeoutRunnable = Runnable {
            if (!isHandled) {
                isHandled = true
                onLoadingChanged(false)
                Log.d("AdMobService", "Rewarded ad load timeout, providing fallback")
                onReward()
            }
        }

        handler.postDelayed(timeoutRunnable, 4000)

        try {
            val adRequest = AdRequest.Builder().build()
            RewardedAd.load(
                context.applicationContext,
                REWARDED_AD_UNIT_ID,
                adRequest,
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        if (isHandled) {
                            rewardedAd = ad
                            return
                        }
                        isHandled = true
                        handler.removeCallbacks(timeoutRunnable)
                        onLoadingChanged(false)
                        showLoadedRewarded(activity, ad, onReward)
                        preloadRewarded(context)
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        if (isHandled) return
                        isHandled = true
                        handler.removeCallbacks(timeoutRunnable)
                        onLoadingChanged(false)
                        onReward()
                    }
                }
            )
        } catch (_: Throwable) {
            if (!isHandled) {
                isHandled = true
                handler.removeCallbacks(timeoutRunnable)
                onLoadingChanged(false)
                onReward()
            }
        }
    }

    private fun showLoadedRewarded(activity: Activity, ad: RewardedAd, onReward: () -> Unit) {
        var rewardEarned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                if (!rewardEarned) {
                    onReward()
                }
            }

            override fun onAdFailedToShowFullScreenContent(p0: AdError) {
                onReward()
            }
        }
        ad.show(activity) {
            rewardEarned = true
            onReward()
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    fun isNetworkAvailable(context: Context): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val nw = connectivityManager.activeNetwork ?: return false
        val actNw = connectivityManager.getNetworkCapabilities(nw) ?: return false
        return actNw.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            actNw.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            actNw.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    @VisibleForTesting
    internal fun resetForTest(context: Context? = null, sessionShown: Boolean = false) {
        sessionInterstitialShown = sessionShown
        hasRecordedProcessLaunch = false
        isMobileAdsInitialized = false
        interstitialAd = null
        rewardedAd = null
        isLoadingRewarded = false
        context?.applicationContext?.getSharedPreferences(PREFS_ADMOB, Context.MODE_PRIVATE)
            ?.edit()?.clear()?.apply()
    }
}
