package dev.kala.player

import dev.kala.player.util.formatDuration
import dev.kala.player.util.formatSeekDelta
import dev.kala.player.util.formatSize
import dev.kala.player.util.seekDragTarget
import dev.kala.player.util.shouldResume
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatTest {
    @Test fun durations() {
        assertEquals("00:00", formatDuration(0))
        assertEquals("00:28", formatDuration(28_000))
        assertEquals("10:34", formatDuration(634_000))
        assertEquals("1:49:49", formatDuration(6_589_000))
        assertEquals("2:49:04", formatDuration(10_144_000))
    }
    @Test fun sizes() {
        assertEquals("0 MB", formatSize(0))
        assertEquals("888 MB", formatSize(888L * 1024 * 1024))
        assertEquals("6.2 GB", formatSize(6_700_000_000L))
    }
    @Test fun seekDelta() {
        assertEquals("+00:30", formatSeekDelta(30_000))
        assertEquals("-00:10", formatSeekDelta(-10_000))
        assertEquals("+01:05", formatSeekDelta(65_000))
    }
    @Test fun seekDragClamps() {
        // full-width drag spans 120 s by default
        assertEquals(60_000L, seekDragTarget(0, 500f, 1000, 600_000))
        assertEquals(0L, seekDragTarget(5_000, -2000f, 1000, 600_000))
        assertEquals(600_000L, seekDragTarget(590_000, 2000f, 1000, 600_000))
        // degenerate inputs never crash
        assertEquals(5_000L, seekDragTarget(5_000, 100f, 0, 600_000))
        assertEquals(5_000L, seekDragTarget(5_000, 100f, 1000, 0))
    }
    @Test fun resumeRules() {
        assertFalse(shouldResume(0, 600_000))           // never started
        assertFalse(shouldResume(2_000, 600_000))        // intro
        assertTrue(shouldResume(120_000, 600_000))       // middle
        assertFalse(shouldResume(595_000, 600_000))      // credits
        assertTrue(shouldResume(60_000, 0))              // unknown duration
    }
}
