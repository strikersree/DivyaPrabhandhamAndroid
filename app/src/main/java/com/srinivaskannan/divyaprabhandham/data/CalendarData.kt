package com.srinivaskannan.divyaprabhandham.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * The Thirunakshatram calendar (KAN-55, ported from iOS CalendarData.swift).
 *
 * `assets/calendar.json` is a byte copy of DivyaPrabhandhamCalendar's
 * `out/calendar.json` (KAN-14): 100 Tamil years worked out by the date
 * generator and checked against the Pambu Panchangam. The website and the iOS
 * app carry the same file, so none of them can disagree. Refresh it with a
 * straight copy after regenerating.
 *
 * Dates stay ISO strings ("2026-12-20"): they are civil days in Thanjavur,
 * not instants, and comparing strings sidesteps time zones.
 */
@Serializable
data class CalendarFile(
    val place: String,
    /** Star names, indexed by [CalendarYear.sunriseStars]. */
    val stars: List<String>,
    /** Tamil names by event id, shown when reading in Tamil script. */
    val namesTa: Map<String, String>? = null,
    val years: List<CalendarYear>,
)

@Serializable
data class CalendarYear(
    val tamilYear: String,
    val startYear: Int,
    /** The first day of each Tamil month, Chithirai first. */
    val monthStarts: List<MonthStart>,
    val nextYearStart: String,
    val events: List<CalendarEvent>,
    val periods: List<CalendarPeriod>,
    /** One character per day from Chithirai 1: the star at sunrise, as an
     *  index into [CalendarFile.stars] written 0-9 then a-q. */
    val sunriseStars: String,
) {
    @Serializable
    data class MonthStart(val month: String, val date: String)
}

@Serializable
data class CalendarEvent(
    val id: String,
    val group: String,
    val name: String,
    /** Null in the rare year with no qualifying day. */
    val date: String? = null,
    val star: String? = null,
    /** "Margazhi 21". */
    val tamilDate: String? = null,
    /** Can move by a day; not yet checked against that year's almanac. */
    val approx: Boolean? = null,
)

@Serializable
data class CalendarPeriod(
    val id: String,
    val name: String,
    val start: String? = null,
    /** Inclusive. */
    val end: String? = null,
    val approx: Boolean? = null,
)

/** What the Calendar tab lists: one kind for a day, one for a span, and one
 *  for a day from the Pambu Panchangam update (KAN-75). */
data class CalendarItem(
    val id: String,
    val event: CalendarEvent?,
    val period: CalendarPeriod?,
    val start: String,
    val end: String,
    val category: Category,
    /** Tamil month of [start], e.g. "Margazhi". Periods take it from the
     *  event that opens them; see [CalendarStore.items]. */
    val tamilMonth: String?,
    val tamilDay: Int?,
    val panchangam: PanchangamEvent? = null,
) {
    enum class Category {
        AZHWAR, ACHARYA, UTSAVAM,
        FESTIVAL, EKADASI, POURNAMI, AMAVASAI, VRATHAM, TEMPLE, MUHURTHAM,
    }

    val isPeriod: Boolean get() = period != null
    /** The id the significance notes (KAN-60) are kept under. */
    val dataId: String get() = event?.id ?: period?.id ?: panchangam!!.id
    val dataName: String get() = event?.name ?: period?.name ?: panchangam!!.name
    val approx: Boolean get() = (event?.approx ?: period?.approx) == true
    /** Listed when the day is opened, but not marked on the grid or week. */
    val dayOnly: Boolean get() = panchangam?.dayOnly == true
}

object CalendarStore {
    var file: CalendarFile? by mutableStateOf(null)
        private set
    /** The Pambu Panchangam update (KAN-75), with its days by date. */
    var panchangam: PanchangamFile? by mutableStateOf(null)
        private set
    private var panchangamDays: Map<String, PanchangamDay> = emptyMap()

    private val json = Json { ignoreUnknownKeys = true }

