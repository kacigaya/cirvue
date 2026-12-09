package app.cirvue

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import app.cirvue.capture.Source
import app.cirvue.recognize.Recognizer
import app.cirvue.search.Query
import app.cirvue.search.Vertical
import app.cirvue.select.Selection
import app.cirvue.select.SelectionGeometry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Tool { Draw, Box, Text }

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
    var lines: Set<Int> by mutableStateOf(emptySet())
        private set

    /** The selected part of the image. The user can share it with another app. */
    var cropped: Bitmap? by mutableStateOf(null)
        private set

    private var job: Job? = null
    private var boxesJob: Job? = null

    fun show(stage: Stage) {
        job?.cancel(); boxesJob?.cancel()
        this.stage = stage
        selection = null
        cropped = null
        panel = Panel.Hidden
        query = ""
        vertical = Vertical.Web
        textBoxes = emptyList()
        lines = emptySet()
        if (stage is Stage.Select) {
            boxesJob = scope.launch {
                runCatching { recognizer.textBoxes(stage.image) }.onSuccess { boxes ->
                    textBoxes = boxes.map { Rect(it.left, it.top, it.right, it.bottom) }
                }
                runCatching { recognizer.warmUp() }
            }
        }
    }

    fun pickTool(tool: Tool) {
        this.tool = tool
        changeLines(emptySet())
    }

    fun toggleLine(index: Int) = changeLines(if (index in lines) lines - index else lines + index)

    fun addLines(indices: Set<Int>) = changeLines(lines + indices)

    fun selectAllLines() = changeLines(textBoxes.indices.toSet())

    private fun changeLines(lines: Set<Int>) {
        job?.cancel()
        this.lines = lines
        selection = null
        cropped = null
        panel = Panel.Hidden
    }

    fun copyLines() {
        val stage = stage as? Stage.Select ?: return
        val boxes = SelectionGeometry.readingOrder(textBoxes, lines)
        job?.cancel()
        job = scope.launch {
            val text = runCatching { readLines(stage.image, boxes, "\n") }.getOrDefault("")
            if (text.isNotBlank()) copy(text)
        }
    }

    fun searchLines() {
        val stage = stage as? Stage.Select ?: return
        val boxes = SelectionGeometry.readingOrder(textBoxes, lines)
        if (boxes.isEmpty()) return
        job?.cancel()
        panel = Panel.Working
        job = scope.launch {
            try {
                val text = readLines(stage.image, boxes, " ")
                val union = boxes.reduce { a, b -> Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom)) }
                cropped = withContext(Dispatchers.Default) { crop(stage.image, union) }
                query = text
                panel = if (text.isBlank()) {
                    Panel.NothingFound
                } else {
                    if (autoSearch()) search(text, vertical)
                    Panel.Ready(Query(text))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                panel = Panel.Failed
            }
        }
    }

    private suspend fun readLines(image: Bitmap, boxes: List<Rect>, separator: String): String {
        val size = Size(image.width.toFloat(), image.height.toFloat())
        return boxes.mapNotNull { box ->
            val r = SelectionGeometry.lineCrop(box, size)
            if (r.width < 1f || r.height < 1f) return@mapNotNull null
            val x = r.left.toInt()
            val y = r.top.toInt()
            val line = withContext(Dispatchers.Default) {
                Bitmap.createBitmap(image, x, y, r.width.toInt().coerceIn(1, image.width - x), r.height.toInt().coerceIn(1, image.height - y))
            }
            recognizer.readText(line).takeIf { it.isNotBlank() }
        }.joinToString(separator)
    }

    fun copyQuery() {
        query.trim().takeIf { it.isNotEmpty() }?.let(copy)
    }

    fun select(selection: Selection) {
        val stage = stage as? Stage.Select ?: return
        this.selection = selection
        lines = emptySet()
        job?.cancel()
        cropped = null
        val canRecognize = recognizer.hasText || recognizer.hasVision
        panel = if (canRecognize) Panel.Working else Panel.NoModels
        job = scope.launch {
            try {
                val crop = withContext(Dispatchers.Default) { crop(stage.image, selection.bounds) }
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

    /** Null when the selection lies outside the image. */
    private fun crop(image: Bitmap, bounds: Rect): Bitmap? {
        val r = SelectionGeometry.cropRect(bounds, Size(image.width.toFloat(), image.height.toFloat()))
        if (r.width < 1f || r.height < 1f) return null
        val x = r.left.toInt()
        val y = r.top.toInt()
        val w = r.width.toInt().coerceIn(1, image.width - x)
        val h = r.height.toInt().coerceIn(1, image.height - y)
        return Bitmap.createBitmap(image, x, y, w, h)
    }
}
