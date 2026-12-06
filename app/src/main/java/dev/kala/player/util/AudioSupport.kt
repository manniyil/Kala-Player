package dev.kala.player.util

import androidx.media3.common.PlaybackException

/**
 * Honest user-facing messages for audio the device (and the bundled FFmpeg
 * fallback) cannot decode. Kept pure so the wording is unit-testable.
 */
object AudioSupport {

    /** Message when playback fails because no renderer supports the format, else null. */
    fun unsupportedErrorMessage(errorCode: Int): String? =
        if (errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED) {
            "This audio format isn't supported"
        } else {
            null
        }

    /**
     * Message when the media has audio tracks but none can be decoded, so playback
     * continues silently. Returns null when there is no audio at all (nothing to warn
     * about) or when at least one audio track is supported or selected.
     */
    fun silentAudioMessage(hasAudioTracks: Boolean, anyAudioSupported: Boolean, anyAudioSelected: Boolean): String? =
        if (hasAudioTracks && !anyAudioSupported && !anyAudioSelected) {
            "Audio format not supported - playing without sound"
        } else {
            null
        }
}
