package com.srinivaskannan.divyaprabhandham.ui.calendar

import android.Manifest
import android.content.Context
import android.icu.text.DateIntervalFormat
import android.icu.util.DateInterval
import android.icu.util.ULocale
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.srinivaskannan.divyaprabhandham.data.CalendarItem
import com.srinivaskannan.divyaprabhandham.data.CalendarPrefs
import com.srinivaskannan.divyaprabhandham.data.CalendarStore
import com.srinivaskannan.divyaprabhandham.data.IndianTime
import com.srinivaskannan.divyaprabhandham.data.MoonPhase
import com.srinivaskannan.divyaprabhandham.data.ObservanceNotes
import com.srinivaskannan.divyaprabhandham.data.PanchangamDay
import com.srinivaskannan.divyaprabhandham.data.PanchangamEvent
import com.srinivaskannan.divyaprabhandham.data.PanchangamNames
import com.srinivaskannan.divyaprabhandham.data.SunPlace
import com.srinivaskannan.divyaprabhandham.data.SunTimes
import com.srinivaskannan.divyaprabhandham.data.TamilCalendarNames
import com.srinivaskannan.divyaprabhandham.data.Ui
import com.srinivaskannan.divyaprabhandham.data.UiText
import com.srinivaskannan.divyaprabhandham.prefs.AppState
import com.srinivaskannan.divyaprabhandham.prefs.ScriptChoice
import com.srinivaskannan.divyaprabhandham.ui.theme.LocalAppState
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoField
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * One day's details (KAN-75, ported from iOS CalendarDayDetail.swift for
 * KAN-73/74/79): the date, sunrise and sunset, the tithi with the moon's
 * shape, the star and yogam, and the day's observances with why each matters
 * (KAN-60). The month view shows it under the grid; the week view in a sheet.
 */
@Composable
internal fun CalendarDayDetail(day: String, openSettings: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val appState = LocalAppState.current
    val english = appState.uiEnglish
    val items = remember(CalendarStore.file, CalendarPrefs.version, day) {
        CalendarStore.items(day, day)
    }
    val useMyLocation = rememberUseMyLocation()

    Column(modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 10.dp).semantics(mergeDescendants = true) {}) {
            Text(calFormat(CalendarStore.date(day), "EEEE, d MMMM", english), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            // "Karthigai 17 · Bharani": the Tamil date and the star at sunrise.
            val line = listOfNotNull(
                CalendarStore.tamilDate(day)?.let { "${TamilCalendarNames.month(it.first, english)} ${it.second}" },
                CalendarStore.sunriseStar(day)?.let { TamilCalendarNames.star(it, english) },
            ).joinToString(" · ")
            if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (SunPlace.choice == SunPlace.Choice.UNSET) {
            SunPrompt(onHere = useMyLocation, onThanjavur = { SunPlace.useThanjavur(context) })
        }
        SunRow(day, openSettings)
        if (SunPlace.choice == SunPlace.Choice.HERE &&
            (SunPlace.status == SunPlace.Status.DENIED || SunPlace.status == SunPlace.Status.FAILED)
        ) {
            Text(
                appState.ui(if (SunPlace.status == SunPlace.Status.DENIED) Ui.SUN_DENIED else Ui.SUN_FAILED),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
            )
        }

        CalendarStore.panchangamDay(day)?.let { PanchangamGrid(day, it) }

        HorizontalDivider(Modifier.padding(vertical = 4.dp))

        if (items.isEmpty()) {
            Text(
                appState.ui(Ui.CAL_NOTHING_THIS_DAY),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
        items.forEachIndexed { i, item ->
            DetailRow(day, item)
            if (i < items.lastIndex) HorizontalDivider(Modifier.padding(start = 44.dp))
        }

        Footnote(day, Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp))
    }
}

/** Asks for coarse location when it hasn't been granted, then takes one fix.
 *  The same flow serves the prompt card and Calendar settings. */
@Composable
internal fun rememberUseMyLocation(): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scope.launch { SunPlace.locate(context) } else SunPlace.denied()
    }
    return {
        SunPlace.chooseHere(context)
        if (SunPlace.hasPermission(context)) scope.launch { SunPlace.locate(context) }
        else launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }
}

// Sunrise and sunset

