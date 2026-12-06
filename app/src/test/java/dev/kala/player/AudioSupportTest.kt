package dev.kala.player

import androidx.media3.common.PlaybackException
import dev.kala.player.util.AudioSupport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioSupportTest {

    @Test
    fun `unsupported format error maps to plain message`() {
        assertEquals(
            "This audio format isn't supported",
            AudioSupport.unsupportedErrorMessage(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED)
        )
    }

    @Test
    fun `other errors keep generic handling`() {
        assertNull(AudioSupport.unsupportedErrorMessage(PlaybackException.ERROR_CODE_DECODING_FAILED))
    }

    @Test
    fun `audio present but undecodable warns`() {
        assertEquals(
            "Audio format not supported - playing without sound",
            AudioSupport.silentAudioMessage(hasAudioTracks = true, anyAudioSupported = false, anyAudioSelected = false)
        )
    }

    @Test
    fun `no audio tracks means no warning`() {
        assertNull(AudioSupport.silentAudioMessage(hasAudioTracks = false, anyAudioSupported = false, anyAudioSelected = false))
    }

    @Test
    fun `supported audio means no warning`() {
        assertNull(AudioSupport.silentAudioMessage(hasAudioTracks = true, anyAudioSupported = true, anyAudioSelected = false))
        assertNull(AudioSupport.silentAudioMessage(hasAudioTracks = true, anyAudioSupported = true, anyAudioSelected = true))
    }
}
