package com.srinivaskannan.divyaprabhandham.suite

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.AtomicFile
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.billingclient.api.ProductDetails
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// The ad-free bundles shared by the four apps (KAN-103; iOS: SuiteBundle.swift, KAN-84).
//
// This file is the same in Divya Prabhandham, Desika Sthothram, Divya Desams and
// Panniru Thirumurai apart from its package line. Change it in one, copy it to the
// other three.
//
// Google Play purchases belong to the app they were made in: Billing in Desika
// Sthothram never sees a purchase made in Divya Prabhandham. So every app sells the
// bundles as its own one-time products, and each app answers one question for the
// others on the same phone: "which bundles does Play say were bought in you?"
// [SuiteProvider] answers it, [SuiteEntitlements] asks it and remembers the answers.
//
// Where that doesn't reach is another phone: there, the app the bundle was bought in
// has to be installed and opened once, so that Play can tell it about the purchase.

/** The four apps. */
enum class SuiteApp(
    val packageName: String,
    private val tamilName: String,
    private val englishName: String,
    /**
     * What removing ads in this app alone costs on Play, in whole rupees. Used only
     * to show what a bundle saves, so it must never be more than the real price.
     */
    val listPriceInr: Int,
    /**
     * SHA-256 of the certificate Google Play signs this app with (Play Console,
     * Play app signing, "App signing key certificate"). Public, not a secret.
     * Until it is filled in, release builds of the other apps don't believe this one.
     */
    val certificates: Set<String>,
) {
    DIVYA_PRABHANDHAM(
        "com.srinivaskannan.divyaprabhandham", "திவ்ய பிரபந்தம்", "Divya Prabhandham", 200, emptySet(),
    ),
    DESIKA_STHOTHRAM(
        "com.srinivaskannan.desikasthothram", "தேசிக ஸ்தோத்திரம்", "Desika Sthothram", 400, emptySet(),
    ),
    DIVYA_DESAMS(
        "com.srinivaskannan.divyadesam", "திவ்ய தேசங்கள்", "Divya Desams", 600, emptySet(),
    ),
    PANNIRU_THIRUMURAI(
        "com.srinivaskannan.panniruthirumurai", "பன்னிரு திருமுறை", "Panniru Thirumurai", 400, emptySet(),
    );

    fun name(tamil: Boolean): String = if (tamil) tamilName else englishName

    companion object {
        private const val DEBUG_SUFFIX = ".debug"

        /** The app a package name belongs to, release or debug build, or null. */
        fun of(packageName: String): SuiteApp? =
            entries.firstOrNull { it.packageName == packageName.removeSuffix(DEBUG_SUFFIX) }

        fun current(context: Context): SuiteApp =
            checkNotNull(of(context.packageName)) { "${context.packageName} is not one of the four apps" }

        /** Debug builds talk to debug builds, release builds to release builds. */
        internal fun sameBuildKind(a: String, b: String): Boolean =
            a.endsWith(DEBUG_SUFFIX) == b.endsWith(DEBUG_SUFFIX)

        internal fun installedName(app: SuiteApp, context: Context): String =
            app.packageName + if (context.packageName.endsWith(DEBUG_SUFFIX)) DEBUG_SUFFIX else ""
    }
}

/**
 * A bundle: one purchase that removes ads from several of the apps. Its name and price
 * are set in the Play Console. [productId] is the same in every app; product ids on
 * Play belong to an app, so there is no clash.
 */
enum class SuiteBundle(val productId: String, val apps: List<SuiteApp>) {
    /** All four apps. */
    ALL_4("suite_all4", SuiteApp.entries),

    /** The three Srivaishnava apps, without Panniru Thirumurai. */
    ALL_3(
        "suite_all3",
        listOf(SuiteApp.DIVYA_PRABHANDHAM, SuiteApp.DESIKA_STHOTHRAM, SuiteApp.DIVYA_DESAMS),
    );

    /** What its apps cost bought one by one, in whole rupees. */
    val listPriceInr: Int get() = apps.sumOf { it.listPriceInr }

    fun tagline(tamil: Boolean): String = when (this) {
        ALL_4 -> if (tamil) "4 செயலிகளும்" else "All 4 apps"
        ALL_3 -> if (tamil) "3 ஸ்ரீவைஷ்ணவச் செயலிகள்" else "3 Srivaishnava apps"
    }

    /** "Removes ads in Divya Prabhandham, Desika Sthothram and Divya Desams." */
    fun coverage(tamil: Boolean): String {
        val names = apps.map { it.name(tamil) }
        val list = names.dropLast(1).joinToString(", ") + (if (tamil) ", " else " and ") + names.last()
        return if (tamil) "$list ஆகிய செயலிகளில் விளம்பரங்கள் இல்லை." else "Removes ads in $list."
    }

    /**
     * How much less than [listPriceInr] a price is, as a percentage rounded down so it
     * is never overstated, or null when it isn't a rupee price or saves nothing.
     */
    fun savingPercent(priceMicros: Long, currency: String): Int? {
        if (currency != "INR") return null
        val list = listPriceInr * 1_000_000L
        return ((list - priceMicros) * 100 / list).toInt().takeIf { it in 1..<100 }
    }

