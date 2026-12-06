package dev.kala.player.util

import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Locale

/** Encoding detection and timestamp shifting for external subtitle files. Pure JVM, unit-tested. */
object SubtitleTools {

    fun detectCharset(bytes: ByteArray): Charset {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte())
            return Charsets.UTF_8
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte())
            return Charset.forName("UTF-16LE")
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte())
            return Charset.forName("UTF-16BE")
        // UTF-16 without a BOM: mostly-ASCII text has a zero byte in every other position.
        if (bytes.size >= 4) {
            val n = minOf(bytes.size, 2000)
            var evenZero = 0; var oddZero = 0
            for (i in 0 until n) if (bytes[i] == 0.toByte()) { if (i % 2 == 0) evenZero++ else oddZero++ }
            if (oddZero > n / 4 && evenZero < n / 20) return Charset.forName("UTF-16LE")
            if (evenZero > n / 4 && oddZero < n / 20) return Charset.forName("UTF-16BE")
        }
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(bytes))
            Charsets.UTF_8
        } catch (e: Exception) {
            Charset.forName("windows-1252")
        }
    }

    fun decodeToUtf8(bytes: ByteArray): String =
        String(bytes, detectCharset(bytes)).removePrefix("\uFEFF")

    private data class Span(val start: Int, val end: Int, val ms: Long, val pattern: String)

    private fun parseTime(s: String, pattern: String): Long? = runCatching {
        when (pattern) {
            "ass" -> { // H:MM:SS.cc
                val p = s.split(":", ".")
                if (p.size != 4) return null
                p[0].toLong() * 3600000 + p[1].toLong() * 60000 + p[2].toLong() * 1000 + p[3].toLong() * 10
            }
            else -> { // HH:MM:SS,mmm or HH:MM:SS.mmm
                val p = s.split(":", ",", ".")
                if (p.size != 4) return null
                p[0].toLong() * 3600000 + p[1].toLong() * 60000 + p[2].toLong() * 1000 + p[3].toLong()
            }
        }
    }.getOrNull()

    private fun formatTime(ms: Long, pattern: String, sep: Char): String {
        val v = ms.coerceAtLeast(0)
        val h = v / 3600000; val m = (v % 3600000) / 60000; val s = (v % 60000) / 1000
        return if (pattern == "ass") {
            val c = (v % 1000) / 10
            "%d:%02d:%02d.%02d".format(Locale.US, h, m, s, c)
        } else {
            "%02d:%02d:%02d%c%03d".format(Locale.US, h, m, s, sep, v % 1000)
        }
    }

    // "-->" cue lines in srt/vtt. Hours are optional (WebVTT allows MM:SS.mmm).
    private val CUE_TIME = Regex("""(?<![\d:])(?:(\d{1,2}):)?(\d{2}):(\d{2})[,.](\d{3})(?!\d)""")
    private val ASS_TIME = Regex("""(?<![\d:])(\d{1,2}:\d{2}:\d{2}\.\d{2})(?!\d)""")

    fun canShift(extension: String): Boolean =
        extension.lowercase(Locale.US) in setOf("srt", "vtt", "ass", "ssa")

    /** True when the text has real cue timing for its format, so an empty or wrong file is rejected up front. */
    fun looksLikeSubtitles(text: String, extension: String): Boolean = when (extension.lowercase(Locale.US)) {
        "ass", "ssa" -> text.contains("[Events]", ignoreCase = true) && text.contains("Dialogue:")
        "ttml", "xml", "dfxp" -> text.contains("<tt", ignoreCase = true) && text.contains("<p", ignoreCase = true)
        else -> text.lineSequence().any { it.contains("-->") && CUE_TIME.containsMatchIn(it) }
    }

    /**
     * Shifts cue times in an srt/vtt/ass file by [offsetMs] (positive = subtitles appear later).
     * Only the timing lines are touched: "-->" lines for srt/vtt, the start and end fields of
     * Dialogue/Comment lines for ass. Cue text is never rewritten.
     */
    fun shiftTimestamps(text: String, extension: String, offsetMs: Long): String {
        if (offsetMs == 0L) return text
        val ass = extension.lowercase(Locale.US).let { it == "ass" || it == "ssa" }
        return text.split("\n").joinToString("\n") { line ->
            if (ass) {
                if (line.startsWith("Dialogue:") || line.startsWith("Comment:")) {
                    var commas = 0; var cut = line.length
                    for (k in line.indices) if (line[k] == ',' && ++commas == 3) { cut = k; break }
                    val head = ASS_TIME.replace(line.substring(0, cut)) { m ->
                        val ms = parseTime(m.value, "ass") ?: return@replace m.value
                        formatTime(ms + offsetMs, "ass", '.')
                    }
                    head + line.substring(cut)
                } else line
            } else if (line.contains("-->")) {
                CUE_TIME.replace(line) { m ->
                    val h = m.groupValues[1].ifEmpty { "0" }.toLong()
                    val ms = h * 3600000 + m.groupValues[2].toLong() * 60000 +
                        m.groupValues[3].toLong() * 1000 + m.groupValues[4].toLong()
                    val sep = m.value[m.value.length - 4]
                    formatTime(ms + offsetMs, "std", sep)
                }
            } else line
        }
    }

    fun mimeTypeFor(extension: String): String = when (extension.lowercase(Locale.US)) {
        "srt" -> "application/x-subrip"
        "vtt" -> "text/vtt"
        "ass", "ssa" -> "text/x-ssa"
        "ttml", "xml", "dfxp" -> "application/ttml+xml"
        else -> "application/x-subrip"
    }
}
