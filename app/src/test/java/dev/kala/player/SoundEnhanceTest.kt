package dev.kala.player

import dev.kala.player.util.SoundEnhancePreset
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundEnhanceTest {

    @Test
    fun `band gains clamp inside a narrow device range`() {
        // Device that only allows +-1dB
        val clamped = SoundEnhancePreset.clampBands(intArrayOf(-100, 100), 5)
        assertArrayEquals(intArrayOf(100, 100, 0, 100, 100), clamped)
    }

    @Test
    fun `band gains pass through a wide device range unchanged`() {
        val clamped = SoundEnhancePreset.clampBands(intArrayOf(-1500, 1500), 5)
        assertArrayEquals(SoundEnhancePreset.EQ_BAND_MB, clamped)
    }

    @Test
    fun `fewer device bands than preset bands is safe`() {
        val clamped = SoundEnhancePreset.clampBands(intArrayOf(-1500, 1500), 3)
        assertEquals(3, clamped.size)
        assertArrayEquals(intArrayOf(250, 100, 0), clamped)
    }

    @Test
    fun `preset stays gentle and inside effect limits`() {
        assertEquals(5, SoundEnhancePreset.EQ_BAND_MB.size)
        assertTrue(SoundEnhancePreset.EQ_BAND_MB.all { it in 0..300 })
        assertTrue(SoundEnhancePreset.BASS_STRENGTH in 0..400)
        assertTrue(SoundEnhancePreset.VIRT_STRENGTH in 0..500)
    }

    @Test
    fun `sound enhance defaults to off`() {
        assertTrue(!dev.kala.player.data.AppPrefs().soundEnhance)
    }
}
