package com.srinivaskannan.divyaprabhandham.ui.settings

import androidx.core.app.NotificationManagerCompat
import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.srinivaskannan.divyaprabhandham.ads.AdBanner
import com.srinivaskannan.divyaprabhandham.ads.AdConfig
import com.srinivaskannan.divyaprabhandham.ads.AdFreeOfferDialog
import com.srinivaskannan.divyaprabhandham.ads.TipJarBundleSheet
import com.srinivaskannan.divyaprabhandham.billing.TipJar
import com.srinivaskannan.divyaprabhandham.data.Division
import com.srinivaskannan.divyaprabhandham.data.TamilProsody
import com.srinivaskannan.divyaprabhandham.data.Ui
import com.srinivaskannan.divyaprabhandham.media.LocalAmazonRemote
import com.srinivaskannan.divyaprabhandham.notify.ReminderScheduler
import com.srinivaskannan.divyaprabhandham.prefs.AccentChoice
import com.srinivaskannan.divyaprabhandham.prefs.AppState
import com.srinivaskannan.divyaprabhandham.prefs.AppearanceChoice
import com.srinivaskannan.divyaprabhandham.prefs.FontChoice
import com.srinivaskannan.divyaprabhandham.prefs.ReminderTime
import com.srinivaskannan.divyaprabhandham.prefs.ScriptChoice
import com.srinivaskannan.divyaprabhandham.prefs.UiLanguage
import com.srinivaskannan.divyaprabhandham.prefs.WidgetAayiram
import com.srinivaskannan.divyaprabhandham.suite.BundleText
import com.srinivaskannan.divyaprabhandham.suite.SuiteBundle
import com.srinivaskannan.divyaprabhandham.suite.addToWhatIsOwned
import com.srinivaskannan.divyaprabhandham.suite.fromPrice
import com.srinivaskannan.divyaprabhandham.sync.GoogleSyncManager
import com.srinivaskannan.divyaprabhandham.sync.SyncStatus
import com.srinivaskannan.divyaprabhandham.ui.components.BackButton
import com.srinivaskannan.divyaprabhandham.ui.components.GroupFooter
import com.srinivaskannan.divyaprabhandham.ui.components.GroupHeader
import com.srinivaskannan.divyaprabhandham.ui.components.ListRow
import com.srinivaskannan.divyaprabhandham.ui.components.PlayerAccessDialog
import com.srinivaskannan.divyaprabhandham.ui.theme.LocalAppState
import com.srinivaskannan.divyaprabhandham.ui.theme.color
import com.srinivaskannan.divyaprabhandham.ui.theme.supportsDynamicColor
import kotlinx.coroutines.launch

/**
 * Settings, as a master list with detail panes.
 *
 * The panes are held in local state rather than as navigation routes: they are
 * leaves with no deep links into them and no state worth restoring, so putting
 * them on the back stack would only mean seven more routes to keep in step with
 * the widget's URI scheme for no gain.
 */
private enum class Pane { NONE, SYNC, SCRIPT, APPEARANCE, APP_ICON, FONT, ACCENT, NOTIFICATIONS, WIDGET }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    sync: GoogleSyncManager,
    tipJar: TipJar,
    onOpenAbout: () -> Unit,
    onOpenTipJar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appState = LocalAppState.current
    var pane by remember { mutableStateOf(Pane.NONE) }
    var showAdFreeOffer by remember { mutableStateOf(false) }

    if (showAdFreeOffer) {
        AdFreeOfferDialog(
            tipJar = tipJar,
            onDismiss = { showAdFreeOffer = false },
        )
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(paneTitle(appState, pane)) },
                navigationIcon = {
                    if (pane != Pane.NONE) BackButton { pane = Pane.NONE }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            when (pane) {
                Pane.NONE -> RootList(
                    appState = appState,
                    sync = sync,
                    tipJar = tipJar,
                    onPane = { pane = it },
                    onOpenAbout = onOpenAbout,
                    onOpenTipJar = onOpenTipJar,
                )
                Pane.SYNC -> SyncPane(appState, sync)
                Pane.SCRIPT -> ScriptPane(appState)
                Pane.APPEARANCE -> AppearancePane(appState)
                Pane.APP_ICON -> AppIconPane(appState)
                Pane.FONT -> FontPane(appState)
                Pane.ACCENT -> AccentPane(appState)
                Pane.NOTIFICATIONS -> NotificationsPane(appState)
                Pane.WIDGET -> WidgetPane(appState)
            }
            if (pane == Pane.NONE) {
                AdBanner(
                    placement = AdConfig.Placement.SETTINGS,
                    onOfferAdFree = { showAdFreeOffer = true },
                )
            }
        }
    }
}

