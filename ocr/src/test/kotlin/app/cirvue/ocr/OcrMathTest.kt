package app.cirvue.ocr

import org.junit.Assert.*
import org.junit.Test

class OcrMathTest {
    @Test fun dictionaryPreservesQuotedCharactersAndUnicode() {
        val dictionary = parseDictionary("""
            PostProcess:
              character_dict:
              - '!'
              - ''''
              - "\\u0041"
              - 🛅
              - 　
            Other: true
        """.trimIndent().replace("\\\\u", "\\u"))
        assertEquals(listOf("", "!", "'", "A", "🛅", "　", " "), dictionary)
    }

    @Test(expected = IllegalArgumentException::class)
    fun missingDictionaryFails() { parseDictionary("name: rec") }

    private val ctcDictionary = listOf("", "A", "B", " ")

    private fun winnerProbs(winners: List<Int>) = FloatArray(winners.size * ctcDictionary.size) { .01f }.also { data ->
        winners.forEachIndexed { t, c -> data[t * ctcDictionary.size + c] = .9f }
    }

    @Test fun ctcCollapsesRepeatsButBlankSeparatesThem() {
        val winners = listOf(0, 1, 1, 0, 1, 2, 3, 3)
        val decoded = decodeCtc(winnerProbs(winners), winners.size, ctcDictionary)
        assertEquals("AAB ", decoded.text)
        assertEquals(.9f, decoded.confidence, .00001f)
        val empty = decodeCtc(floatArrayOf(1f, 0f, 0f, 0f), 1, ctcDictionary)
        assertEquals("", empty.text)
        assertEquals(0f, empty.confidence, 0f)
        assertEquals(emptyList<CtcWord>(), empty.words)
    }

    @Test fun ctcSplitsWordsOnSpacesWithTimesteps() {
        val winners = listOf(1, 2, 0, 3, 3, 1, 0, 1, 3, 2)
        val decoded = decodeCtc(winnerProbs(winners), winners.size, ctcDictionary)
        assertEquals("AB AA B", decoded.text)
        assertEquals(.9f, decoded.confidence, .00001f)
        assertEquals(listOf(CtcWord("AB", 0, 1), CtcWord("AA", 5, 7), CtcWord("B", 9, 9)), decoded.words)
    }

    @Test fun ctcConsecutiveSpacesMakeNoEmptyWords() {
        val winners = listOf(1, 3, 0, 3, 2)
        val decoded = decodeCtc(winnerProbs(winners), winners.size, ctcDictionary)
        assertEquals("A  B", decoded.text)
        assertEquals(listOf(CtcWord("A", 0, 0), CtcWord("B", 4, 4)), decoded.words)
    }

    @Test(expected = IllegalArgumentException::class)
    fun ctcRejectsWrongClassCount() { decodeCtc(FloatArray(3), 1, listOf("", "a")) }

    @Test fun wordBoxesMapTimestepsToLinePixelsAndClamp() {
        val line = Box(100f, 10f, 200f, 30f)
        val words = listOf(CtcWord("a", 0, 1), CtcWord("b", 5, 9), CtcWord("c", 12, 12))
        assertEquals(listOf(Box(100f, 10f, 132f, 30f), Box(180f, 10f, 200f, 30f)),
            wordBoxes(words, steps = 10, paddedWidth = 320, resizedWidth = 200, line = line))
    }

    @Test fun wordBoxesScaleByPaddingAndResize() {
        val line = Box(0f, 0f, 50f, 20f)
        assertEquals(listOf(Box(0f, 0f, 25f, 20f)),
            wordBoxes(listOf(CtcWord("x", 0, 4)), steps = 20, paddedWidth = 160, resizedWidth = 80, line = line))
    }

    @Test fun resizeMatchesHalfEvenAndLimits() {
        assertEquals(Size(1088, 2400), detectionSize(1080, 2400))
        assertEquals(Size(64, 128), detectionSize(20, 40))
        assertEquals(Size(448, 960), detectionSize(1080, 2400, 960, "max"))
        assertEquals(Size(32, 4000), detectionSize(1, 10000))
        assertEquals(Size(64, 64), detectionSize(80, 80)) // 2.5 rounds to even.
        assertEquals(Size(3200, 48), recognitionSize(10000, 1))
        assertEquals(Size(144, 48), recognitionSize(90, 30))
    }

    @Test fun tensorHasCorrectChannelsNormalizationAndPadding() {
        val red = intArrayOf(0xffff0000.toInt())
        val det = imageTensor(red, 1, 1, Size(1, 1), true)
        assertEquals(-.485f / .229f, det[0], .00001f)
        assertEquals((1f - .406f) / .225f, det[2], .00001f)
        assertArrayEquals(floatArrayOf(1f, 0f, -1f, 0f, -1f, 0f),
            imageTensor(red, 1, 1, Size(1, 1), false, 2), 0f)
    }

    @Test fun unclipUsesAreaOverPerimeter() {
        assertEquals(Box(-2f, -2f, 12f, 12f), unclip(Box(0f, 0f, 10f, 10f), .8f))
    }

    @Test fun dbScoresWholeBoxRejectsSmallAndClamps() {
        val map = FloatArray(20 * 20)
        for (y in 0..8) for (x in 0..8) map[y * 20 + x] = .9f
        val boxes = dbBoxes(map, 20, 20, 40, 40)
        assertEquals(1, boxes.size)
        assertEquals(0f, boxes.single().left, 0f)
        assertEquals(22f, boxes.single().right, 0f)
        assertTrue(dbBoxes(map, 20, 20, 40, 40, boxThreshold = .95f).isEmpty())
        assertTrue(dbBoxes(FloatArray(400), 20, 20, 40, 40).isEmpty())
        val tiny = FloatArray(400); tiny[0] = 1f
        assertTrue(dbBoxes(tiny, 20, 20, 40, 40).isEmpty())
    }

    @Test fun fastScoreIncludesBackgroundInsideComponentBox() {
        val map = FloatArray(400)
        for (y in 1..10) for (x in 1..10) {
            if (y == 1 || y == 10 || x == 1 || x == 10) map[y * 20 + x] = 1f
        }
        assertTrue(dbBoxes(map, 20, 20, 20, 20).isEmpty()) // Mean is .36, below .45.
        assertEquals(1, dbBoxes(map, 20, 20, 20, 20, boxThreshold = .35f).size)
    }

    @Test fun dbUsesEightConnectedPixelsAndCandidateLimit() {
        val map = FloatArray(400)
        for (y in 1..4) for (x in 1..4) map[y * 20 + x] = 1f
        for (y in 5..8) for (x in 5..8) map[y * 20 + x] = 1f
        for (y in 12..16) for (x in 12..16) map[y * 20 + x] = 1f
        assertEquals(2, dbBoxes(map, 20, 20, 20, 20).size)
        assertEquals(1, dbBoxes(map, 20, 20, 20, 20, maxCandidates = 1).size)
    }

    @Test fun sortingUsesLineToleranceThenLeftEdge() {
        val right = Box(50f, 10f, 90f, 30f)
        val left = Box(0f, 15f, 40f, 35f)
        val next = Box(0f, 60f, 40f, 80f)
        assertEquals(listOf(left, right, next), sortBoxes(listOf(next, right, left)))
    }
}
