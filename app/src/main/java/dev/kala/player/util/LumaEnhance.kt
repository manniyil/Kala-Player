package dev.kala.player.util

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram

/**
 * Single-pass "Enhance": gentle saturation/contrast/brightness grade plus
 * luma-only sharpening, ALL faded to zero in shadow luma so dark and noisy
 * areas are left untouched. Chroma is never modified independently: the
 * sharpen delta is added equally to R, G and B, and saturation mixes toward
 * the pixel's own luma. See [EnhanceFx] for the matching unit-tested math.
 */
@UnstableApi
class LumaEnhanceEffect(
    private val gain: Float,
    private val threshold: Float,
    private val saturation: Float,
    private val contrast: Float,
    private val brightness: Float,
    private val fadeLo: Float,
    private val fadeHi: Float
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHighPrecision: Boolean): GlShaderProgram =
        LumaEnhanceShaderProgram(
            gain, threshold, saturation, contrast, brightness, fadeLo, fadeHi, useHighPrecision
        )
}

@UnstableApi
private class LumaEnhanceShaderProgram(
    private val gain: Float,
    private val threshold: Float,
    private val saturation: Float,
    private val contrast: Float,
    private val brightness: Float,
    private val fadeLo: Float,
    private val fadeHi: Float,
    useHighPrecision: Boolean
) : BaseGlShaderProgram(useHighPrecision, /* texturePoolCapacity= */ 1) {

    private val glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
    private var texelSize = floatArrayOf(0f, 0f)

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        texelSize = floatArrayOf(1f / inputWidth, 1f / inputHeight)
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, /* texUnitIndex= */ 0)
            glProgram.setBufferAttribute("aFramePosition", GlUtil.getNormalizedCoordinateBounds(), /* size= */ 4)
            glProgram.setFloatsUniform("uTexelSize", texelSize)
            glProgram.setFloatUniform("uGain", gain)
            glProgram.setFloatUniform("uThreshold", threshold)
            glProgram.setFloatUniform("uSat", saturation)
            glProgram.setFloatUniform("uCon", contrast)
            glProgram.setFloatUniform("uBri", brightness)
            glProgram.setFloatsUniform("uFade", floatArrayOf(fadeLo, fadeHi))
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, /* first= */ 0, /* count= */ 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException.from(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException.from(e)
        }
    }

    companion object {
        private const val VERTEX_SHADER = """
attribute vec4 aFramePosition;
varying vec2 vTexSamplingCoord;
void main() {
  gl_Position = aFramePosition;
  vTexSamplingCoord = aFramePosition.xy * 0.5 + 0.5;
}
"""
        private const val FRAGMENT_SHADER = """
precision mediump float;
varying vec2 vTexSamplingCoord;
uniform sampler2D uTexSampler;
uniform vec2 uTexelSize;
uniform float uGain;
uniform float uThreshold;
uniform float uSat;
uniform float uCon;
uniform float uBri;
uniform vec2 uFade;
float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }
float lumAt(vec2 uv) { return luma(texture2D(uTexSampler, uv).rgb); }
float highPass(vec2 uv, vec2 t) {
  float n = lumAt(uv + vec2(0.0, -t.y)) + lumAt(uv + vec2(0.0, t.y))
          + lumAt(uv + vec2(-t.x, 0.0)) + lumAt(uv + vec2(t.x, 0.0));
  return n * 0.25;
}
void main() {
  vec4 c = texture2D(uTexSampler, vTexSamplingCoord);
  float lc = luma(c.rgb);
  float fade = smoothstep(uFade.x, uFade.y, lc);
  // Gentle grade, faded out in shadows: saturation toward own luma, then
  // contrast around the 0.5 pivot, then a hair of brightness.
  c.rgb = mix(vec3(lc), c.rgb, 1.0 + uSat * fade);
  c.rgb = (c.rgb - 0.5) * (1.0 + uCon * fade) + 0.5 + uBri * fade;
  // Two-scale luma high-pass: sharpen only edges that persist at 1px AND 2px.
  float d1 = lc - highPass(vTexSamplingCoord, uTexelSize);
  float d2 = lc - highPass(vTexSamplingCoord, uTexelSize * 2.0);
  if (abs(d1) >= uThreshold && abs(d2) >= uThreshold * 0.5 && d1 * d2 > 0.0) {
    c.rgb += uGain * d1 * fade;
  }
  gl_FragColor = vec4(clamp(c.rgb, 0.0, 1.0), c.a);
}
"""
    }
}
