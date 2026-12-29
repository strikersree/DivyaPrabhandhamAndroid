package com.srinivaskannan.divyaprabhandham.ui.calendar

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.srinivaskannan.divyaprabhandham.data.CalendarStore
import com.srinivaskannan.divyaprabhandham.data.SunPlace
import com.srinivaskannan.divyaprabhandham.data.Ui
import com.srinivaskannan.divyaprabhandham.ui.theme.LocalAppState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The Calendar tab (KAN-55/56, KAN-75, ported from iOS CalendarView.swift): a
 * week view or a month view of the Thirunakshatrams, utsavams, Anadhyayana
 * Kaalam and, from the Pambu Panchangam update, festivals, Ekadasis, the full
 * and new moons and vrathams, with each day's sunrise, sunset, tithi, moon,
 * star and yogam.
 *
 * Dates come from the bundled `calendar.json` and `panchangam.json` (see
 * CalendarData.kt and Panchangam.kt), reckoned for Thanjavur as the Pambu
 * Panchangam reckons them. The week view replaced the list of upcoming days;
 * Calendar settings choose the sunrise place and which kinds of day are marked.
 */
@Composable
fun CalendarScreen(
    onOpenSubscribe: () -> Unit,
    modifier: Modifier = Modifier,
    /** A day to show over the Calendar, from the dawn notification (KAN-105). */
    openDay: String? = null,
    onDayClosed: () -> Unit = {},
) {
    val context = LocalContext.current
    var today by remember { mutableStateOf(CalendarStore.todayIso()) }
    // A phone left on the tab past midnight moves on to the new day.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = CalendarStore.todayIso() }
    LaunchedEffect(Unit) {
        SunPlace.load(context)
        CalendarStore.load(context)
        // They chose their own location but no fix was had last time: try
        // again now, quietly, if the permission is still there.
        if (SunPlace.choice == SunPlace.Choice.HERE && SunPlace.here == null && SunPlace.hasPermission(context)) {
            SunPlace.locate(context)
        }
    }

    // Week or month, remembered on this device. The old list view ("list")
    // opens as the week view that replaced it.
    val prefs = remember { context.getSharedPreferences("dp.calendar", Context.MODE_PRIVATE) }
    var monthMode by remember { mutableStateOf(prefs.getString("mode", "week") == "month") }
    var options by remember { mutableStateOf(false) }

    val buttons: @Composable () -> Unit = {
        CalendarHeaderButtons(
            monthMode = monthMode,
            onToggle = {
                monthMode = !monthMode
                prefs.edit().putString("mode", if (monthMode) "month" else "week").apply()
            },
            onOptions = { options = true },
            onSubscribe = onOpenSubscribe,
        )
    }

    // The week view sits on the grouped background, status bar included.
    val ground = if (monthMode) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLow
    Box(modifier.fillMaxSize().background(ground).windowInsetsPadding(WindowInsets.statusBars)) {
        if (monthMode) {
            CalendarMonthView(today = today, openSettings = { options = true }, accessory = buttons)
        } else {
            CalendarWeekView(today = today, accessory = buttons)
        }
    }

    if (options) CalendarOptionsSheet(onDismiss = { options = false })

    // Once the data is in, and only for a day it covers: the link can come from outside.
    // After an update What's New goes first, so the two sheets never stack.
    val coverage = CalendarStore.coverage
    if (openDay != null && coverage != null && !LocalAppState.current.whatsNewDue) {
        val known = runCatching { CalendarStore.iso(CalendarStore.date(openDay)) }.getOrNull()
            ?.takeIf { it >= coverage.first && it <= coverage.second }
        if (known != null) CalendarDaySheet(known, onDismiss = onDayClosed) else LaunchedEffect(openDay) { onDayClosed() }
    }
}

/** Switch between week and month, open Calendar settings, and open the
 *  subscribe screen, beside the month title. */
@Composable
private fun CalendarHeaderButtons(monthMode: Boolean, onToggle: () -> Unit, onOptions: () -> Unit, onSubscribe: () -> Unit) {
    val appState = LocalAppState.current
    val haptics = LocalHapticFeedback.current
    val tint = MaterialTheme.colorScheme.primary
    Row {
        IconButton(onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onToggle() }) {
            Icon(
                if (monthMode) Icons.Filled.ViewWeek else Icons.Filled.CalendarMonth,
                contentDescription = appState.ui(if (monthMode) Ui.CALENDAR_WEEK_VIEW else Ui.CAL_MONTH_VIEW),
                tint = tint,
            )
        }
        IconButton(onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onOptions() }) {
            Icon(Icons.Filled.Tune, contentDescription = appState.ui(Ui.CALENDAR_OPTIONS), tint = tint)
        }
        IconButton(onClick = onSubscribe) {
            Icon(Icons.Filled.EditCalendar, contentDescription = appState.ui(Ui.CALENDAR_SUBSCRIBE), tint = tint)
        }
    }
}

/** "December 2026" with the year in grey, over the Tamil months the
 *  Gregorian month spans. Shared by the week and month views; the week view
 *  puts its own line of dates and months under it instead. */
@Composable
internal fun CalendarMonthTitle(month: LocalDate, english: Boolean, modifier: Modifier = Modifier, showSpan: Boolean = true) {
    val span = if (showSpan) CalendarStore.tamilSpan(month, english) else null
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

internal fun calFormat(date: LocalDate, pattern: String, english: Boolean): String =
    DateTimeFormatter.ofPattern(pattern, if (english) Locale.forLanguageTag("en-IN") else Locale.forLanguageTag("ta-IN"))
        .format(date)

// Colours shared with the month view and the Home banner

internal val AcharyaColor = Color(0xFF5856D6)
internal val UtsavamColor = Color(0xFF34C759)
internal val PeriodColor = Color(0.86f, 0.66f, 0.20f)