    /**
     * This bundle as this person buys it. Someone who already bought Remove Ads in this
     * app gets the discount offer tagged [REMOVE_ADS_OWNER_TAG], if the product has one
     * (KAN-104). Play hands every offer to everyone, so nobody else may be shown it.
     */
    fun forSale(product: ProductDetails, boughtRemoveAds: Boolean): BundleOffer? {
        val offers = product.oneTimePurchaseOfferDetailsList.orEmpty()
        val full = offers.firstOrNull { !it.isForOwners } ?: product.oneTimePurchaseOfferDetails
        val lower = offers.firstOrNull { it.isForOwners }
            ?.takeIf { boughtRemoveAds && (full == null || it.priceAmountMicros < full.priceAmountMicros) }
        val offer = lower ?: full?.takeIf { !it.isForOwners } ?: return null
        return BundleOffer(
            bundle = this,
            title = product.name,
            price = offer.formattedPrice,
            priceMicros = offer.priceAmountMicros,
            currency = offer.priceCurrencyCode,
            offerToken = offer.offerToken,
            fullPrice = if (lower != null) full?.let { FullPrice(it.formattedPrice, it.priceAmountMicros) } else null,
        )
    }

    private val ProductDetails.OneTimePurchaseOfferDetails.isForOwners: Boolean
        get() = offerTags?.contains(REMOVE_ADS_OWNER_TAG) == true

    companion object {
        /**
         * The tag that marks a bundle's discount offer in the Play Console as the one for
         * people who already bought Remove Ads in the same app.
         */
        const val REMOVE_ADS_OWNER_TAG = "remove-ads-owner"

        /** The bundles an app sells: only those that cover it. Bigger first. */
        fun offeredIn(app: SuiteApp): List<SuiteBundle> = entries.filter { app in it.apps }

        fun of(productId: String): SuiteBundle? = entries.firstOrNull { it.productId == productId }

        /** Shown after a restore that found nothing here. */
        fun restoreHint(tamil: Boolean): String =
            if (tamil) {
                "வேறு செயலியில் தொகுப்பை வாங்கியிருந்தால், அந்தச் செயலியை இந்தச் சாதனத்தில் நிறுவி ஒருமுறை திறக்கவும்."
            } else {
                "Bought a bundle in one of the other apps? Install that app on this device and open it once."
            }
    }
}

/**
 * What this app knows about bundles: those Play says were bought here, and those the
 * other apps said were bought in them. Ads are off when any of them covers this app.
 *
 * Kept in small files of its own rather than the app's settings, because
 * [SuiteProvider] reads them from a different process.
 */
class SuiteEntitlements(context: Context) {
    private val context = context.applicationContext
    private val files = SuiteFiles(this.context)
    val app: SuiteApp = SuiteApp.current(this.context)

    /** Every bundle known to be owned, in whichever app it was bought. */
    var owned: Set<SuiteBundle> by mutableStateOf(readOwned())
        private set

    /** True when a bundle bought in any of the apps covers this one. */
    val coversThisApp: Boolean get() = owned.any { app in it.apps }

    /** A purchase just completed, or one of Play's answers listed it. */
    @Synchronized
    fun addBoughtHere(bundle: SuiteBundle) {
        setBoughtHere(files.boughtHere().orEmpty() + bundle)
    }

    /**
     * Play's full, definite answer about this app. One that no longer lists a bundle
     * means it was refunded. Never call this for a failed query (offline, no account).
     */
    @Synchronized
    fun setBoughtHere(bundles: Set<SuiteBundle>) {
        if (files.boughtHere() != bundles) files.saveBoughtHere(bundles)
        owned = readOwned()
    }

    /**
     * Asks each of the other apps on this phone what was bought in it. An app that
     * isn't installed, isn't really ours, or hasn't heard from Play yet changes
     * nothing: what it said before still stands.
     */
    suspend fun askOtherApps() = withContext(Dispatchers.IO) {
        for (other in SuiteApp.entries) {
            if (other == app) continue
            val answer = SuiteProvider.ask(context, other) ?: continue
            synchronized(this@SuiteEntitlements) {
                val heard = files.boughtElsewhere()
                if (heard[other].orEmpty() != answer) {
                    files.saveBoughtElsewhere(heard + (other to answer))
                }
            }
        }
        synchronized(this@SuiteEntitlements) { owned = readOwned() }
    }

    private fun readOwned(): Set<SuiteBundle> =
        files.boughtHere().orEmpty() + files.boughtElsewhere().values.flatten()
}

/** The two files behind [SuiteEntitlements], one product id (or app and product id) a line. */
internal class SuiteFiles(context: Context) {
    private val directory = File(context.filesDir, "suite")
    private val here = AtomicFile(File(directory, "bought_here.txt"))
    private val elsewhere = AtomicFile(File(directory, "bought_elsewhere.txt"))

    /** Null until Play has given a definite answer in this install. */
    fun boughtHere(): Set<SuiteBundle>? = read(here)?.mapNotNull(SuiteBundle::of)?.toSet()

