package com.srinivaskannan.divyaprabhandham.suite

import com.android.billingclient.api.ProductDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Which of a bundle's Play offers a person is shown (KAN-104). Only in this app: the
 * others share the code but don't have org.json for unit tests.
 */
class SuiteOfferTest {
    private fun offer(rupees: Int, token: String, vararg tags: String) =
        """{"formattedPrice":"₹$rupees.00","priceAmountMicros":${rupees}000000,"priceCurrencyCode":"INR",""" +
            """"offerIdToken":"$token","offerTags":[${tags.joinToString(",") { "\"$it\"" }}]}"""

    /** Play Billing has no public way to make one; this is how the library itself does it. */
    private fun product(vararg offers: String): ProductDetails {
        val json = """{"productId":"suite_all4","type":"inapp","title":"Sannidhi (App)","name":"Sannidhi",""" +
            """"oneTimePurchaseOfferDetails":${offers.first()},""" +
            """"oneTimePurchaseOfferDetailsList":[${offers.joinToString(",")}]}"""
        return ProductDetails::class.java.getDeclaredConstructor(String::class.java)
            .apply { isAccessible = true }.newInstance(json)
    }

    private val full = offer(1199, "full")
    private val lower = offer(999, "owner", SuiteBundle.REMOVE_ADS_OWNER_TAG)

    @Test fun `a new buyer never sees the owners' price, whatever order Play lists them in`() {
        for (details in listOf(product(full, lower), product(lower, full))) {
            val sold = SuiteBundle.ALL_4.forSale(details, boughtRemoveAds = false)!!
            assertEquals("full", sold.offerToken)
            assertEquals(1_199_000_000, sold.priceMicros)
            assertNull(sold.fullPrice)
        }
        assertNull(SuiteBundle.ALL_4.forSale(product(lower), boughtRemoveAds = false))
    }

    @Test fun `someone who bought Remove Ads gets the lower price and sees the full one`() {
        val sold = SuiteBundle.ALL_4.forSale(product(full, lower), boughtRemoveAds = true)!!
        assertEquals("owner", sold.offerToken)
        assertEquals("₹999.00", sold.price)
        assertEquals("₹1199.00", sold.fullPrice?.formatted)
    }

    @Test fun `without an owners' offer, or with a dearer one, everyone pays the full price`() {
        assertEquals("full", SuiteBundle.ALL_4.forSale(product(full), boughtRemoveAds = true)!!.offerToken)
        val dearer = offer(1300, "dearer", SuiteBundle.REMOVE_ADS_OWNER_TAG)
        assertEquals("full", SuiteBundle.ALL_4.forSale(product(full, dearer), boughtRemoveAds = true)!!.offerToken)
    }
}
