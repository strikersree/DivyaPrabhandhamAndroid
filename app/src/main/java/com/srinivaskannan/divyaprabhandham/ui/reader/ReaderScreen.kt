package com.srinivaskannan.divyaprabhandham.ui.reader

import com.srinivaskannan.divyaprabhandham.media.LocalRecitationPosition
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.gestures.animateScrollBy
import com.srinivaskannan.divyaprabhandham.prefs.ReadingPlace
import com.srinivaskannan.divyaprabhandham.ui.streak.ReadingTimeEffect
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.srinivaskannan.divyaprabhandham.data.BookSection
import com.srinivaskannan.divyaprabhandham.data.Essence
import com.srinivaskannan.divyaprabhandham.data.Stanza
import com.srinivaskannan.divyaprabhandham.data.TamilProsody
import com.srinivaskannan.divyaprabhandham.data.Ui
import com.srinivaskannan.divyaprabhandham.data.Work
import com.srinivaskannan.divyaprabhandham.prefs.AppState
import com.srinivaskannan.divyaprabhandham.prefs.LastRead
import com.srinivaskannan.divyaprabhandham.prefs.ReaderThemeChoice
import com.srinivaskannan.divyaprabhandham.prefs.ScriptChoice
import com.srinivaskannan.divyaprabhandham.ui.collections.AddToCollectionSheet
import com.srinivaskannan.divyaprabhandham.ui.components.shareText
import com.srinivaskannan.divyaprabhandham.ui.components.sharePasuramImage
import com.srinivaskannan.divyaprabhandham.ui.share.ShareCardRenderer
import com.srinivaskannan.divyaprabhandham.ui.share.ShareCardTime
import com.srinivaskannan.divyaprabhandham.ui.share.SharedPasuram
import com.srinivaskannan.divyaprabhandham.ui.theme.LocalAppState
import com.srinivaskannan.divyaprabhandham.ui.theme.LocalRepository
import com.srinivaskannan.divyaprabhandham.ui.theme.ReaderPalette
import com.srinivaskannan.divyaprabhandham.ui.theme.ReadingFonts
import com.srinivaskannan.divyaprabhandham.ui.theme.currentReaderTheme
import com.srinivaskannan.divyaprabhandham.ui.theme.readerPalette
import com.srinivaskannan.divyaprabhandham.ui.theme.readerThemeIsForced
import com.srinivaskannan.divyaprabhandham.ui.theme.repeatHighlight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The reader.
 *
 * A few decisions carried over from iOS because they were hard-won there:
 *
 *  - Verse text is selectable, and the essence action lives on the pasuram
 *    number badge rather than on the card, so a long press inside the verse
 *    still starts text selection there. Add to Collection is the one
 *    deliberate exception: by explicit product decision it lives on a
 *    long-press of the whole card instead, which does take over that
 *    long-press from text selection — the trade the badge placement was
 *    originally chosen to avoid, accepted here on purpose for this action.
 *  - Progress tracks the furthest verse currently on screen, so scrolling back
 *    up winds the bar down rather than leaving it stuck at the end.
 *  - Adjacent-section cards top and bottom let a reciter move through the text
 *    continuously, and they push onto the back stack so Back retraces.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    section: BookSection,
    work: Work?,
    initialStanzaKey: String?,
    onBack: () -> Unit,
    onOpenSection: (sectionId: String, stanzaKey: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val appState = LocalAppState.current
    val repository = LocalRepository.current
    val theme = currentReaderTheme(appState)
    val palette = readerPalette(theme)
    val accent = MaterialTheme.colorScheme.primary

    val stanzas = remember(section.id, appState.scriptChoice) {
        section.stanzas(appState.scriptChoice)
    }
    val verseCount = remember(stanzas) {
        stanzas.count { !it.isHeading && !it.isDescription && !it.isSalutation && !it.isAdivaravu }
    }

    // The prosody switch's confirmation. The marks are small, and on a line
    // that happens to be all short syllables the difference between on and
    // off is a row of 1s that is easy to miss, so the switch says what it did.
    val prosodyHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Time on this page counts toward the day's reading, under its division.
    ReadingTimeEffect(
        remember(section.id) {
            repository.workContaining(section.id)?.id
                ?.let { repository.divisionForWork(it) }
                ?.let { ReadingPlace.Division(it.id) }
        },
    )

    val listState = rememberLazyListState()
    val previous = remember(section.id) { repository.previousSection(section.id) }
    val next = remember(section.id) { repository.nextSection(section.id) }
    val decadEssence = remember(section.id) { repository.decadEssence(section.id) }

    var essenceSheet by remember { mutableStateOf<EssenceTarget?>(null) }
    var fontBarExpanded by remember { mutableStateOf(false) }
    var themeMenuOpen by remember { mutableStateOf(false) }
    // Hides the app bar, the reading-progress hairline and the font-size
    // control, leaving only a small floating circle to exit -- matching the
    // iOS reader, where the same toggle hides its whole toolbar too. The
    // bottom navigation bar goes with it (see AppScaffold's barHidden).
    // Kept on AppState, so the shell can hide the bar and shrink the pill.
    var isFullscreen by appState::readerFullscreen
    DisposableEffect(Unit) { onDispose { appState.readerFullscreen = false } }

    val thaniyan = remember(section.id, appState.scriptChoice) {
        section.thaniyan(appState.scriptChoice)
    }

    // Header rows sit above the verses, so the index of a verse in the list is
    // offset by however many of them are present.
    val leadingRows = remember(decadEssence, previous, thaniyan) {
        1 + (if (decadEssence != null) 1 else 0) + (if (previous != null) 1 else 0) +
            (if (thaniyan != null) 1 else 0)
    }

    /** Furthest verse currently on screen, 0..1. */
    val progress by remember {
        derivedStateOf {
            if (verseCount == 0) return@derivedStateOf 0f
            val furthest = listState.layoutInfo.visibleItemsInfo
                .maxOfOrNull { it.index } ?: return@derivedStateOf 0f
            ((furthest - leadingRows + 1).coerceIn(0, verseCount)).toFloat() / verseCount
        }
    }
    val animatedProgress by animateFloatAsState(progress, label = "readingProgress")

    // Record recency once per section, and restore the scroll position.
    LaunchedEffect(section.id) {
        appState.noteVisited(section.id)
        val key = initialStanzaKey
            ?: appState.lastRead?.takeIf { it.sectionId == section.id }?.stanzaKey
        if (key != null) {
            // An exact couplet ("…#2674.71", from a Divya Desam) by its
            // address; a plain key (a bookmark, the reading position) by
            // the first stanza it names, as it always has.
            val index = stanzas.indexOfFirst { section.addressKey(it) == key }
                .takeIf { it >= 0 }
                ?: stanzas.indexOfFirst { section.key(it) == key }
            if (index >= 0) listState.scrollToItem(index + leadingRows)
        }
    }

    // Follow recitation: ring the pasuram being recited and keep it in view,
    // as lyrics do. The position comes from the shell, which follows Amazon
    // Music; this page only reads it.
    val recitation = LocalRecitationPosition.current
    val workId = work?.id ?: remember(section.id) { repository.workContaining(section.id)?.id }
    val hasTimedRecitation = remember(workId, section.id) {
        workId?.let { repository.amazonTarget(it) }?.mark(section.id) != null
    }
    val followsThisPage = appState.followRecitation && workId != null &&
        recitation?.workId == workId && recitation.sectionId == section.id
    val followIndex = if (followsThisPage) recitation?.stanzaIndex else null
    // Scrolling by hand while following lets go of the recitation, until
    // "Back to recitation" is tapped.
    var followDetached by remember(section.id) { mutableStateOf(false) }
    LaunchedEffect(followsThisPage) { followDetached = false }
    LaunchedEffect(listState, followsThisPage) {
        if (!followsThisPage) return@LaunchedEffect
        listState.interactionSource.interactions.collect {
            if (it is DragInteraction.Start) followDetached = true
        }
    }
    // Follow your reading (KAN-68): the first pasuram card at least a third
    // on screen. A third rather than a half, so a pasuram taller than twice
    // the screen (large text) can still be the one. Read from the list's
    // layout, so it only changes when a card crosses that line.
    val topPasuramIndex by remember(stanzas, leadingRows) {
        derivedStateOf {
            val info = listState.layoutInfo
            info.visibleItemsInfo.firstNotNullOfOrNull { item ->
                val index = item.index - leadingRows
                val stanza = stanzas.getOrNull(index) ?: return@firstNotNullOfOrNull null
                if (stanza.isDescription || stanza.isHeading || stanza.isSalutation || stanza.isAdivaravu) {
                    return@firstNotNullOfOrNull null
                }
                val shown = minOf(item.offset + item.size, info.viewportEndOffset) -
                    maxOf(item.offset, info.viewportStartOffset)
                index.takeIf { item.size > 0 && shown >= item.size * 0.35f }
            }
        }
    }

    LaunchedEffect(followIndex, followDetached) {
        val index = followIndex ?: return@LaunchedEffect
        if (followDetached) return@LaunchedEffect
        // The recited card a fifth of the way down the screen, where the eye
        // already is, rather than pinned to the top edge.
        val target = index + leadingRows
        val lead = listState.layoutInfo.viewportSize.height * 0.2f
        val shown = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }
        if (shown == null) listState.animateScrollToItem(target)
        val offset = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }?.offset
            ?: return@LaunchedEffect
        listState.animateScrollBy(offset - lead)
    }
    // When the recitation moves on from this decade to the next one, turn
    // the page with it.
    val recitingSection = recitation?.takeIf { it.workId == workId }?.sectionId
    var lastRecitingSection by remember(section.id) { mutableStateOf(recitingSection) }
    LaunchedEffect(recitingSection) {
        val was = lastRecitingSection
        lastRecitingSection = recitingSection
        if (appState.followRecitation && !followDetached && was == section.id &&
            next != null && recitingSection == next.id
        ) {
            onOpenSection(next.id, null)
        }
    }

    // Remember where the reader got to. Debounced: without it every verse that
    // scrolls past writes to DataStore and schedules a sync push.
    LaunchedEffect(section.id, stanzas) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .debounce(400)
            .distinctUntilChanged()
            .collect { index ->
                val stanza = stanzas.getOrNull(index - leadingRows) ?: return@collect
                appState.updateLastRead(LastRead(section.id, section.key(stanza)))
            }
    }

    Scaffold(
        modifier = modifier,
        containerColor = palette.background,
        snackbarHost = { SnackbarHost(prosodyHost) },
        topBar = {
            // The whole bar -- back button included -- goes away in
            // fullscreen; `exitFullscreenButton` in the content Box below is
            // the only way back once it does. System Back (button or
            // gesture) still works regardless, so leaving the reader
            // entirely is never blocked by this.
            if (!isFullscreen) {
                TopAppBar(
                    // No work/section title in the bar -- ReaderHeader (the
                    // first item in the list below) already carries it, and an
                    // empty title keeps the bar to just its buttons rather than
                    // a title that would have to make room for them.
                    title = {},
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = appState.ui(Ui.BACK),
                            )
                        }
                    },
                    actions = {
                        // Fullscreen, Prosody and Theme are the reading-controls
                        // cluster -- grouped by sitting adjacent in this one
                        // actions row, in that order, matching the iOS layout
                        // this was ported from. Fullscreen only ever enters here
                        // (the bar itself disappears once it's on), so the icon
                        // never needs to show the "exit" state.
                        IconButton(onClick = { isFullscreen = true }) {
                            Icon(
                                Icons.Filled.OpenInFull,
                                contentDescription = appState.ui(Ui.FULLSCREEN_TOGGLE),
                                tint = palette.secondaryText,
                            )
                        }
                        // Follow recitation, only where there is a timed
                        // recitation to follow. Also a switch in Settings.
                        if (hasTimedRecitation) {
                            IconButton(onClick = {
                                val on = !appState.followRecitation
                                appState.updateFollowRecitation(on)
                                scope.launch {
                                    prosodyHost.currentSnackbarData?.dismiss()
                                    prosodyHost.showSnackbar(
                                        appState.ui(if (on) Ui.FOLLOW_RECITATION_ON else Ui.FOLLOW_RECITATION_OFF),
                                        duration = SnackbarDuration.Short,
                                    )
                                }
                            }) {
                                Icon(
                                    Icons.Filled.GraphicEq,
                                    contentDescription = appState.ui(Ui.FOLLOW_RECITATION),
                                    tint = if (appState.followRecitation) accent else palette.secondaryText,
                                )
                            }
                        }
                        // Only under Tamil: the romanisations show vowel length in
                        // their spelling already, and the marks would be annotating
                        // a script the verse was not composed in. Hidden rather
                        // than disabled -- a dead control in the app bar reads as
                        // broken, and the script is only ever changed from
                        // Settings, so nobody watches the bar reflow.
                        if (appState.scriptChoice == ScriptChoice.TAMIL) {
                            IconButton(onClick = {
                                val on = appState.toggleSyllableMarks()
                                scope.launch {
                                    prosodyHost.currentSnackbarData?.dismiss()
                                    prosodyHost.showSnackbar(
                                        appState.ui(if (on) Ui.PROSODY_ON else Ui.PROSODY_OFF),
                                        duration = SnackbarDuration.Short,
                                    )
                                }
                            }) {
                                Icon(
                                    Icons.Filled.Numbers,
                                    contentDescription = appState.ui(Ui.PROSODY_TOGGLE),
                                    tint = if (appState.showSyllableMarks) accent else palette.secondaryText,
                                )
                            }
                        }
                        // While a global appearance dictates the palette (High
                        // Contrast, or a forced Dark) the reader's own picker is
                        // hidden rather than sitting there appearing to do nothing.
                        if (!readerThemeIsForced(appState)) {
                            Box {
                                IconButton(onClick = { themeMenuOpen = true }) {
                                    Icon(
                                        themeIcon(theme),
                                        contentDescription = appState.ui(Ui.CHANGE_THEME),
                                    )
                                }
                                DropdownMenu(
                                    expanded = themeMenuOpen,
                                    onDismissRequest = { themeMenuOpen = false },
                                ) {
                                    // Auto follows Appearance and the time of
                                    // day; the tick marks the active choice.
                                    val selectedCheck: @Composable (Boolean) -> Unit = { on ->
                                        if (on) Icon(Icons.Filled.Check, contentDescription = null)
                                    }
                                    DropdownMenuItem(
                                        text = { Text(appState.ui(Ui.THEME_AUTO)) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.BrightnessMedium, contentDescription = null)
                                        },
                                        trailingIcon = { selectedCheck(!appState.readerThemeIsManual) },
                                        onClick = {
                                            appState.useAutomaticReaderTheme()
                                            themeMenuOpen = false
                                        },
                                    )
                                    ReaderThemeChoice.pickable.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(themeLabel(appState, option)) },
                                            leadingIcon = {
                                                Icon(themeIcon(option), contentDescription = null)
                                            },
                                            trailingIcon = {
                                                selectedCheck(appState.readerThemeIsManual && appState.theme == option)
                                            },
                                            onClick = {
                                                appState.updateTheme(option)
                                                themeMenuOpen = false
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = palette.background,
                        titleContentColor = palette.text,
                        actionIconContentColor = palette.secondaryText,
                        navigationIconContentColor = palette.text,
                    ),
                )
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "header") {
                    ReaderHeader(work = work, palette = palette)
                }

                if (decadEssence != null) {
                    item(key = "decadEssence") {
                        DecadEssenceCard(
                            accent = accent,
                            palette = palette,
                            onClick = {
                                essenceSheet = EssenceTarget(null, decadEssence)
                            },
                        )
                    }
                }

                if (previous != null) {
                    item(key = "prev") {
                        AdjacentSectionCard(
                            target = previous,
                            isNext = false,
                            palette = palette,
                            accent = accent,
                            onClick = { onOpenSection(previous.id, null) },
                        )
                    }
                }

                if (thaniyan != null) {
                    item(key = "thaniyan") {
                        ThaniyanCard(text = thaniyan, palette = palette)
                    }
                }

                items(
                    count = stanzas.size,
                    // addressKey, not key: every Thirumadal couplet shares
                    // the plain key "…#2674", and a repeated item key throws.
                    key = { section.addressKey(stanzas[it]) },
                ) { index ->
                    val stanza = stanzas[index]
                    when {
                        stanza.isDescription -> DecadeDescription(stanza.text, palette, accent)
                        stanza.isHeading -> AttributionHeader(stanza.text, accent)
                        stanza.isSalutation -> SalutationLine(stanza.text, palette)
                        stanza.isAdivaravu -> AdivaravuLine(stanza.text, palette)
                        else -> StanzaCard(
                            stanza = stanza,
                            section = section,
                            work = work,
                            palette = palette,
                            accent = accent,
                            follow = when {
                                followIndex != null ->
                                    if (followIndex == stanza.index) FollowState.CURRENT else FollowState.DIMMED
                                appState.highlightOnScroll && topPasuramIndex == index -> FollowState.CURRENT
                                else -> FollowState.OFF
                            },
                            onShowEssence = { essence ->
                                essenceSheet = EssenceTarget(stanza.number, essence)
                            },
                        )
                    }
                }

                if (next != null) {
                    item(key = "next") {
                        AdjacentSectionCard(
                            target = next,
                            isNext = true,
                            palette = palette,
                            accent = accent,
                            onClick = { onOpenSection(next.id, null) },
                        )
                    }
                }
            }

            // A hairline under the app bar showing how far through the section
            // the reader has got. Suppressed in fullscreen along with the
            // font-size control below -- see isFullscreen's own comment.
            if (!isFullscreen) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(palette.secondaryText.copy(alpha = 0.15f)),
                )
                Box(
                    Modifier
                        .fillMaxWidth(animatedProgress)
                        .height(3.dp)
                        .background(accent)
                        .semantics {
                            contentDescription = appState.ui(Ui.READING_PROGRESS)
                        },
                )

                if (followsThisPage && followDetached) {
                    FilledTonalButton(
                        onClick = { followDetached = false },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp),
                    ) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(appState.ui(Ui.FOLLOW_RECITATION_RESUME))
                    }
                }

                FontSizeControl(
                    expanded = fontBarExpanded,
                    onExpandedChange = { fontBarExpanded = it },
                    palette = palette,
                    appState = appState,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp),
                )
            } else {
                // The only chrome left once fullscreen is on: a small
                // floating circle over the top-trailing corner of the text,
                // the one way back to the app bar (besides system Back,
                // which leaves the reader outright). windowInsetsPadding
                // stands in for the status-bar clearance the app bar would
                // otherwise have provided.
                FilledTonalIconButton(
                    onClick = { isFullscreen = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(16.dp)
                        .size(40.dp),
                ) {
                    Icon(
                        Icons.Filled.CloseFullscreen,
                        contentDescription = appState.ui(Ui.EXIT_FULLSCREEN),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    essenceSheet?.let { target ->
        EssenceSheet(
            number = target.number,
            essence = target.essence,
            palette = palette,
            accent = accent,
            onDismiss = { essenceSheet = null },
        )
    }
}

private data class EssenceTarget(val number: Int?, val essence: Essence?)

/** A pasuram's part in a followed recitation, as lyrics show it: the one
 *  being recited is ringed, the rest are quietened. */
enum class FollowState { OFF, CURRENT, DIMMED }

@Composable
private fun ReaderHeader(
    work: Work?,
    palette: ReaderPalette,
) {
    val appState = LocalAppState.current
    if (work == null) return
    Column(
        modifier = Modifier.padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = work.title(appState.scriptChoice),
            style = MaterialTheme.typography.headlineSmall,
            color = palette.text,
        )
        // Tamil puts the attribution after the author's name, English before.
        val author = work.author(appState.scriptChoice)
        val composed = appState.ui(Ui.COMPOSED_BY)
        Text(
            text = if (appState.scriptChoice == ScriptChoice.TAMIL) {
                "$author $composed"
            } else {
                "$composed $author"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondaryText,
        )
    }
}

/**
 * One pasuram, with bookmark, share and the essence affordance. Also used by
 * a Divya Desam's page, so a temple's pasurams read exactly as in the reader.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun StanzaCard(
    stanza: Stanza,
    section: BookSection,
    work: Work?,
    palette: ReaderPalette,
    accent: Color,
    onShowEssence: (Essence?) -> Unit,
    follow: FollowState = FollowState.OFF,
) {
    val appState = LocalAppState.current
    val repository = LocalRepository.current
    val context = LocalContext.current
    val key = section.key(stanza)
    val followAlpha by animateFloatAsState(
        if (follow == FollowState.DIMMED) 0.4f else 1f,
        label = "followAlpha",
    )
    val bookmarked = appState.isBookmarked(key)
    val essence = stanza.number?.let { repository.essence(it, section.id) }

    val fontFamily = ReadingFonts.family(context, appState.fontChoice, appState.scriptChoice)
    val size = appState.fontSize.sp
    val lineHeight = appState.fontSize * ReadingFonts.lineHeightMultiplier(appState.scriptChoice)

    var essenceMenuOpen by remember { mutableStateOf(false) }
    var shareMenuOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Long-press anywhere on the card opens Add to Collection, per an
    // explicit decision to use the card rather than the pasuram-number
    // badge. Note this does take over the card's long-press from the verse
    // text's own long-press-to-select — the exact trade the badge placement
    // was originally chosen to avoid — so long-pressing a verse now opens
    // this sheet instead of starting a text selection.
    var addToCollectionOpen by remember { mutableStateOf(false) }

    if (addToCollectionOpen) {
        AddToCollectionSheet(pasuramKey = key, onDismiss = { addToCollectionOpen = false })
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = {}, onLongClick = { addToCollectionOpen = true }),
        shape = MaterialTheme.shapes.large,
        color = when {
            // The pasuram being recited takes a wash of the accent as well
            // as the ring, so it stands out on a pale page too.
            follow == FollowState.CURRENT ->
                accent.copy(alpha = 0.14f).compositeOver(palette.card)
            stanza.repeatsTwice -> repeatHighlight(palette)
            else -> palette.card
        },
        border = if (follow == FollowState.CURRENT) {
            androidx.compose.foundation.BorderStroke(2.5.dp, accent)
        } else {
            palette.cardBorder?.let { border ->
                androidx.compose.foundation.BorderStroke(
                    width = if (bookmarked) 2.5.dp else 1.5.dp,
                    color = if (bookmarked) accent else border,
                )
            }
        },
        tonalElevation = if (palette.cardBorder == null) 1.dp else 0.dp,
    ) {
        Column(
            modifier = Modifier
                .graphicsLayer { alpha = followAlpha }
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (stanza.number != null) {
                    Box {
                        Surface(
                            shape = CircleShape,
                            color = accent.copy(alpha = 0.12f),
                            // The essence action hangs off the number badge,
                            // not the card, so a long press inside the verse
                            // still selects text.
                            modifier = Modifier.pointerInput(essence) {
                                if (essence == null) return@pointerInput
                                detectTapGestures(
                                    onLongPress = { essenceMenuOpen = true },
                                )
                            },
                        ) {
                            Text(
                                text = "${appState.ui(Ui.PASURAM)} ${stanza.label}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = essenceMenuOpen,
                            onDismissRequest = { essenceMenuOpen = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(appState.ui(Ui.EXPLAIN_DEFINE)) },
                                leadingIcon = {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                },
                                onClick = {
                                    essenceMenuOpen = false
                                    onShowEssence(essence)
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { appState.toggleBookmark(key) }) {
                    Icon(
                        imageVector = if (bookmarked) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = appState.ui(
                            if (bookmarked) Ui.REMOVE_BOOKMARK else Ui.ADD_BOOKMARK,
                        ),
                        tint = if (bookmarked) accent else palette.secondaryText,
                    )
                }
                // A menu rather than a single action: there are two honest
                // answers now, and the system share sheet cannot ask. The
                // card is offered first because it is the new one and the one
                // worth seeing; the text share is unchanged underneath it.
                Box {
                    IconButton(onClick = { shareMenuOpen = true }) {
                        Icon(
                            Icons.Filled.Share,
                            contentDescription = appState.ui(Ui.SHARE),
                            tint = palette.secondaryText,
                        )
                    }
                    DropdownMenu(
                        expanded = shareMenuOpen,
                        onDismissRequest = { shareMenuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(appState.ui(Ui.SHARE_AS_IMAGE)) },
                            leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                            onClick = {
                                shareMenuOpen = false
                                val pasuram = buildSharedPasuram(appState, stanza, section, work)
                                val caption = buildShareText(appState, stanza, section, work)
                                // Off the main thread: a 1414x2000 bitmap and
                                // its text layout are not free, and this runs
                                // from a tap in a scrolling list.
                                scope.launch {
                                    val bitmap = withContext(Dispatchers.Default) {
                                        ShareCardRenderer.render(context, pasuram)
                                    }
                                    if (bitmap != null) {
                                        sharePasuramImage(context, bitmap, pasuram.fileName, caption)
                                    } else {
                                        shareText(context, caption)
                                    }
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(appState.ui(Ui.SHARE_AS_TEXT)) },
                            leadingIcon = { Icon(Icons.Filled.Notes, contentDescription = null) },
                            onClick = {
                                shareMenuOpen = false
                                shareText(context, buildShareText(appState, stanza, section, work))
                            },
                        )
                    }
                }
            }

            SelectionContainer {
                Text(
                    text = stanzaAnnotatedText(
                        stanza,
                        marks = if (appState.syllableMarksActive) {
                            SpanStyle(
                                fontSize = size * 0.42f,
                                baselineShift = BaselineShift(-0.38f),
                                fontWeight = FontWeight.SemiBold,
                                color = palette.secondaryText,
                            )
                        } else {
                            null
                        },
                    ),
                    style = TextStyle(
                        fontFamily = fontFamily,
                        fontSize = size,
                        lineHeight = lineHeight.sp,
                        color = palette.text,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * The same pasuram as a card. Values only -- no composable, no repository --
 * so the render can be handed to a background dispatcher.
 */
private fun buildSharedPasuram(
    appState: AppState,
    stanza: Stanza,
    section: BookSection,
    work: Work?,
): SharedPasuram {
    val prelude = stanza.preludeEnd?.let { stanza.text.substring(0, it).trim() }
    val verse = stanza.preludeEnd?.let { stanza.text.substring(it).trim() } ?: stanza.text
    return SharedPasuram(
        heading = stanza.label?.let { "${appState.ui(Ui.PASURAM)} $it" }
            ?: section.title(appState.scriptChoice),
        prelude = prelude,
        verse = verse,
        attribution = "— ${work?.title(appState.scriptChoice) ?: section.title(appState.scriptChoice)}, " +
            appState.ui(Ui.FULL_BOOK_NAME),
        script = appState.scriptChoice,
        font = appState.fontChoice,
        time = ShareCardTime.current(),
    )
}

private fun buildShareText(
    appState: AppState,
    stanza: Stanza,
    section: BookSection,
    work: Work?,
): String = buildString {
    stanza.label?.let { appendLine("${appState.ui(Ui.PASURAM)} $it") }
    appendLine(stanza.text)
    appendLine()
    val source = work?.title(appState.scriptChoice) ?: section.title(appState.scriptChoice)
    append("— $source, ${appState.ui(Ui.FULL_BOOK_NAME)}")
}

/** The closing homage to the Azhwar ("பெரியாழ்வார் திருவடிகளே சரணம்"), set as
 *  one bold line under the last pasuram rather than inside its card. */
@Composable
private fun SalutationLine(text: String, palette: ReaderPalette) {
    val appState = LocalAppState.current
    val context = LocalContext.current
    Text(
        text = text,
        style = TextStyle(
            fontFamily = ReadingFonts.family(context, appState.fontChoice, appState.scriptChoice),
            fontSize = appState.fontSize.sp,
            fontWeight = FontWeight.Bold,
            color = palette.text,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
    )
}

/**
 * A decade's closing அடிவரவு, after the last card: the label in bold, the
 * opening words in italics, in the quieter text colour, as on iOS.
 */
@Composable
private fun AdivaravuLine(text: String, palette: ReaderPalette) {
    val appState = LocalAppState.current
    val context = LocalContext.current
    val colon = text.indexOf(':')
    val label = if (colon > 0) text.substring(0, colon) else ""
    val body = if (colon > 0) text.substring(colon + 1).trim() else ""
    val styled = buildAnnotatedString {
        if (label.isNotEmpty() && body.isNotEmpty()) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("$label: ") }
            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(body) }
        } else {
            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(text) }
        }
    }
    Text(
        text = styled,
        style = TextStyle(
            fontFamily = ReadingFonts.family(context, appState.fontChoice, appState.scriptChoice),
            fontSize = (appState.fontSize * 0.88f).sp,
            lineHeight = (appState.fontSize * 0.88f * 1.45f).sp,
            color = palette.secondaryText,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
    )
}

/**
 * The decad-heading block that opens each thirumozhi section: reference line,
 * decad name, and an optional parenthetical theme.
 */
@Composable
private fun DecadeDescription(
    text: String,
    palette: ReaderPalette,
    accent: Color,
) {
    val lines = remember(text) {
        text.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        lines.firstOrNull()?.let { first ->
            if (first.startsWith("(")) {
                Text(
                    text = first,
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = palette.secondaryText,
                    textAlign = TextAlign.Center,
                )
            } else {
                Text(
                    text = first,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                )
            }
        }
        if (lines.size > 1) {
            Text(
                text = lines[1],
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.text,
                textAlign = TextAlign.Center,
            )
        }
        if (lines.size > 2) {
            Text(
                text = lines.drop(2).joinToString(" "),
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                color = palette.secondaryText,
                textAlign = TextAlign.Center,
            )
        }
        Box(
            Modifier
                .padding(top = 6.dp)
                .width(64.dp)
                .height(1.5.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.30f)),
        )
    }
}