@Composable
private fun RootList(
    appState: AppState,
    sync: GoogleSyncManager,
    tipJar: TipJar,
    onPane: (Pane) -> Unit,
    onOpenAbout: () -> Unit,
    onOpenTipJar: () -> Unit,
) {
    val context = LocalContext.current
    ListRow(
        title = appState.ui(Ui.SYNC_TITLE),
        subtitle = if (appState.syncEnabled) appState.ui(Ui.SYNC_ON) else null,
        leading = Icons.Filled.CloudSync,
        onClick = { onPane(Pane.SYNC) },
    )
    HorizontalDivider()

    GroupHeader(appState.ui(Ui.APPEARANCE_HEADER))
    ListRow(
        title = appState.ui(Ui.SCRIPT_HEADER),
        leading = Icons.Filled.Translate,
        trailingText = appState.scriptChoice.label,
        onClick = { onPane(Pane.SCRIPT) },
    )
    ListRow(
        title = appState.ui(Ui.APPEARANCE_HEADER),
        leading = Icons.Filled.Contrast,
        trailingText = appearanceLabel(appState, appState.appearance),
        onClick = { onPane(Pane.APPEARANCE) },
    )
    ListRow(
        title = appState.ui(Ui.APP_ICON_HEADER),
        leading = Icons.Filled.Apps,
        trailingText = appIconLabel(appState),
        onClick = { onPane(Pane.APP_ICON) },
    )
    ListRow(
        title = appState.ui(Ui.FONT_HEADER),
        leading = Icons.Filled.FormatSize,
        trailingText = fontLabel(appState, appState.fontChoice),
        onClick = { onPane(Pane.FONT) },
    )
    ListRow(
        title = appState.ui(Ui.ACCENT_HEADER),
        leading = Icons.Filled.Palette,
        trailingText = accentLabel(appState, appState.accentChoice),
        onClick = { onPane(Pane.ACCENT) },
    )

    GroupHeader(appState.ui(Ui.NOTIFICATIONS_HEADER))
    ListRow(
        title = appState.ui(Ui.DAILY_REMINDERS),
        leading = Icons.Filled.Notifications,
        trailingText = if (appState.notificationsEnabled && appState.reminderTimes.isNotEmpty()) {
            appState.reminderTimes.joinToString(", ") { it.label() }
        } else {
            appState.ui(Ui.REMINDERS_OFF)
        },
        onClick = { onPane(Pane.NOTIFICATIONS) },
    )
    ListRow(
        title = appState.ui(Ui.WIDGET_HEADER),
        leading = Icons.Filled.Widgets,
        onClick = { onPane(Pane.WIDGET) },
    )
    PlayerControlsRow(appState)

    GroupHeader(appState.ui(Ui.HIGHLIGHT_HEADER))
    SwitchRow(
        icon = Icons.Filled.GraphicEq,
        title = appState.ui(Ui.FOLLOW_RECITATION),
        footer = appState.ui(Ui.FOLLOW_RECITATION_FOOTER),
        checked = appState.followRecitation,
        onCheckedChange = { appState.updateFollowRecitation(it) },
    )
    SwitchRow(
        icon = Icons.Filled.BorderColor,
        title = appState.ui(Ui.HIGHLIGHT_ON_SCROLL),
        footer = appState.ui(Ui.HIGHLIGHT_ON_SCROLL_FOOTER),
        checked = appState.highlightOnScroll,
        onCheckedChange = { appState.updateHighlightOnScroll(it) },
    )

    GroupHeader(appState.ui(Ui.ABOUT))
    ListRow(
        title = appState.ui(Ui.TIP_JAR),
        subtitle = if (appState.isSupporter) appState.ui(Ui.SUPPORTER_SINCE) else null,
        leading = Icons.Filled.VolunteerActivism,
        onClick = onOpenTipJar,
    )
    // Three states: already ad-free (purchased, or grandfathered in by
    // having tipped — nothing to do, just confirm it); the product loaded
    // and ready to buy; or not loaded yet (Play Console product doesn't
    // exist yet, or the query is still in flight) — silently absent rather
    // than a dead button, matching TipJar's own stated policy.
    if (appState.isAdFree) {
        ListRow(
            title = appState.ui(Ui.ALREADY_AD_FREE),
            leading = Icons.Filled.Block,
            showChevron = false,
        )
    } else {
        tipJar.adFreeProduct?.let { product ->
            ListRow(
                title = appState.ui(Ui.UNLOCK_AD_FREE),
                subtitle = "${appState.ui(Ui.UNLOCK_AD_FREE_DETAIL)} — ${product.price}",
                leading = Icons.Filled.Block,
                onClick = { tipJar.purchase(product) },
            )
        }
    }
    BundleRows(appState, tipJar)
    // The Play listing is where an update is actually taken, and it is also
    // the honest answer to "am I on the newest one?" -- Play says so on the
    // page. The automatic check (see update/InAppUpdate.kt) is the reminder;
    // this is for somebody who came looking.
    ListRow(
        title = appState.ui(Ui.CHECK_FOR_UPDATES),
        leading = Icons.Filled.SystemUpdate,
        onClick = { openPlayListing(context) },
    )
    ListRow(
        title = appState.ui(Ui.ABOUT),
        leading = Icons.Filled.Info,
        onClick = onOpenAbout,
    )
}

