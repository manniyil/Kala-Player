package dev.kala.player.util

import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import kotlin.math.abs

/**
 * Fixed "Enhance" filter: gently richer colour, a touch of contrast, mild
 * luma-only sharpening. One on/off preset by design - no levels.
 * This is NOT HDR: no HDR metadata, no tone mapping, the display stays SDR.
 *
 * v2.4: after v2.3's residual speckle in blurry backgrounds and blotchy
 * shadows, every part of the filter now fades to ZERO as luma drops into
 * shadow ([fade]), and sharpening only fires when the 1px and 2px high-pass
 * agree in sign - isolated codec speckle flips or vanishes across scales,
 * real edges persist. All of it runs in one custom GL pass
 * ([LumaEnhanceEffect]) so the fade can be per-pixel.
 */
@UnstableApi
object EnhanceFx {
    const val CONTRAST = 0.06f         // fraction, applied around the 0.5 pivot
    const val SATURATION = 0.08f       // fraction (v2.3's 8 on the -100..100 scale)
    const val BRIGHTNESS = 0.01f       // fraction
    const val SHARP_GAIN = 0.5f
    const val SHARP_THRESHOLD = 0.025f // ~6/255 luma
    const val FADE_LO = 0.06f          // below this luma: filter does nothing at all
    const val FADE_HI = 0.25f          // above this luma: full strength

    /** smoothstep(FADE_LO, FADE_HI, luma) - same curve as the GLSL pass. */
    fun fade(luma: Float): Float {
        val t = ((luma - FADE_LO) / (FADE_HI - FADE_LO)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun saturationFactor(luma: Float): Float = 1f + SATURATION * fade(luma)
    fun contrastFactor(luma: Float): Float = 1f + CONTRAST * fade(luma)
    fun brightnessAdd(luma: Float): Float = BRIGHTNESS * fade(luma)

    /**
     * Sharpen delta for one pixel. [d1] = 1px luma high-pass, [d2] = 2px.
     * Fires only when both are over threshold AND agree in sign (persistent
     * edge), then scaled by the shadow fade.
     */
    fun sharpenDelta(d1: Float, d2: Float, luma: Float): Float =
        if (abs(d1) >= SHARP_THRESHOLD && abs(d2) >= SHARP_THRESHOLD * 0.5f && d1 * d2 > 0f)
            SHARP_GAIN * d1 * fade(luma)
        else 0f

    fun effects(): List<Effect> = listOf(
        LumaEnhanceEffect(
            gain = SHARP_GAIN,
            threshold = SHARP_THRESHOLD,
            saturation = SATURATION,
            contrast = CONTRAST,
            brightness = BRIGHTNESS,
            fadeLo = FADE_LO,
            fadeHi = FADE_HI
        )
    )
}
