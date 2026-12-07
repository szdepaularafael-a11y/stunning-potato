package x.nexus.vision

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorMathTest {
    private val d = 1e-4f

    @Test fun identityKeepsColor() {
        val out = ColorMath.apply(Params(), floatArrayOf(0.2f, 0.5f, 0.9f))
        assertArrayEquals(floatArrayOf(0.2f, 0.5f, 0.9f), out, d)
    }

    @Test fun zeroSaturationGivesGray() {
        val out = ColorMath.apply(Params(sat = 0f), floatArrayOf(1f, 0f, 0f))
        assertEquals(out[0], out[1], d)
        assertEquals(out[1], out[2], d)
        assertEquals(0.2126f, out[0], d)
    }

    @Test fun saturationKeepsGrayUnchanged() {
        val out = ColorMath.apply(Params(sat = 3f), floatArrayOf(0.4f, 0.4f, 0.4f))
        assertArrayEquals(floatArrayOf(0.4f, 0.4f, 0.4f), out, d)
    }

    @Test fun highSaturationIncreasesChannelSpread() {
        val src = floatArrayOf(0.6f, 0.4f, 0.4f)
        val out = ColorMath.apply(Params(sat = 2.5f), src)
        assertTrue(out[0] - out[1] > src[0] - src[1])
    }

    @Test fun contrastKeepsMidGray() {
        val out = ColorMath.apply(Params(contrast = 1.8f), floatArrayOf(0.5f, 0.5f, 0.5f))
        assertArrayEquals(floatArrayOf(0.5f, 0.5f, 0.5f), out, d)
    }

    @Test fun outputAlwaysClamped() {
        val out = ColorMath.apply(Params(sat = 3f, contrast = 1.8f, brightness = 1.5f), floatArrayOf(1f, 0f, 1f))
        out.forEach { assertTrue(it in 0f..1f) }
    }

    @Test fun sfMatrixLayoutIsColumnMajorWithTranslation() {
        val p = Params(contrast = 1.2f)
        val m = ColorMath.sfMatrix(p)
        assertEquals(16, m.size)
        assertEquals(1f, m[15], d)
        assertEquals(0.5f * (1f - 1.2f), m[12], d)
        assertEquals(1.2f, m[0], d) // identidade * contraste
        assertEquals(1.2f, m[5], d)
        assertEquals(1.2f, m[10], d)
    }

    @Test fun clampedLimitsValues() {
        val p = Params(sat = 99f, contrast = -3f, tint = 5f).clamped()
        assertEquals(3f, p.sat, d)
        assertEquals(0.5f, p.contrast, d)
        assertEquals(0.35f, p.tint, d)
    }

    @Test fun identityDetection() {
        assertTrue(Params().colorIsIdentity())
        assertTrue(!Params(sat = 1.1f).colorIsIdentity())
        assertTrue(Params(sat = 2f).colorIsIdentity(includeSat = false))
    }

    @Test fun presetsAreValid() {
        Presets.all.forEach { assertEquals(it.p, it.p.clamped()) }
    }
}
