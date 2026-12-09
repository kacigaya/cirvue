package app.cirvue.select

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TextLayoutTest {
    private val firstLine = OcrLine("one two", Rect(10f, 10f, 100f, 30f), listOf("one" to Rect(10f, 10f, 50f, 30f), "two" to Rect(55f, 10f, 100f, 30f)))
    private val secondRowLeft = OcrLine("three", Rect(120f, 12f, 200f, 32f), emptyList())
    private val secondRow = OcrLine("four five", Rect(10f, 50f, 100f, 70f), listOf("five" to Rect(60f, 50f, 100f, 70f), "four" to Rect(10f, 50f, 55f, 70f)))

    private val layout = TextLayout.of(listOf(secondRow, secondRowLeft, firstLine))

    @Test fun readingOrderSortsRowsThenLinesThenWords() {
        assertEquals(listOf("one", "two", "three", "four", "five"), layout.words.map { it.text })
        assertEquals(listOf(0, 0, 0, 1, 1), layout.words.map { it.row })
        assertEquals(listOf(0, 0, 1, 2, 2), layout.words.map { it.line })
        assertEquals(listOf(firstLine.box, secondRowLeft.box, secondRow.box), layout.lines)
    }

    @Test fun blankLinesAreSkippedAndEmptyWordsFallBackToLineText() {
        val result = TextLayout.of(listOf(OcrLine(" ", Rect(0f, 0f, 10f, 10f), emptyList()), secondRowLeft))
        assertEquals(listOf(Word("three", secondRowLeft.box, 0, 0)), result.words)
        assertEquals(listOf(secondRowLeft.box), result.lines)
    }

    @Test fun wordAtUsesSlopAroundWordBox() {
        val single = TextLayout.of(listOf(OcrLine("ab", Rect(10f, 10f, 50f, 30f), listOf("ab" to Rect(10f, 10f, 50f, 30f)))))
        assertNull(single.wordAt(Offset(55f, 20f), 0f))
        assertEquals(0, single.wordAt(Offset(55f, 20f), 6f))
    }

    @Test fun nearestWordWeightsVerticalDistanceSixteenTimes() {
        val above = OcrLine("x", Rect(100f, 0f, 200f, 10f), listOf("x" to Rect(100f, 0f, 200f, 10f)))
        val beside = OcrLine("y", Rect(0f, 25f, 100f, 35f), listOf("y" to Rect(0f, 25f, 100f, 35f)))
        assertEquals(1, TextLayout.of(listOf(above, beside)).nearestWord(Offset(150f, 25f)))
    }

    @Test fun nearestWordClampsToLineEnds() {
        val line = TextLayout.of(listOf(OcrLine("a b", Rect(0f, 0f, 90f, 10f), listOf("a" to Rect(0f, 0f, 40f, 10f), "b" to Rect(50f, 0f, 90f, 10f)))))
        assertEquals(0, line.nearestWord(Offset(-20f, 5f)))
        assertEquals(1, line.nearestWord(Offset(200f, 5f)))
        assertEquals(1, line.nearestWord(Offset(70f, 5f)))
        assertNull(TextLayout.Empty.nearestWord(Offset.Zero))
    }

    @Test fun textOfJoinsRowsWithNewlineAndWordsWithSpace() {
        assertEquals("one two three\nfour five", layout.textOf(0..4))
        assertEquals("two", layout.textOf(1..1))
        assertEquals("", layout.textOf(1..0))
    }

    @Test fun runsHaveOneRectPerLineInOrder() {
        assertEquals(listOf(Rect(10f, 10f, 100f, 30f), secondRowLeft.box, Rect(10f, 50f, 100f, 70f)), layout.runs(0..4))
        assertEquals(listOf(Rect(55f, 10f, 100f, 30f), secondRowLeft.box), layout.runs(1..2))
        assertEquals(listOf(0, 1, 2), layout.lineIndices(1..3))
    }

    @Test fun boundsUnionsSelectedWordsOrIsZero() {
        assertEquals(Rect(10f, 10f, 200f, 70f), layout.bounds(0..4))
        assertEquals(Rect(55f, 10f, 100f, 30f), layout.bounds(1..1))
        assertEquals(Rect.Zero, layout.bounds(3..2))
    }
}
