package com.srinivaskannan.divyaprabhandham.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan

/**
 * Sunrise and sunset for any place and day (KAN-75, ported from iOS
 * SunTimes.swift for KAN-74), worked out on the phone with NOAA's solar
 * equations, so they need no data and no network.
 *
 * By default a "sunrise" is the moment the sun's centre is on the true
 * horizon, with no allowance for refraction: the convention the Pambu
 * Panchangam's own sunrise table and day lengths follow (checked against them
 * for KAN-72, within a minute). Weather apps use the sun's upper edge with
 * refraction ([CIVIL]), which comes about 3 minutes earlier at sunrise and
 * later at sunset.
 */
object SunTimes {
    /** Altitude of the sun's centre, in degrees, that counts as rising. */
    const val PAMBU = 0.0
    const val CIVIL = -0.833

    data class Place(val latitude: Double, val longitude: Double, val timeZone: String) {
        val zone: ZoneId get() = runCatching { ZoneId.of(timeZone) }.getOrDefault(ZoneId.systemDefault())

        companion object {
            val THANJAVUR = Place(10.7870, 79.1378, "Asia/Kolkata")
        }
    }

    /** Rise and set on the civil day [iso] ("2027-01-15") at [place]. Null
     *  for a polar day or night. */
    fun riseSet(iso: String, place: Place, altitude: Double = PAMBU): Pair<Instant, Instant>? {
        val day = runCatching { LocalDate.parse(iso) }.getOrNull() ?: return null
        val localNoon = day.atTime(12, 0).atZone(place.zone).toInstant()
        // Start from local noon, then refine each event at its own moment.
        val rise = refine(localNoon, place, altitude, rising = true) ?: return null
        val set = refine(localNoon, place, altitude, rising = false) ?: return null
        return rise to set
    }

    private fun refine(start: Instant, place: Place, altitude: Double, rising: Boolean): Instant? {
        var t = start.epochSecond.toDouble()
        repeat(3) { t = event(t, place, altitude, rising) ?: return null }
        return Instant.ofEpochSecond(t.toLong())
    }

    /** The rise or set on the UTC day of [t] (seconds), using the sun's
     *  position at [t]. */
    private fun event(t: Double, place: Place, altitude: Double, rising: Boolean): Double? {
        val jd = t / 86_400 + 2_440_587.5
        val (decl, eqTime) = sun(jd)
        val lat = Math.toRadians(place.latitude)
        val cosH = (sin(Math.toRadians(altitude)) - sin(lat) * sin(decl)) / (cos(lat) * cos(decl))
        if (abs(cosH) > 1) return null
        val hourAngle = Math.toDegrees(acos(cosH))
        // Minutes after 0h UTC of the day the estimate falls in.
        val noon = 720 - 4 * place.longitude - eqTime
        val minutes = noon + (if (rising) -4 else 4) * hourAngle
        val dayStart = floor(t / 86_400) * 86_400
        var result = dayStart + minutes * 60
        // Keep to the same local day as the estimate.
        if (result - t > 43_200) result -= 86_400
        if (t - result > 43_200) result += 86_400
        return result
    }

    /** The sun's apparent longitude in degrees, for the moon's phase. */
    fun longitude(jd: Double): Double {
        val t = (jd - 2_451_545) / 36_525
        val l0 = (280.46646 + t * (36_000.76983 + t * 0.0003032)) % 360
        val m = 357.52911 + t * (35_999.05029 - 0.0001537 * t)
        val c = sin(Math.toRadians(m)) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
            sin(Math.toRadians(2 * m)) * (0.019993 - 0.000101 * t) + sin(Math.toRadians(3 * m)) * 0.000289
        val omega = 125.04 - 1934.136 * t
        return l0 + c - 0.00569 - 0.00478 * sin(Math.toRadians(omega))
    }

