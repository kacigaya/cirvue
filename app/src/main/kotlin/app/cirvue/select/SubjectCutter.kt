// Portions adapted from TextGrab, https://github.com/AhmetCanArslan/TextGrab
// Copyright (c) 2026 Noah (notune)
// Copyright (c) 2026 AhmetCanArslan
// SPDX-License-Identifier: MIT (see third_party/TextGrab-LICENSE)
package app.cirvue.select

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.graphics.Bitmap
import androidx.core.graphics.scale
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class Subject(val image: Bitmap, val left: Int, val top: Int)

class SubjectCutter private constructor(
    private val environment: OrtEnvironment,
    private val session: OrtSession,
) : AutoCloseable {
    private var closed = false

    fun cut(image: Bitmap): List<Subject> {
        check(!closed) { "SubjectCutter is closed" }
        require(!image.isRecycled) { "Bitmap is recycled" }
        val source = if (image.config == Bitmap.Config.HARDWARE) {
            requireNotNull(image.copy(Bitmap.Config.ARGB_8888, false)) { "Cannot read hardware bitmap" }
        } else image
        try {
            val prob = predict(source)
            val parts = SubjectMath.components(prob)
            val owner = IntArray(prob.size)
            parts.forEachIndexed { k, cells -> for (cell in cells) owner[cell] = k + 1 }
            return parts.mapIndexed { k, cells -> cutout(source, prob, owner, k + 1, cells) }
        } finally {
            if (source !== image) source.recycle()
        }
    }

    private fun predict(source: Bitmap): FloatArray {
        val side = SubjectMath.SIDE
        val scaled = source.scale(side, side)
        val pixels = IntArray(side * side).also { scaled.getPixels(it, 0, side, 0, 0, side, side) }
        if (scaled !== source) scaled.recycle()
        val raw = OnnxTensor.createTensor(environment, FloatBuffer.wrap(SubjectMath.input(pixels)),
            longArrayOf(1, 3, side.toLong(), side.toLong())).use { input ->
            session.run(mapOf(session.inputNames.first() to input)).use { output ->
                val tensor = output.get(session.outputNames.first()).orElseThrow() as? OnnxTensor
                    ?: error("Subject output must be a tensor")
                val buffer = tensor.floatBuffer
                FloatArray(buffer.remaining()).also { buffer.get(it) }
            }
        }
        require(raw.size == side * side) { "Subject output has ${raw.size} values" }
        return SubjectMath.normalize(raw)
    }

    private fun cutout(source: Bitmap, prob: FloatArray, owner: IntArray, label: Int, cells: IntArray): Subject {
        val side = SubjectMath.SIDE
        var minX = side
        var minY = side
        var maxX = 0
        var maxY = 0
        for (cell in cells) {
            val x = cell % side
            val y = cell / side
            minX = min(minX, x)
            maxX = max(maxX, x)
            minY = min(minY, y)
            maxY = max(maxY, y)
        }
        val left0 = max(0, minX - EDGE_CELLS)
        val top0 = max(0, minY - EDGE_CELLS)
        val right0 = min(side - 1, maxX + EDGE_CELLS)
        val bottom0 = min(side - 1, maxY + EDGE_CELLS)
        val gw = right0 - left0 + 1
        val gh = bottom0 - top0 + 1
        val grid = IntArray(gw * gh) { i ->
            val cell = (top0 + i / gw) * side + left0 + i % gw
            if (owner[cell] != 0 && owner[cell] != label) 0 else (prob[cell] * 255).toInt() shl 24
        }
        val sx = source.width / side.toFloat()
        val sy = source.height / side.toFloat()
        val left = (left0 * sx).toInt()
        val top = (top0 * sy).toInt()
        val w = (((right0 + 1) * sx).toInt() - left).coerceIn(1, source.width - left)
        val h = (((bottom0 + 1) * sy).toInt() - top).coerceIn(1, source.height - top)
        val gridBitmap = Bitmap.createBitmap(grid, gw, gh, Bitmap.Config.ARGB_8888)
        val mask = gridBitmap.scale(w, h)
        val alpha = IntArray(w * h).also { mask.getPixels(it, 0, w, 0, 0, w, h) }
        if (mask !== gridBitmap) mask.recycle()
        gridBitmap.recycle()
        val pixels = IntArray(w * h).also { source.getPixels(it, 0, w, left, top, w, h) }
        for (i in pixels.indices) {
            val a = SubjectMath.alpha((alpha[i] ushr 24) / 255f)
            pixels[i] = (pixels[i] and 0xFFFFFF) or (a shl 24)
        }
        return Subject(Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888), left, top)
    }

    override fun close() {
        if (closed) return
        closed = true
        session.close()
    }

    companion object {
        private const val EDGE_CELLS = 2

        fun open(model: ByteArray, threads: Int = 2): SubjectCutter {
            require(threads > 0) { "threads must be positive" }
            val environment = OrtEnvironment.getEnvironment()
            val session = OrtSession.SessionOptions().use { options ->
                options.setIntraOpNumThreads(threads)
                options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                environment.createSession(model, options)
            }
            try {
                validate(session)
            } catch (error: Throwable) {
                session.close()
                throw error
            }
            return SubjectCutter(environment, session)
        }

        private fun validate(session: OrtSession) {
            val side = SubjectMath.SIDE.toLong()
            val input = session.inputInfo.values.first().info as? TensorInfo
                ?: error("Subject input must be a tensor")
            val output = session.outputInfo.values.first().info as? TensorInfo
                ?: error("Subject output must be a tensor")
            require(input.type == OnnxJavaType.FLOAT && input.shape.size == 4 &&
                (input.shape[0] == 1L || input.shape[0] < 0) && input.shape[1] == 3L &&
                input.shape[2] == side && input.shape[3] == side) {
                "Unsupported subject input shape: ${input.shape.contentToString()}"
            }
            require(output.type == OnnxJavaType.FLOAT && output.shape.size == 4 &&
                (output.shape[0] == 1L || output.shape[0] < 0) && output.shape[1] == 1L &&
                output.shape[2] == side && output.shape[3] == side) {
                "Unsupported subject output shape: ${output.shape.contentToString()}"
            }
        }
    }
}

