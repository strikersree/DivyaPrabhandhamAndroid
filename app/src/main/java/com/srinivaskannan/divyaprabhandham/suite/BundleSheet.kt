package com.srinivaskannan.divyaprabhandham.suite

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.srinivaskannan.divyaprabhandham.R
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch

// The bundle sheet (KAN-103; iOS: BundleSheet.swift, KAN-84): the apps' splash screens
// fanned out like a hand of cards, the bundles below with their price, what the same
// apps cost one by one struck through, and Buy and Restore purchases.
//
// This file is the same in all four apps apart from its package line and the R import.
// Each app passes in its own store's offers and actions, so nothing here knows TipJar
// or AdFreeStore. The card images are drawable-nodpi/suite_card_*.webp in each app.

/** A bundle as Play sells it to this person. */
data class BundleOffer(
    val bundle: SuiteBundle,
    /** The product's name in the Play Console. */
    val title: String,
    /** The price as Play formats it, in the person's own currency. */
    val price: String,
    val priceMicros: Long,
    val currency: String,
    /** Which of the product's offers this is, for Play's purchase flow. */
    val offerToken: String? = null,
    /** Set when [price] is the lower one: what everyone else pays for the bundle. */
    val fullPrice: FullPrice? = null,
)

data class FullPrice(val formatted: String, val micros: Long)

/** Bought, or part of a bigger one that was. */
fun Set<SuiteBundle>.cover(bundle: SuiteBundle): Boolean = any { it.apps.containsAll(bundle.apps) }

/** "from ₹999", or the one price where only one bundle is sold. */
fun List<BundleOffer>.fromPrice(tamil: Boolean): String? {
    val cheapest = minByOrNull { it.priceMicros } ?: return null
    if (size == 1) return cheapest.price
    return if (tamil) "${cheapest.price} முதல்" else "from ${cheapest.price}"
}

/** Whether a bundle sold here would remove ads somewhere the [owned] ones don't. */
fun List<BundleOffer>.addToWhatIsOwned(owned: Set<SuiteBundle>): Boolean {
    val covered = owned.flatMap { it.apps }.toSet()
    return any { !covered.containsAll(it.bundle.apps) }
}

object BundleText {
    fun rowTitle(tamil: Boolean) = if (tamil) "விளம்பரமில்லாத் தொகுப்புகள்" else "Ad-free bundles"
    fun offerButton(tamil: Boolean) =
        if (tamil) "எல்லாச் செயலிகளிலும் விளம்பரம் நீக்க" else "Remove ads in all the apps"
    fun restore(tamil: Boolean) = if (tamil) "வாங்கியதை மீட்டெடு" else "Restore purchases"
    fun restored(tamil: Boolean) = if (tamil) "மீட்டெடுக்கப்பட்டது" else "Purchases restored"
}

/**
 * @param offers the bundles this app's store has loaded, bigger first.
 * @param owned every bundle known to be owned, bought here or in another app.
 * @param onBuy opens Play's purchase sheet; the result arrives through [owned].
 * @param onRestore asks Play and the other apps again; true when this app is ad-free after.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BundleSheet(
    app: SuiteApp,
    offers: List<BundleOffer>,
    owned: Set<SuiteBundle>,
    tamil: Boolean,
    onBuy: (SuiteBundle) -> Unit,
    onRestore: suspend () -> Boolean,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    // Start on the biggest bundle not already owned.
    var selected by remember {
        mutableStateOf(offers.firstOrNull { !owned.cover(it.bundle) }?.bundle ?: SuiteBundle.offeredIn(app).first())
    }
    val offer = offers.firstOrNull { it.bundle == selected } ?: offers.firstOrNull()
    val bundle = offer?.bundle ?: selected
    var restoring by remember { mutableStateOf(false) }
    var foundNothing by remember { mutableStateOf(false) }

    // Bought (or found by a restore) while the sheet was open: it has done its job.
    val ownedAtOpen = remember { owned }
    LaunchedEffect(owned) { if (!ownedAtOpen.containsAll(owned)) close() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            BundleFan(bundle.apps)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    if (tamil) "செயலிகள் அனைத்திலும் விளம்பரமின்றி" else "Ad-free across the apps",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    bundle.coverage(tamil),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                offers.forEach {
                    OfferRow(it, it.bundle == bundle, owned.cover(it.bundle), tamil) { selected = it.bundle }
                }
            }

            if (offers.any { it.fullPrice != null }) {
                Text(
                    if (tamil) {
                        "இந்தச் செயலியில் விளம்பரங்களை நீக்க ஏற்கனவே பணம் செலுத்தியுள்ளதால், உங்களுக்கு விலை குறைவு."
                    } else {
                        "You already paid to remove ads in this app, so your price is lower."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            Button(
                onClick = { offer?.let { onBuy(it.bundle) } },
                enabled = offer != null && !owned.cover(offer.bundle),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(
                    when {
                        offer == null -> if (tamil) "வாங்க" else "Buy"
                        tamil -> "${offer.title} வாங்க · ${offer.price}"
                        else -> "Buy ${offer.title} · ${offer.price}"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (tamil) "ஒருமுறை வாங்கினால் போதும்; சந்தா இல்லை." else "One-time purchase. No subscription.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                TextButton(
                    enabled = !restoring,
                    onClick = {
                        restoring = true
                        foundNothing = false
                        scope.launch {
                            foundNothing = !onRestore()
                            restoring = false
                        }
                    },
                ) {
                    if (restoring) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(BundleText.restore(tamil))
                    }
                }
                if (foundNothing) {
                    Text(
                        SuiteBundle.restoreHint(tamil),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun OfferRow(offer: BundleOffer, selected: Boolean, owned: Boolean, tamil: Boolean, onSelect: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = shape,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = null)
            Column(Modifier.weight(1f)) {
                Text(offer.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    offer.bundle.tagline(tamil),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                if (owned) {
                    Text(
                        if (tamil) "வாங்கியது" else "Owned",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    return@Column
                }
                Text(offer.price, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val saving = offer.saving(tamil)
                if (saving != null) {
                    Text(
                        saving.first,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textDecoration = TextDecoration.LineThrough,
                    )
                    Text(
                        saving.second,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/**
 * The price struck through, and what is saved on it. For someone paying the lower price
 * that is the bundle's full price, which Play gives in any currency.
 *
 * Otherwise it is the apps bought one by one, and only in rupees: those prices are known
 * in rupees, and turning them into another currency would show a price nobody was charged.
 */