    /** The sun's declination (radians) and the equation of time (minutes). */
    private fun sun(jd: Double): Pair<Double, Double> {
        val rad = Math.PI / 180
        val t = (jd - 2_451_545) / 36_525
        val l0 = (280.46646 + t * (36_000.76983 + t * 0.0003032)) % 360
        val m = 357.52911 + t * (35_999.05029 - 0.0001537 * t)
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        val lambda = longitude(jd)
        val omega = 125.04 - 1934.136 * t
        val eps0 = 23 + (26 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60) / 60
        val eps = eps0 + 0.00256 * cos(omega * rad)
        val decl = asin(sin(eps * rad) * sin(lambda * rad))
        val y = tan(eps * rad / 2).pow(2)
        val eq = y * sin(2 * l0 * rad) - 2 * e * sin(m * rad) + 4 * e * y * sin(m * rad) * cos(2 * l0 * rad) -
            0.5 * y * y * sin(4 * l0 * rad) - 1.25 * e * e * sin(2 * m * rad)
        return decl to 4 * eq / rad
    }
}

/**
 * The moon's shape on a day (KAN-75, ported from iOS MoonPhase.swift for
 * KAN-79), from how far the moon is ahead of the sun: 0° at the new moon,
 * 180° at the full moon, 360° at the next. Each tithi is 12° of it.
 *
 * On the days the Pambu update covers, the angle comes from the day's own
 * tithi, so the picture always agrees with the tithi printed beside it.
 * Elsewhere it is worked out with a short form of Meeus's lunar theory,
 * within 5° of every Pambu tithi of Jan–Apr 2027. Either way the moment is
 * sunrise at Thanjavur, the panchangam's own day.
 */
object MoonPhase {
    fun elongation(iso: String): Double? {
        val sunrise = SunTimes.riseSet(iso, SunTimes.Place.THANJAVUR)?.first ?: return null
        val first = CalendarStore.panchangamDay(iso)?.tithi?.firstOrNull()
        val n = first?.let(::number)
        if (first != null && n != null) {
            return fromTithi(n, first.end?.let(IndianTime::instant)?.toInstant(), sunrise)
        }
        return astronomical(sunrise)
    }

    /** The fraction of the disc that is lit, 0 to 1. */
    fun lit(elongation: Double): Double = (1 - cos(Math.toRadians(elongation))) / 2

    private val order = listOf("Prathamai", "Dwitiya", "Tritiya", "Chaturthi", "Panchami", "Shashti", "Saptami",
        "Ashtami", "Navami", "Dasami", "Ekadasi", "Dwadasi", "Trayodasi", "Chaturdasi")

    /** 1 for Shukla Prathamai through 15 for Pournami, then 16 for Krishna
     *  Prathamai through 30 for Amavasai. */
    fun number(run: PanchangamDay.Run): Int? = when (run.n) {
        "Pournami" -> 15
        "Amavasai" -> 30
        else -> order.indexOf(run.n).takeIf { it >= 0 }?.let { it + 1 + if (run.p == "k") 15 else 0 }
    }

    /** Tithi [n] ends when the moon is n × 12° ahead. A tithi lasts about
     *  23 h 37 min on average, so the time left until it ends says how far
     *  into its 12° the moon is at sunrise. */
    private fun fromTithi(n: Int, end: Instant?, sunrise: Instant): Double {
        val high = n * 12.0
        val low = high - 12
        if (end == null) return high - 6
        val left = (end.epochSecond - sunrise.epochSecond) / (23.625 * 3600) * 12
        return (high - left).coerceIn(low, high)
    }

    /** The moon's longitude from the ten largest terms of Meeus, Astronomical
     *  Algorithms ch. 47, less the sun's. */
    fun astronomical(at: Instant): Double {
        val jd = at.epochSecond / 86_400.0 + 2_440_587.5
        val t = (jd - 2_451_545) / 36_525
        val r = Math.PI / 180
        val d = 297.8501921 + 445_267.1114034 * t
        val m = 357.5291092 + 35_999.0502909 * t
        val mp = 134.9633964 + 477_198.8675055 * t
        val f = 93.2720950 + 483_202.0175233 * t
        val l = 218.3164477 + 481_267.88123421 * t
        val moon = l +
            6.288774 * sin(mp * r) + 1.274027 * sin((2 * d - mp) * r) + 0.658314 * sin(2 * d * r) +
            0.213618 * sin(2 * mp * r) - 0.185116 * sin(m * r) - 0.114332 * sin(2 * f * r) +
            0.058793 * sin((2 * d - 2 * mp) * r) + 0.057066 * sin((2 * d - m - mp) * r) +
            0.053322 * sin((2 * d + mp) * r) + 0.045758 * sin((2 * d - m) * r)
        val e = (moon - SunTimes.longitude(jd)) % 360
        return if (e < 0) e + 360 else e
    }
}
