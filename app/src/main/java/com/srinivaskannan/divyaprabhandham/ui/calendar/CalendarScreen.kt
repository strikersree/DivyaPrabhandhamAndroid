package com.srinivaskannan.divyaprabhandham.ui.calendar

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.srinivaskannan.divyaprabhandham.data.CalendarItem
import com.srinivaskannan.divyaprabhandham.data.CalendarStore
import com.srinivaskannan.divyaprabhandham.data.ObservanceNotes
import com.srinivaskannan.divyaprabhandham.data.TamilCalendarNames
import com.srinivaskannan.divyaprabhandham.data.Ui
import com.srinivaskannan.divyaprabhandham.prefs.AppState
import com.srinivaskannan.divyaprabhandham.prefs.ScriptChoice
import com.srinivaskannan.divyaprabhandham.ui.theme.LocalAppState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The Calendar tab (KAN-55/56, ported from iOS CalendarView.swift): the coming
 * year's Thirunakshatrams, utsavams and Anadhyayana Kaalam, as a list grouped
 * by Tamil month or as a month grid. Tapping an observance tells why the day
 * matters (KAN-60).
 *
 * Dates come from the bundled `calendar.json` (see CalendarData.kt), reckoned
 * for Thanjavur as the Pambu Panchangam reckons them.
 */
@Composable
fun CalendarScreen(onOpenSubscribe: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val appState = LocalAppState.current
    var today by remember { mutableStateOf(CalendarStore.todayIso()) }
    // A phone left on the tab past midnight moves on to the new day.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = CalendarStore.todayIso() }
    LaunchedEffect(Unit) { CalendarStore.load(context) }

    // List or month, remembered on this device.
    val prefs = remember { context.getSharedPreferences("dp.calendar", Context.MODE_PRIVATE) }
    var monthMode by remember { mutableStateOf(prefs.getString("mode", "list") == "month") }
    var detail by remember { mutableStateOf<CalendarItem?>(null) }

    val buttons: @Composable () -> Unit = {
        CalendarHeaderButtons(
            monthMode = monthMode,
            onToggle = {
                monthMode = !monthMode
                prefs.edit().putString("mode", if (monthMode) "month" else "list").apply()
            },
            onSubscribe = onOpenSubscribe,
        )
    }

    Box(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        if (monthMode) {
            CalendarMonthView(today = today, accessory = buttons)
        } else {
            CalendarList(today = today, accessory = buttons, onOpen = { detail = it })
        }
    }

    detail?.let { item -> SignificanceSheet(item, onDismiss = { detail = null }) }
}

/** Switch between list and month, and open the subscribe screen. The month
 *  view puts them beside its own month title, as the list does. */
@Composable
private fun CalendarHeaderButtons(monthMode: Boolean, onToggle: () -> Unit, onSubscribe: () -> Unit) {
    val appState = LocalAppState.current
    val haptics = LocalHapticFeedback.current
    val tint = MaterialTheme.colorScheme.primary
    Row {
        IconButton(onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onToggle() }) {
            Icon(
                if (monthMode) Icons.AutoMirrored.Filled.List else Icons.Filled.CalendarMonth,
                contentDescription = appState.ui(if (monthMode) Ui.CAL_LIST_VIEW else Ui.CAL_MONTH_VIEW),
                tint = tint,
            )
        }
        IconButton(onClick = onSubscribe) {
            Icon(Icons.Filled.EditCalendar, contentDescription = appState.ui(Ui.CALENDAR_SUBSCRIBE), tint = tint)
        }
    }
}

/** "December 2026" with the year in grey, over the Tamil months the
 *  Gregorian month spans. Shared by the list and month views. */
