package app.cirvue

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.core.graphics.get
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import app.cirvue.capture.Source
import app.cirvue.recognize.Recognizer
import app.cirvue.search.Query
import app.cirvue.search.Vertical
import app.cirvue.select.Selection
import app.cirvue.select.LineStyle
import app.cirvue.select.OcrLine
import app.cirvue.select.Pixels
import app.cirvue.select.SelectionGeometry
import app.cirvue.select.Subject
import app.cirvue.select.TextLayout
import app.cirvue.translate.Translation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

enum class Tool { Draw, Box, Text, Color }

sealed interface Stage {
    data object Camera : Stage
    /** The screenshot was blocked or turned off. */
    data object Blocked : Stage
    data class Select(val image: Bitmap, val source: Source) : Stage
}

sealed interface Panel {
    data object Hidden : Panel
    data object Working : Panel
    data class Ready(val query: Query) : Panel
    data object NoModels : Panel
    data object NothingFound : Panel
    data object Failed : Panel
    data class Color(val argb: Int) : Panel
}

/**
 * State of one search: the image, the selection, and the query. It lives in the activity, which
 * handles configuration changes itself, so the image never needs to be saved.
 */
class SearchState(
    private val scope: CoroutineScope,
    private val recognizer: Recognizer,
    private val autoSearch: () -> Boolean,
    private val search: (String, Vertical) -> Unit,
    private val share: (Bitmap) -> Unit,
    private val copy: (String) -> Unit,
) {
    var stage: Stage by mutableStateOf(Stage.Camera)
        private set
    var tool by mutableStateOf(Tool.Draw)
        private set
    var selection: Selection? by mutableStateOf(null)
        private set
    var panel: Panel by mutableStateOf(Panel.Hidden)
        private set
    var query by mutableStateOf("")
    var vertical by mutableStateOf(Vertical.Web)
    var textBoxes: List<Rect> by mutableStateOf(emptyList())
        private set
    var layout by mutableStateOf(TextLayout.Empty)
        private set
    var styles: List<LineStyle> by mutableStateOf(emptyList())
        private set
    var reading by mutableStateOf(false)
        private set
    var words: IntRange by mutableStateOf(IntRange.EMPTY)
        private set
    var subject: Subject? by mutableStateOf(null)
        private set
    var canTranslate by mutableStateOf(false)
        private set
    var translations: Map<Int, String> by mutableStateOf(emptyMap())
        private set
    var translated by mutableStateOf(false)
        private set
    var translating by mutableStateOf(false)
        private set
    var translateFailed by mutableStateOf(false)
        private set

    /** The selected part of the image. The user can share it with another app. */
    var cropped: Bitmap? by mutableStateOf(null)
        private set

    private var job: Job? = null
    private var boxesJob: Job? = null
    private var wordsJob: Job? = null
    private var translateJob: Job? = null

    fun show(stage: Stage) {
        job?.cancel(); boxesJob?.cancel(); wordsJob?.cancel(); translateJob?.cancel()
        this.stage = stage
        selection = null
        cropped = null
        panel = Panel.Hidden
        query = ""
        vertical = Vertical.Web
        textBoxes = emptyList()
        layout = TextLayout.Empty
        styles = emptyList()
        words = IntRange.EMPTY
        subject = null
        translations = emptyMap()
        translated = false
        translating = false
        translateFailed = false
        reading = false
        canTranslate = recognizer.canTranslate
        if (stage is Stage.Select) {
            boxesJob = scope.launch {
                runCatching { recognizer.textBoxes(stage.image) }.onSuccess { boxes ->
                    textBoxes = boxes.map { Rect(it.left, it.top, it.right, it.bottom) }
                }
                if (tool != Tool.Text) runCatching { recognizer.warmUp() }
            }
            if (tool == Tool.Text) startReading(stage)
        }
    }

    private fun startReading(stage: Stage.Select) {
        if (wordsJob?.isActive == true) return
        val boxes = boxesJob
        wordsJob = scope.launch {
            boxes?.join()
            readWords(stage)
        }
    }

    private suspend fun readWords(stage: Stage.Select) {
        if (reading || layout.words.isNotEmpty()) return
        reading = true
        try {
            val boxes = textBoxes.map { RectF(it.left, it.top, it.right, it.bottom) }
            val lines = runCatching { recognizer.readLines(stage.image, boxes) }.getOrDefault(emptyList())
            val read = withContext(Dispatchers.Default) {
                val layout = TextLayout.of(lines.map { line ->
                    OcrLine(line.text, line.box.toRect(), line.words.map { it.text to it.box.toRect() })
                })
                layout to layout.lines.map { style(stage.image, it) }
            }
            layout = read.first
            styles = read.second
        } finally {
            reading = false
        }
    }

    fun pickTool(tool: Tool) {
        this.tool = tool
        selectWords(IntRange.EMPTY)
        val stage = stage as? Stage.Select ?: return
        if (tool == Tool.Text) startReading(stage)
    }

    fun selectWords(range: IntRange) {
        job?.cancel()
        words = range
        selection = null
        subject = null
        cropped = null
        panel = Panel.Hidden
    }

    fun selectAllWords() = selectWords(layout.words.indices)

    fun copyWords() {
        selectedText().takeIf { it.isNotBlank() }?.let(copy)
    }

    fun searchWords() {
        val stage = stage as? Stage.Select ?: return
        val text = selectedText().replace('\n', ' ').trim()
        if (text.isEmpty()) return
        job?.cancel()
        job = scope.launch {
            cropped = withContext(Dispatchers.Default) { crop(stage.image, layout.bounds(words)) }
            query = text
            if (autoSearch()) search(text, vertical)
            panel = Panel.Ready(Query(text))
        }
    }

    private fun selectedText(): String {
        if (!translated || translations.isEmpty()) return layout.textOf(words)
        val lines = layout.lineIndices(words)
        return buildString {
            lines.forEachIndexed { i, line ->
                if (i > 0) append(if (layout.lineRow(lines[i - 1]) != layout.lineRow(line)) "\n" else " ")
                append(translations[line] ?: layout.lineText(line))
            }
        }
    }

    fun translateWords() {
        val stage = stage as? Stage.Select ?: return
        val layout = layout
        val picked = layout.lineIndices(words).toSet()
        translated = true
        translateFailed = false
        translateJob?.cancel()
        translateJob = scope.launch {
            translating = true
            try {
                val texts = layout.lines.indices.map(layout::lineText)
                val paragraphs = Translation.paragraphs(texts.zip(layout.lines))
                    .filter { p -> p.lines.any { it in picked } && p.lines.any { it !in translations } }
                val target = Locale.getDefault().getDisplayLanguage(Locale.ENGLISH).ifBlank { "English" }
                for (batch in paragraphs.chunked(TRANSLATE_BATCH)) {
                    val answers = recognizer.translate(stage.image, batch.map { it.text }, target)
                    val next = translations.toMutableMap()
                    batch.zip(answers).forEach { (paragraph, answer) ->
                        if (answer == null) return@forEach
                        val parts = Translation.distribute(answer, paragraph.lines.map { layout.lines[it].width })
                        paragraph.lines.zip(parts).forEach { (line, text) -> next[line] = text }
                    }
                    translations = next
                }
                if (picked.none { it in translations }) {
                    translated = false
                    translateFailed = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                translated = false
                translateFailed = true
            } finally {
                translating = false
            }
        }
    }

    fun showOriginal() {
        translateJob?.cancel()
        translated = false
        translateFailed = false
    }

    fun pickColor(argb: Int) {
        selectWords(IntRange.EMPTY)
        panel = Panel.Color(argb)
    }

    fun copyValue(text: String) = copy(text)

    fun copyQuery() {
        query.trim().takeIf { it.isNotEmpty() }?.let(copy)
    }

    fun select(selection: Selection) {
        val stage = stage as? Stage.Select ?: return
        this.selection = selection
        words = IntRange.EMPTY
        subject = null
        job?.cancel()
        cropped = null
        val canRecognize = recognizer.hasText || recognizer.hasVision
        panel = if (canRecognize) Panel.Working else Panel.NoModels
        job = scope.launch {
            try {
                val bounds = findSubject(stage.image, selection)
                val crop = withContext(Dispatchers.Default) { crop(stage.image, bounds) }
                cropped = crop
                if (!canRecognize) return@launch
                val result = crop?.let { recognizer.recognize(it) }
                query = result?.text.orEmpty()
                panel = if (result == null || result.text.isBlank()) {
                    Panel.NothingFound
                } else {
                    if (autoSearch() && !result.review) search(result.text, vertical)
                    Panel.Ready(result)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                panel = Panel.Failed
            }
        }
    }

    fun submit() {
        val text = query.trim()
        if (text.isNotEmpty()) search(text, vertical)
    }

    fun pickSuggestion(text: String) {
        query = text
        search(text, vertical)
    }

    fun shareImage() {
        cropped?.let(share)
    }

    private suspend fun findSubject(image: Bitmap, selection: Selection): Rect {
        val size = Size(image.width.toFloat(), image.height.toFloat())
        val tap = selection as? Selection.Tap
        if (tap != null && selection.bounds in textBoxes) return selection.bounds
        val region = if (tap != null) SelectionGeometry.objectRegion(tap.point, size) else SelectionGeometry.cropRect(selection.bounds, size)
        val part = withContext(Dispatchers.Default) { crop(image, region, pad = false) } ?: return selection.bounds
        val found = runCatching { recognizer.subjects(part) }.getOrDefault(emptyList())
            .map { Subject(it.image, it.left + region.left.toInt(), it.top + region.top.toInt()) }
        val hit = if (tap == null) found.firstOrNull() else found.firstOrNull { it.covers(tap.point) }
        subject = hit
        if (tap == null || hit == null) return selection.bounds
        val bounds = Rect(hit.left.toFloat(), hit.top.toFloat(), (hit.left + hit.image.width).toFloat(), (hit.top + hit.image.height).toFloat())
        this.selection = Selection.Tap(tap.point, bounds)
        return bounds
    }

    private fun Subject.covers(point: Offset): Boolean {
        val x = point.x.toInt() - left
        val y = point.y.toInt() - top
        return x in 0 until image.width && y in 0 until image.height && image[x, y] ushr 24 > OBJECT_HIT_ALPHA
    }

    private fun style(image: Bitmap, box: Rect): LineStyle {
        val pixel = { x: Int, y: Int -> image[x, y] }
        val l = box.left.toInt(); val t = box.top.toInt(); val r = box.right.toInt(); val b = box.bottom.toInt()
        val paper = Pixels.paper(pixel, image.width, image.height, l, t, r, b)
        return LineStyle(paper, Pixels.ink(pixel, image.width, image.height, l, t, r, b, paper))
    }

    /** Null when the selection lies outside the image. */
    private fun crop(image: Bitmap, bounds: Rect, pad: Boolean = true): Bitmap? {
        val size = Size(image.width.toFloat(), image.height.toFloat())
        val r = if (pad) SelectionGeometry.cropRect(bounds, size) else bounds.intersect(Rect(Offset.Zero, size))
        if (r.width < 1f || r.height < 1f) return null
        val x = r.left.toInt()
        val y = r.top.toInt()
        val w = r.width.toInt().coerceIn(1, image.width - x)
        val h = r.height.toInt().coerceIn(1, image.height - y)
        return Bitmap.createBitmap(image, x, y, w, h)
    }

    private companion object {
        const val TRANSLATE_BATCH = 8
        const val OBJECT_HIT_ALPHA = 64
    }
}

private fun RectF.toRect() = Rect(left, top, right, bottom)
