package com.srinivaskannan.divyaprabhandham.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.srinivaskannan.divyaprabhandham.data.CalendarStore
import com.srinivaskannan.divyaprabhandham.data.Ui
import com.srinivaskannan.divyaprabhandham.prefs.BuiltInCollections
import com.srinivaskannan.divyaprabhandham.ui.calendar.PeriodColor
import com.srinivaskannan.divyaprabhandham.ui.calendar.calFormat
import com.srinivaskannan.divyaprabhandham.ui.theme.LocalAppState

/**
 * A quiet banner on Home while Anadhyayana Kaalam is on (KAN-16, ported from
 * iOS AnadhyayanaBanner): from the day after Thirukarthigai Deepam until the
 * Adhyayana Utsavam begins, the Prabandham itself is not recited, only the
 * thaniyans. Tapping it opens Podhu Thaniyangal, which holds every work's
 * thaniyans in order, so they can be read straight through.
 *
 * The dates come from the bundled calendar (CalendarStore), the same ones the
 * Calendar tab and the website's feeds show. Renders nothing outside the
 * period. Home loads the calendar; the banner appears once it is in.
 */
@Composable
fun AnadhyayanaBanner(onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val appState = LocalAppState.current
    val period = CalendarStore.period(CalendarStore.todayIso()) ?: return
    val collection = appState.collection(BuiltInCollections.PODHU_THANIYANGAL_ID) ?: return
    val english = appState.uiEnglish
    // "until 9 Dec · Podhu Thaniyangal".
    val until = period.end?.let {
        appState.ui(Ui.CAL_UNTIL).format(calFormat(CalendarStore.date(it), "d MMM", english))
    }
    val detail = listOfNotNull(until, collection.displayName(appState.scriptChoice)).joinToString(" · ")

    Surface(
        onClick = { onOpen(collection.id) },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The month view's colour for the period, so the two read as one.
            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = PeriodColor, modifier = Modifier.width(28.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(appState.ui(Ui.ANADHYAYANA_BANNER), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
