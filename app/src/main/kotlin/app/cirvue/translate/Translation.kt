// Portions adapted from TextGrab, https://github.com/AhmetCanArslan/TextGrab
// Copyright (c) 2026 Noah (notune)
// Copyright (c) 2026 AhmetCanArslan
// SPDX-License-Identifier: MIT (see third_party/TextGrab-LICENSE)

package app.cirvue.translate

import androidx.compose.ui.geometry.Rect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class Paragraph(val lines: List<Int>, val text: String)

object Translation {
    private const val MAX_LINE_GAP = 0.9f
    private const val RUN_ON_GAP = 1.3f
    private const val MAX_FRAGMENT_GAP = 1.2f
    private const val MIN_LINE_HEIGHT_RATIO = 0.5f
    private const val MIN_FRAGMENT_HEIGHT_RATIO = 0.7f
    private const val SENTENCE_END = ".!?…。！？؟"

    private val bullet = Regex("""^\s*([•·‣▪◦●○*+]|[-–—]|\(?\d{1,2}[.)]|[a-zA-Z][.)])\s+""")
    private val numeric = Regex(
        """[\d\s.,:;/%$€£¥₺+\-–()×x*]*\d[\d\s.,:;/%$€£¥₺+\-–()]*""" +
            """(am|pm|kb|mb|gb|tb|km|kg|cm|mm|m|g|h|min|s|ms)?\.?""",
        RegexOption.IGNORE_CASE,
    )
    private val protectedToken = Regex("""https?://\S+|www\.\S+|[\w.+-]+@[\w-]+\.[\w.]+|[@#]\w+""")
    private val whitespace = Regex("""\s+""")
    private val segmentHead = Regex("""^\s*(\d{1,3})\s*[.)\]]\s*(.*)$""")

    fun paragraphs(lines: List<Pair<String, Rect>>): List<Paragraph> {
        val runs = ArrayList<MutableList<Int>>()
        for (id in lines.indices) {
            if (isUntranslatable(lines[id].first)) continue
            val run = runs
                .filter { continues(lines, it.last(), id) }
                .minByOrNull { lines[id].second.top - lines[it.last()].second.bottom }
            if (run != null) run.add(id) else runs.add(mutableListOf(id))
        }
        absorbFragments(lines, runs)
        return runs.map { run ->
            Paragraph(run, joinLines(run.map { lines[it].first }))
        }.filter { it.text.isNotBlank() }
    }

    fun prompt(texts: List<String>, target: String): String {
        val instructions = """
            Translate each numbered segment into $target. The segments are OCR text from one screen, in reading order. Use them as context for each other.

            Rules:
            - Answer only with lines "<number>. <translation>", one per segment, in the same order. No notes, no explanations, no blank lines.
            - Never add, drop or explain content. Never comment on OCR mistakes.
            - Keep verbatim: URLs, email addresses, @handles, #hashtags, file names, code, version numbers, numbers with their units, and brand or product names.
            - A segment already in $target stays unchanged.
            - Use the wording that software uses for interface text.

            Segments:
        """.trimIndent()
        return instructions + "\n" + texts.mapIndexed { i, text -> "${i + 1}. $text" }.joinToString("\n")
    }

    fun maxTokens(texts: List<String>): Int =
        (texts.sumOf { it.length } / 2 + 16 * texts.size).coerceIn(64, 2048)

    fun parse(answer: String, count: Int): List<String?> {
        val out = arrayOfNulls<String>(count)
        var current = -1
        val sb = StringBuilder()
        fun flush() {
            if (current in 0 until count) out[current] = sb.toString().trim()
            sb.setLength(0)
        }
        for (line in answer.lines()) {
            val match = segmentHead.find(line)
            if (match != null) {
                flush()
                current = match.groupValues[1].toInt() - 1
                sb.append(match.groupValues[2])
            } else if (current >= 0 && line.isNotBlank()) {
                sb.append(' ').append(line.trim())
            }
        }
        flush()
        if (count == 1 && answer.lines().none { segmentHead.containsMatchIn(it) }) {
            answer.trim().takeIf { it.isNotEmpty() }?.let { out[0] = it }
        }
        return out.toList()
    }