/**
 * Opens this app's Play listing, preferring the Play app itself and falling
 * back to the browser where it is absent. The release id is named rather than
 * read from packageName because a debug build's id carries a .debug suffix and
 * has no listing.
 */
/**
 * Whether the Now Playing pill may see and control Amazon Music. The question
 * is first asked when a recitation is tapped; this row is where a "no" then
 * can be changed, and a "yes" taken back. The switch itself is the system's,
 * so the row only leads there.
 */
@Composable
private fun PlayerControlsRow(appState: AppState) {
    val remote = LocalAmazonRemote.current
    // Nothing to control without Amazon Music.
    if (!remote.isInstalled) return
    var asking by remember { mutableStateOf(false) }

    ListRow(
        title = appState.ui(Ui.PLAYER_CONTROLS),
        leading = Icons.Filled.MusicNote,
        trailingText = appState.ui(if (remote.hasAccess) Ui.PLAYER_CONTROLS_ON else Ui.REMINDERS_OFF),
        onClick = { if (remote.hasAccess) remote.openAccessSettings() else asking = true },
    )
    if (asking) {
        PlayerAccessDialog(
            declineLabel = appState.ui(Ui.NOT_NOW),
            onTurnOn = {
                asking = false
                remote.openAccessSettings()
            },
            onDecline = { asking = false },
            onDismiss = { asking = false },
        )
    }
}

/**
 * A switch with its explanation under the title: the two Pasuram highlight
 * settings. Follow recitation is also switchable from the reader's waveform
 * button; the same setting either way.
 */
@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    footer: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = footer,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

private fun openPlayListing(context: Context) {
    val id = "com.srinivaskannan.divyaprabhandham"
    val play = Intent(Intent.ACTION_VIEW, "market://details?id=$id".toUri())
    val web = Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$id".toUri())
    runCatching { context.startActivity(play) }.onFailure {
        runCatching { context.startActivity(web) }
    }
}

/**
 * The ad-free bundles and Restore purchases (KAN-103). The bundles are offered to an
 * ad-free reader too, since owning this app's unlock still leaves ads in the others,
 * but not once nothing sold here would add anything.
 */
