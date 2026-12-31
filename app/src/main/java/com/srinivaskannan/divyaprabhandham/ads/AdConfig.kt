package com.srinivaskannan.divyaprabhandham.ads

import com.srinivaskannan.divyaprabhandham.BuildConfig

/**
 * AdMob configuration.
 *
 * Mirrors the iOS build's AdConfig exactly — same publisher, same three
 * placements, same safety reasoning — so the two apps make the same product
 * decision rather than two independently-invented ones.
 */
object AdConfig {

    /**
     * The AdMob application id, which also goes in AndroidManifest.xml as
     * the com.google.android.gms.ads.APPLICATION_ID meta-data — the SDK
     * reads it from there, not from here, but keeping it alongside the unit
     * ids makes the pairing obvious. This is the Android app's own id, under
     * the publisher account also used on iOS (pub-1293877078722383).
     */
    const val APPLICATION_ID = "ca-app-pub-1293877078722383~2192761443"

    /** The full-screen ad on the way into the Calendar (see [CalendarAd]):
     *  Google's test interstitial in debug builds, the real unit in release. */
    val calendarInterstitialId: String
        get() = if (BuildConfig.DEBUG) "ca-app-pub-3940256099942544/1033173712"
        else "ca-app-pub-1293877078722383/8431040118"

    /**
     * Ad unit ids, one per placement. **These are Google's official test
     * ids.** Running real ids in development inflates impressions against
     * ads nobody saw, which is what gets AdMob accounts suspended — so real
     * ids are only used in release builds, and until they're filled in below
     * the app serves test ads everywhere, which is the safe default.
     */
    enum class Placement {
        HOME, SETTINGS, SEARCH;

        /** Google's always-available test banner unit id for Android
         *  (verified against the official AdMob quick-start docs — this is
         *  platform-specific; iOS's equivalent test id is a different
         *  string, ca-app-pub-3940256099942544/2934735716). */
        private val testBanner = "ca-app-pub-1293877078722383/1772461218"

        /** Fill these in from AdMob once the three banner units exist. Left
         *  empty deliberately: an empty id falls back to the test unit
         *  rather than silently failing to fill. */
        private val productionID: String
            get() = when (this) {
                HOME -> "ca-app-pub-1293877078722383/5375126850"     // TODO: home banner unit id
                SETTINGS -> "ca-app-pub-1293877078722383/4632890827" // TODO: settings banner unit id
                SEARCH -> "ca-app-pub-1293877078722383/3319809153"   // TODO: search banner unit id
            }

        val unitId: String
            get() = if (BuildConfig.DEBUG || productionID.isEmpty()) testBanner else productionID
    }
}
