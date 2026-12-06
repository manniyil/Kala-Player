package dev.kala.player

import dev.kala.player.util.SubtitleTools
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleToolsTest {

    @Test
    fun detectsUtf8Bom() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte(), 65, 66)
        assertEquals(Charsets.UTF_8, SubtitleTools.detectCharset(bytes))
    }

    @Test
    fun detectsUtf16LeBom() {
        val bytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 65, 0)
        assertEquals("UTF-16LE", SubtitleTools.detectCharset(bytes).name())
    }

    @Test
    fun detectsPlainUtf8() {
        val bytes = "Hello Malayalam: ആണ്".toByteArray(Charsets.UTF_8)
        assertEquals(Charsets.UTF_8, SubtitleTools.detectCharset(bytes))
    }

    @Test
    fun fallsBackToLatin1ForInvalidUtf8() {
        // 0xE9 alone is not valid UTF-8 (café in windows-1252)
        val bytes = byteArrayOf(99, 97, 102, 0xE9.toByte())
        assertEquals("windows-1252", SubtitleTools.detectCharset(bytes).name())
        assertEquals("café", SubtitleTools.decodeToUtf8(bytes))
    }

    @Test
    fun shiftsSrtTimestampsLater() {
        val srt = "1\n00:01:10,500 --> 00:01:12,000\nHello world\n"
        val out = SubtitleTools.shiftTimestamps(srt, "srt", 1500)
        assertTrue(out.contains("00:01:12,000 --> 00:01:13,500"))
        assertTrue(out.contains("Hello world"))
    }

    @Test
    fun shiftsVttNegativeClampsAtZero() {
        val vtt = "WEBVTT\n\n00:00:01.000 --> 00:00:03.000\nHi\n"
        val out = SubtitleTools.shiftTimestamps(vtt, "vtt", -5000)
        assertTrue(out.contains("00:00:00.000"))
    }

    @Test
    fun shiftsAssDialogueTimes() {
        val ass = "Dialogue: 0,0:09:15.60,0:09:18.20,Default,,0,0,0,,Some text 00:00:00,000\n"
        val out = SubtitleTools.shiftTimestamps(ass, "ass", 2000)
        assertTrue(out.contains("0:09:17.60,0:09:20.20"))
        // the srt-looking token inside cue text must stay untouched by ass shifting
        assertTrue(out.contains("Some text 00:00:00,000"))
    }

    @Test
    fun zeroOffsetLeavesTextAlone() {
        val srt = "1\n00:01:10,500 --> 00:01:12,000\nHello\n"
        assertEquals(srt, SubtitleTools.shiftTimestamps(srt, "srt", 0))
    }

    @Test
    fun mimeTypes() {
        assertEquals("application/x-subrip", SubtitleTools.mimeTypeFor("srt"))
        assertEquals("text/vtt", SubtitleTools.mimeTypeFor("vtt"))
        assertEquals("text/x-ssa", SubtitleTools.mimeTypeFor("ass"))
    }

    @Test
    fun stripsUtf8BomFromDecodedText() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "1\n".toByteArray()
        assertEquals("1\n", SubtitleTools.decodeToUtf8(bytes))
    }

    @Test
    fun detectsUtf16WithoutBom() {
        val le = "1\n00:00:01,000 --> 00:00:02,000\nHi\n".toByteArray(Charsets.UTF_16LE)
        assertEquals("UTF-16LE", SubtitleTools.detectCharset(le).name())
        val be = "1\n00:00:01,000 --> 00:00:02,000\nHi\n".toByteArray(Charsets.UTF_16BE)
        assertEquals("UTF-16BE", SubtitleTools.detectCharset(be).name())
        assertTrue(SubtitleTools.decodeToUtf8(le).contains("Hi"))
    }

    @Test
    fun shiftsShortVttTimes() {
        val vtt = "WEBVTT\n\n01:05.250 --> 01:07.000\nHi\n"
        val out = SubtitleTools.shiftTimestamps(vtt, "vtt", 2000)
        assertTrue(out, out.contains("00:01:07.250 --> 00:01:09.000"))
    }

    @Test
    fun srtCueTextWithTimeTokenIsUntouched() {
        val srt = "1\n00:00:10,000 --> 00:00:12,000\nMeet at 00:05:00,000 sharp\n"
        val out = SubtitleTools.shiftTimestamps(srt, "srt", 1000)
        assertTrue(out.contains("00:00:11,000 --> 00:00:13,000"))
        assertTrue(out.contains("Meet at 00:05:00,000 sharp"))
    }

    @Test
    fun assTwoDigitHourNotCorrupted() {
        val ass = "Dialogue: 0,10:00:00.00,10:00:05.00,Default,,0,0,0,,x\n"
        val out = SubtitleTools.shiftTimestamps(ass, "ass", 1000)
        assertTrue(out, out.contains("10:00:01.00,10:00:06.00"))
    }

    @Test
    fun crlfSurvivesShift() {
        val srt = "1\r\n00:00:01,000 --> 00:00:02,000\r\nHi\r\n"
        val out = SubtitleTools.shiftTimestamps(srt, "srt", 500)
        assertTrue(out.contains("00:00:01,500 --> 00:00:02,500"))
        assertTrue(out.contains("1\r\n00:00:01,500 --> 00:00:02,500\r\nHi\r\n"))
    }

    @Test
    fun rejectsFilesThatAreNotSubtitles() {
        assertTrue(!SubtitleTools.looksLikeSubtitles("", "srt"))
        assertTrue(!SubtitleTools.looksLikeSubtitles("just some notes", "txt"))
        assertTrue(!SubtitleTools.looksLikeSubtitles("[Script Info]\nTitle: x\n", "ass"))
        assertTrue(SubtitleTools.looksLikeSubtitles("1\n00:00:01,000 --> 00:00:02,000\nHi\n", "srt"))
        assertTrue(SubtitleTools.looksLikeSubtitles("WEBVTT\n\n00:01.000 --> 00:02.000\nHi\n", "vtt"))
        assertTrue(SubtitleTools.looksLikeSubtitles("[Events]\nDialogue: 0,0:00:01.00,0:00:02.00,D,,0,0,0,,x", "ass"))
        assertTrue(SubtitleTools.looksLikeSubtitles("<tt><body><div><p begin=\"1s\">x</p></div></body></tt>", "ttml"))
    }

    @Test
    fun canShiftOnlyKnownTextFormats() {
        assertTrue(SubtitleTools.canShift("SRT"))
        assertTrue(!SubtitleTools.canShift("ttml"))
    }
}