    fun saveBoughtHere(bundles: Set<SuiteBundle>) = write(here, bundles.map { it.productId })

    fun boughtElsewhere(): Map<SuiteApp, Set<SuiteBundle>> = decode(read(elsewhere).orEmpty())

    fun saveBoughtElsewhere(bundles: Map<SuiteApp, Set<SuiteBundle>>) = write(elsewhere, encode(bundles))

    private fun read(file: AtomicFile): List<String>? =
        runCatching { file.readFully().decodeToString().lines().filter { it.isNotBlank() } }.getOrNull()

    private fun write(file: AtomicFile, lines: List<String>) {
        directory.mkdirs()
        val stream = runCatching { file.startWrite() }.getOrElse { Log.w(TAG, "suite: $it"); return }
        try {
            stream.write(lines.joinToString("\n").encodeToByteArray())
            file.finishWrite(stream)
        } catch (error: java.io.IOException) {
            Log.w(TAG, "suite: $error")
            file.failWrite(stream)
        }
    }

    companion object {
        fun encode(bundles: Map<SuiteApp, Set<SuiteBundle>>): List<String> =
            bundles.flatMap { (app, owned) -> owned.map { "${app.packageName} ${it.productId}" } }

        fun decode(lines: List<String>): Map<SuiteApp, Set<SuiteBundle>> =
            lines.mapNotNull { line ->
                val (packageName, productId) = line.split(' ').takeIf { it.size == 2 } ?: return@mapNotNull null
                val app = SuiteApp.of(packageName) ?: return@mapNotNull null
                val bundle = SuiteBundle.of(productId) ?: return@mapNotNull null
                app to bundle
            }.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
    }
}

/**
 * Tells the other three apps, and nobody else, which bundles were bought in this one.
 *
 * It is exported, because the other apps are other apps, so it checks the caller
 * itself: one of the four package names, signed with a certificate we know. A
 * signature permission would do that only if all four were signed with one key, and
 * Play gives each app its own.
 *
 * It runs in a process of its own (see the manifest), so that being asked doesn't
 * load this whole app in the background; the Application class does nothing there.
 */
class SuiteProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val context = context ?: return null
        // Verified by the system to belong to whoever is calling.
        val caller = callingPackage
        if (caller == null || !isOneOfOurs(context, caller)) throw SecurityException("Not available to $caller")
        if (method != METHOD_BOUGHT_HERE) return null
        val bought = SuiteFiles(context).boughtHere() ?: return null
        return Bundle().apply { putStringArray(KEY_PRODUCT_IDS, bought.map { it.productId }.toTypedArray()) }
    }

    // There is nothing to browse or change here; call() is the only way in.
    override fun query(
        uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, order: String?,
    ): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?): Int = 0

    companion object {
        private const val METHOD_BOUGHT_HERE = "boughtHere"
        private const val KEY_PRODUCT_IDS = "productIds"

        /** What [other] says was bought in it, or null if it can't be asked or doesn't know yet. */
        internal fun ask(context: Context, other: SuiteApp): Set<SuiteBundle>? {
            val packageName = SuiteApp.installedName(other, context)
            // Checked here too: anyone could make an app with that package name and
            // hand it round outside Play.
            if (!isOneOfOurs(context, packageName)) return null
            return try {
                // "Unstable": if the other app dies mid-answer, this one doesn't.
                context.contentResolver.acquireUnstableContentProviderClient("$packageName.suite")?.use { client ->
                    client.call(METHOD_BOUGHT_HERE, null, null)
                        ?.getStringArray(KEY_PRODUCT_IDS)
                        ?.mapNotNull(SuiteBundle::of)
                        ?.toSet()
                }
            } catch (error: Exception) {
                Log.w(TAG, "suite: ${other.name} didn't answer: $error")
                null
            }
        }

        /** Whether an installed package is one of the four apps, and signed as it should be. */
        internal fun isOneOfOurs(context: Context, packageName: String): Boolean {
            val app = SuiteApp.of(packageName) ?: return false
            if (!SuiteApp.sameBuildKind(packageName, context.packageName)) return false
            val packages = context.packageManager
            // Same key as this app: nobody else has it. This is every debug build.
            if (packages.checkSignatures(context.packageName, packageName) == PackageManager.SIGNATURE_MATCH) return true
            return app.certificates.any { isSignedWith(packages, packageName, it) }
        }

        private fun isSignedWith(packages: PackageManager, packageName: String, sha256: String): Boolean {
            val digest = sha256.replace(":", "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return packages.hasSigningCertificate(packageName, digest, PackageManager.CERT_INPUT_SHA256)
            }
            @Suppress("DEPRECATION", "PackageManagerGetSignatures")
            val signatures = try {
                packages.getPackageInfo(packageName, PackageManager.GET_SIGNATURES).signatures
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
            // Android 8: exactly one signer, and it must be ours.
            val only = signatures?.singleOrNull() ?: return false
            return MessageDigest.getInstance("SHA-256").digest(only.toByteArray()).contentEquals(digest)
        }
    }
}

private const val TAG = "Suite"
