package com.srinivaskannan.divyaprabhandham.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.srinivaskannan.divyaprabhandham.data.CalendarItem
import com.srinivaskannan.divyaprabhandham.data.CalendarStore
import com.srinivaskannan.divyaprabhandham.data.ObservanceNotes
import com.srinivaskannan.divyaprabhandham.data.TamilCalendarNames
import com.srinivaskannan.divyaprabhandham.data.Ui
import com.srinivaskannan.divyaprabhandham.prefs.ScriptChoice
import com.srinivaskannan.divyaprabhandham.ui.theme.LocalAppState
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * The Calendar tab's month view (KAN-56, ported from iOS CalendarMonthView):
 * the month and year at the top, a row of weekday initials, one ruled row per
 * week, today in a filled circle, small marks under the days that have
 * something, and the chosen day's observances below the grid, each with why
 * the day matters (KAN-60). Swipe sideways for the next or previous month.
 *
 * Each day carries its Tamil date under the number, the first of a Tamil month
 * names it, and Anadhyayana Kaalam is drawn as one bar running across its
 * days.
 */
@Composable
internal fun CalendarMonthView(today: String, accessory: @Composable () -> Unit) {
    val appState = LocalAppState.current
    val english = appState.uiEnglish
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val todayDate = CalendarStore.date(today)
    val thisMonth = todayDate.withDayOfMonth(1)
    val firstDay = remember { WeekFields.of(Locale.getDefault()).firstDayOfWeek }

    // A year back and two ahead, kept inside what the data covers.
    val back = remember(CalendarStore.file, today) {
        val cover = CalendarStore.coverage?.first?.let { CalendarStore.date(it).withDayOfMonth(1) }
        if (cover == null) 12 else ChronoUnit.MONTHS.between(cover, thisMonth).toInt().coerceIn(0, 12)
    }
    val pager = rememberPagerState(initialPage = back) { back + 25 }
    val offset = pager.currentPage - back
    fun monthAt(page: Int): LocalDate = thisMonth.plusMonths((page - back).toLong())

    var selected by remember { mutableStateOf<String?>(null) }
    val selectedDay = selected ?: today
    // Turning to another month selects its first day, or today when turning
    // back to this month, as Calendar does.
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { page ->
            selected = if (page == back) null else CalendarStore.iso(monthAt(page))
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Header
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            CalendarMonthTitle(monthAt(pager.currentPage), english, Modifier.weight(1f))
            if (offset != 0) {
                Text(
                    appState.ui(Ui.CAL_TODAY),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 10.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selected = null
                            scope.launch { pager.animateScrollToPage(back) }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            accessory()
        }

        // Weekday initials
        val names = remember(english, firstDay) {
            val locale = if (english) Locale.forLanguageTag("en-IN") else Locale.forLanguageTag("ta-IN")
            (0 until 7).map { i ->
                val dow = firstDay.plus(i.toLong())
                dow to dow.getDisplayName(java.time.format.TextStyle.NARROW_STANDALONE, locale)
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
            names.forEach { (dow, label) ->
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        HorizontalDivider()

        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxWidth().height(RowHeight * 6),
            verticalAlignment = Alignment.Top,
        ) { page ->
            MonthGrid(monthAt(page), firstDay, today, selectedDay) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selected = it
            }
        }
        HorizontalDivider()
        DayDetail(selectedDay)
    }
}

private val RowHeight = 64.dp

private fun weeks(month: LocalDate, firstDay: DayOfWeek): List<List<String?>> {
    val lead = ((month.dayOfWeek.value - firstDay.value) + 7) % 7
    val days = month.lengthOfMonth()
    val cells = List(lead) { null } + (1..days).map { CalendarStore.iso(month.withDayOfMonth(it)) }
    return cells.chunked(7).map { it + List(7 - it.size) { null } }
}

@Composable
private fun MonthGrid(month: LocalDate, firstDay: DayOfWeek, today: String, selectedDay: String, onSelect: (String) -> Unit) {
    val weeks = remember(month, firstDay) { weeks(month, firstDay) }
    val first = weeks.first().filterNotNull().first()
    val last = weeks.last().filterNotNull().last()
    val items = remember(CalendarStore.file, first, last) { CalendarStore.items(first, last) }
    Column {
        weeks.forEachIndexed { w, week ->
            Row(Modifier.fillMaxWidth().height(RowHeight)) {
                week.forEachIndexed { column, day ->
                    Box(Modifier.weight(1f).fillMaxSize()) {
                        if (day != null) DayCell(day, column, items, today, selectedDay, onSelect)
                    }
                }
            }
            if (w < weeks.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun DayCell(day: String, column: Int, items: List<CalendarItem>, today: String, selectedDay: String, onSelect: (String) -> Unit) {
    val appState = LocalAppState.current
    val english = appState.uiEnglish
    val tamilNames = appState.scriptChoice == ScriptChoice.TAMIL
    val date = CalendarStore.date(day)
    val isToday = day == today
    val isSelected = day == selectedDay
    val weekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
    val tamil = CalendarStore.tamilDate(day)
    val events = items.filter { !it.isPeriod && it.start == day }
    val period = items.firstOrNull { it.isPeriod && it.start <= day && day <= it.end }
    val accent = MaterialTheme.colorScheme.primary
    val label = buildList {
        add(calFormat(date, "EEEE, d MMMM", english))
        tamil?.let { add("${TamilCalendarNames.month(it.first, english)} ${it.second}") }
        events.forEach { add(CalendarStore.name(it, tamilNames)) }
        period?.let { add(CalendarStore.name(it, tamilNames)) }
    }.joinToString(", ")

    Column(
        Modifier.fillMaxSize().clickable { onSelect(day) }.padding(top = 4.dp)
            .semantics(mergeDescendants = true) { contentDescription = label; selected = isSelected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Box(
            Modifier.size(30.dp).clip(CircleShape).background(
                when {
                    isToday -> accent
                    isSelected -> MaterialTheme.colorScheme.onSurface
                    else -> androidx.compose.ui.graphics.Color.Transparent
                },
            ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                calFormat(date, "d", english),
                fontSize = 18.sp,
                lineHeight = 20.sp,
                fontWeight = if (isToday || isSelected) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    isToday -> MaterialTheme.colorScheme.onPrimary
                    isSelected -> MaterialTheme.colorScheme.surface
                    weekend -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
        }
        // The Tamil date, with the month's name on its first day.
        Text(
            when {
                tamil == null -> " "
                tamil.second == 1 -> TamilCalendarNames.month(tamil.first, english)
                else -> "${tamil.second}"
            },
            fontSize = 10.sp,
            // Tamil glyphs would otherwise take a tall line and push the
            // marks under them out of the row.
            style = androidx.compose.ui.text.TextStyle(
                lineHeight = 12.sp,
                platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                    alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                    trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
                ),
            ),
            maxLines = 1,
            fontWeight = if (tamil?.second == 1) FontWeight.SemiBold else FontWeight.Normal,
            color = if (tamil?.second == 1) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Dots for the day's own observances, coloured by kind, over a bar
        // for a period that runs through the day, squared off where it
        // continues into the next or previous day so it reads as one span.
        Row(Modifier.height(6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            CalendarItem.Category.entries.filter { k -> events.any { it.category == k } }.forEach { k ->
                val c = when (k) {
                    CalendarItem.Category.AZHWAR -> accent
                    CalendarItem.Category.ACHARYA -> AcharyaColor
                    CalendarItem.Category.UTSAVAM -> UtsavamColor
                }
                Box(Modifier.size(6.dp).clip(CircleShape).background(c))
            }
        }
        if (period != null) {
            val startsHere = period.start == day || column == 0
            val endsHere = period.end == day || column == 6
            Box(
                Modifier.fillMaxWidth()
                    .padding(start = if (startsHere) 6.dp else 0.dp, end = if (endsHere) 6.dp else 0.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(
                        topStart = if (startsHere) 2.dp else 0.dp, bottomStart = if (startsHere) 2.dp else 0.dp,
                        topEnd = if (endsHere) 2.dp else 0.dp, bottomEnd = if (endsHere) 2.dp else 0.dp,
                    ))
                    .background(PeriodColor),
            )
        }
    }
}

/** The chosen day: its date, Tamil date and sunrise star, then each
 *  observance with why the day matters (KAN-60). */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.DayDetail(day: String) {
    val context = LocalContext.current
    val appState = LocalAppState.current
    val english = appState.uiEnglish
    val tamilNames = appState.scriptChoice == ScriptChoice.TAMIL
    val items = remember(CalendarStore.file, day) { CalendarStore.items(day, day) }
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 96.dp)) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text(calFormat(CalendarStore.date(day), "EEEE, d MMMM", english), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            // "Karthigai 17 · Bharani": the Tamil date and the star at sunrise.
            val line = listOfNotNull(
                CalendarStore.tamilDate(day)?.let { "${TamilCalendarNames.month(it.first, english)} ${it.second}" },
                CalendarStore.sunriseStar(day)?.let { TamilCalendarNames.star(it, english) },
            ).joinToString(" · ")
            if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (items.isEmpty()) {
            Text(
                appState.ui(Ui.CAL_NOTHING_THIS_DAY),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        items.forEachIndexed { i, item ->
            val name = CalendarStore.name(item, tamilNames)
            val title = if (item.category == CalendarItem.Category.UTSAVAM) name else "$name · ${appState.ui(Ui.THIRUNAKSHATRAM_LABEL)}"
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
            val about = remember(item.dataId, english) { ObservanceNotes.about(context, item.dataId, english) }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.padding(top = 6.dp).size(12.dp).clip(CircleShape).background(categoryColor(item)))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        if (trailing.isNotEmpty()) {
                            Spacer(Modifier.width(8.dp))
                            Text(trailing, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (about != null) {
                        Text(about, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (i < items.lastIndex) HorizontalDivider(Modifier.padding(start = 44.dp))
        }
    }
}
