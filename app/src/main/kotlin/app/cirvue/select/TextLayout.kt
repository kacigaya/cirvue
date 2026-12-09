// Portions adapted from TextGrab, https://github.com/AhmetCanArslan/TextGrab
// Copyright (c) 2026 Noah (notune)
// Copyright (c) 2026 AhmetCanArslan
// SPDX-License-Identifier: MIT (see third_party/TextGrab-LICENSE)

package app.cirvue.select

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.max
import kotlin.math.min

data class OcrLine(val text: String, val box: Rect, val words: List<Pair<String, Rect>>)

data class LineStyle(val paper: Int, val ink: Int)

data class Word(val text: String, val box: Rect, val line: Int, val row: Int)

class TextLayout(val words: List<Word>, val lines: List<Rect>) {
    private val lineRanges: Map<Int, IntRange> =
        words.indices.groupBy { words[it].line }.mapValues { (_, indices) -> indices.first()..indices.last() }

    fun wordAt(point: Offset, slop: Float): Int? =
        words.indexOfFirst { it.box.inflate(slop).contains(point) }.takeIf { it >= 0 }

    fun nearestWord(point: Offset): Int? {
        val range = lineRanges.entries.minByOrNull { (line, _) ->
            val box = lines[line]
            val dx = distance(point.x, box.left, box.right)
            val dy = distance(point.y, box.top, box.bottom)
            dx * dx + 16f * dy * dy
        }?.value ?: return null
        if (point.x <= words[range.first].box.right) return range.first
        if (point.x >= words[range.last].box.left) return range.last
        return range.minBy { distance(point.x, words[it].box.left, words[it].box.right) }
    }

    fun textOf(range: IntRange): String = buildString {
        for (i in range) {
            if (i > range.first) append(if (words[i - 1].row != words[i].row) "\n" else " ")
            append(words[i].text)
        }
    }

    fun runs(range: IntRange): List<Rect> {
        val result = mutableListOf<Rect>()
        var line = -1
        for (i in range) {
            val word = words[i]
            if (word.line == line) {
                result[result.lastIndex] = result.last().merged(word.box)
            } else {
                result += word.box
                line = word.line
            }
        }
        return result
    }

    fun bounds(range: IntRange): Rect =
        range.map { words[it].box }.reduceOrNull { a, b -> a.merged(b) } ?: Rect.Zero

    fun lineIndices(range: IntRange): List<Int> = range.map { words[it].line }.distinct()

    fun lineText(line: Int): String = lineRanges[line]?.joinToString(" ") { words[it].text }.orEmpty()

    fun lineRow(line: Int): Int = lineRanges[line]?.let { words[it.first].row } ?: -1

    private fun distance(v: Float, from: Float, to: Float) = max(0f, max(from - v, v - to))

    companion object {
        val Empty: TextLayout = TextLayout(emptyList(), emptyList())

        fun of(lines: List<OcrLine>): TextLayout {
            val rows = mutableListOf<MutableList<OcrLine>>()
            for (line in lines.filter { it.text.isNotBlank() }.sortedBy { it.box.center.y }) {
                val row = rows.lastOrNull()
                if (row != null && sameRow(row.first().box, line.box)) row += line else rows += mutableListOf(line)
            }
            val words = mutableListOf<Word>()
            val boxes = mutableListOf<Rect>()
            rows.forEachIndexed { rowIndex, row ->
                for (line in row.sortedBy { it.box.left }) {
                    val lineIndex = boxes.size
                    boxes += line.box
                    val parts = line.words.ifEmpty { listOf(line.text to line.box) }
                    for ((text, box) in parts.sortedBy { it.second.left }) {
                        words += Word(text, box, lineIndex, rowIndex)
                    }
                }
            }
            return TextLayout(words, boxes)
        }

        private fun sameRow(a: Rect, b: Rect): Boolean {
            val overlap = min(a.bottom, b.bottom) - max(a.top, b.top)
            return overlap > 0.5f * min(a.height, b.height)
        }
    }
}

private fun Rect.merged(other: Rect): Rect =
    Rect(min(left, other.left), min(top, other.top), max(right, other.right), max(bottom, other.bottom))
