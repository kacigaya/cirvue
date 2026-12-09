// Portions adapted from TextGrab, https://github.com/AhmetCanArslan/TextGrab
// Copyright (c) 2026 Noah (notune)
// Copyright (c) 2026 AhmetCanArslan
// SPDX-License-Identifier: MIT (see third_party/TextGrab-LICENSE)
package app.cirvue.select

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

object Pixels {
    private const val INK_MIN_DISTANCE = 120
    private val BLACK = 0xFF000000.toInt()
    private val WHITE = 0xFFFFFFFF.toInt()

    fun hex(argb: Int): String = "#" + (argb and 0xFFFFFF).toString(16).padStart(6, '0').uppercase()

    fun rgb(argb: Int): String = "rgb(${red(argb)}, ${green(argb)}, ${blue(argb)})"

    fun hsl(argb: Int): String {
        val r = red(argb) / 255.0
        val g = green(argb) / 255.0
        val b = blue(argb) / 255.0
        val hi = maxOf(r, g, b)
        val lo = minOf(r, g, b)
        val l = (hi + lo) / 2
        val d = hi - lo
        var hue = 0.0
        var sat = 0.0
        if (d > 0) {
            sat = d / (1 - abs(2 * l - 1))
            val sector = when (hi) {
                r -> (g - b) / d + if (g < b) 6 else 0
                g -> (b - r) / d + 2
                else -> (r - g) / d + 4
            }
            hue = sector * 60
        }
        return "hsl(${hue.roundToInt() % 360}, ${(sat * 100).roundToInt()}%, ${(l * 100).roundToInt()}%)"
    }

    fun paper(pixel: (Int, Int) -> Int, width: Int, height: Int, left: Int, top: Int, right: Int, bottom: Int): Int {
        val margin = max(2, ((bottom - top) * 0.15f).toInt())
        val x0 = (left - margin).coerceIn(0, width - 1)
        val x1 = (right + margin).coerceIn(0, width - 1)
        val y0 = (top - margin).coerceIn(0, height - 1)
        val y1 = (bottom + margin).coerceIn(0, height - 1)
        val stepX = max(1, (x1 - x0) / 24)
        val stepY = max(1, (y1 - y0) / 6)
        val ring = buildList<Int> {
            for (x in x0..x1 step stepX) {
                add(pixel(x, y0))
                add(pixel(x, y1))
            }
            for (y in y0..y1 step stepY) {
                add(pixel(x0, y))
                add(pixel(x1, y))
            }
        }
        return average(ring)
    }

    fun ink(pixel: (Int, Int) -> Int, width: Int, height: Int, left: Int, top: Int, right: Int, bottom: Int, paper: Int): Int {
        val x0 = left.coerceIn(0, width - 1)
        val x1 = right.coerceIn(0, width - 1)
        val y0 = top.coerceIn(0, height - 1)
        val y1 = bottom.coerceIn(0, height - 1)
        val stepX = max(1, (x1 - x0) / 64)
        val stepY = max(1, (y1 - y0) / 12)
        val far = buildList<Int> {
            for (y in y0..y1 step stepY) {
                for (x in x0..x1 step stepX) {
                    val c = pixel(x, y)
                    if (distance(c, paper) > INK_MIN_DISTANCE) add(c)
                }
            }
        }
        val bucket = far.groupBy { (red(it) shr 5 shl 10) or (green(it) shr 5 shl 5) or (blue(it) shr 5) }
            .values.maxByOrNull { it.size }
            ?: return if (luminance(paper) > 0.5) BLACK else WHITE
        return average(bucket)
    }

    fun blur(pixels: IntArray, width: Int, height: Int, radius: Int = 2, passes: Int = 3): IntArray {
        val a = pixels.copyOf()
        val b = IntArray(a.size)
        repeat(passes) {
            boxPass(a, b, width, height, radius, horizontal = true)
            boxPass(b, a, width, height, radius, horizontal = false)
        }
        return a
    }

    private fun boxPass(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int, horizontal: Boolean) {
        val n = 2 * radius + 1
        for (y in 0 until height) {
            for (x in 0 until width) {
                var r = 0
                var g = 0
                var b = 0
                for (k in -radius..radius) {
                    val i = if (horizontal) {
                        y * width + (x + k).coerceIn(0, width - 1)
                    } else {
                        (y + k).coerceIn(0, height - 1) * width + x
                    }
                    val c = src[i]
                    r += red(c)
                    g += green(c)
                    b += blue(c)
                }
                dst[y * width + x] = opaque(r / n, g / n, b / n)
            }
        }
    }

    private fun average(colors: List<Int>): Int {
        var r = 0
        var g = 0
        var b = 0
        for (c in colors) {
            r += red(c)
            g += green(c)
            b += blue(c)
        }
        val n = colors.size
        return opaque(r / n, g / n, b / n)
    }

    private fun distance(a: Int, b: Int): Int =
        abs(red(a) - red(b)) + abs(green(a) - green(b)) + abs(blue(a) - blue(b))

    private fun luminance(argb: Int): Double {
        fun linear(channel: Int): Double {
            val c = channel / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(red(argb)) + 0.7152 * linear(green(argb)) + 0.0722 * linear(blue(argb))
    }

    private fun red(c: Int): Int = (c shr 16) and 0xFF

    private fun green(c: Int): Int = (c shr 8) and 0xFF

    private fun blue(c: Int): Int = c and 0xFF

    private fun opaque(r: Int, g: Int, b: Int): Int = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}
