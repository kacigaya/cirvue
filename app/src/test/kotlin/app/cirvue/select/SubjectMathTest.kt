package app.cirvue.select

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubjectMathTest {
    private fun FloatArray.paint(side: Int, xs: IntRange, ys: IntRange) {
        for (y in ys) for (x in xs) this[y * side + x] = 1f
    }

    @Test
    fun inputNormalizesEachChannelPlane() {
        val plane = SubjectMath.SIDE * SubjectMath.SIDE
        val pixels = IntArray(plane)
        pixels[5] = (0xFF shl 24) or (0x40 shl 16) or (0x80 shl 8) or 0xC0
        val data = SubjectMath.input(pixels)
        assertEquals(3 * plane, data.size)
        assertEquals((64 / 255.0 - 0.485) / 0.229, data[5].toDouble(), 1e-4)
        assertEquals((128 / 255.0 - 0.456) / 0.224, data[plane + 5].toDouble(), 1e-4)
        assertEquals((192 / 255.0 - 0.406) / 0.225, data[2 * plane + 5].toDouble(), 1e-4)
        assertEquals((0.0 - 0.485) / 0.229, data[0].toDouble(), 1e-4)
    }

    @Test
    fun normalizeRangesToUnitInterval() {
        assertArrayEquals(floatArrayOf(0f, 0f, 0f), SubjectMath.normalize(floatArrayOf(2f, 2f, 2f)), 0f)
        assertArrayEquals(floatArrayOf(0f, 0.25f, 1f), SubjectMath.normalize(floatArrayOf(-1f, 0f, 3f)), 1e-6f)
    }

    @Test
    fun componentsSplitBlobsDropTinyAndSortLargestFirst() {
        val side = 20
        val prob = FloatArray(side * side)
        prob.paint(side, 0..3, 0..1)
        prob.paint(side, 10..12, 10..12)
        prob[19] = 1f
        val parts = SubjectMath.components(prob, side)
        assertEquals(2, parts.size)
        assertEquals(9, parts[0].size)
        assertEquals(8, parts[1].size)
        assertTrue(parts[0].all { it % side in 10..12 && it / side in 10..12 })
    }

    @Test
    fun alphaHitsEndpointsAndMidpoint() {
        assertEquals(0, SubjectMath.alpha(0.35f))
        assertEquals(255, SubjectMath.alpha(0.65f))
        assertTrue(SubjectMath.alpha(0.5f) in 127..128)
    }
}