@Composable
internal fun CalendarMonthTitle(month: LocalDate, english: Boolean, modifier: Modifier = Modifier) {
    val span = CalendarStore.tamilSpan(month, english)
    Column(modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                calFormat(month, "MMMM", english),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                calFormat(month, "yyyy", english),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        if (span != null) {
            Text(span, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// MARK: - List

private enum class Filter(val label: Ui) {
    ALL(Ui.CAL_FILTER_ALL), AZHWARS(Ui.CAL_FILTER_AZHWARS),
    ACHARYAS(Ui.CAL_FILTER_ACHARYAS), UTSAVAMS(Ui.CAL_FILTER_UTSAVAMS),
}

private data class MonthGroup(val id: String, val month: String?, val items: List<CalendarItem>)

@Composable
private fun CalendarList(today: String, accessory: @Composable () -> Unit, onOpen: (CalendarItem) -> Unit) {
    val appState = LocalAppState.current
    val english = appState.uiEnglish
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    val file = CalendarStore.file

    // One year ahead. Anything further is better met by subscribing.
    val items = remember(file, today, filter) {
        val horizon = CalendarStore.iso(CalendarStore.date(today).plusDays(365))
        CalendarStore.items(today, horizon).filter {
            when (filter) {
                Filter.ALL -> true
                Filter.AZHWARS -> it.category == CalendarItem.Category.AZHWAR
                Filter.ACHARYAS -> it.category == CalendarItem.Category.ACHARYA
                Filter.UTSAVAMS -> it.category == CalendarItem.Category.UTSAVAM
            }
        }
    }
    // Periods already under way go in a "Now" section of their own, so the
    // month list below reads strictly forward.
    val ongoing = remember(items) { items.filter { it.start < today } }
    // Consecutive items sharing a Tamil month; the same month a year later is
    // a separate group.
    val months = remember(items) {
        val groups = mutableListOf<MonthGroup>()
        for (item in items.filter { it.start >= today }) {
            val last = groups.lastOrNull()
            if (last != null && last.month == item.tamilMonth) groups[groups.lastIndex] = last.copy(items = last.items + item)
            else groups += MonthGroup(item.id, item.tamilMonth, listOf(item))
        }
        groups
    }
    // The day each row stands for in the title: a period under way stands
    // for today, not the day it began.
    val rowDay = remember(ongoing, months) {
        ongoing.associate { it.id to today } + months.flatMap { g -> g.items.map { it.id to it.start } }
    }

    val listState = rememberLazyListState()
    // The title names the month of the first row on screen, as the iOS
    // Calendar's list does; kept when only headers are showing.
    var titleDay by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(listState, rowDay) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.firstNotNullOfOrNull { rowDay[it.key] } }
            .collect { if (it != null) titleDay = it }
    }
    LaunchedEffect(filter) { titleDay = null; listState.scrollToItem(0) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.Top,
        ) {
            CalendarMonthTitle(CalendarStore.date(titleDay ?: today), english, Modifier.weight(1f))
            accessory()
        }

        LazyColumn(
            state = listState,
            // Room at the foot for the Continue Reading pill over every tab.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Chips rather than a segmented control: the Tamil labels are too
            // long to share a phone's width in four equal segments.
            item(key = "filter") {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Filter.entries.forEach { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(appState.ui(f.label), maxLines = 1) },
                        )
                    }
                }
            }
            if (file == null) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                return@LazyColumn
            }
            if (ongoing.isNotEmpty()) {
                item(key = "h-now") { SectionHeader(appState.ui(Ui.CAL_NOW), null) }
                ongoing.forEachIndexed { i, item ->
                    item(key = item.id) { RowCard(item, i == 0, i == ongoing.lastIndex, today, onOpen) }
                }
            }
            for (group in months) {
                item(key = "h-${group.id}") {
                    SectionHeader(
                        group.month?.let { TamilCalendarNames.month(it, english) } ?: "",
                        gregorianSpan(group.items, english),
                    )
                }
                group.items.forEachIndexed { i, item ->
                    item(key = item.id) { RowCard(item, i == 0, i == group.items.lastIndex, today, onOpen) }
                }
            }
            item(key = "note") {
                Text(
                    appState.ui(Ui.CALENDAR_NOTE),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, sub: String?) {
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (sub != null) {
            Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One row of a month's group: the first and last carry the group's rounded
 *  corners, so the rows read as one card, as an inset grouped list does. */
@Composable
private fun RowCard(item: CalendarItem, first: Boolean, last: Boolean, today: String, onOpen: (CalendarItem) -> Unit) {
    val appState = LocalAppState.current
    val english = appState.uiEnglish
    val tamilNames = appState.scriptChoice == ScriptChoice.TAMIL
    val haptics = LocalHapticFeedback.current
    val r = 20.dp
    val shape = RoundedCornerShape(
        topStart = if (first) r else 0.dp, topEnd = if (first) r else 0.dp,
        bottomStart = if (last) r else 0.dp, bottomEnd = if (last) r else 0.dp,
    )
    val accent = MaterialTheme.colorScheme.primary
    val hint = appState.ui(Ui.CAL_ABOUT_HINT)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().clip(shape)
            .clickable(onClickLabel = hint) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpen(item)
            },
    ) {
        Column {
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DateBadge(item.start, item.start == today, english)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(CalendarStore.name(item, tamilNames), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    subtitle(item, appState, english)?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    relativeDay(item, today, appState, english)?.let {
                        Text(it, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = accent)
                    }
                    if (item.approx) ApproxChip(appState)
                }
            }
            if (!last) HorizontalDivider(Modifier.padding(start = 72.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        }
    }
}

/** Day of the month over the weekday, like a page torn from a daily
 *  calendar. A period shows its first day. */
@Composable
private fun DateBadge(day: String, isToday: Boolean, english: Boolean) {
    val date = CalendarStore.date(day)
    val accent = MaterialTheme.colorScheme.primary
    Column(
        Modifier.size(46.dp).clip(RoundedCornerShape(10.dp))
            .background(if (isToday) accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        Text(calFormat(date, "d", english), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = color)
        Text(calFormat(date, "EEE", english).uppercase(), style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
    }
}

@Composable
private fun ApproxChip(appState: AppState) {
    Text(
        appState.ui(Ui.CAL_APPROX),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** "Kettai · Margazhi 21" for a Thirunakshatram: the star, then the Tamil
 *  date, which is how the day is known. A period shows its span. */
private fun subtitle(item: CalendarItem, appState: AppState, english: Boolean): String? {
    val e = item.event
    if (e != null) {
        val parts = mutableListOf<String>()
        if (item.category != CalendarItem.Category.UTSAVAM) e.star?.let { parts += TamilCalendarNames.star(it, english) }
        if (item.tamilMonth != null && item.tamilDay != null) parts += "${TamilCalendarNames.month(item.tamilMonth, english)} ${item.tamilDay}"
        if (e.group == "adhyayana") parts += appState.ui(Ui.ADHYAYANA_UTSAVAM)
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }
    val p = item.period ?: return null
    val s = p.start ?: return null
    val en = p.end ?: return null
    return "${calFormat(CalendarStore.date(s), "d MMM", english)} – ${calFormat(CalendarStore.date(en), "d MMM", english)}"
}

/** "Today", "Tomorrow", or for a period under way, "until 9 Dec". */
private fun relativeDay(item: CalendarItem, today: String, appState: AppState, english: Boolean): String? = when {
    item.start < today -> appState.ui(Ui.CAL_UNTIL).format(calFormat(CalendarStore.date(item.end), "d MMM", english))
    item.start == today -> appState.ui(Ui.CAL_TODAY)
    item.start == CalendarStore.dayAfter(today) -> appState.ui(Ui.CAL_TOMORROW)
    else -> null
}

private fun gregorianSpan(items: List<CalendarItem>, english: Boolean): String? {
    val first = items.firstOrNull()?.let { CalendarStore.date(it.start) } ?: return null
    val last = items.lastOrNull()?.let { CalendarStore.date(it.start) } ?: return null
    val a = calFormat(first, "MMM yyyy", english)
    val b = calFormat(last, "MMM yyyy", english)
    return if (a == b) a else "${calFormat(first, "MMM", english)} – $b"
}

internal fun calFormat(date: LocalDate, pattern: String, english: Boolean): String =
    DateTimeFormatter.ofPattern(pattern, if (english) Locale.forLanguageTag("en-IN") else Locale.forLanguageTag("ta-IN"))
        .format(date)

// MARK: - Significance (KAN-60)

internal val AcharyaColor = Color(0xFF5856D6)
internal val UtsavamColor = Color(0xFF34C759)
internal val PeriodColor = Color(0.86f, 0.66f, 0.20f)

@Composable
internal fun categoryColor(item: CalendarItem): Color = when {
    item.isPeriod -> PeriodColor
    item.category == CalendarItem.Category.AZHWAR -> MaterialTheme.colorScheme.primary
    item.category == CalendarItem.Category.ACHARYA -> AcharyaColor
    else -> UtsavamColor
}

/** "Thirunakshatram", "Utsavam", "Adhyayana Utsavam", or for Anadhyayana
 *  Kaalam, what the period is. */
internal fun kindLabel(item: CalendarItem, appState: AppState): String = when {
    item.isPeriod -> appState.ui(Ui.ANADHYAYANA_LABEL)
    item.category != CalendarItem.Category.UTSAVAM -> appState.ui(Ui.THIRUNAKSHATRAM_LABEL)
    item.event?.group == "adhyayana" -> appState.ui(Ui.ADHYAYANA_UTSAVAM)
    else -> appState.ui(Ui.UTSAVAM_LABEL)
}

/** Why the day matters, over the same name, date and star the row shows.
 *  Swipe down or Done to dismiss. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SignificanceSheet(item: CalendarItem, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val appState = LocalAppState.current
    val english = appState.uiEnglish
    val tamilNames = appState.scriptChoice == ScriptChoice.TAMIL
    val color = categoryColor(item)
    val about = remember(item.dataId, english) { ObservanceNotes.about(context, item.dataId, english) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(8.dp))
                Text(kindLabel(item, appState), style = MaterialTheme.typography.titleSmall, color = color, modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(appState.ui(Ui.DONE)) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(CalendarStore.name(item, tamilNames), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(fullDate(item, english), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                subtitle(item, appState, english)?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (item.approx) Box(Modifier.padding(top = 2.dp)) { ApproxChip(appState) }
            }
            if (about != null) {
                HorizontalDivider()
                Text(about, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** "Sunday, 20 December 2026", or a period's first and last days. */
private fun fullDate(item: CalendarItem, english: Boolean): String {
    val s = CalendarStore.date(item.start)
    if (item.start == item.end) return calFormat(s, "EEEE, d MMMM yyyy", english)
    return "${calFormat(s, "d MMMM", english)} – ${calFormat(CalendarStore.date(item.end), "d MMMM yyyy", english)}"
}