/** Attribution lines like "நாதமுனிகள் அருளிச் செய்தது". */
/**
 * A rare few pasurams (5 across the whole corpus) carry a short editorial
 * prelude before the verse itself begins — e.g. Adhigarasangraham's
 * Pasuram 41. The split point is [Stanza.preludeEnd] (parsed and stripped
 * of its marker character upstream in StanzaParser, so [Stanza.text] itself
 * is always clean); this renders that leading span in italics and the rest
 * normally. Stanzas without a prelude render unchanged.
 */
private fun stanzaAnnotatedText(stanza: Stanza, marks: SpanStyle?): AnnotatedString {
    fun body(s: String) = if (marks == null) AnnotatedString(s) else syllableMarked(s, marks)
    val end = stanza.preludeEnd
    if (end == null || end <= 0 || end > stanza.text.length) return body(stanza.text)
    return buildAnnotatedString {
        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(body(stanza.text.substring(0, end))) }
        append(body(stanza.text.substring(end)))
    }
}

/**
 * The verse with a small number after each syllable: 1 for குறில், 2 for
 * நெடில்.
 *
 * Inline rather than positioned under each syllable, which is what keeps it
 * to a single AnnotatedString -- selection, wrapping and the reader's themes
 * all keep working, and nothing is placed by coordinate, so Tamil's pre-base
 * vowel signs (ெ ே ை ொ ோ ௌ, stored after their consonant but drawn before
 * it) never have to be reasoned about.
 *
 * Built here, in the UI, and never in the model: share text, the clipboard
 * and search all keep reading [Stanza.text], so the numbers cannot leak into
 * anything a reader sends or searches.
 */