internal object SubjectMath {
    const val SIDE = 320
    private const val KEEP = 0.5f
    private const val EDGE_LOW = 0.35f
    private const val EDGE_HIGH = 0.65f
    private val MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
    private val STD = floatArrayOf(0.229f, 0.224f, 0.225f)

    fun input(pixels: IntArray): FloatArray {
        val plane = SIDE * SIDE
        require(pixels.size == plane) { "Expected $plane pixels, got ${pixels.size}" }
        val data = FloatArray(3 * plane)
        for (i in 0 until plane) {
            val p = pixels[i]
            data[i] = ((((p shr 16) and 0xFF) / 255f) - MEAN[0]) / STD[0]
            data[plane + i] = ((((p shr 8) and 0xFF) / 255f) - MEAN[1]) / STD[1]
            data[2 * plane + i] = (((p and 0xFF) / 255f) - MEAN[2]) / STD[2]
        }
        return data
    }

    fun normalize(prob: FloatArray): FloatArray {
        val low = prob.min()
        val range = prob.max() - low
        return FloatArray(prob.size) { if (range > 0f) (prob[it] - low) / range else 0f }
    }

    fun components(prob: FloatArray, side: Int = SIDE): List<IntArray> {
        val n = side * side
        require(prob.size == n) { "Expected $n cells, got ${prob.size}" }
        val visited = BooleanArray(n)
        val queue = IntArray(n)
        val parts = mutableListOf<IntArray>()
        var tail = 0
        fun visit(cell: Int) {
            if (!visited[cell] && prob[cell] >= KEEP) {
                visited[cell] = true
                queue[tail++] = cell
            }
        }
        for (seed in 0 until n) {
            val start = tail
            visit(seed)
            var head = start
            while (head < tail) {
                val cell = queue[head++]
                val x = cell % side
                if (x > 0) visit(cell - 1)
                if (x < side - 1) visit(cell + 1)
                if (cell >= side) visit(cell - side)
                if (cell + side < n) visit(cell + side)
            }
            if ((tail - start) * 100 >= n) parts.add(queue.copyOfRange(start, tail))
        }
        return parts.sortedByDescending { it.size }
    }

    fun alpha(p: Float): Int {
        val t = ((p - EDGE_LOW) / (EDGE_HIGH - EDGE_LOW)).coerceIn(0f, 1f)
        return (t * t * (3 - 2 * t) * 255).roundToInt()
    }
}