    fun distribute(text: String, widths: List<Float>): List<String> {
        if (widths.size <= 1) return List(widths.size) { text }

        val spaced = text.any { it.isWhitespace() }
        val tokens = if (spaced) text.split(whitespace).filter { it.isNotEmpty() } else text.map { it.toString() }
        val total = tokens.sumOf { it.length }.toFloat()
        val sumWidth = widths.sum().coerceAtLeast(1f)
        val out = List(widths.size) { StringBuilder() }
        var line = 0
        var used = 0f
        var boundary = total * widths[0] / sumWidth
        for (token in tokens) {
            while (line < widths.size - 1 && used + token.length / 2f > boundary) {
                line++
                boundary += total * widths[line] / sumWidth
            }
            if (out[line].isNotEmpty() && spaced) out[line].append(' ')
            out[line].append(token)
            used += token.length
        }
        return out.map { it.toString() }
    }

    private fun absorbFragments(lines: List<Pair<String, Rect>>, runs: MutableList<MutableList<Int>>) {
        for (run in runs.filter { it.size == 1 }) {
            val id = run[0]
            val box = lines[id].second
            val host = runs.firstOrNull { candidate ->
                candidate !== run && candidate.size > 1 && !sameRow(lines[candidate.last()].second, box) &&
                    candidate.any { sameRow(lines[it].second, box) && isBeside(lines[it].second, box) }
            } ?: continue
            host.add(id)
            host.sort()
            run.clear()
        }
        runs.removeAll { it.isEmpty() }
    }

    private fun continues(lines: List<Pair<String, Rect>>, prev: Int, id: Int): Boolean {
        val (prevText, a) = lines[prev]
        val (nextText, b) = lines[id]
        if (sameRow(a, b)) return false
        if (bullet.containsMatchIn(nextText.trimStart())) return false
        if (b.center.y < a.center.y) return false

        val height = max(a.height, b.height)
        if (height <= 0f) return false
        val gap = b.top - a.bottom
        if (gap < -0.6f * height) return false
        if (min(a.height, b.height) / height < MIN_LINE_HEIGHT_RATIO) return false

        val end = prevText.trimEnd()
        val runsOn = end.lastOrNull()?.let { it.isLetter() || it == ',' } == true &&
            nextText.trimStart().firstOrNull()?.isLowerCase() == true
        if (gap > (if (runsOn) RUN_ON_GAP else MAX_LINE_GAP) * height) return false

        val aligned = abs(a.left - b.left) <= 0.6f * height ||
            abs(a.right - b.right) <= 0.6f * height ||
            abs(a.center.x - b.center.x) <= 0.6f * height
        val overlap = min(a.right, b.right) - max(a.left, b.left)
        if (overlap <= 0f || (!aligned && overlap < 0.4f * min(a.width, b.width))) return false

        if (!runsOn && end.lastOrNull()?.let { it in SENTENCE_END } == true && a.width < 0.6f * b.width) return false
        return true
    }

    private fun sameRow(a: Rect, b: Rect): Boolean =
        abs(a.center.y - b.center.y) < 0.5f * min(a.height, b.height)

    private fun isBeside(a: Rect, b: Rect): Boolean {
        val height = max(a.height, b.height)
        if (height <= 0f || min(a.height, b.height) / height < MIN_FRAGMENT_HEIGHT_RATIO) return false
        val gap = max(b.left - a.right, a.left - b.right)
        return gap in -0.5f * height..MAX_FRAGMENT_GAP * height
    }

    private fun isUntranslatable(line: String): Boolean {
        val t = line.trim()
        return t.none { it.isLetter() } || numeric.matches(t) || protectedToken.matches(t)
    }

    private fun joinLines(lines: List<String>): String {
        val sb = StringBuilder()
        for (line in lines) {
            val t = line.trim()
            if (t.isEmpty()) continue
            if (sb.isEmpty()) {
                sb.append(t)
            } else if (sb.length > 1 && sb.last() == '-' && sb[sb.length - 2].isLetter() &&
                t.first().isLowerCase()
            ) {
                sb.setLength(sb.length - 1)
                sb.append(t)
            } else if (isCjk(sb.last()) && t.first().let { isCjk(it) || it in SENTENCE_END }) {
                sb.append(t)
            } else {
                sb.append(' ').append(t)
            }
        }
        return sb.toString()
    }

    private fun isCjk(c: Char): Boolean = c.code.let {
        it in 0x3040..0x30FF || it in 0x3400..0x4DBF || it in 0x4E00..0x9FFF ||
            it in 0xAC00..0xD7AF || it in 0xFF00..0xFF60
    }
}
