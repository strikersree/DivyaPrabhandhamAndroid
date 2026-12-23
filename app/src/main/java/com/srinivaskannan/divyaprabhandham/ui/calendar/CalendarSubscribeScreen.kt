package com.srinivaskannan.divyaprabhandham.ui.calendar

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.srinivaskannan.divyaprabhandham.data.Ui
import com.srinivaskannan.divyaprabhandham.ui.components.BackButton
import com.srinivaskannan.divyaprabhandham.ui.components.ListRow
import com.srinivaskannan.divyaprabhandham.ui.theme.LocalAppState
import kotlinx.coroutines.delay

/**
 * The three calendar subscriptions the website serves (KAN-17), offered in
 * the app (KAN-15; iOS CalendarSubscribeView). Subscribing hands the feed to
 * the person's calendar, which then fetches new and corrected dates by
 * itself, so the app keeps no calendar data of its own here.
 *
 * Google Calendar through its add-by-URL link (the usual calendar on
 * Android), and the plain https address to copy into any other calendar app.
 */
private enum class Feed(val path: String, val title: Ui, val sub: Ui) {
    AZHWARS("azhwars", Ui.FEED_AZHWARS, Ui.FEED_AZHWARS_SUB),
    ACHARYAS("acharyas", Ui.FEED_ACHARYAS, Ui.FEED_ACHARYAS_SUB),
    FESTIVALS("festivals", Ui.FEED_FESTIVALS, Ui.FEED_FESTIVALS_SUB);

    val https get() = "https://$HOST/calendar/$path.ics"
    val webcal get() = "webcal://$HOST/calendar/$path.ics"
    val google get() = "https://calendar.google.com/calendar/r?cid=${Uri.encode(webcal)}"

    companion object {
        /** Always the production host. */
        const val HOST = "www.prabhandham.in"
    }
}

/** Opens Google's add-by-URL page in the browser. Left to Android, the Google
 *  Calendar app takes the link, opens on the month and offers nothing. */
private fun openInBrowser(context: Context, url: String) {
    val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE)
    val browser = context.packageManager.resolveActivity(web, PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo?.packageName?.takeIf { it != "android" }
    val open = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(Intent(open).setPackage(browser)) }
        .recoverCatching { context.startActivity(open) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarSubscribeScreen(onBack: () -> Unit) {
    val appState = LocalAppState.current
    val context = LocalContext.current
    var copied by remember { mutableStateOf<Feed?>(null) }
    LaunchedEffect(copied) {
        if (copied != null) { delay(2000); copied = null }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(appState.ui(Ui.CALENDAR)) }, navigationIcon = { BackButton(onBack) })
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Text(
                    appState.ui(Ui.CALENDAR_SUB),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            Feed.entries.forEach { feed ->
                item(key = feed.path) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(appState.ui(feed.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(appState.ui(feed.sub), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))) {
                            Column {
                                ListRow(
                                    title = "Google Calendar",
                                    leading = Icons.Filled.Event,
                                    showChevron = false,
                                    onClick = { openInBrowser(context, feed.google) },
                                )
                                HorizontalDivider(Modifier.padding(start = 58.dp))
                                ListRow(
                                    title = appState.ui(if (copied == feed) Ui.LINK_COPIED else Ui.COPY_LINK),
                                    subtitle = feed.https,
                                    leading = if (copied == feed) Icons.Filled.Check else Icons.Filled.Link,
                                    showChevron = false,
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText(appState.ui(feed.title), feed.https))
                                        copied = feed
                                    },
                                )
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "${appState.ui(Ui.CALENDAR_NOTE)} ${appState.ui(Ui.CALENDAR_GOOGLE_NOTE)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}