private fun syllableMarked(text: String, mark: SpanStyle): AnnotatedString =
    buildAnnotatedString {
        for (segment in TamilProsody.scan(text)) {
            when (segment) {
                is TamilProsody.Segment.Other -> append(segment.text)
                is TamilProsody.Segment.Syllable -> {
                    append(segment.text)
                    withStyle(mark) { append(if (segment.long) "2" else "1") }
                }
            }
        }
    }

@Composable
internal fun AttributionHeader(text: String, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Rule(accent, Modifier.weight(1f))
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            textAlign = TextAlign.Center,
        )
        Rule(accent, Modifier.weight(1f))
    }
}

/**
 * The invocatory verse that opens every Desika Prabandham work — a prelude
 * to the work as a whole, not to any single pasuram, so it renders as its
 * own card above Pasuram 1 rather than folded into it. Italic red, a
 * theme-independent styling choice (matching the printed convention of
 * setting a taniyan apart in red ink) rather than pulled from the reader
 * palette, which otherwise varies across light/sepia/night.
 */
@Composable
private fun ThaniyanCard(text: String, palette: ReaderPalette) {
    val thaniyanRed = Color(0xFFA1272E)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = palette.card,
        border = palette.cardBorder?.let { androidx.compose.foundation.BorderStroke(1.dp, it) },
        tonalElevation = if (palette.cardBorder == null) 1.dp else 0.dp,
    ) {
        Text(
            text = text,
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            style = MaterialTheme.typography.bodyLarge,
            fontStyle = FontStyle.Italic,
            color = thaniyanRed,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Rule(accent: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(1.5.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.35f)),
    )
}

