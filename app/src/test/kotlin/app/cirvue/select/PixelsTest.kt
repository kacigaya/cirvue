package app.cirvue.select

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelsTest {
    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val dark = 0xFF101010.toInt()
    private val red = 0xFFFF0000.toInt()

    @Test fun hexRgbAndHslForPureRed() {
        assertEquals("#FF0000", Pixels.hex(red))
        assertEquals("rgb(255, 0, 0)", Pixels.rgb(red))
        assertEquals("hsl(0, 100%, 50%)", Pixels.hsl(red))
    }

    @Test fun hslForIndigoUsesRoundedPercentages() {
        assertEquals("#3F51B5", Pixels.hex(0xFF3F51B5.toInt()))
        assertEquals("hsl(231, 48%, 48%)", Pixels.hsl(0xFF3F51B5.toInt()))
    }

    @Test fun greyHasZeroHueAndSaturation() {
        val grey = 0xFF808080.toInt()
        assertEquals("rgb(128, 128, 128)", Pixels.rgb(grey))
        assertEquals("hsl(0, 0%, 50%)", Pixels.hsl(grey))
        assertEquals("hsl(0, 0%, 100%)", Pixels.hsl(white))
    }

    @Test fun paperIsTheRingAroundUniformSurroundings() {
        val pixel = { x: Int, y: Int -> if (x in 15..25 && y in 15..25) dark else white }
        assertEquals(white, Pixels.paper(pixel, 40, 40, 15, 15, 25, 25))
    }

    @Test fun inkPicksDarkTextOnLightPaper() {
        val pixel = { x: Int, _: Int -> if (x in 8..10) dark else white }
        assertEquals(dark, Pixels.ink(pixel, 20, 20, 2, 2, 18, 18, white))
    }

    @Test fun inkFallsBackToBlackOnLightPaperAndWhiteOnDarkPaper() {
        assertEquals(black, Pixels.ink({ _: Int, _: Int -> white }, 20, 20, 2, 2, 18, 18, white))
        assertEquals(white, Pixels.ink({ _: Int, _: Int -> dark }, 20, 20, 2, 2, 18, 18, dark))
    }

    @Test fun blurKeepsUniformImageUnchanged() {
        val image = IntArray(25) { red }
        assertArrayEquals(image, Pixels.blur(image, 5, 5))
    }

    @Test fun blurSmoothsSingleBrightPixelAndKeepsInput() {
        val image = IntArray(25) { black }
        image[12] = white
        val out = Pixels.blur(image, 5, 5, radius = 1, passes = 1)
        assertTrue((out[12] shr 16 and 0xFF) in 1..254)
        assertTrue((out[11] shr 16 and 0xFF) > 0)
        assertEquals(white, image[12])
    }

    @Test fun blurClampsAtImageEdges() {
        val image = intArrayOf(black, black, black, white)
        val out = Pixels.blur(image, 4, 1, radius = 1, passes = 1)
        assertEquals(170, (out[3] shr 16) and 0xFF)
    }
}
