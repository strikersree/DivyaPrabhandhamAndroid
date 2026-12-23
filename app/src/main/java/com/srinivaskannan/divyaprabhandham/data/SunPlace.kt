package com.srinivaskannan.divyaprabhandham.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.ZoneId
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToLong

/**
 * Where the Calendar's sunrise and sunset are for (KAN-75, ported from iOS
 * SunPlace.swift for KAN-74).
 *
 * The reader is asked once, in the Calendar's day details: their own location,
 * or Thanjavur, the place the Pambu Panchangam is reckoned for. Until they
 * answer, and whenever location can't be had, it is Thanjavur, and the place
 * is always named beside the times.
 *
 * Only coarse location is asked for. One fix is taken when they choose (or
 * tap Update), kept on this device rounded to about a kilometre, and nothing
 * follows them around afterwards. The geocoder is asked only for the town's
 * name.
 */
object SunPlace {
    enum class Choice { UNSET, THANJAVUR, HERE }
    enum class Status { IDLE, LOCATING, DENIED, FAILED }

    data class Here(val place: SunTimes.Place, val name: String?)

    var choice by mutableStateOf(Choice.UNSET)
        private set
    var here by mutableStateOf<Here?>(null)
        private set
    var status by mutableStateOf(Status.IDLE)
        private set

    private const val FILE = "dp.sun"
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        choice = runCatching { Choice.valueOf(p.getString("choice", null) ?: "") }.getOrDefault(Choice.UNSET)
        if (p.contains("lat") && p.contains("lon")) {
            here = Here(
                SunTimes.Place(
                    p.getFloat("lat", 0f).toDouble(), p.getFloat("lon", 0f).toDouble(),
                    p.getString("zone", null) ?: ZoneId.systemDefault().id,
                ),
                p.getString("name", null),
            )
        }
    }

    /** The place the times are for right now. */
    val place: SunTimes.Place get() = here?.takeIf { choice == Choice.HERE }?.place ?: SunTimes.Place.THANJAVUR

    /** True when the times shown are for the reader's own location. */
    val usingHere: Boolean get() = choice == Choice.HERE && here != null

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun useThanjavur(context: Context) {
        choice = Choice.THANJAVUR
        status = Status.IDLE
        save(context)
    }

    /** The reader chose their own location; the screen asks for permission
     *  next, then calls [locate] or [denied]. */
    fun chooseHere(context: Context) {
        choice = Choice.HERE
        status = Status.LOCATING
        save(context)
    }

    fun denied() {
        if (choice == Choice.HERE) status = Status.DENIED
    }

    /** Takes one coarse fix and names the town. */
    @SuppressLint("MissingPermission")
    suspend fun locate(context: Context) {
        if (!hasPermission(context)) { denied(); return }
        status = Status.LOCATING
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val location = fix(lm, context)
        if (status != Status.LOCATING || choice != Choice.HERE) return
        if (location == null) { status = Status.FAILED; return }

        // About a kilometre: plenty for sunrise, and no more than that kept.
        val lat = (location.latitude * 100).roundToLong() / 100.0
        val lon = (location.longitude * 100).roundToLong() / 100.0
        val name = townName(context, lat, lon)
        here = Here(SunTimes.Place(lat, lon, ZoneId.systemDefault().id), name)
        save(context)
        status = Status.IDLE
    }

    /** A recent fix the phone already has, else a fresh one from the first
     *  provider that gives one: network (Wi-Fi and cell), then fused, then
     *  GPS, which works outdoors where the others can't. */
    @SuppressLint("MissingPermission")
    private suspend fun fix(lm: LocationManager, context: Context): Location? {
        val providers = buildList {
            add(LocationManager.NETWORK_PROVIDER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }.filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }

        // Sunrise moves by a minute only every few dozen kilometres, so a fix
        // from the last few hours is as good as a new one.
        val now = System.currentTimeMillis()
        val recent = (providers + LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .filter { now - it.time < 6 * 3_600_000L }
            .maxByOrNull { it.time }
        if (recent != null) return recent

        for (p in providers) {
            val wait = if (p == LocationManager.GPS_PROVIDER) 30_000L else 12_000L
            val got = runCatching { withTimeoutOrNull(wait) { current(lm, p, context) } }.getOrNull()
            if (got != null) return got
            if (status != Status.LOCATING) return null
        }
        return null
    }

    @SuppressLint("MissingPermission")
    private suspend fun current(lm: LocationManager, provider: String, context: Context): Location? =
        suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            LocationManagerCompat.getCurrentLocation(lm, provider, signal, ContextCompat.getMainExecutor(context)) {
                if (cont.isActive) cont.resume(it)
            }
        }

    private suspend fun townName(context: Context, lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        val address = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(10_000) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<android.location.Address>) {
                                if (cont.isActive) cont.resume(addresses.firstOrNull())
                            }
                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(null)
                            }
                        })
                    }
                }
            } else {
                withContext(Dispatchers.IO) {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
                }
            }
        }.getOrNull() ?: return null
        return address.locality ?: address.subAdminArea ?: address.adminArea
    }

    private fun save(context: Context) {
        val e = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString("choice", choice.name)
        here?.let {
            e.putFloat("lat", it.place.latitude.toFloat()).putFloat("lon", it.place.longitude.toFloat())
                .putString("zone", it.place.timeZone)
            if (it.name != null) e.putString("name", it.name) else e.remove("name")
        }
        e.apply()
    }
}