@Composable
private fun DecadEssenceCard(
    accent: Color,
    palette: ReaderPalette,
    onClick: () -> Unit,
) {
    val appState = LocalAppState.current
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = accent.copy(alpha = 0.10f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.AutoMirrored.Filled.MenuBook,
                contentDescription = null,
                tint = accent,
            )
            Text(
                text = appState.ui(Ui.DECAD_ESSENCE),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = palette.text,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AdjacentSectionCard(
    target: BookSection,
    isNext: Boolean,
    palette: ReaderPalette,
    accent: Color,
    onClick: () -> Unit,
) {
    val appState = LocalAppState.current
    val caption = appState.ui(if (isNext) Ui.NEXT_SECTION else Ui.PREVIOUS_SECTION)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = palette.card,
        border = palette.cardBorder?.let {
            androidx.compose.foundation.BorderStroke(1.5.dp, it)
        },
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = if (isNext) Alignment.Start else Alignment.End,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = caption,
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondaryText,
            )
            Text(
                text = target.title(appState.scriptChoice),
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
            )
        }
    }
}

/**
 * The text-size control: a small button that expands into a slider and folds
 * itself away again, so it is available without sitting on top of the verses.
 */
@Composable
private fun FontSizeControl(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    palette: ReaderPalette,
    appState: AppState,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        if (expanded) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("A", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = appState.fontSize,
                        onValueChange = { appState.updateFontSize(it) },
                        valueRange = AppState.MIN_FONT_SIZE..AppState.MAX_FONT_SIZE,
                        steps = (AppState.MAX_FONT_SIZE - AppState.MIN_FONT_SIZE).toInt() - 1,
                        modifier = Modifier
                            .width(200.dp)
                            .semantics {
                                contentDescription = appState.ui(Ui.FONT_SIZE)
                            },
                    )
                    Text("A", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { onExpandedChange(false) }) {
                        Icon(
                            Icons.Filled.FormatSize,
                            contentDescription = appState.ui(Ui.DONE),
                        )
                    }
                }
            }
        } else {
            FilledTonalIconButton(
                onClick = { onExpandedChange(true) },
                modifier = Modifier.size(52.dp),
            ) {
                Icon(
                    Icons.Filled.FormatSize,
                    contentDescription = appState.ui(Ui.FONT_SIZE),
                )
            }
        }
    }
}

private fun themeLabel(appState: AppState, theme: ReaderThemeChoice): String = when (theme) {
    ReaderThemeChoice.LIGHT -> appState.ui(Ui.THEME_LIGHT_READER)
    ReaderThemeChoice.SEPIA -> appState.ui(Ui.THEME_SEPIA)
    ReaderThemeChoice.NIGHT -> appState.ui(Ui.THEME_NIGHT)
    ReaderThemeChoice.CONTRAST_LIGHT, ReaderThemeChoice.CONTRAST_DARK ->
        appState.ui(Ui.THEME_HIGH_CONTRAST)
}

private fun themeIcon(theme: ReaderThemeChoice) = when (theme) {
    ReaderThemeChoice.LIGHT -> Icons.Filled.LightMode
    ReaderThemeChoice.SEPIA -> Icons.AutoMirrored.Filled.MenuBook
    ReaderThemeChoice.NIGHT -> Icons.Filled.Bedtime
    ReaderThemeChoice.CONTRAST_LIGHT, ReaderThemeChoice.CONTRAST_DARK -> Icons.Filled.Visibility
}
