package dev.kala.player.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatDuration(ms: Long): String {
    if (ms < 0) return "0:00"
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) "%.1f GB".format(mb / 1024.0) else "%.0f MB".format(mb)
}

fun formatDate(epochSec: Long): String {
    if (epochSec <= 0) return ""
    return SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(epochSec * 1000))
}

/** Signed delta like +00:30 / -00:10 for the seek gesture overlay. */
fun formatSeekDelta(deltaMs: Long): String {
    val sign = if (deltaMs >= 0) "+" else "-"
    return sign + formatDuration(kotlin.math.abs(deltaMs))
}

/** Gesture seek: full-width horizontal drag spans [fullDragMs]. Result clamped to the video. */
fun seekDragTarget(startMs: Long, dragPx: Float, widthPx: Int, durationMs: Long, fullDragMs: Long = 120_000L): Long {
    if (widthPx <= 0 || durationMs <= 0) return startMs
    val delta = (dragPx / widthPx) * fullDragMs
    return (startMs + delta.toLong()).coerceIn(0L, durationMs)
}

/** True when a saved position is worth resuming: past the intro, not at the credits. */
fun shouldResume(positionMs: Long, durationMs: Long): Boolean {
    if (positionMs < 5_000) return false
    if (durationMs > 0 && positionMs > durationMs - 10_000) return false
    return true
}