/** Asked once: the reader's own place, or Thanjavur. */
@Composable
private fun SunPrompt(onHere: () -> Unit, onThanjavur: () -> Unit) {
    val appState = LocalAppState.current
    val haptics = LocalHapticFeedback.current
    Column(
        Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp).fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.WbTwilight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(appState.ui(Ui.SUN_PROMPT_TITLE), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
        Text(appState.ui(Ui.SUN_PROMPT_BODY), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onHere() }) {
                Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(appState.ui(Ui.SUN_USE_MY_LOCATION))
            }
            OutlinedButton(onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onThanjavur() }) {
                Text(appState.ui(Ui.SUN_KEEP_THANJAVUR))
            }
        }
    }
}

@Composable
private fun SunRow(day: String, openSettings: () -> Unit) {
    val context = LocalContext.current
    val appState = LocalAppState.current
    val haptics = LocalHapticFeedback.current
    val place = SunPlace.place
    val times = remember(day, place) { SunTimes.riseSet(day, place) }
    val placeName = if (SunPlace.usingHere) SunPlace.here?.name ?: appState.ui(Ui.SUN_MY_LOCATION) else appState.ui(Ui.SUN_THANJAVUR)
    val accent = MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 2.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (times != null) {
            val rise = clock(context, times.first, place.zone, day, appState.uiEnglish)
            val set = clock(context, times.second, place.zone, day, appState.uiEnglish)
            SunTime(Icons.Outlined.WbSunny, Color(0xFFFF9500), rise, "${appState.ui(Ui.SUNRISE)} $rise")
            SunTime(Icons.Filled.WbTwilight, Color(0xFF5856D6), set, "${appState.ui(Ui.SUNSET)} $set")
        }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.clip(RoundedCornerShape(8.dp))
                .clickable(onClickLabel = appState.ui(Ui.CALENDAR_OPTIONS)) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    openSettings()
                }
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .semantics(mergeDescendants = true) { contentDescription = appState.ui(Ui.SUN_TIMES_FOR).format(placeName) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (SunPlace.status == SunPlace.Status.LOCATING) {
                CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.5.dp)
            } else {
                Icon(if (SunPlace.usingHere) Icons.Filled.MyLocation else Icons.Filled.LocationOn, null, tint = accent, modifier = Modifier.size(14.dp))
            }
            Text(placeName, style = MaterialTheme.typography.bodyMedium, color = accent, maxLines = 1)
            Icon(Icons.Filled.ChevronRight, null, tint = accent, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun SunTime(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, time: String, label: String) {
    Row(
        Modifier.semantics(mergeDescendants = true) { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Text(time, style = MaterialTheme.typography.bodyMedium)
    }
}

// Tithi, star and yogam

@Composable
private fun PanchangamGrid(day: String, p: PanchangamDay) {
    val context = LocalContext.current
    val appState = LocalAppState.current
    val english = appState.uiEnglish
    // Wide enough for the Tamil labels, which run longer.
    val labelWidth = if (english) 64.dp else 96.dp
    val elongation = remember(day, CalendarStore.panchangam) { MoonPhase.elongation(day) }
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        GridLine(appState.ui(Ui.TITHI_LABEL), labelWidth) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (elongation != null) MoonGlyph(elongation, 15.dp, Modifier.padding(top = 2.dp))
                Text(dayRuns(context, day, p.tithi, tithi = true, english), style = MaterialTheme.typography.bodyMedium)
            }
        }
        GridLine(appState.ui(Ui.STAR_LABEL), labelWidth) {
            Text(dayRuns(context, day, p.star, tithi = false, english), style = MaterialTheme.typography.bodyMedium)
        }
        GridLine(appState.ui(Ui.YOGAM_LABEL), labelWidth) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    dayYogam(p, english),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (p.karinal == true) {
                    Text(
                        appState.ui(Ui.KARINAL_LABEL),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GridLine(label: String, labelWidth: Dp, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(labelWidth))
        Box(Modifier.weight(1f)) { content() }
    }
}

/** "Shukla Saptami until 9:46 am, then Ashtami". The paksha is named first,
 *  and again only where it changes. Shared with the dawn notification
 *  (KAN-105), like [dayYogam] and [clock], so both say it the same way. */
internal fun dayRuns(context: Context, day: String, runs: List<PanchangamDay.Run>, tithi: Boolean, english: Boolean): String {
    val parts = mutableListOf<String>()
    var lastPaksha: String? = null
    for (r in runs) {
        var name = if (tithi) PanchangamNames.tithi(r.n, english) else TamilCalendarNames.star(r.n, english)
        if (tithi && r.p != null && r.p != lastPaksha) {
            name = "${UiText.string(if (r.p == "s") Ui.PAKSHA_SHUKLA else Ui.PAKSHA_KRISHNA, english)} $name"
            lastPaksha = r.p
        }
        r.end?.let(IndianTime::instant)?.let {
            name += " " + UiText.string(Ui.CAL_UNTIL, english).format(clock(context, it.toInstant(), IndianTime.zone, day, english))
        }
        parts += if (parts.isEmpty()) name else UiText.string(Ui.CALENDAR_THEN, english).format(name)
    }
    return parts.joinToString(", ")
}

/** "Siddha, then Marana". */
internal fun dayYogam(p: PanchangamDay, english: Boolean): String = p.yogam.mapIndexed { i, y ->
    val name = UiText.string(
        when (y) {
            "siddha" -> Ui.YOGAM_SIDDHA
            "amirtha" -> Ui.YOGAM_AMIRTHA
            else -> Ui.YOGAM_MARANA
        },
        english,
    )
    if (i == 0) name else UiText.string(Ui.CALENDAR_THEN, english).format(name)
}.joinToString(", ")

// The day's observances

@Composable
private fun DetailRow(day: String, item: CalendarItem) {
    val context = LocalContext.current
    val appState = LocalAppState.current
    val english = appState.uiEnglish
    val tamilNames = appState.scriptChoice == ScriptChoice.TAMIL
    val name = CalendarStore.name(item, tamilNames)
    val e = item.panchangam
    val title = when {
        item.isPeriod -> name
        e != null -> if (item.category == CalendarItem.Category.ACHARYA) "$name · ${appState.ui(Ui.THIRUNAKSHATRAM_LABEL)}" else name
        item.category == CalendarItem.Category.UTSAVAM -> name
        else -> "$name · ${appState.ui(Ui.THIRUNAKSHATRAM_LABEL)}"
    }
    val trailing = when {
        item.isPeriod -> {
            val p = item.period!!
            if (p.start != null && p.end != null)
                "${calFormat(CalendarStore.date(p.start), "d MMM", english)} – ${calFormat(CalendarStore.date(p.end), "d MMM", english)}"
            else ""
        }
        item.approx -> appState.ui(Ui.CAL_APPROX)
        else -> ""
    }
    val lines = buildList {
        e?.tithi?.let { add(tithiSpan(context, day, it, appState)) }
        e?.window?.let { add(windowLine(context, day, it, e.date, e.lagnam, appState)) }
    }
    val about = if (e != null) (if (english) e.note else e.noteTa)
    else remember(item.dataId, english) { ObservanceNotes.about(context, item.dataId, english) }

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CalendarStyle.Dot(if (item.isPeriod) null else item.category, 12.dp, Modifier.padding(top = 5.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                if (trailing.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Text(trailing, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (about != null) {
                Text(about, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

/** "Ekadasi 6:37 pm, 2 Jan – 7:30 pm": when the tithi holds. */
private fun tithiSpan(context: Context, day: String, s: PanchangamEvent.TithiSpan, appState: AppState): String {
    val english = appState.uiEnglish
    val name = PanchangamNames.tithi(s.n, english)
    val until = IndianTime.instant(s.until)?.toInstant() ?: return name
    val from = s.from?.let(IndianTime::instant)?.toInstant()
        ?: return "$name " + appState.ui(Ui.CAL_UNTIL).format(clock(context, until, IndianTime.zone, day, english))
    return "$name " + appState.ui(Ui.CALENDAR_SPAN).format(
        clock(context, from, IndianTime.zone, day, english), clock(context, until, IndianTime.zone, day, english),
    )
}

/** "Muhurtham · Mesha lagnam · 9:30 – 10:30 am". */
private fun windowLine(context: Context, day: String, w: PanchangamEvent.Window, date: String, lagnam: String?, appState: AppState): String {
    val english = appState.uiEnglish
    val label = when (w.label) {
        "pongal" -> Ui.WINDOW_PONGAL
        "nonbu" -> Ui.WINDOW_NONBU
        "vasthu" -> Ui.WINDOW_VASTHU
        else -> Ui.WINDOW_MUHURTHAM
    }
    val parts = mutableListOf(appState.ui(label))
    if (lagnam != null) parts += appState.ui(Ui.LAGNAM_FORMAT).format(PanchangamNames.lagnam(lagnam, english))
    val a = IndianTime.instant("${date}T${w.from}")?.toInstant()
    val b = IndianTime.instant("${date}T${w.to}")?.toInstant()
    if (a != null && b != null) {
        parts += appState.ui(Ui.CALENDAR_SPAN).format(
            clock(context, a, IndianTime.zone, day, english), clock(context, b, IndianTime.zone, day, english),
        )
    }
    return parts.joinToString(" · ")
}

@Composable
private fun Footnote(day: String, modifier: Modifier) {
    val appState = LocalAppState.current
    val english = appState.uiEnglish
    val p = CalendarStore.panchangam
    val text = when {
        CalendarStore.panchangamDay(day) != null -> appState.ui(Ui.PANCHANGAM_SOURCE)
        p != null -> appState.ui(Ui.PANCHANGAM_COVERAGE).format(
            appState.ui(Ui.CALENDAR_SPAN).format(
                calFormat(CalendarStore.date(p.first), "d MMMM", english),
                calFormat(CalendarStore.date(p.last), "d MMMM yyyy", english),
            ),
        )
        else -> null
    } ?: return
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline, modifier = modifier)
}

// Formatting

private fun locale(english: Boolean): Locale = Locale.forLanguageTag(if (english) "en-IN" else "ta-IN")

/** A time in [zone], following the phone's 12- or 24-hour setting, with the
 *  date when it falls on another day than [day], and "IST" when the phone is
 *  set to another time zone. */
internal fun clock(context: Context, instant: Instant, zone: ZoneId, day: String, english: Boolean): String {
    val loc = locale(english)
    val skeleton = if (android.text.format.DateFormat.is24HourFormat(context)) "Hmm" else "hmma"
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(loc, skeleton)
    val at = instant.atZone(zone)
    val formatter = if (!english && pattern.contains('a')) {
        // The locale data says "AM"/"PM" for Tamil; write the Tamil words,
        // first, as they are said: "முற்பகல் 9:46".
        DateTimeFormatterBuilder()
            .appendText(ChronoField.AMPM_OF_DAY, mapOf(0L to "முற்பகல்", 1L to "பிற்பகல்"))
            .appendLiteral(' ')
            .appendPattern("h:mm")
            .toFormatter(loc)
    } else DateTimeFormatter.ofPattern(pattern, loc)
    var s = formatter.format(at)
    if (at.toLocalDate().toString() != day) s += ", " + DateTimeFormatter.ofPattern("d MMM", loc).format(at)
    val device = ZoneId.systemDefault()
    if (device.rules.getOffset(instant) != zone.rules.getOffset(instant)) {
        s += " " + if (zone.id == "Asia/Kolkata") "IST" else zone.rules.getOffset(instant).toString()
    }
    return s
}

/** "14 – 20 Dec", "28 Dec – 3 Jan"; Tamil puts the month where Tamil puts it. */
internal fun weekRange(first: LocalDate, last: LocalDate, english: Boolean): String {
    val f = DateIntervalFormat.getInstance("dMMM", ULocale.forLocale(locale(english)))
    f.timeZone = android.icu.util.TimeZone.getTimeZone("UTC")
    val a = first.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    val b = last.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    return f.format(DateInterval(a, b))
}

// Colours and marks

/** The Calendar's colours by kind of day (KAN-56, extended for KAN-73/75). */
internal object CalendarStyle {
    @Composable
    fun color(k: CalendarItem.Category): Color = when (k) {
        CalendarItem.Category.AZHWAR -> MaterialTheme.colorScheme.primary
        CalendarItem.Category.ACHARYA -> AcharyaColor
        CalendarItem.Category.UTSAVAM, CalendarItem.Category.FESTIVAL -> UtsavamColor
        CalendarItem.Category.EKADASI -> Color(0xFF30B0C7)
        CalendarItem.Category.POURNAMI, CalendarItem.Category.AMAVASAI -> Color(0xFF8E8E93)
        CalendarItem.Category.VRATHAM -> Color(0xFFFFCC00)
        CalendarItem.Category.TEMPLE -> Color(0xFFA2845E)
        CalendarItem.Category.MUHURTHAM -> Color(0xFFFF2D55)
    }

    /** A filled dot, a ring for the full moon, or the period's colour when
     *  there is no category. */
    @Composable
    fun Dot(k: CalendarItem.Category?, size: Dp, modifier: Modifier = Modifier) {
        val base = modifier.size(size).clip(CircleShape)
        when (k) {
            CalendarItem.Category.POURNAMI ->
                Box(base.border(max(1.2f, size.value / 6).dp, color(k), CircleShape))
            null -> Box(base.background(PeriodColor))
            else -> Box(base.background(color(k)))
        }
    }

    private val order = listOf(
        CalendarItem.Category.AZHWAR, CalendarItem.Category.ACHARYA, CalendarItem.Category.FESTIVAL,
        CalendarItem.Category.UTSAVAM, CalendarItem.Category.EKADASI, CalendarItem.Category.POURNAMI,
        CalendarItem.Category.AMAVASAI, CalendarItem.Category.VRATHAM, CalendarItem.Category.TEMPLE,
        CalendarItem.Category.MUHURTHAM,
    )

    /** The kinds marked on a day, in a fixed order, at most [limit]. */
    fun marked(items: List<CalendarItem>, limit: Int = 4): List<CalendarItem.Category> {
        val seen = mutableListOf<CalendarItem.Category>()
        for (k in order) {
            if (items.none { it.category == k && !it.isPeriod && !it.dayOnly }) continue
            // Festivals and utsavams share a colour; one dot for both.
            if (k == CalendarItem.Category.UTSAVAM && CalendarItem.Category.FESTIVAL in seen) continue
            seen += k
        }
        return seen.take(limit)
    }
}

/**
 * The moon as it looks on a day (KAN-79): the lit part pale gold, the dark
 * part a solid grey, waxing lit on the right and waning on the left.
 */
@Composable
internal fun MoonGlyph(elongation: Double, size: Dp, modifier: Modifier = Modifier) {
    val appState = LocalAppState.current
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    // Solid, so the gold never shows through: deep grey on a dark screen,
    // mid grey on a light one.
    val shadow = if (dark) Color(0xFF3D3D3D) else Color(0xFF949494)
    val pct = (MoonPhase.lit(elongation) * 100).roundToInt()
    val label = when {
        pct >= 99 -> appState.ui(Ui.MOON_FULL)
        pct <= 1 -> appState.ui(Ui.MOON_NEW)
        else -> appState.ui(if (elongation < 180) Ui.MOON_WAXING else Ui.MOON_WANING).format(pct)
    }
    Canvas(modifier.size(size).semantics { contentDescription = label }) {
        val r = this.size.minDimension / 2
        val c = center
        drawCircle(MoonLight, r, c)
        val k = cos(Math.toRadians(elongation))
        val waxing = elongation < 180
        val steps = 40
        val path = Path()
        // The dark limb, top to bottom: the left edge while waxing, the right while waning.
        for (i in 0..steps) {
            val a = Math.PI * i / steps
            val x = (if (waxing) -1 else 1) * sin(a)
            val y = -cos(a)
            if (i == 0) path.moveTo(c.x + (x * r).toFloat(), c.y + (y * r).toFloat())
            else path.lineTo(c.x + (x * r).toFloat(), c.y + (y * r).toFloat())
        }
        // The terminator, half an ellipse, bottom back to top.
        for (i in steps downTo 0) {
            val a = Math.PI * i / steps
            val x = (if (waxing) k else -k) * sin(a)
            val y = -cos(a)
            path.lineTo(c.x + (x * r).toFloat(), c.y + (y * r).toFloat())
        }
        path.close()
        drawPath(path, shadow)
        val stroke = max(0.75f, this.size.minDimension / 18)
        drawCircle(Color(0xB3808080), r - stroke / 2, c, style = Stroke(stroke))
    }
}

private val MoonLight = Color(0xFFFAE08F)
