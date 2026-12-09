package app.cirvue.translate

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationTest {
    private fun row(top: Float, left: Float = 0f, right: Float = 200f) = Rect(left, top, right, top + 20f)

    @Test fun consecutiveLinesJoinWithSpaceIntoOneParagraph() {
        val lines = listOf("Hello there" to row(0f), "General text" to row(22f))
        assertEquals(listOf(Paragraph(listOf(0, 1), "Hello there General text")), Translation.paragraphs(lines))
    }

    @Test fun lineGapBeyondSpacingStartsNewParagraph() {
        val lines = listOf("Hello there" to row(0f), "Far away" to row(140f))
        assertEquals(
            listOf(Paragraph(listOf(0), "Hello there"), Paragraph(listOf(1), "Far away")),
            Translation.paragraphs(lines),
        )
    }

    @Test fun bulletStartsNewParagraphAndRunOnLinesJoinIt() {
        val lines = listOf("Intro words" to row(0f), "• first" to row(22f), "second part" to row(44f))
        assertEquals(
            listOf(Paragraph(listOf(0), "Intro words"), Paragraph(listOf(1, 2), "• first second part")),
            Translation.paragraphs(lines),
        )
    }

    @Test fun untranslatableLinesBelongToNoParagraph() {
        val lines = listOf(
            "Total" to row(0f),
            "42.50" to row(22f),
            "www.example.org" to row(44f),
            "Next" to row(66f),
        )
        assertEquals(
            listOf(Paragraph(listOf(0), "Total"), Paragraph(listOf(3), "Next")),
            Translation.paragraphs(lines),
        )
    }

    @Test fun cjkLinesJoinWithoutSpaceAndHyphenatedWordsRejoin() {
        val cjk = listOf("日本語" to row(0f), "テキスト" to row(22f))
        assertEquals(listOf(Paragraph(listOf(0, 1), "日本語テキスト")), Translation.paragraphs(cjk))
        val hyphen = listOf("inter-" to row(0f), "national" to row(22f))
        assertEquals(listOf(Paragraph(listOf(0, 1), "international")), Translation.paragraphs(hyphen))
    }

    @Test fun promptNumbersSegmentsInOrderInOneTurn() {
        val prompt = Translation.prompt(listOf("Open", "Settings"), "German")
        assertTrue(prompt.contains("into German"))
        assertTrue(prompt.endsWith("1. Open\n2. Settings"))
    }

    @Test fun maxTokensIsHalfTheCharsPlusSixteenPerSegmentWithinBounds() {
        assertEquals(516, Translation.maxTokens(listOf("a".repeat(1000))))
        assertEquals(64, Translation.maxTokens(emptyList()))
        assertEquals(2048, Translation.maxTokens(listOf("a".repeat(10_000))))
    }

    @Test fun parseReadsNumberedLinesWithDotOrParenAndBlankLines() {
        assertEquals(listOf("Hallo", "Welt", "Tschüss"), Translation.parse("1. Hallo\n2) Welt\n\n   3.  Tschüss  ", 3))
    }

    @Test fun parseReturnsNullForMissingSegment() {
        assertEquals(listOf("Eins", null, "Drei"), Translation.parse("1. Eins\n3. Drei", 3))
    }

    @Test fun parseIgnoresNumbersOutsideRange() {
        assertEquals(listOf(null, "zwei"), Translation.parse("0. x\n4. y\n2. zwei", 2))
    }

    @Test fun parseJoinsContinuationLines() {
        assertEquals(listOf("Erste Zeile zwei"), Translation.parse("1. Erste\nZeile zwei", 1))
    }

    @Test fun parseUsesWholeUnnumberedAnswerForSingleSegment() {
        assertEquals(listOf("Ja"), Translation.parse("  Ja  \n", 1))
    }

    @Test fun distributeKeepsEveryWordAndFillsEverySlot() {
        val out = Translation.distribute("one two three four", listOf(100f, 100f))
        assertEquals(2, out.size)
        assertEquals(listOf("one", "two", "three", "four"), out.flatMap { it.split(' ') })
        assertEquals(listOf("one two", "three four"), out)
    }

    @Test fun distributeSplitsCjkBetweenCharactersWithoutDroppingAny() {
        val text = "日本語テキスト"
        val out = Translation.distribute(text, listOf(1f, 1f, 1f))
        assertEquals(3, out.size)
        assertEquals(text, out.joinToString(""))
    }

    @Test fun distributeWithOneOrNoSlotsKeepsText() {
        assertEquals(listOf("whole text"), Translation.distribute("whole text", listOf(50f)))
        assertEquals(emptyList<String>(), Translation.distribute("whole text", emptyList()))
    }
}
