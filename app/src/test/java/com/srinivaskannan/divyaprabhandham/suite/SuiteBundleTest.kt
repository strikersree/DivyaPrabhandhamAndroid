package com.srinivaskannan.divyaprabhandham.suite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The ad-free bundles (KAN-103). The same in all four apps apart from the package line. */
class SuiteBundleTest {
    private fun offer(bundle: SuiteBundle, rupees: Long) =
        BundleOffer(bundle, bundle.name, "₹$rupees", rupees * 1_000_000, "INR")

    @Test fun `Panniru Thirumurai sells only the bundle that covers it`() {
        assertEquals(listOf(SuiteBundle.ALL_4), SuiteBundle.offeredIn(SuiteApp.PANNIRU_THIRUMURAI))
        assertEquals(listOf(SuiteBundle.ALL_4, SuiteBundle.ALL_3), SuiteBundle.offeredIn(SuiteApp.DIVYA_PRABHANDHAM))
    }

    @Test fun `savings are rounded down and only shown in rupees`() {
        assertEquals(1600, SuiteBundle.ALL_4.listPriceInr)
        assertEquals(1200, SuiteBundle.ALL_3.listPriceInr)
        assertEquals(25, SuiteBundle.ALL_4.savingPercent(1_199_000_000, "INR"))
        assertEquals(16, SuiteBundle.ALL_3.savingPercent(999_000_000, "INR"))
        assertNull(SuiteBundle.ALL_4.savingPercent(14_990_000, "USD"))
        assertNull(SuiteBundle.ALL_3.savingPercent(1_200_000_000, "INR"))
        assertNull(SuiteBundle.ALL_3.savingPercent(1_300_000_000, "INR"))
    }

    @Test fun `debug and release package names are the same app but never mixed`() {
        assertEquals(SuiteApp.DESIKA_STHOTHRAM, SuiteApp.of("com.srinivaskannan.desikasthothram"))
        assertEquals(SuiteApp.DESIKA_STHOTHRAM, SuiteApp.of("com.srinivaskannan.desikasthothram.debug"))
        assertNull(SuiteApp.of("com.example.desikasthothram"))
        assertFalse(SuiteApp.sameBuildKind("com.srinivaskannan.divyadesam", "com.srinivaskannan.divyadesam.debug"))
    }

    @Test fun `every app has its own well-formed signing fingerprints`() {
        val all = SuiteApp.entries.flatMap { app ->
            assertEquals(app.name, 3, app.certificates.size)
            app.certificates
        }
        assertEquals(all.size, all.toSet().size)
        all.forEach { assertTrue(it, Regex("([0-9A-F]{2}:){31}[0-9A-F]{2}").matches(it)) }
    }

    @Test fun `what other apps said survives being written down`() {
        val heard = mapOf(
            SuiteApp.DESIKA_STHOTHRAM to setOf(SuiteBundle.ALL_4, SuiteBundle.ALL_3),
            SuiteApp.DIVYA_DESAMS to setOf(SuiteBundle.ALL_3),
        )
        assertEquals(heard, SuiteFiles.decode(SuiteFiles.encode(heard)))
        assertTrue(SuiteFiles.decode(listOf("", "nonsense", "com.example.app suite_all4", "a b c")).isEmpty())
    }

    @Test fun `bundles are offered until nothing is left to add`() {
        val offers = listOf(offer(SuiteBundle.ALL_4, 1199), offer(SuiteBundle.ALL_3, 999))
        assertTrue(offers.addToWhatIsOwned(emptySet()))
        assertTrue(offers.addToWhatIsOwned(setOf(SuiteBundle.ALL_3)))
        assertFalse(offers.addToWhatIsOwned(setOf(SuiteBundle.ALL_4)))
        assertFalse(emptyList<BundleOffer>().addToWhatIsOwned(emptySet()))
        assertEquals("from ₹999", offers.fromPrice(tamil = false))
        assertEquals("₹1199", offers.take(1).fromPrice(tamil = false))
    }

    @Test fun `a bigger bundle covers the smaller one but not the other way round`() {
        assertTrue(setOf(SuiteBundle.ALL_4).cover(SuiteBundle.ALL_3))
        assertFalse(setOf(SuiteBundle.ALL_3).cover(SuiteBundle.ALL_4))
        assertFalse(emptySet<SuiteBundle>().cover(SuiteBundle.ALL_3))
    }

    @Test fun `the amount off shows decimals only when there are any`() {
        assertEquals("₹1,600", money(1600.0, "INR"))
        assertEquals("₹200.50", money(200.5, "INR"))
    }
}