    /** Decodes the bundled file once, off the main thread. It is about a
     *  megabyte (each year also carries the star at every sunrise, for the
     *  month view), which takes a noticeable moment to parse. */
    suspend fun load(context: Context) {
        CalendarPrefs.load(context)
        if (file != null) return
        val (decoded, update) = withContext(Dispatchers.Default) {
            fun <T> read(name: String, serializer: kotlinx.serialization.KSerializer<T>): T? = runCatching {
                context.assets.open(name).bufferedReader().use { json.decodeFromString(serializer, it.readText()) }
            }.getOrNull()
            read("calendar.json", CalendarFile.serializer()) to read("panchangam.json", PanchangamFile.serializer())
        }
        if (file == null) {
            panchangamDays = update?.days?.associateBy { it.date } ?: emptyMap()
            panchangam = update
            file = decoded
        }
    }

    /** The day's tithi, star and yogam, on the days the update covers. */
    fun panchangamDay(iso: String): PanchangamDay? = panchangamDays[iso]

    fun category(e: PanchangamEvent): CalendarItem.Category = when (e.group.removeSuffix("More")) {
        "ekadasi" -> CalendarItem.Category.EKADASI
        "moon" -> if (e.tithi?.n == "Pournami") CalendarItem.Category.POURNAMI else CalendarItem.Category.AMAVASAI
        "vratham" -> CalendarItem.Category.VRATHAM
        "thirunakshatram" -> CalendarItem.Category.ACHARYA
        "temple" -> CalendarItem.Category.TEMPLE
        "muhurtham" -> CalendarItem.Category.MUHURTHAM
        else -> CalendarItem.Category.FESTIVAL // festival, month
    }

    /** Not Srivaishnava observances, though the data carries them: the
     *  Thiruvannamalai (Saiva) Deepam falls a day before the Pancharatra one
     *  in some years. Same list as the website's FEED_EXCLUDED_IDS. */
    val excludedIds = setOf("thiruvannamalai_deepam")

    /** Everything from [from] up to and including [to] (ISO days), in date
     *  order, that the reader has chosen to see ([CalendarPrefs]). A period is
     *  included while any of its days fall in the range, so one already under
     *  way still shows. */
    fun items(from: String, to: String): List<CalendarItem> {
        val file = file ?: return emptyList()
        val groupDefaults = panchangam?.groups ?: emptyMap()
        val out = mutableListOf<CalendarItem>()
        for (year in file.years) {
            if ("${year.startYear + 1}-04-30" < from) continue
            if ("${year.startYear}-04-01" > to) break
            for (e in year.events) {
                if (e.id in excludedIds) continue
                val d = e.date ?: continue
                if (d < from || d > to) continue
                val (month, day) = splitTamilDate(e.tamilDate)
                val category = when (e.group) {
                    "azhwar" -> CalendarItem.Category.AZHWAR
                    "acharya" -> CalendarItem.Category.ACHARYA
                    else -> CalendarItem.Category.UTSAVAM
                }
                if (!CalendarPrefs.isOn(category.name.lowercase(), groupDefaults)) continue
                out += CalendarItem("${e.id}-${year.startYear}", e, null, d, d, category, month, day)
            }
            for (p in year.periods) {
                val s = p.start ?: continue
                val e = p.end ?: continue
                if (e < from || s > to) continue
                // A period has no Tamil date of its own; Anadhyayana Kaalam
                // begins the day after Karthigai Deepam, so the month is read
                // from the event on the day before its start.
                val opener = year.events.firstOrNull { ev -> ev.date?.let { dayAfter(it) == s } == true }
                val (month, day) = splitTamilDate(opener?.tamilDate)
                out += CalendarItem("${p.id}-${year.startYear}", null, p, s, e,
                    CalendarItem.Category.UTSAVAM, month, day?.plus(1))
            }
        }
        for (e in panchangam?.events.orEmpty()) {
            if (e.date < from || e.date > to) continue
            if (!CalendarPrefs.isOn(e.group, groupDefaults)) continue
            val t = tamilDate(e.date)
            out += CalendarItem(e.id, null, null, e.date, e.date, category(e), t?.first, t?.second, panchangam = e)
        }
        return out.sortedWith(compareBy({ it.start }, { it.id }))
    }

