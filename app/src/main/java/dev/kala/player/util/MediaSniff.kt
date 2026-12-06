package dev.kala.player.util

/** Video file detection by extension and by magic bytes, for the filesystem fallback scan. Pure JVM, unit-tested. */
object MediaSniff {

    val VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "avi", "mov", "webm", "m4v", "3gp", "3g2", "ts", "m2ts",
        "mpg", "mpeg", "wmv", "flv", "vob", "ogv", "rmvb", "divx", "f4v"
    )

    fun hasVideoExtension(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext.isNotEmpty() && ext in VIDEO_EXTENSIONS
    }

    private fun at(b: ByteArray, i: Int, vararg v: Int): Boolean {
        if (b.size < i + v.size) return false
        return v.indices.all { (b[i + it].toInt() and 0xFF) == v[it] }
    }

    /** Recognises common video container magic bytes. Pass at least 380 bytes for TS detection. */
    fun looksLikeVideoHeader(b: ByteArray): Boolean {
        if (at(b, 4, 0x66, 0x74, 0x79, 0x70)) return true // "ftyp": mp4/mov/m4v/3gp
        if (at(b, 0, 0x1A, 0x45, 0xDF, 0xA3)) return true // EBML: mkv/webm
        if (at(b, 0, 0x00, 0x00, 0x01, 0xBA) || at(b, 0, 0x00, 0x00, 0x01, 0xB3)) return true // MPEG PS/video
        if (at(b, 0, 0x52, 0x49, 0x46, 0x46) && at(b, 8, 0x41, 0x56, 0x49, 0x20)) return true // RIFF....AVI
        if (at(b, 0, 0x46, 0x4C, 0x56)) return true // FLV
        if (at(b, 0, 0x30, 0x26, 0xB2, 0x75)) return true // ASF/WMV
        // MPEG-TS: 0x47 sync byte every 188 bytes
        if (b.size >= 377 && (b[0].toInt() and 0xFF) == 0x47 &&
            (b[188].toInt() and 0xFF) == 0x47 && (b[376].toInt() and 0xFF) == 0x47
        ) return true
        return false
    }
}
