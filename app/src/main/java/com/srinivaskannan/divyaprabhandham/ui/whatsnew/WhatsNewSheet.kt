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
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Spellcheck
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
 * next release with something new to tell. Mirrors iOS's WhatsNewView.
 */
object WhatsNew {
    const val VERSION = "2.1"

    class Feature(
        val icon: ImageVector,
        val title: Pair<String, String>,
        val detail: Pair<String, String>,
    )

    /** Tamil first, English second, as in UiText. */
    val features = listOf(
        Feature(
            Icons.Filled.CalendarMonth,
            "நாட்காட்டியில் பஞ்சாங்கம்" to "Panchangam in the Calendar",
            "2027 ஏப்ரல் 14 வரை ஒவ்வொரு நாளுக்கும் திதி, நட்சத்திரம், யோகம், விசேஷங்கள். புதிய வாரப் பார்வையில் தமிழ்த் தேதியும் நிலவின் வடிவமும். ஒரு நாளைத் தொட்டு விவரங்களைப் பாருங்கள்." to
                "Tithi, star, yogam and observances for each day until 14 April 2027. The new week view shows the Tamil date and the moon's shape. Tap a day for its details.",
        ),
        Feature(
            Icons.Filled.WbTwilight,
            "சூரிய உதயம், அஸ்தமனம்" to "Sunrise and sunset",
            "உங்கள் ஊருக்கோ தஞ்சாவூருக்கோ, ஒவ்வொரு நாளின் விவரங்களிலும். இடத்தை நாட்காட்டி அமைப்புகளில் மாற்றலாம்." to
                "For your town or for Thanjavur, in each day's details. Change the place in Calendar settings.",
        ),
        Feature(
            Icons.Filled.NotificationsActive,
            "விடியற்காலை அறிவிப்பு" to "A notification at dawn",
            "சூரிய உதயத்துக்குச் சுமார் அரை மணி நேரம் முன், அன்றைய பஞ்சாங்கம் அறிவிப்பாக வரும். தொட்டால் அந்த நாள் திறக்கும். அமைப்புகளில் நிறுத்தலாம்." to
                "About half an hour before sunrise, the day's panchangam arrives as a notification. Tap it to open the day. You can switch it off in Settings.",
        ),
        Feature(
            Icons.Filled.AutoStories,
            "வாசிப்புடன் தொடர்" to "Follow your reading",
            "நீங்கள் படிக்கும் பாசுரம், நகர்த்தும்போது ஒளிர்ந்து காட்டப்படும். அமைப்புகளில் நிறுத்தலாம்." to
                "The pasuram you are reading is highlighted as you scroll. You can switch it off in Settings.",
        ),
        Feature(
            Icons.Filled.Spellcheck,
            "பாசுரத் திருத்தங்கள்" to "Corrected text",
            "திருப்பாவை, திருவாய்மொழி உட்படப் பாசுரங்களில் சுமார் 70 எழுத்துத் திருத்தங்கள். பிழைகளைத் தெரிவித்த அனைவருக்கும் நன்றி." to
                "About 70 corrections to the pasurams, including Thiruppavai and Thiruvaimozhi. Thank you to everyone who wrote to us.",
        ),
    )

    /** Told only once Play has bundles to sell (KAN-103), since Settings shows
     *  nothing before then. */
    val bundles = Feature(
        Icons.Filled.Layers,
        "விளம்பரமில்லாத் தொகுப்புகள்" to "Ad-free bundles",
        "ஒரே வாங்குதலில் இந்தச் செயலியிலும் எங்கள் மற்ற செயலிகளிலும் விளம்பரங்கள் நீங்கும். அமைப்புகளில் காணலாம்." to
            "One purchase removes the ads here and in our other apps too. Find them in Settings.",
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsNewSheet(bundlesOnSale: Boolean, onDismiss: () -> Unit) {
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
            (WhatsNew.features + listOfNotNull(WhatsNew.bundles.takeIf { bundlesOnSale })).forEach { feature ->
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