@Composable
private fun BundleRows(appState: AppState, tipJar: TipJar) {
    val tamil = !appState.uiEnglish
    val offers = tipJar.bundleOffers
    var showBundles by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf(false) }
    var restored by remember { mutableStateOf<Boolean?>(null) }
    val scope = rememberCoroutineScope()

    if (offers.addToWhatIsOwned(tipJar.suite.owned)) {
        ListRow(
            title = BundleText.rowTitle(tamil),
            subtitle = offers.joinToString(" · ") { it.title },
            leading = Icons.Filled.Layers,
            trailingText = offers.fromPrice(tamil),
            onClick = { showBundles = true },
        )
    }
    ListRow(
        title = BundleText.restore(tamil),
        subtitle = when (restored) {
            true -> BundleText.restored(tamil)
            false -> SuiteBundle.restoreHint(tamil)
            null -> null
        },
        leading = Icons.Filled.Restore,
        showChevron = false,
        onClick = {
            if (!restoring) {
                restoring = true
                restored = null
                scope.launch {
                    restored = tipJar.restore()
                    restoring = false
                }
            }
        },
    )
    if (showBundles) TipJarBundleSheet(tipJar, onDismiss = { showBundles = false })
}

@Composable
private fun SyncPane(appState: AppState, sync: GoogleSyncManager) {
    GroupHeader(appState.ui(Ui.ACCOUNT_HEADER))
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = appState.ui(Ui.SYNC_TOGGLE),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = appState.syncEnabled,
                onCheckedChange = { enabled ->
                    appState.updateSyncEnabled(enabled)
                    // Turning the switch on is an explicit act, so this is the
                    // one place the account chooser may appear unprompted.
                    if (enabled) sync.pull(appState, interactive = true)
                    else sync.disconnect()
                },
            )
        }
    }
    GroupFooter(appState.ui(Ui.SYNC_FOOTER))

    if (appState.syncEnabled) {
        // A slow tick so "N minutes ago" advances while the screen is open,
        // without the user having to leave and come back.
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(sync.lastSyncedAt) {
            while (true) {
                now = System.currentTimeMillis()
                kotlinx.coroutines.delay(30_000)
            }
        }
        val syncedAt = sync.lastSyncedAt
        val isProblem = sync.status == SyncStatus.Failed ||
            sync.status == SyncStatus.NeedsConsent
        ListRow(
            title = appState.ui(Ui.SYNC_NOW),
            // A long status ("Sync failed — tap to retry") goes in the subtitle,
            // which wraps to two lines cleanly; the trailing slot keeps only
            // short states so it can never be squeezed into vertical text.
            subtitle = when (sync.status) {
                SyncStatus.Failed -> appState.ui(Ui.SYNC_FAILED)
                SyncStatus.NeedsConsent -> appState.ui(Ui.SYNC_NEEDS_CONSENT)
                else -> null
            },
            trailingText = when {
                sync.isSyncing -> appState.ui(Ui.SYNC_SYNCING)
                isProblem -> null
                syncedAt != null -> RelativeTime.syncedAgo(now, syncedAt, appState.uiLanguage)
                else -> appState.ui(Ui.SYNC_NEVER)
            },
            showChevron = false,
            onClick = { sync.pull(appState, interactive = true) },
        )
    }
    GroupFooter(appState.ui(Ui.ACCOUNT_FOOTER))
}

@Composable
private fun ScriptPane(appState: AppState) {
    // App language: the chrome (menus, labels), independent of the verses.
    GroupHeader(appState.ui(Ui.APP_LANGUAGE_HEADER))
    ChoiceRow(
        title = appState.ui(Ui.LANG_ENGLISH),
        selected = appState.uiLanguage == UiLanguage.ENGLISH,
        onClick = { appState.updateUiLanguage(UiLanguage.ENGLISH) },
    )
    ChoiceRow(
        title = appState.ui(Ui.LANG_TAMIL),
        selected = appState.uiLanguage == UiLanguage.TAMIL,
        onClick = { appState.updateUiLanguage(UiLanguage.TAMIL) },
    )

    // Content language: how the pasurams themselves are rendered.
    GroupHeader(appState.ui(Ui.CONTENT_LANGUAGE_HEADER))
    ScriptChoice.entries.forEach { choice ->
        ChoiceRow(
            title = choice.label,
            subtitle = choice.detail,
            selected = appState.scriptChoice == choice,
            onClick = { appState.updateScript(choice) },
        )
    }
    GroupFooter(appState.ui(Ui.SCRIPT_FOOTER))

    // Syllable numbers for reciters. Sits under the script picker because it
    // only means anything with Tamil selected, and is disabled rather than
    // hidden under the other scripts so the setting does not appear to vanish.
    val tamil = appState.scriptChoice == ScriptChoice.TAMIL
    GroupHeader(appState.ui(Ui.SYLLABLE_HEADER))
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = appState.ui(Ui.SYLLABLE_LABEL),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (tamil) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = appState.ui(Ui.SYLLABLE_DETAIL),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = appState.showSyllableMarks,
                    enabled = tamil,
                    onCheckedChange = { appState.updateSyllableMarks(it) },
                )
            }
            if (tamil && appState.showSyllableMarks) {
                SyllablePreview()
            }
        }
    }
    GroupFooter(appState.ui(Ui.SYLLABLE_FOOTER))
}

