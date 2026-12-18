package com.srinivaskannan.divyaprabhandham.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * The first Calendar update (KAN-75, ported from iOS Panchangam.swift for
 * KAN-73): festivals, Ekadasis, the full and new moons, vrathams and more
 * Thirunakshatrams, plus each day's tithi, star and yogam, from the Pambu
 * Panchangam (Parabhava 2026-27).
 *
 * `assets/panchangam.json` is a byte copy of DivyaPrabhandhamCalendar's
 * `out/panchangam.json`, written by `panchangam_app.py` from the reviewed
 * spreadsheet; iOS carries the same file. Only dates, times and names are in
 * it, never Pambu's text.
 *
 * Times are minutes in Indian time ("2027-01-01T18:15"), already moved off
 * Pambu's printed clock (which assumes a 6:00 AM sunrise every day) to real
 * IST: Thanjavur sunrise plus the printed nazhigai.
 */
@Serializable
data class PanchangamFile(
    val source: String,
    val place: String,
    val timeZone: String,
    /** The first and last days [days] covers. */
    val first: String,
    val last: String,
    /** Every group the events use, and whether it is shown before the reader
     *  changes anything. */
    val groups: Map<String, Boolean>,
    val days: List<PanchangamDay>,
    val events: List<PanchangamEvent>,
)

@Serializable
data class PanchangamDay(
    val date: String,
    /** The tithis from sunrise to the next sunrise, in order. The last one has
     *  no [Run.end]: it is still running at the next sunrise. */
    val tithi: List<Run>,
    val star: List<Run>,
    /** "siddha", "amirtha" or "marana"; two when it changes during the day
     *  (Pambu doesn't print when). */
    val yogam: List<String>,
    val karinal: Boolean? = null,
) {
    @Serializable
    data class Run(
        val n: String,
        /** "s" (Shukla, waxing) or "k" (Krishna, waning); none for Pournami
         *  and Amavasai. */
        val p: String? = null,
        val end: String? = null,
    )
}

@Serializable
data class PanchangamEvent(
    val id: String,
    val date: String,
    /** A group from [PanchangamFile.groups]: "festival", "ekadasi", "moon",
     *  "vratham", "month", "thirunakshatram", "temple", "muhurtham", or one of
     *  their "More" twins, which start off. */
    val group: String,
    val name: String,
    val nameTa: String,
    /** Shown when the day is opened, but not marked on the grid or the week. */
    val dayOnly: Boolean? = null,
    /** For an Ekadasi or a full or new moon: when the tithi begins and ends. */
    val tithi: TithiSpan? = null,
    /** A printed window, such as the muhurtham's. */
    val window: Window? = null,
    val lagnam: String? = null,
    val note: String? = null,
    val noteTa: String? = null,
) {
    @Serializable
    data class TithiSpan(val n: String, val from: String? = null, val until: String)

    @Serializable
    data class Window(
        /** "09:30", Indian time. */
        val from: String,
        val to: String,
        /** "pongal", "nonbu", "vasthu" or "muhurtham". */
        val label: String,
    )
}

/** Which kinds of day the Calendar marks (KAN-73/75). Every group starts as the
 *  data says; a change is kept on this device. */
object CalendarPrefs {
    /** The groups calendar.json's own events fall in. */
    val builtIn = listOf("azhwar", "acharya", "utsavam")
    /** New Thirunakshatrams on by default sit with the Acharyas' switch; only
     *  their "More" twin has one of its own. */
    private val followsAcharya = setOf("thirunakshatram")

    private const val FILE = "dp.calendarShow"
    private val overrides = mutableStateMapOf<String, Boolean>()
    private var loaded = false
    /** Bumped on every change, for lists remembered by what they show. */
    var version by mutableIntStateOf(0)
        private set

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        prefs.all.forEach { (k, v) -> if (v is Boolean) overrides[k] = v }
    }

    fun isOn(group: String, defaults: Map<String, Boolean>): Boolean {
        val g = if (group in followsAcharya) "acharya" else group
        return overrides[g] ?: defaults[g] ?: true
    }

    fun set(context: Context, group: String, on: Boolean) {
        overrides[group] = on
        version++
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(group, on).apply()
    }
}

/** Indian time, in which every time in panchangam.json is written. */
object IndianTime {
    val zone: ZoneId = ZoneId.of("Asia/Kolkata")
    private val parser = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")

    /** "2027-01-01T18:15" in Indian time. */
    fun instant(s: String): ZonedDateTime? =
        runCatching { LocalDateTime.parse(s, parser).atZone(zone) }.getOrNull()
}

/** Tamil spellings for the panchangam's names (KAN-73). */
object PanchangamNames {
    private val tithis = mapOf(
        "Prathamai" to "பிரதமை", "Dwitiya" to "துவிதியை", "Tritiya" to "திருதியை", "Chaturthi" to "சதுர்த்தி",
        "Panchami" to "பஞ்சமி", "Shashti" to "சஷ்டி", "Saptami" to "சப்தமி", "Ashtami" to "அஷ்டமி",
        "Navami" to "நவமி", "Dasami" to "தசமி", "Ekadasi" to "ஏகாதசி", "Dwadasi" to "துவாதசி",
        "Trayodasi" to "திரயோதசி", "Chaturdasi" to "சதுர்த்தசி", "Pournami" to "பௌர்ணமி", "Amavasai" to "அமாவாசை",
    )
    private val lagnams = mapOf(
        "Mesha" to "மேஷ", "Rishaba" to "ரிஷப", "Mithuna" to "மிதுன", "Kataka" to "கடக", "Simha" to "சிம்ம",
        "Kanya" to "கன்யா", "Thula" to "துலா", "Vrischika" to "விருச்சிக", "Dhanus" to "தனுர்",
        "Makara" to "மகர", "Kumbha" to "கும்ப", "Meena" to "மீன",
    )

    fun tithi(name: String, english: Boolean) = if (english) name else tithis[name] ?: name
    fun lagnam(name: String, english: Boolean) = if (english) name else lagnams[name] ?: name
}
