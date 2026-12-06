package dev.kala.player

import dev.kala.player.util.MediaSniff
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaSniffTest {

    @Test
    fun recognisesVideoExtensions() {
        assertTrue(MediaSniff.hasVideoExtension("movie.MKV"))
        assertTrue(MediaSniff.hasVideoExtension("clip.mp4"))
        assertTrue(MediaSniff.hasVideoExtension("old.ts"))
        assertFalse(MediaSniff.hasVideoExtension("notes.txt"))
        assertFalse(MediaSniff.hasVideoExtension("www.1TamilMV - movie (2025)"))
    }

    @Test
    fun extensionlessLiteNamesNeedSniffing() {
        // Lite-style name: dots inside but no video extension at the end
        assertFalse(MediaSniff.hasVideoExtension("www.1TamilMV - movie (2025)"))
        assertTrue(MediaSniff.hasVideoExtension("movie.mkv"))
    }

    private fun head(vararg ints: Int): ByteArray =
        ByteArray(400).also { b -> ints.forEachIndexed { i, v -> b[i] = v.toByte() } }

    @Test
    fun sniffsMp4Ftyp() {
        val b = head(0, 0, 0, 0x20, 0x66, 0x74, 0x79, 0x70)
        assertTrue(MediaSniff.looksLikeVideoHeader(b))
    }

    @Test
    fun sniffsMkvEbml() {
        assertTrue(MediaSniff.looksLikeVideoHeader(head(0x1A, 0x45, 0xDF, 0xA3, 0x93)))
    }

    @Test
    fun sniffsTsSyncBytes() {
        val b = ByteArray(400)
        b[0] = 0x47; b[188] = 0x47; b[376] = 0x47
        assertTrue(MediaSniff.looksLikeVideoHeader(b))
    }

    @Test
    fun rejectsJpegAndText() {
        assertFalse(MediaSniff.looksLikeVideoHeader(head(0xFF, 0xD8, 0xFF, 0xE0))) // jpeg
        assertFalse(MediaSniff.looksLikeVideoHeader("hello world this is plain text".toByteArray()))
    }
}
