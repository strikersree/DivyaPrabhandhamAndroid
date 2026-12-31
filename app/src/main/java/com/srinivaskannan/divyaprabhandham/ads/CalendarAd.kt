package com.srinivaskannan.divyaprabhandham.ads

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.srinivaskannan.divyaprabhandham.prefs.AppState

/**
 * The full-screen ad on the way into the Calendar tab, every third visit
 * (KAN-108, the same rules as iOS's CalendarAd).
 *
 * A tap on the tab is a natural break, which is what AdMob asks of a
 * full-screen ad. Only taps count: the dawn notification also opens the
 * Calendar, but an ad there would land on someone who has just opened the app.
 * Never from open pasurams or during a recitation, and never for people with
 * ad-free access.
 *
 * The ad is loaded one visit ahead and shown at once or not at all. One that
 * arrived late would cover a page already being read, which AdMob forbids, so
 * a visit without a ready ad passes and the next one gets it.
 *
 * Main thread only, as the ads SDK requires.
 */
object CalendarAd {

    /** One ad in this many visits. */
    const val VISITS_PER_AD = 3

    /** Google's ads expire an hour after loading. */
    private const val LIFETIME_MS = 55 * 60 * 1000L

    private var ad: InterstitialAd? = null
    private var loadedAt = 0L
    private var isLoading = false

    private val readyAd: InterstitialAd?
        get() = ad?.takeIf { SystemClock.elapsedRealtime() - loadedAt < LIFETIME_MS }

    /**
     * The Calendar tab was tapped. [isBusy]: pasurams are open or a recitation
     * is playing. The ad then waits for the next visit.
     */
    fun calendarOpened(activity: Activity?, appState: AppState, isBusy: Boolean) {
        if (activity == null || appState.isAdFree) return
        appState.noteCalendarVisit()
        val ready = readyAd
        if (appState.calendarVisits >= VISITS_PER_AD && !isBusy && ready != null) {
            appState.resetCalendarVisits()
            ad = null // an ad can be shown only once
            ready.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdFailedToShowFullScreenContent(error: AdError) {
                    Log.w(TAG, "Interstitial not shown: ${error.message}")
                }
            }
            ready.show(activity)
            return
        }
        prepare(activity, appState)
    }

    /** Loads the ad if the next visit is due one and none is ready. */
    fun prepare(context: Context, appState: AppState) {
        if (appState.isAdFree || appState.calendarVisits < VISITS_PER_AD - 1) return
        if (readyAd != null || isLoading) return
        isLoading = true
        InterstitialAd.load(
            context.applicationContext,
            AdConfig.calendarInterstitialId,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(loaded: InterstitialAd) {
                    isLoading = false
                    ad = loaded
                    loadedAt = SystemClock.elapsedRealtime()
                }

                // Tried again on the next visit, or when the app comes forward.
                override fun onAdFailedToLoad(error: LoadAdError) {
                    isLoading = false
                    ad = null
                    Log.w(TAG, "Interstitial failed to load: ${error.message}")
                }
            },
        )
    }

    private const val TAG = "CalendarAd"
}
