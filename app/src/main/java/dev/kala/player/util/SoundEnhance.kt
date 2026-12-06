package dev.kala.player.util

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.util.Log

/**
 * One fixed "Sound enhance" preset on Android's audio effects: gentle V-EQ,
 * mild bass boost, virtualizer only when the output supports it.
 * Never called Dolby or Atmos: it is exactly these three stock effects.
 *
 * Effects attach to the player's audio session, which changes whenever the
 * player is rebuilt (decoder switch, Enhance toggle), so [attach] is called
 * on every audio-session change and rebuilds the effects for the new session.
 */
object SoundEnhancePreset {
    // Gentle V: +2.5dB low, +1dB low-mid, flat mid, +1dB high-mid, +1.5dB top
    val EQ_BAND_MB = intArrayOf(250, 100, 0, 100, 150)
    const val BASS_STRENGTH = 300      // of 1000
    const val VIRT_STRENGTH = 400      // of 1000

    fun clampBands(range: IntArray, bandCount: Int): IntArray =
        (0 until bandCount).map { b ->
            val want = EQ_BAND_MB.getOrElse(b) { 0 }
            want.coerceIn(range[0], range[1])
        }.toIntArray()
}

class SoundEnhanceController {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var sessionId: Int = 0

    var enabled: Boolean = false
        private set

    /** True when at least one effect could be created on this device. */
    var supported: Boolean = true
        private set

    fun setEnabled(on: Boolean) {
        enabled = on
        apply()
    }

    /** Call when the player's audio session changes (including player rebuilds). */
    fun attach(newSessionId: Int) {
        if (newSessionId == 0) return
        if (newSessionId != sessionId) {
            releaseAll()
            sessionId = newSessionId
        }
        if (enabled) apply()
    }

    fun release() = releaseAll()

    private fun apply() {
        releaseAll()
        if (!enabled || sessionId == 0) return
        var anyOk = false
        runCatching {
            Equalizer(0, sessionId).apply {
                val bands = numberOfBands.toInt().coerceAtMost(SoundEnhancePreset.EQ_BAND_MB.size)
                val range = bandLevelRange.let { intArrayOf(it[0].toInt(), it[1].toInt()) }
                SoundEnhancePreset.clampBands(range, bands).forEachIndexed { band, mb ->
                    setBandLevel(band.toShort(), mb.toShort())
                }
                enabled = true
            }.also { equalizer = it }
            anyOk = true
        }.onFailure { Log.w("SoundEnhance", "equalizer unavailable", it) }
        runCatching {
            BassBoost(0, sessionId).apply {
                setStrength(SoundEnhancePreset.BASS_STRENGTH.toShort())
                enabled = true
            }.also { bassBoost = it }
            anyOk = true
        }.onFailure { Log.w("SoundEnhance", "bass boost unavailable", it) }
        runCatching {
            Virtualizer(0, sessionId).apply {
                if (strengthSupported) {
                    setStrength(SoundEnhancePreset.VIRT_STRENGTH.toShort())
                    enabled = true
                    anyOk = true
                } else {
                    release()
                }
            }.also { if (it.enabled) virtualizer = it }
        }.onFailure { Log.w("SoundEnhance", "virtualizer unavailable", it) }
        supported = anyOk
    }

    private fun releaseAll() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null; bassBoost = null; virtualizer = null
    }
}
