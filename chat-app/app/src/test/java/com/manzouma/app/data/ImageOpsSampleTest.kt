package com.manzouma.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A big photo is decoded at a sample size that fits the phone's memory, and the size is worked
 * out from the picture's own bounds - never a guess, never a full decode first.
 */
class ImageOpsSampleTest {

    @Test
    fun aPictureThatAlreadyFitsIsNotSampled() {
        assertEquals(1, ImageOps.sampleFor(1080, 1920))
        assertEquals(1, ImageOps.sampleFor(0, 0))
        assertEquals(1, ImageOps.sampleFor(-1, 500))
    }

    @Test
    fun aHugePictureIsSampledDownIntoTheBudget() {
        // 8000 x 6000 = 48 megapixels, twice the 24 MP budget: one halving is enough.
        assertEquals(2, ImageOps.sampleFor(8000, 6000))
        val sampled = (8000 / 2).toLong() * (6000 / 2)
        assertTrue("sampled pixels stay inside the budget", sampled <= 24_000_000L)
    }

    @Test
    fun aPhoneCameraPanoramaIsSampledUntilItFits() {
        // 20000 x 4000 = 80 megapixels: one halving is 20 MP, inside the 24 MP budget.
        val sample = ImageOps.sampleFor(20000, 4000)
        assertTrue("sampling actually happened", sample > 1)
        val pixels = (20000L / sample) * (4000L / sample)
        assertTrue("sampled pixels stay inside the budget: $pixels", pixels <= 24_000_000L)
    }
}
