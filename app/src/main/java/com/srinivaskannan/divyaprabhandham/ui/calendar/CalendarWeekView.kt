package com.srinivaskannan.divyaprabhandham.ui.calendar

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.srinivaskannan.divyaprabhandham.data.CalendarItem
import com.srinivaskannan.divyaprabhandham.data.CalendarPrefs
import com.srinivaskannan.divyaprabhandham.data.CalendarStore
import com.srinivaskannan.divyaprabhandham.data.MoonPhase
import com.srinivaskannan.divyaprabhandham.data.PanchangamNames
import com.srinivaskannan.divyaprabhandham.data.SunPlace
import com.srinivaskannan.divyaprabhandham.data.TamilCalendarNames
import com.srinivaskannan.divyaprabhandham.data.Ui
import com.srinivaskannan.divyaprabhandham.prefs.ScriptChoice
import com.srinivaskannan.divyaprabhandham.ui.theme.LocalAppState
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * The Calendar tab's week view (KAN-75, ported from iOS CalendarWeekView.swift
 * for KAN-73), in place of the list of upcoming days: the seven days of a
 * week, each with its Tamil date, star, tithi and moon, and what it observes.
 * Swipe sideways for the next or previous week; tap a day for its details in
 * a sheet.
 */
@Composable
internal fun CalendarWeekView(today: String, accessory: @Composable () -> Unit) {
    val appState = LocalAppState.current
    val english = appState.uiEnglish
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val firstDay = remember { WeekFields.of(Locale.getDefault()).firstDayOfWeek }
    // Half a year back, a year ahead.
    val back = 26
    val pager = rememberPagerState(initialPage = back) { back + 53 }
    var openDay by remember { mutableStateOf<String?>(null) }

    fun days(page: Int): List<String> {
        val t = CalendarStore.date(today)
        val lead = ((t.dayOfWeek.value - firstDay.value) + 7) % 7
        val start = t.minusDays(lead.toLong()).plusWeeks((page - back).toLong())
        return (0 until 7).map { CalendarStore.iso(start.plusDays(it.toLong())) }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        // The month of the week's middle day, as Calendar titles a week, over
        // the week's dates and the Tamil months they fall in.
        val shown = days(pager.currentPage)
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 6.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                CalendarMonthTitle(CalendarStore.date(shown[3]), english, Modifier.weight(1f), showSpan = false)
                accessory()
            }
            // Tall enough for the Today pill, so the header doesn't jump when it comes and goes.
            Row(Modifier.heightIn(min = 34.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    weekSpan(shown, english),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                // Back to this week, once swiped away from it.
                if (pager.currentPage != back) {
                    Text(
                        appState.ui(Ui.CAL_TODAY),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 8.dp, end = 12.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                scope.launch { pager.animateScrollToPage(back) }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.Top) { page ->
            val week = days(page)
            val items = remember(CalendarStore.file, CalendarPrefs.version, week.first()) {
                CalendarStore.items(week.first(), week.last())
            }
            LazyColumn(
                // Room at the foot for the Continue Reading pill over every tab.
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (CalendarStore.file == null) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    }
                    return@LazyColumn
                }
                week.forEachIndexed { i, day ->
                    item(key = day) {
                        DayRow(
                            day, items.filter { it.start <= day && day <= it.end && !it.dayOnly },
                            today, first = i == 0, last = i == 6,
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            openDay = day
                        }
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

    openDay?.let { CalendarDaySheet(it, onDismiss = { openDay = null }) }
}

/** "14 – 20 Dec · Karthigai – Margazhi". */
private fun weekSpan(days: List<String>, english: Boolean): String {
    val dates = weekRange(LocalDate.parse(days[0]), LocalDate.parse(days[6]), english)
    val a = CalendarStore.tamilDate(days[0])?.first ?: return dates
    val b = CalendarStore.tamilDate(days[6])?.first ?: return dates
    val months = if (a == b) TamilCalendarNames.month(a, english)
    else "${TamilCalendarNames.month(a, english)} – ${TamilCalendarNames.month(b, english)}"
    return "$dates · $months"
}

/** One day: date badge with the moon under it, then the Tamil date, star and
 *  tithi, then what the day observes. The rows of a week read as one card. */
@Composable
private fun DayRow(day: String, items: List<CalendarItem>, today: String, first: Boolean, last: Boolean, onOpen: () -> Unit) {
    val appState = LocalAppState.current
    val english = appState.uiEnglish
    val tamilNames = appState.scriptChoice == ScriptChoice.TAMIL
    val r = 20.dp
    val shape = RoundedCornerShape(
        topStart = if (first) r else 0.dp, topEnd = if (first) r else 0.dp,
        bottomStart = if (last) r else 0.dp, bottomEnd = if (last) r else 0.dp,
    )
    val elongation = remember(day, CalendarStore.panchangam) { MoonPhase.elongation(day) }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().clip(shape).clickable(onClickLabel = appState.ui(Ui.CAL_ABOUT_HINT), onClick = onOpen),
    ) {
        Column {
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 10.dp).semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DateBadge(day, day == today, english)
                    if (elongation != null) MoonGlyph(elongation, 16.dp)
                }
                Column(Modifier.weight(1f).heightIn(min = 46.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    dayLine(day, english, appState)?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    items.forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CalendarStyle.Dot(if (item.isPeriod) null else item.category, 8.dp)
                            Text(CalendarStore.name(item, tamilNames), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                Icon(
                    Icons.Filled.ChevronRight, contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(top = 12.dp).size(20.dp),
                )
            }
            if (!last) HorizontalDivider(Modifier.padding(start = 74.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        }
    }
}

/** "Margazhi 21 · Kettai · Krishna Trayodasi": the Tamil date, the star at
 *  sunrise and, where the update covers the day, the tithi at sunrise. */
private fun dayLine(day: String, english: Boolean, appState: com.srinivaskannan.divyaprabhandham.prefs.AppState): String? {
    val parts = mutableListOf<String>()
    CalendarStore.tamilDate(day)?.let { parts += "${TamilCalendarNames.month(it.first, english)} ${it.second}" }
    CalendarStore.sunriseStar(day)?.let { parts += TamilCalendarNames.star(it, english) }
    CalendarStore.panchangamDay(day)?.tithi?.firstOrNull()?.let { first ->
        var t = PanchangamNames.tithi(first.n, english)
        if (first.p != null) t = "${appState.ui(if (first.p == "s") Ui.PAKSHA_SHUKLA else Ui.PAKSHA_KRISHNA)} $t"
        parts += t
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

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

/** A day's details in a sheet, with Calendar settings on top of it when the
 *  sunrise place is tapped. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CalendarDaySheet(day: String, onDismiss: () -> Unit) {
    val appState = LocalAppState.current
    var options by remember { mutableStateOf(false) }
    // Opened in full, so the day's observances aren't left below the fold.
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp).navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(appState.ui(Ui.DONE)) }
            }
            CalendarDayDetail(day, openSettings = { options = true })
        }
    }
    if (options) CalendarOptionsSheet(onDismiss = { options = false })
}

/**
 * Calendar settings (KAN-75, from iOS CalendarOptionsView.swift): where sunrise
 * and sunset are for, and which kinds of day the Calendar marks. Groups the
 * update turns on by default come first; the rest wait to be switched on, so
 * the calendar stays uncrowded.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CalendarOptionsSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val appState = LocalAppState.current
    val haptics = LocalHapticFeedback.current
    val useMyLocation = rememberUseMyLocation()
    val groupDefaults = CalendarStore.panchangam?.groups ?: emptyMap()
    // A group the data doesn't carry is left out, so a reviewer's change to
    // the spreadsheet can't leave a switch that does nothing.
    fun present(g: Group) = g.id in CalendarPrefs.builtIn || groupDefaults[g.id] != null
    fun onByDefault(g: Group) = g.id in CalendarPrefs.builtIn || groupDefaults[g.id] == true

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp).navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(appState.ui(Ui.CALENDAR_OPTIONS), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(appState.ui(Ui.DONE)) }
            }

            SectionTitle(appState.ui(Ui.SUN_HEADER))
            Card {
                ChoiceRow(appState.ui(Ui.SUN_THANJAVUR), SunPlace.choice != SunPlace.Choice.HERE) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    SunPlace.useThanjavur(context)
                }
                HorizontalDivider(Modifier.padding(start = 16.dp))
                ChoiceRow(
                    SunPlace.here?.name?.let { "${appState.ui(Ui.SUN_MY_LOCATION)} · $it" } ?: appState.ui(Ui.SUN_MY_LOCATION),
                    SunPlace.choice == SunPlace.Choice.HERE,
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    useMyLocation()
                }
                if (SunPlace.choice == SunPlace.Choice.HERE) {
                    HorizontalDivider(Modifier.padding(start = 16.dp))
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        when (SunPlace.status) {
                            SunPlace.Status.LOCATING -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text(appState.ui(Ui.SUN_LOCATING), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            SunPlace.Status.DENIED -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(appState.ui(Ui.SUN_DENIED), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                TextButton(onClick = {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }) { Text(appState.ui(Ui.OPEN_SETTINGS)) }
                            }
                            SunPlace.Status.FAILED ->
                                Text(appState.ui(Ui.SUN_FAILED), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            SunPlace.Status.IDLE ->
                                TextButton(onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); useMyLocation() }) {
                                    Text(appState.ui(Ui.SUN_UPDATE_LOCATION))
                                }
                        }
                    }
                }
            }
            Footer(appState.ui(Ui.SUN_FOOTER))

            SectionTitle(appState.ui(Ui.SHOW_ON_CALENDAR))
            Card { Toggles(groups.filter { present(it) && onByDefault(it) }, groupDefaults) }

            SectionTitle(appState.ui(Ui.SHOW_IF_YOU_LIKE))
            Card { Toggles(groups.filter { present(it) && !onByDefault(it) }, groupDefaults) }
            Footer(appState.ui(Ui.SHOW_FOOTER))
        }
    }
}

private data class Group(val id: String, val title: Ui, val sub: Ui? = null)

/** Every switch, in the order shown. */
private val groups = listOf(
    Group("festival", Ui.GROUP_FESTIVAL),
    Group("utsavam", Ui.GROUP_UTSAVAM),
    Group("ekadasi", Ui.GROUP_EKADASI),
    Group("moon", Ui.GROUP_MOON),
    Group("vratham", Ui.GROUP_VRATHAM, Ui.GROUP_VRATHAM_SUB),
    Group("azhwar", Ui.GROUP_AZHWAR),
    Group("acharya", Ui.GROUP_ACHARYA),
    Group("month", Ui.GROUP_MONTH),
    Group("festivalMore", Ui.GROUP_FESTIVAL_MORE, Ui.GROUP_FESTIVAL_MORE_SUB),
    Group("vrathamMore", Ui.GROUP_VRATHAM_MORE, Ui.GROUP_VRATHAM_MORE_SUB),
    Group("thirunakshatramMore", Ui.GROUP_THIRUNAKSHATRAM_MORE, Ui.GROUP_THIRUNAKSHATRAM_MORE_SUB),
    Group("temple", Ui.GROUP_TEMPLE, Ui.GROUP_TEMPLE_SUB),
    Group("muhurtham", Ui.GROUP_MUHURTHAM, Ui.GROUP_MUHURTHAM_SUB),
)

@Composable
private fun Toggles(list: List<Group>, groupDefaults: Map<String, Boolean>) {
    val context = LocalContext.current
    val appState = LocalAppState.current
    list.forEachIndexed { i, g ->
        val on = CalendarPrefs.isOn(g.id, groupDefaults)
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Switch) { CalendarPrefs.set(context, g.id, !on) }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(appState.ui(g.title), style = MaterialTheme.typography.bodyLarge)
                g.sub?.let { Text(appState.ui(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = on, onCheckedChange = null)
        }
        if (i < list.lastIndex) HorizontalDivider(Modifier.padding(start = 16.dp))
    }
}

@Composable
private fun ChoiceRow(title: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 32.dp, end = 24.dp, top = 18.dp, bottom = 6.dp),
    )
}

@Composable
private fun Footer(text: String) {
    Text(
        text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 32.dp, end = 24.dp, top = 6.dp),
    )
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) { content() }
}
