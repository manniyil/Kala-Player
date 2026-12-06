package dev.kala.player

import dev.kala.player.util.EnhanceFx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EnhanceFxTest {

    @Test
    fun `deep shadows get no change at all`() {
        // Below FADE_LO the whole filter must be a no-op
        assertEquals(0f, EnhanceFx.fade(0.0f), 0f)
        assertEquals(0f, EnhanceFx.fade(0.02f), 0f)
        assertEquals(1f, EnhanceFx.saturationFactor(0.02f), 0f)
        assertEquals(1f, EnhanceFx.contrastFactor(0.02f), 0f)
        assertEquals(0f, EnhanceFx.brightnessAdd(0.02f), 0f)
        assertEquals(0f, EnhanceFx.sharpenDelta(0.3f, 0.3f, 0.02f), 0f)
    }

    @Test
    fun `fade reaches full strength above the fade band and is monotonic`() {
        assertEquals(1f, EnhanceFx.fade(0.5f), 0.0001f)
        var prev = -1f
        var l = 0f
        while (l <= 1f) {
            val f = EnhanceFx.fade(l)
            assertTrue(f >= prev)
            prev = f
            l += 0.01f
        }
    }

    @Test
    fun `sharpen fires only on edges persistent across scales`() {
        // Speckle: strong 1px spike that flips or dies at 2px -> no sharpen
        assertEquals(0f, EnhanceFx.sharpenDelta(0.2f, -0.05f, 0.5f), 0f)
        assertEquals(0f, EnhanceFx.sharpenDelta(0.2f, 0.005f, 0.5f), 0f)
        // Below threshold -> no sharpen
        assertEquals(0f, EnhanceFx.sharpenDelta(0.01f, 0.01f, 0.5f), 0f)
        // Real edge: consistent at both scales -> half gain
        assertEquals(0.1f, EnhanceFx.sharpenDelta(0.2f, 0.15f, 0.5f), 0.0001f)
        assertEquals(-0.1f, EnhanceFx.sharpenDelta(-0.2f, -0.15f, 0.5f), 0.0001f)
    }

    @Test
    fun `effect intensities stay gentle and inside valid ranges`() {
        assertTrue(EnhanceFx.CONTRAST in 0f..0.08f)
        assertTrue(EnhanceFx.BRIGHTNESS in 0f..0.03f)
        assertTrue(EnhanceFx.SATURATION in 0f..0.12f)
        assertTrue(EnhanceFx.SHARP_GAIN in 0f..0.6f)
        assertTrue(EnhanceFx.SHARP_THRESHOLD in 0.01f..0.05f)
        assertTrue(EnhanceFx.FADE_LO < EnhanceFx.FADE_HI)
    }

    @Test
    fun `enhance defaults to off`() {
        assertTrue(!dev.kala.player.data.AppPrefs().enhance)
    }
}