    // Names

    /** Shorter English names where the data's own carries a qualifier the app
     *  doesn't need. Same as the website feed's FEED_NAMES. */
    private val englishNames = mapOf("karthigai_deepam" to "Thirukarthigai Deepam")

    /** An observance's name in Tamil script when the reader reads Tamil,
     *  otherwise in English. The other scripts read the English for now. */
    fun name(id: String, fallback: String, tamil: Boolean): String {
        if (tamil) file?.namesTa?.get(id)?.let { return it }
        return englishNames[id] ?: fallback
    }

    fun name(item: CalendarItem, tamil: Boolean): String {
        item.panchangam?.let { return if (tamil) it.nameTa else it.name }
        return name(item.dataId, item.dataName, tamil)
    }

    /** "Karthigai – Margazhi": the Tamil months a Gregorian month spans. */
    fun tamilSpan(monthOf: LocalDate, english: Boolean): String? {
        val first = monthOf.withDayOfMonth(1)
        val last = first.plusMonths(1).minusDays(1)
        val a = tamilDate(iso(first))?.first ?: return null
        val b = tamilDate(iso(last))?.first ?: return null
        val ma = TamilCalendarNames.month(a, english)
        val mb = TamilCalendarNames.month(b, english)
        return if (a == b) ma else "$ma – $mb"
    }

    // One day

    private fun year(containing: String): CalendarYear? = file?.years?.firstOrNull { y ->
        val first = y.monthStarts.firstOrNull()?.date ?: return@firstOrNull false
        containing >= first && containing < y.nextYearStart
    }

    /** The Tamil month and day of a civil day, e.g. ("Margazhi", 21). */
    fun tamilDate(iso: String): Pair<String, Int>? {
        val y = year(iso) ?: return null
        val start = y.monthStarts.lastOrNull { it.date <= iso } ?: return null
        val n = ChronoUnit.DAYS.between(date(start.date), date(iso)).toInt()
        return start.month to n + 1
    }

    /** The star at sunrise that day, the one the day is named by. */
    fun sunriseStar(iso: String): String? {
        val file = file ?: return null
        val y = year(iso) ?: return null
        val first = y.monthStarts.firstOrNull()?.date ?: return null
        val n = ChronoUnit.DAYS.between(date(first), date(iso)).toInt()
        if (n < 0 || n >= y.sunriseStars.length) return null
        val ch = y.sunriseStars[n]
        val index = when (ch) {
            in '0'..'9' -> ch - '0'
            in 'a'..'q' -> 10 + (ch - 'a')
            else -> return null
        }
        return file.stars.getOrNull(index)
    }

    /** The period under way on a day, if any (Anadhyayana Kaalam is the only
     *  one the data has). */
    fun period(on: String): CalendarPeriod? = year(on)?.periods?.firstOrNull { p ->
        val s = p.start ?: return@firstOrNull false
        val e = p.end ?: return@firstOrNull false
        s <= on && on <= e
    }

    /** The first and last ISO days the data covers. */
    val coverage: Pair<String, String>?
        get() {
            val f = file ?: return null
            val first = f.years.firstOrNull()?.monthStarts?.firstOrNull()?.date ?: return null
            val next = f.years.lastOrNull()?.nextYearStart ?: return null
            return first to iso(date(next).minusDays(1))
        }

    // Day arithmetic on ISO strings

    fun date(iso: String): LocalDate = LocalDate.parse(iso)
    fun iso(date: LocalDate): String = date.toString()
    fun dayAfter(iso: String): String = iso(date(iso).plusDays(1))

    /** Today as the phone's own calendar sees it, as an ISO day. */
    fun todayIso(): String = LocalDate.now().toString()

    fun splitTamilDate(s: String?): Pair<String?, Int?> {
        val parts = s?.split(" ") ?: return null to null
        if (parts.size != 2) return null to null
        return parts[0] to parts[1].toIntOrNull()
    }
}

