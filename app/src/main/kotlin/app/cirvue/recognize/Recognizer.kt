package app.cirvue.recognize

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.core.graphics.scale
import app.cirvue.models.ModelPack
import app.cirvue.models.ModelStore
import app.cirvue.ocr.TextLine
import app.cirvue.ocr.TextRecognizer
import app.cirvue.search.Query
import app.cirvue.search.QueryBuilder
import app.cirvue.select.Subject
import app.cirvue.select.SubjectCutter
import app.cirvue.translate.Translation
import app.cirvue.vlm.VisionModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference

/**
 * Runs OCR and the vision model on a crop and builds the query. Native models load on first
 * use and stay loaded until [release]. All native calls run on one thread, because neither
 * model is thread-safe.
 */
class Recognizer(
    private val models: ModelStore,
    private val subjectModel: () -> ByteArray,
    private val threads: Int = defaultThreads(),
) {
    private val native = Dispatchers.Default.limitedParallelism(1)
    private var ocr: TextRecognizer? = null
    private var cutter: SubjectCutter? = null
    private var vlm: VisionModel? = null
    private var vlmPack: ModelPack? = null

    val hasText: Boolean get() = models.isInstalled(ModelPack.Text)
    val hasVision: Boolean get() = visionPack() != null
    val canTranslate: Boolean get() = models.isInstalled(ModelPack.VisionFull)

    /**
     * Text regions of the whole image, so a tap can select a line. Empty without OCR. Detection
     * runs on a downscaled copy: full resolution takes seconds and would delay the first search.
     */
    suspend fun textBoxes(image: Bitmap): List<RectF> = withContext(native) {
        val ocr = textRecognizer() ?: return@withContext emptyList()
        val scale = (DETECT_MAX_SIDE.toFloat() / maxOf(image.width, image.height)).coerceAtMost(1f)
        if (scale == 1f) return@withContext ocr.detect(image)
        val small = image.scale((image.width * scale).toInt(), (image.height * scale).toInt())
        ocr.detect(small).map { RectF(it.left / scale, it.top / scale, it.right / scale, it.bottom / scale) }
    }

    suspend fun readLines(image: Bitmap, boxes: List<RectF>): List<TextLine> = withContext(native) {
        textRecognizer()?.read(image, boxes).orEmpty().filter { it.confidence >= MIN_CONFIDENCE }
    }

    suspend fun subjects(image: Bitmap): List<Subject> = withContext(native) {
        val cutter = cutter ?: SubjectCutter.open(subjectModel(), threads).also { cutter = it }
        cutter.cut(image)
    }

    suspend fun translate(image: Bitmap, texts: List<String>, target: String): List<String?> {
        val answer = runVision(fullOnly = true) { model ->
            model.describe(image, Translation.prompt(texts, target), Translation.maxTokens(texts))
        }
        return Translation.parse(answer.orEmpty(), texts.size)
    }

    /** Loads the models ahead of the first search, so the first result comes sooner. */
    suspend fun warmUp() = withContext(native) {
        textRecognizer()
        visionModel()
        Unit
    }

    suspend fun recognize(crop: Bitmap): Query = coroutineScope {
        val lines: List<TextLine> = withContext(native) { textRecognizer()?.recognize(crop).orEmpty() }
            .filter { it.confidence >= MIN_CONFIDENCE }
        val coverage = coverage(lines.map { it.box }, crop.width, crop.height)
        val texts = lines.map { it.text }
        val needsVision = texts.isEmpty() || coverage < QueryBuilder.TEXT_SELECTION_COVERAGE
        val description = if (needsVision) describe(crop, texts) else null
        QueryBuilder.build(texts, coverage, description)
    }

    private suspend fun describe(crop: Bitmap, texts: List<String>): String? = runVision(fullOnly = false) { model ->
        if (vlmPack == ModelPack.VisionFull) {
            model.describe(crop, fullPrompt(texts), FULL_MAX_TOKENS)
        } else {
            model.describe(crop, litePrompt(texts), LITE_MAX_TOKENS)
        }
    }

    private suspend fun runVision(fullOnly: Boolean, block: (VisionModel) -> String): String? = coroutineScope {
        // One task looks up and runs the model, so release() cannot close it in between.
        val running = AtomicReference<VisionModel?>()
        val job = async(native) {
            visionModel()?.takeIf { !fullOnly || vlmPack == ModelPack.VisionFull }?.let { model ->
                running.set(model)
                block(model)
            }
        }
        try {
            job.await()
        } catch (e: CancellationException) {
            // The native loop checks this flag between tokens; the thread frees up right after.
            running.get()?.cancel()
            throw e
        }
    }

    suspend fun release() = withContext(native) {
        ocr?.close(); ocr = null
        cutter?.close(); cutter = null
        vlm?.close(); vlm = null; vlmPack = null
    }

    /** The full model when it is installed, because it names more objects. */
    private fun visionPack(): ModelPack? =
        listOf(ModelPack.VisionFull, ModelPack.VisionLite).firstOrNull(models::isInstalled)

    private fun textRecognizer(): TextRecognizer? {
        if (ocr == null && hasText) {
            val f = { name: String -> models.file(ModelPack.Text, name) }
            ocr = TextRecognizer.open(f("det.onnx"), f("rec.onnx"), f("rec.yml"), threads)
        }
        return ocr
    }

    private fun visionModel(): VisionModel? {
        val pack = visionPack()
        if (pack != vlmPack) {
            // The user installed or deleted a pack since the last search.
            vlm?.close(); vlm = null; vlmPack = pack
        }
        if (vlm == null && pack != null) {
            val f = { name: String -> models.file(pack, name) }
            vlm = if (pack == ModelPack.VisionFull) {
                VisionModel.load(f("model.gguf"), f("mmproj.gguf"), threads, FULL_MAX_SIDE, FULL_IMAGE_TOKENS)
            } else {
                VisionModel.load(f("model.gguf"), f("mmproj.gguf"), threads)
            }
        }
        return vlm
    }

    private companion object {
        const val LITE_MAX_TOKENS = 24

        /** The four answer lines of [fullPrompt] took 19 to 31 tokens in tests. */
        const val FULL_MAX_TOKENS = 64

        /**
         * Image tokens for Gemma 4, from its budgets of 70, 140, 280, 560, and 1120. On redroid
         * a search took 4.8 s with 70, 6.9 s with 140, and 13.9 s with 280. 140 was the smallest
         * budget that read a small logo. OCR reads the small text, so more is not necessary.
         */
        const val FULL_IMAGE_TOKENS = 140

        /** 140 tokens cover about 320 000 pixels. A larger image only costs time to copy. */
        const val FULL_MAX_SIDE = 1024

        /** Below this, PP-OCR output is mostly misread icons and textures. */
        const val MIN_CONFIDENCE = 0.5f

        /** Long side for tap-target detection. Screen text stays at least about 10 px tall. */
        const val DETECT_MAX_SIDE = 1440

        /** Fixed answer lines, which `QueryBuilder` reads. */
        fun fullPrompt(texts: List<String>): String = buildString {
            append("Identify the main object in this image for a web search.\n")
            append("Answer with exactly these four lines:\n")
            append("type: what it is, in 1 to 4 general words\n")
            append("brand: the brand, or unknown\n")
            append("name: the exact product model, place, artwork, or species name, or unknown\n")
            append("query: a web search query of at most 8 words. ")
            append("Start with the brand and the name if you know them.\n")
            append("Give a brand or a name only if you can read it or you are sure.")
            if (texts.isNotEmpty()) {
                append("\nText read from the image: \"")
                append(texts.joinToString(" ").take(160))
                append("\".")
            }
        }

        /** SmolVLM2 follows one short instruction better than a list of fields. */
        fun litePrompt(texts: List<String>): String = buildString {
            append("Write a short web search query that identifies the main object in this image. ")
            append("Use at most 8 words. Name a brand or model only if it is clearly readable. ")
            append("If you are not sure what it is, describe it in general words. ")
            if (texts.isNotEmpty()) {
                append("Text visible in the image: \"")
                append(texts.joinToString(" ").take(160))
                append("\". ")
            }
            append("Output only the query.")
        }

        fun coverage(boxes: List<RectF>, width: Int, height: Int): Float {
            if (width <= 0 || height <= 0) return 0f
            val area = boxes.sumOf { (it.width() * it.height()).toDouble() }
            return (area / (width.toDouble() * height)).toFloat().coerceIn(0f, 1f)
        }

        /** Big cores only; using every core makes small cores the bottleneck. */
        fun defaultThreads() = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)
    }
}
