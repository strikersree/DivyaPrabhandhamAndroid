package com.srinivaskannan.divyaprabhandham.ui.whatsnew

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.TempleHindu
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.srinivaskannan.divyaprabhandham.ui.theme.LocalAppState
import kotlinx.coroutines.launch

/**
 * What's New (KAN-67): the features a release brings, shown once as a sheet
 * the first time the app opens after updating to it. A fresh install never
 * sees it — finishing onboarding marks it seen ([AppState.completeOnboarding]).
 *
 * [VERSION] names the content, not the build, so a bug-fix release with the
 * same list does not show it again. Raise it, and rewrite [features], for the
 * next release with something new to tell. Mirrors iOS's WhatsNewView, less
 * the new Search, which Android already covers with Ask.
 */
object WhatsNew {
    const val VERSION = "2.0"

    class Feature(
        val icon: ImageVector,
        val title: Pair<String, String>,
        val detail: Pair<String, String>,
    )

    /** Tamil first, English second, as in UiText. */
    val features = listOf(
        Feature(
            Icons.Filled.WbTwilight,
            "மார்கழி காலைகள்" to "Margazhi mornings",
            "மார்கழியின் ஒவ்வொரு நாளும் காலை 6 மணிக்கு அன்றைய திருப்பாவைப் பாசுரம் அறிவிப்பாக வரும். தொட்டால் படிக்கலாம்." to
                "At 6 AM on each day of Margazhi, the day's Thiruppavai pasuram arrives as a notification. Tap it to read.",
        ),
        Feature(
            Icons.Filled.CalendarMonth,
            "புதிய நாட்காட்டி" to "New Calendar tab",
            "ஆழ்வார், ஆசார்யர் திருநக்ஷத்திரங்கள், உற்சவங்கள், அனத்யயன காலம் — பட்டியலாகவோ தமிழ்த் தேதிகளுடன் மாதமாகவோ. ஒரு நாளைத் தொட்டு அதன் சிறப்பை அறியுங்கள்; Google Calendar-இலும் சேர்க்கலாம்." to
                "Thirunakshatrams of the Azhwars and Acharyas, festivals and Anadhyayana Kaalam, as a list or a month with Tamil dates. Tap a day to learn its significance, or add them to Google Calendar.",
        ),
        Feature(
            Icons.Filled.AutoStories,
            "அனத்யயன காலம்" to "Anadhyayana Kaalam",
            "அனத்யயன காலத்தில், முகப்பில் உள்ள பட்டை பொதுத் தனியன்களைத் திறக்கும்." to
                "During Anadhyayana Kaalam, a banner on Home opens Podhu Thaniyangal.",
        ),
        Feature(
            Icons.Filled.TempleHindu,
            "முகப்பில் திவ்ய தேசங்கள்" to "Divya Desams on Home",
            "திவ்ய தேசங்கள் இப்போது முகப்பில் ஓர் அட்டையாக; கீழ்ப் பட்டியில் அதன் இடத்தை நாட்காட்டி பெறுகிறது." to
                "Divya Desams now open from a card on Home, making room for the Calendar in the bottom bar.",
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsNewSheet(onDismiss: () -> Unit) {
    val appState = LocalAppState.current
    val english = appState.uiEnglish
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 28.dp, end = 28.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                text = if (english) "What's new in this version" else "இந்தப் பதிப்பில் புதியவை",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .semantics { heading() },
            )
            WhatsNew.features.forEach { feature ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = feature.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (english) feature.title.second else feature.title.first,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (english) feature.detail.second else feature.detail.first,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Button(
                onClick = {
                    scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                Text(if (english) "Continue" else "தொடர்க", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
