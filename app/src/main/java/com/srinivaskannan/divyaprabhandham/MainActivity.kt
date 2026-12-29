package com.srinivaskannan.divyaprabhandham

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.srinivaskannan.divyaprabhandham.ui.nav.AppScaffold
import com.srinivaskannan.divyaprabhandham.ui.nav.DeepLink
import com.srinivaskannan.divyaprabhandham.ui.theme.DivyaPrabhandhamTheme
import com.srinivaskannan.divyaprabhandham.update.InAppUpdate
import com.srinivaskannan.divyaprabhandham.update.UpdateRestartBar
import com.srinivaskannan.divyaprabhandham.update.createAppUpdateManager
import kotlinx.coroutines.launch

/**
 * The single activity.
 *
 * The system splash is held through a quick corpus parse (up to
 * [SPLASH_HOLD_MS]); if parsing runs longer, a full-bleed Compose splash takes
 * over until the JSON is in memory. Either way nothing half-built is shown —
 * an empty Home that then pops five divisions into place looks broken.
 */
class MainActivity : ComponentActivity() {

    private var deepLink by mutableStateOf<DeepLink?>(null)

    /** When the activity started, for bounding how long the system splash is held. */
    private val startedAt = android.os.SystemClock.uptimeMillis()

    /**
     * Google's consent screen for the Drive scope. Registered here because the
     * result contract has to be set up before the activity starts.
     */
    /**
     * Play's flexible update flow, and the state its listener reports back.
     * Built lazily so the debug factory can read this activity's intent (see
     * update/UpdateManagerFactory.kt in src/debug).
     */
    private val inAppUpdate by lazy {
        InAppUpdate(this, createAppUpdateManager(this))
    }