/**
 * One marked line, so the reader can see what the setting does before
 * turning it on. Thiruppallandu's opening, which anyone opening this app has
 * already met.
 */
@Composable
private fun SyllablePreview() {
    val sample = "பல்லாண்டு பல்லாண்டு பல்லாயிரத்தாண்டு"
    val mark = SpanStyle(
        fontSize = 8.sp,
        baselineShift = BaselineShift(-0.38f),
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = buildAnnotatedString {
            for (segment in TamilProsody.scan(sample)) {
                when (segment) {
                    is TamilProsody.Segment.Other -> append(segment.text)
                    is TamilProsody.Segment.Syllable -> {
                        append(segment.text)
                        withStyle(mark) { append(if (segment.long) "2" else "1") }
                    }
                }
            }
        },
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
    )
}

@Composable
private fun AppIconPane(appState: AppState) {
    val context = LocalContext.current
    ChoiceRow(
        title = appState.ui(Ui.ONB_ICON_VADAKALAI),
        selected = appState.appIconKey == "vadakalai",
        onClick = {
            appState.updateAppIconKey("vadakalai")
            AppIconSwitcher.apply(context, AppIcon.VADAKALAI)
        },
    )
    ChoiceRow(
        title = appState.ui(Ui.ONB_ICON_THENKALAI),
        selected = appState.appIconKey == "thenkalai",
        onClick = {
            appState.updateAppIconKey("thenkalai")
            AppIconSwitcher.apply(context, AppIcon.THENKALAI)
        },
    )
    GroupFooter(appState.ui(Ui.APP_ICON_FOOTER))
}

private fun appIconLabel(appState: AppState): String =
    if (appState.appIconKey == "thenkalai") appState.ui(Ui.ONB_ICON_THENKALAI)
    else appState.ui(Ui.ONB_ICON_VADAKALAI)

@Composable
private fun AppearancePane(appState: AppState) {
    AppearanceChoice.entries.forEach { choice ->
        ChoiceRow(
            title = appearanceLabel(appState, choice),
            selected = appState.appearance == choice,
            onClick = { appState.updateAppearance(choice) },
        )
    }
    GroupFooter(appState.ui(Ui.APPEARANCE_FOOTER))
}

@Composable
private fun FontPane(appState: AppState) {
    FontChoice.entries.forEach { choice ->
        ChoiceRow(
            title = fontLabel(appState, choice),
            subtitle = choice.preview,
            selected = appState.fontChoice == choice,
            onClick = { appState.updateFontChoice(choice) },
        )
    }
    GroupFooter(appState.ui(Ui.FONT_FOOTER))
}