/** Tamil spellings of the data's month and star names, for the Tamil menu
 *  language. The data spells both in English. */
object TamilCalendarNames {
    val months = mapOf(
        "Chithirai" to "சித்திரை", "Vaikasi" to "வைகாசி", "Aani" to "ஆனி", "Aadi" to "ஆடி",
        "Aavani" to "ஆவணி", "Purattasi" to "புரட்டாசி", "Aippasi" to "ஐப்பசி", "Karthigai" to "கார்த்திகை",
        "Margazhi" to "மார்கழி", "Thai" to "தை", "Maasi" to "மாசி", "Panguni" to "பங்குனி",
    )

    val stars = mapOf(
        "Ashwini" to "அசுவினி", "Bharani" to "பரணி", "Krittika" to "கார்த்திகை", "Rohini" to "ரோகிணி",
        "Mrigashira" to "மிருகசீரிடம்", "Thiruvadhirai" to "திருவாதிரை", "Punarvasu" to "புனர்பூசம்",
        "Poosam" to "பூசம்", "Ayilyam" to "ஆயில்யம்", "Magam" to "மகம்", "Pooram" to "பூரம்",
        "Uthiram" to "உத்திரம்", "Hastham" to "அஸ்தம்", "Chithirai" to "சித்திரை", "Swathi" to "சுவாதி",
        "Visakam" to "விசாகம்", "Anusham" to "அனுஷம்", "Kettai" to "கேட்டை", "Moolam" to "மூலம்",
        "Pooradam" to "பூராடம்", "Uthradam" to "உத்திராடம்", "Thiruvonam" to "திருவோணம்",
        "Avittam" to "அவிட்டம்", "Sadhayam" to "சதயம்", "Poorattadhi" to "பூரட்டாதி",
        "Uthirattadhi" to "உத்திரட்டாதி", "Revathi" to "ரேவதி",
    )

    fun month(name: String, english: Boolean) = if (english) name else months[name] ?: name
    fun star(name: String, english: Boolean) = if (english) name else stars[name] ?: name
}

/**
 * Why each day in the Calendar matters (KAN-60).
 *
 * `assets/observances.json` (shared with iOS) holds a note per calendar id in
 * Tamil and English. The Azhwars' days, Amudhanar's and Desikar's point
 * through `fromAzhwars` to the bios already in `azhwars.json`, so the two
 * can't drift apart.
 */
object ObservanceNotes {
    @Serializable
    data class Note(val en: String, val ta: String)

    @Serializable
    private data class NotesFile(val fromAzhwars: Map<String, String>, val notes: Map<String, Note>)

    @Serializable
    private data class AzhwarBio(val id: String, val bio_en: String? = null, val bio_ta: String? = null)

    @Volatile private var notes: Map<String, Note>? = null
    private val json = Json { ignoreUnknownKeys = true }

    private fun load(context: Context): Map<String, Note> {
        notes?.let { return it }
        val built = runCatching {
            fun read(name: String) = context.assets.open(name).bufferedReader().use { it.readText() }
            val file = json.decodeFromString(NotesFile.serializer(), read("observances.json"))
            val bios = json.decodeFromString(
                kotlinx.serialization.builtins.ListSerializer(AzhwarBio.serializer()), read("azhwars.json"),
            ).associateBy { it.id }
            val out = file.notes.toMutableMap()
            for ((calendarId, azhwarId) in file.fromAzhwars) {
                val bio = bios[azhwarId] ?: continue
                val en = bio.bio_en ?: continue
                val ta = bio.bio_ta ?: continue
                out[calendarId] = Note(en, ta)
            }
            out.toMap()
        }.getOrDefault(emptyMap())
        notes = built
        return built
    }

    /** The note for a calendar event or period id, in the menu language. */
    fun about(context: Context, id: String, english: Boolean): String? =
        load(context)[id]?.let { if (english) it.en else it.ta }
}