    /**
     * The result of Play's own update dialog. A cancel is a "not now" and
     * snoozes that version for a week rather than asking again tomorrow.
     */
    private val updateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result -> inAppUpdate.onFlowResult(result.resultCode) }

    private val consentLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val ready = (application as DivyaPrabhandhamApp).startup
        if (ready is DivyaPrabhandhamApp.Startup.Ready) {
            ready.sync.onConsentResult(result.resultCode == RESULT_OK, ready.appState)
        }
    }

    private companion object {
        // Roughly the system splash's own minimum; past this we show the
        // branded Compose screen rather than freezing on the system splash.
        const val SPLASH_HOLD_MS = 900L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Draw behind the system bars. Their transparency and the display
        // cutout mode come from the activity theme (values*/themes.xml), not
        // androidx's enableEdgeToEdge(): on older Android it sets them through
        // Window.setStatusBarColor/setNavigationBarColor and
        // LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES, all deprecated in
        // Android 15 and flagged by Play Console.
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val app = application as DivyaPrabhandhamApp

        // Hold the system splash through the corpus parse when it is quick — its
        // centred-emblem-on-maroon is enough, and it avoids flashing a second
        // splash for a few frames. Only if loading outlasts the system splash
        // does the Compose branded screen take over (see BrandedSplash). On a
        // fast device the user sees one splash and then content; on a slow one
        // the branded screen bridges the wait.
        splash.setKeepOnScreenCondition {
            app.startup is DivyaPrabhandhamApp.Startup.Loading &&
                android.os.SystemClock.uptimeMillis() - startedAt < SPLASH_HOLD_MS
        }

        deepLink = parseDeepLink(intent)

        setContent {
            when (val startup = app.startup) {
                is DivyaPrabhandhamApp.Startup.Loading -> {
                    // Light system icons over the dark artwork.
                    LaunchedEffect(Unit) { applyBarStyle(dark = true) }
                    BrandedSplash()
                }

                is DivyaPrabhandhamApp.Startup.Failed -> StartupFailure(startup.message)

                is DivyaPrabhandhamApp.Startup.Ready -> {
                    val appState = startup.appState
                    val sync = startup.sync
                    val historyScope = rememberCoroutineScope()
                    val askHistory = remember(sync) {
                        com.srinivaskannan.divyaprabhandham.ask.AskHistoryStore(sync, historyScope)
                    }

                    // System bar icons follow the app's own light/dark choice,
                    // not just the device's — the two can disagree.
                    val systemDark = isSystemInDarkTheme()
                    val dark = appState.forcedDarkMode ?: systemDark
                    LaunchedEffect(dark) { applyBarStyle(dark) }

                    LaunchedEffect(Unit) { startup.tipJar.connect(this@MainActivity) }

                    // Margazhi (KAN-66): the 30 notifications' text follows the
                    // reader's script and menu language, so it is rewritten and
                    // the alarms re-armed whenever either changes.
                    LaunchedEffect(appState.scriptChoice, appState.uiEnglish) {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                            com.srinivaskannan.divyaprabhandham.notify.MargazhiReminder
                                .prepare(this@MainActivity, startup.repository, appState)
                        }
                        com.srinivaskannan.divyaprabhandham.notify.ReminderScheduler
                            .reschedule(this@MainActivity, appState)
                    }
                    // The dawn notification follows the sunrise place (KAN-105).
                    val sunPlace = com.srinivaskannan.divyaprabhandham.data.SunPlace
                    LaunchedEffect(sunPlace.place) {
                        com.srinivaskannan.divyaprabhandham.notify.DawnReminder.schedule(this@MainActivity, appState)
                    }
                    // Someone never asked for notification permission is asked
                    // once, from a week before Margazhi until it ends, and never
                    // over the welcome screens. Settings keeps the switch.
                    val margazhiPermission = androidx.activity.compose.rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission(),
                    ) { granted ->
                        if (granted) {
                            com.srinivaskannan.divyaprabhandham.notify.ReminderScheduler
                                .reschedule(this@MainActivity, appState)
                        }
                    }
                    // Keyed on What's New too: the request waits until that
                    // sheet is closed, so the system dialog never covers it.
                    LaunchedEffect(appState.onboardingComplete, appState.whatsNewDue) {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                            appState.onboardingComplete &&
                            !appState.whatsNewDue &&
                            appState.margazhiNotificationsEnabled &&
                            !appState.margazhiPermissionAsked &&
                            com.srinivaskannan.divyaprabhandham.notify.MargazhiReminder.isNear() &&
                            !androidx.core.app.NotificationManagerCompat.from(this@MainActivity).areNotificationsEnabled()
                        ) {
                            appState.noteMargazhiPermissionAsked()
                            margazhiPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }

                    LaunchedEffect(Unit) {
                        appState.seedOrSyncBuiltInCollection(
                            id = com.srinivaskannan.divyaprabhandham.prefs.BuiltInCollections.DESIKA_PRABHANDHA_SAATHTHUMURAI_ID,
                            name = appState.ui(com.srinivaskannan.divyaprabhandham.data.Ui.DESIKA_SAATHTHUMURAI_NAME),
                            seedKeys = com.srinivaskannan.divyaprabhandham.prefs.BuiltInCollections.desikaPrabhandhaSaaththumuraiKeys,
                            retiredKeys = com.srinivaskannan.divyaprabhandham.prefs.BuiltInCollections.desikaRetiredKeys,
                        )
                        appState.seedOrSyncBuiltInCollection(
                            id = com.srinivaskannan.divyaprabhandham.prefs.BuiltInCollections.PRABHANDHA_SAARAM_ID,
                            name = appState.ui(com.srinivaskannan.divyaprabhandham.data.Ui.PRABHANDHA_SAATHTHUMURAI_NAME),
                            seedKeys = com.srinivaskannan.divyaprabhandham.prefs.BuiltInCollections.prabhandhaSaaramKeys,
                        )
                        appState.seedOrSyncBuiltInCollection(
                            id = com.srinivaskannan.divyaprabhandham.prefs.BuiltInCollections.PODHU_THANIYANGAL_ID,
                            name = appState.ui(com.srinivaskannan.divyaprabhandham.data.Ui.PODHU_THANIYANGAL_NAME),
                            seedKeys = com.srinivaskannan.divyaprabhandham.prefs.BuiltInCollections.podhuThaniyangalKeys(startup.repository),
                        )
                        appState.seedOrSyncBuiltInCollection(
                            id = com.srinivaskannan.divyaprabhandham.prefs.BuiltInCollections.NITHYANUSANTHANAM_ID,
                            name = appState.ui(com.srinivaskannan.divyaprabhandham.data.Ui.NITHYANUSANTHANAM_NAME),
                            seedKeys = com.srinivaskannan.divyaprabhandham.prefs.BuiltInCollections.nithyanusanthanamKeys,
                        )
                        appState.seedOrSyncBuiltInCollection(
                            id = com.srinivaskannan.divyaprabhandham.prefs.BuiltInCollections.KOVIL_THIRUVAAYMOZHI_ID,
                            name = appState.ui(com.srinivaskannan.divyaprabhandham.data.Ui.KOVIL_THIRUVAAYMOZHI_NAME),
                            seedKeys = com.srinivaskannan.divyaprabhandham.prefs.BuiltInCollections.kovilThiruvaaymozhiKeys,
                        )
                    }

                    // A pending Drive grant needs an activity to launch from,
                    // so it is surfaced here rather than in the sync manager.
                    LaunchedEffect(sync.pendingConsent) {
                        sync.pendingConsent?.let { pending ->
                            consentLauncher.launch(
                                IntentSenderRequest.Builder(pending.intentSender).build(),
                            )
                        }
                    }

                    // Pull on resume, so a verse bookmarked on another device
                    // is there when this one comes back to the foreground.
                    // DisposableEffect, not LaunchedEffect: the observer has to
                    // come back off again.
                    val lifecycleOwner = LocalLifecycleOwner.current
                    val suiteScope = rememberCoroutineScope()
                    DisposableEffect(lifecycleOwner) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) {
                                sync.pull(appState)
                                // A bundle bought (or refunded) in one of the other
                                // apps since this one was last in front (KAN-103).
                                suiteScope.launch { startup.tipJar.suite.askOtherApps() }
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    DivyaPrabhandhamTheme(
                        appState = appState,
                        repository = startup.repository,
                        askHistory = askHistory,
                    ) {
                        androidx.compose.foundation.layout.Box(
                            androidx.compose.ui.Modifier.fillMaxSize(),
                        ) {
                            AppScaffold(
                                sync = sync,
                                tipJar = startup.tipJar,
                                deepLink = deepLink,
                                onDeepLinkHandled = { deepLink = null },
                            )
                            // First run: the onboarding sits over the app until
                            // the person finishes or skips it.
                            if (!appState.onboardingComplete) {
                                com.srinivaskannan.divyaprabhandham.ui.onboarding.OnboardingHost(
                                    onFinish = { appState.completeOnboarding() },
                                )
                            } else {
                                // Only once they are past onboarding: a first
                                // run has enough to say already.
                                UpdateRestartBar(
                                    state = inAppUpdate.state,
                                    restartLabel = appState.ui(com.srinivaskannan.divyaprabhandham.data.Ui.UPDATE_RESTART),
                                    readyLabel = appState.ui(com.srinivaskannan.divyaprabhandham.data.Ui.UPDATE_READY),
                                    onRestart = { inAppUpdate.completeUpdate() },
                                    onDismiss = { inAppUpdate.dismissRestart() },
                                    modifier = androidx.compose.ui.Modifier
                                        .align(androidx.compose.ui.Alignment.BottomCenter),
                                )
                                LaunchedEffect(Unit) {
                                    inAppUpdate.checkIfDue(updateLauncher, this@MainActivity)
                                }
                                com.srinivaskannan.divyaprabhandham.ui.streak.StreakCelebrationBanner(
                                    modifier = androidx.compose.ui.Modifier
                                        .align(androidx.compose.ui.Alignment.TopCenter),
                                )
                                // What's New, once, the first time the app
                                // opens after an update (KAN-67).
                                if (appState.whatsNewDue) {
                                    com.srinivaskannan.divyaprabhandham.ui.whatsnew.WhatsNewSheet(
                                        bundlesOnSale = startup.tipJar.bundleOffers.isNotEmpty(),
                                        onDismiss = { appState.noteWhatsNewSeen() },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        inAppUpdate.start()
    }

    override fun onStop() {
        inAppUpdate.stop()
        super.onStop()
    }

    /** Light or dark system-bar icons to suit the page behind them. */
    private fun applyBarStyle(dark: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseDeepLink(intent)?.let { deepLink = it }
    }

    /**
     * Reads the widget and notification links:
     *   divyaprabhandham://resume
     *   divyaprabhandham://open?section=<id>&key=<stanzaKey>
     *   divyaprabhandham://tipjar
     *   divyaprabhandham://calendar?day=<2027-01-01>
     */
    private fun parseDeepLink(intent: Intent?): DeepLink? {
        val uri: Uri = intent?.data ?: return null
        if (uri.scheme != "divyaprabhandham") return null
        return when (uri.host) {
            "resume" -> DeepLink.Resume
            "tipjar" -> DeepLink.TipJar
            "calendar" -> DeepLink.CalendarDay(uri.getQueryParameter("day") ?: return null)
            "open" -> {
                val section = uri.getQueryParameter("section") ?: return null
                DeepLink.OpenVerse(section, uri.getQueryParameter("key"))
            }
            else -> null
        }
    }
}

/**
 * The loading screen shown only when the corpus parse outlasts the system
 * splash — on a fast device it never appears, because the system splash is held
 * through the quick parse and then content draws directly. On a slow device it
 * bridges the remaining wait with the full artwork.
 *
 * Cropped rather than fitted, so it fills the screen with no letterbox bars.
 * That is only safe because the asset is pre-padded vertically to a 0.415 ratio
 * — narrower than any normal phone — so the crop is always taken out of the
 * padding rather than the sides. The wordmark reaches within 3.4% of the
 * artwork's edge; cropping the unpadded art to fill a 20:9 screen would have
 * sliced the first and last letters off "Divya Prabhandham".
 */
@Composable
private fun BrandedSplash() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF6A0F1A)),
    ) {
        Image(
            painter = painterResource(R.drawable.splash_artwork),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * Shown when the corpus could not be loaded. Deliberately plain — no theme,
 * no app state, nothing that depends on the thing that just failed. It exists
 * so a startup failure reads as a failure rather than as a blank window.
 */
@Composable
private fun StartupFailure(message: String) {
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "நாலாயிர திவ்ய பிரபந்தம்\n\n" +
                        "The verses could not be loaded.\n$message",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}