@Composable
private fun AccentPane(appState: AppState) {
    AccentChoice.entries.forEach { choice ->
        // Wallpaper colour only exists on Android 12+; offering it below that
        // would be a row that visibly does nothing.
        if (choice == AccentChoice.DYNAMIC && !supportsDynamicColor) return@forEach
        Surface(
            onClick = { appState.updateAccent(choice) },
            color = MaterialTheme.colorScheme.surface,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(28.dp)
                        .background(
                            color = if (choice == AccentChoice.DYNAMIC) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                choice.color
                            },
                            shape = CircleShape,
                        ),
                )
                Text(
                    text = accentLabel(appState, choice),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                RadioButton(
                    selected = appState.accentChoice == choice,
                    onClick = { appState.updateAccent(choice) },
                )
            }
        }
    }
    GroupFooter(appState.ui(Ui.ACCENT_FOOTER))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationsPane(appState: AppState) {
    val context = LocalContext.current
    var showPicker by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            appState.updateNotificationsEnabled(true)
            ReminderScheduler.reschedule(context, appState)
        } else {
            permissionDenied = true
        }
    }

    val streakPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) ReminderScheduler.reschedule(context, appState) else permissionDenied = true
    }

    // The streak reminder: its own switch, on by default.
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = appState.ui(Ui.STREAK_REMINDER),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = appState.streakRemindersEnabled,
                onCheckedChange = { wanted ->
                    appState.updateStreakRemindersEnabled(wanted)
                    ReminderScheduler.reschedule(context, appState)
                    if (wanted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !NotificationManagerCompat.from(context).areNotificationsEnabled()
                    ) {
                        streakPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
            )
        }
    }
    GroupFooter(appState.ui(Ui.STREAK_REMINDER_FOOTER))

    // Margazhi's daily pasuram (KAN-66): its own switch, on by default.
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = appState.ui(Ui.MARGAZHI_REMINDER),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = appState.margazhiNotificationsEnabled,
                onCheckedChange = { wanted ->
                    appState.updateMargazhiNotificationsEnabled(wanted)
                    ReminderScheduler.reschedule(context, appState)
                    if (wanted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !NotificationManagerCompat.from(context).areNotificationsEnabled()
                    ) {
                        streakPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
            )
        }
    }
    GroupFooter(appState.ui(Ui.MARGAZHI_REMINDER_FOOTER))

    // The day's panchangam before sunrise (KAN-105): its own switch, on by default.
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = appState.ui(Ui.DAWN_REMINDER),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = appState.dawnNotificationsEnabled,
                onCheckedChange = { wanted ->
                    appState.updateDawnNotificationsEnabled(wanted)
                    ReminderScheduler.reschedule(context, appState)
                    if (wanted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !NotificationManagerCompat.from(context).areNotificationsEnabled()
                    ) {
                        streakPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
            )
        }
    }
    GroupFooter(appState.ui(Ui.DAWN_REMINDER_FOOTER))

    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = appState.ui(Ui.DAILY_REMINDERS),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = appState.notificationsEnabled,
                onCheckedChange = { wanted ->
                    when {
                        !wanted -> {
                            appState.updateNotificationsEnabled(false)
                            ReminderScheduler.cancelAll(context)
                        }
                        // Android 13 asks at runtime; below that the permission
                        // is granted at install time, so there is nothing to ask.
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)

                        else -> {
                            appState.updateNotificationsEnabled(true)
                            ReminderScheduler.reschedule(context, appState)
                        }
                    }
                },
            )
        }
    }
    GroupFooter(appState.ui(Ui.NOTIFICATIONS_FOOTER))

    if (permissionDenied) {
        GroupFooter(appState.ui(Ui.NOTIFICATIONS_DENIED))
        TextButton(
            onClick = {
                context.startActivity(
                    Intent(
                        AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            },
            modifier = Modifier.padding(horizontal = 12.dp),
        ) { Text(appState.ui(Ui.OPEN_SETTINGS)) }
    }

    if (appState.notificationsEnabled) {
        appState.reminderTimes.forEach { time ->
            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = time.label(),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            appState.updateReminderTimes(appState.reminderTimes - time)
                            ReminderScheduler.reschedule(context, appState)
                        },
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = appState.ui(Ui.CANCEL))
                    }
                }
            }
        }

        if (appState.reminderTimes.size < AppState.MAX_REMINDERS) {
            TextButton(
                onClick = { showPicker = true },
                modifier = Modifier.padding(horizontal = 12.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text(
                    text = appState.ui(Ui.ADD_TIME),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }

    if (showPicker) {
        // 07:00 matches the iOS default: early enough for a morning reading,
        // late enough not to be an alarm.
        val state = rememberTimePickerState(initialHour = 7, initialMinute = 0)
        AlertDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val times = appState.reminderTimes +
                            ReminderTime(state.hour, state.minute)
                        appState.updateReminderTimes(times.sortedWith(
                            compareBy({ it.hour }, { it.minute }),
                        ))
                        ReminderScheduler.reschedule(context, appState)
                        showPicker = false
                    },
                ) { Text(appState.ui(Ui.DONE)) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text(appState.ui(Ui.CANCEL))
                }
            },
            title = { Text(appState.ui(Ui.REMINDER_TIME)) },
            text = { TimePicker(state = state) },
        )
    }
}

