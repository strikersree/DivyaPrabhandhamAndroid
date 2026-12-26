package com.srinivaskannan.divyaprabhandham.ads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.srinivaskannan.divyaprabhandham.billing.TipJar
import com.srinivaskannan.divyaprabhandham.data.Ui
import com.srinivaskannan.divyaprabhandham.suite.BundleSheet
import com.srinivaskannan.divyaprabhandham.suite.BundleText
import com.srinivaskannan.divyaprabhandham.ui.theme.LocalAppState

/**
 * The ad-free upsell shown from [AdBanner] — either the permanent "Remove
 * ads" label, or the throttled prompt after returning from a tapped ad. One
 * shared dialog for all three placements rather than three copies, so the
 * offer reads identically everywhere it appears.
 */
@Composable
fun AdFreeOfferDialog(tipJar: TipJar, onDismiss: () -> Unit) {
    val appState = LocalAppState.current
    val product = tipJar.adFreeProduct
    var showBundles by remember { mutableStateOf(false) }

    // In place of the dialog rather than on top of it; closing it ends the offer.
    if (showBundles) {
        TipJarBundleSheet(tipJar, onDismiss)
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(appState.ui(Ui.UNLOCK_AD_FREE)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (product != null) {
                        "${appState.ui(Ui.UNLOCK_AD_FREE_DETAIL)} — ${product.price}"
                    } else {
                        appState.ui(Ui.UNLOCK_AD_FREE_DETAIL)
                    },
                )
                // The bundles, which also remove ads in the other apps (KAN-103).
                if (tipJar.bundleOffers.isNotEmpty()) {
                    OutlinedButton(onClick = { showBundles = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(BundleText.offerButton(!appState.uiEnglish), textAlign = TextAlign.Center)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = product != null,
                onClick = {
                    product?.let { tipJar.purchase(it) }
                    onDismiss()
                },
            ) { Text(appState.ui(Ui.UNLOCK_AD_FREE)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(appState.ui(Ui.CLOSE)) }
        },
    )
}

/** The bundle sheet, wired to this app's store. */
@Composable
fun TipJarBundleSheet(tipJar: TipJar, onDismiss: () -> Unit) {
    BundleSheet(
        app = tipJar.suite.app,
        offers = tipJar.bundleOffers,
        owned = tipJar.suite.owned,
        tamil = !LocalAppState.current.uiEnglish,
        onBuy = tipJar::purchase,
        onRestore = tipJar::restore,
        onDismiss = onDismiss,
    )
}