private fun BundleOffer.saving(tamil: Boolean): Pair<String, String>? {
    if (fullPrice != null) {
        val off = money((fullPrice.micros - priceMicros) / 1_000_000.0, currency)
        return fullPrice.formatted to if (tamil) "$off குறைவு" else "$off off"
    }
    val percent = bundle.savingPercent(priceMicros, currency) ?: return null
    return money(bundle.listPriceInr.toDouble(), currency) to if (tamil) "$percent% சேமிப்பு" else "Save $percent%"
}

/** "₹1,600", or "$4.50": decimals only when there are any. */
internal fun money(amount: Double, currency: String): String {
    val locale = if (currency == "INR") Locale.forLanguageTag("en-IN") else Locale.getDefault()
    return NumberFormat.getCurrencyInstance(locale).apply {
        this.currency = Currency.getInstance(currency)
        if (amount % 1.0 == 0.0) maximumFractionDigits = 0
    }.format(amount)
}

/**
 * The apps' splash screens fanned out from the bottom, like a hand of cards. All four
 * cards are always there; one that isn't in the bundle drops away, so switching bundles
 * closes the fan from four to three.
 */
@Composable
private fun BundleFan(apps: List<SuiteApp>) {
    Box(
        // Decorative: the text under it names the apps.
        Modifier.fillMaxWidth().height(250.dp).clearAndSetSemantics { },
        contentAlignment = Alignment.TopCenter,
    ) {
        SuiteApp.entries.forEach { app ->
            val index = apps.indexOf(app)
            val shown = index >= 0
            val fromMiddle = if (shown) index - (apps.size - 1) / 2f else 2f
            val four = apps.size > 3
            val angle by cardSpring(fromMiddle * if (four) 12f else 15f)
            val x by cardSpring(fromMiddle * if (four) 44f else 50f)
            val y by cardSpring(abs(fromMiddle) * 10f + if (shown) 0f else 60f)
            val scale by cardSpring(if (shown) 1f else 0.8f)
            val alpha by cardSpring(if (shown) 1f else 0f)
            Image(
                painterResource(app.card),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    // The middle of the hand in front, as when cards are fanned.
                    .zIndex(if (shown) -abs(fromMiddle) + index * 0.01f else -10f)
                    .graphicsLayer {
                        translationX = x * density
                        translationY = (y + 8f) * density
                        rotationZ = angle
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha.coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .size(width = 126.dp, height = 224.dp)
                    .shadow(10.dp, CARD_SHAPE)
                    .clip(CARD_SHAPE)
                    .border(1.dp, Color.White.copy(alpha = 0.3f), CARD_SHAPE),
            )
        }
    }
}

/** Compose follows the system's "Remove animations" setting by itself. */
@Composable
private fun cardSpring(target: Float) = animateFloatAsState(
    target,
    spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
    label = "card",
)

private val CARD_SHAPE = RoundedCornerShape(14.dp)

private val SuiteApp.card: Int
    @DrawableRes get() = when (this) {
        SuiteApp.DIVYA_PRABHANDHAM -> R.drawable.suite_card_divya_prabhandham
        SuiteApp.DESIKA_STHOTHRAM -> R.drawable.suite_card_desika_sthothram
        SuiteApp.DIVYA_DESAMS -> R.drawable.suite_card_divya_desams
        SuiteApp.PANNIRU_THIRUMURAI -> R.drawable.suite_card_panniru_thirumurai
    }