@Composable
private fun WidgetPane(appState: AppState) {
    val choices = buildList {
        add(WidgetAayiram.ALL)
        Division.all.forEach { division ->
            WidgetAayiram.entries.firstOrNull { it.key == division.id }?.let { add(it) }
        }
    }
    choices.forEach { choice ->
        ChoiceRow(
            title = when (choice) {
                WidgetAayiram.ALL -> appState.ui(Ui.ALL_AAYIRAMS)
                WidgetAayiram.FOLLOW_APP -> appState.ui(Ui.FOLLOW_APP_SETTING)
                else -> Division.byId(choice.key)?.title(appState.scriptChoice) ?: choice.key
            },
            selected = appState.widgetAayiram == choice,
            onClick = { appState.updateWidgetAayiram(choice) },
        )
    }
    GroupFooter(appState.ui(Ui.WIDGET_FOOTER))
}

@Composable
private fun ChoiceRow(
    title: String,
    subtitle: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            RadioButton(selected = selected, onClick = onClick)
        }
    }
}

// MARK: - Labels

private fun paneTitle(appState: AppState, pane: Pane): String = when (pane) {
    Pane.NONE -> appState.ui(Ui.SETTINGS)
    Pane.SYNC -> appState.ui(Ui.SYNC_TITLE)
    Pane.SCRIPT -> appState.ui(Ui.SCRIPT_HEADER)
    Pane.APP_ICON -> appState.ui(Ui.APP_ICON_HEADER)
    Pane.APPEARANCE -> appState.ui(Ui.APPEARANCE_HEADER)
    Pane.FONT -> appState.ui(Ui.FONT_HEADER)
    Pane.ACCENT -> appState.ui(Ui.ACCENT_HEADER)
    Pane.NOTIFICATIONS -> appState.ui(Ui.NOTIFICATIONS_HEADER)
    Pane.WIDGET -> appState.ui(Ui.WIDGET_HEADER)
}

private fun appearanceLabel(appState: AppState, choice: AppearanceChoice): String = when (choice) {
    AppearanceChoice.AUTO -> appState.ui(Ui.THEME_AUTO)
    AppearanceChoice.LIGHT -> appState.ui(Ui.THEME_LIGHT)
    AppearanceChoice.DARK -> appState.ui(Ui.THEME_DARK)
    AppearanceChoice.HIGH_CONTRAST -> appState.ui(Ui.THEME_HIGH_CONTRAST)
}

private fun fontLabel(appState: AppState, choice: FontChoice): String = when (choice) {
    FontChoice.TRADITIONAL -> appState.ui(Ui.FONT_TRADITIONAL)
    FontChoice.MODERN -> appState.ui(Ui.FONT_MODERN)
    FontChoice.CLASSIC -> appState.ui(Ui.FONT_CLASSIC)
    FontChoice.SANS -> appState.ui(Ui.FONT_SANS)
}

private fun accentLabel(appState: AppState, choice: AccentChoice): String = when (choice) {
    AccentChoice.VERMILION -> appState.ui(Ui.ACCENT_VERMILION)
    AccentChoice.GOLD -> appState.ui(Ui.ACCENT_GOLD)
    AccentChoice.PEACOCK -> appState.ui(Ui.ACCENT_PEACOCK)
    AccentChoice.LEAF -> appState.ui(Ui.ACCENT_GREEN)
    AccentChoice.MAROON -> appState.ui(Ui.ACCENT_CRIMSON)
    AccentChoice.DYNAMIC -> appState.ui(Ui.ACCENT_DYNAMIC)
}
