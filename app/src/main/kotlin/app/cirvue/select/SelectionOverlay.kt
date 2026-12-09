package app.cirvue.select

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SweepGradient
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.get
import androidx.core.graphics.scale
import app.cirvue.Tool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val SCRIM_SELECTED = 0.5f
private const val INSET = 0.87f
private const val BACKDROP_DOWNSCALE = 24
private const val BACKDROP_TINT = 0.35f
private const val LOUPE_ZOOM = 4f
private const val LIFT = 0.025f
private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

private sealed interface Gesture {
    data object Pending : Gesture
    data object Pinch : Gesture
    data class Sweep(val anchor: Int) : Gesture
    data class Handle(val fixed: Int, val grip: Offset) : Gesture
}

@Composable
fun SelectionOverlay(
    image: Bitmap,
    tool: Tool,
    selection: Selection?,
    subject: Subject?,
    textBoxes: List<Rect>,
    layout: TextLayout,
    words: IntRange,
    styles: List<LineStyle>,
    translations: Map<Int, String>,
    description: String,
    onSelect: (Selection) -> Unit,
    onSelectWords: (IntRange) -> Unit,
    onPickColor: (Int) -> Unit,
    modifier: Modifier = Modifier,
    wordActions: @Composable () -> Unit = {},
) {
    val select by rememberUpdatedState(onSelect)
    val selectWords by rememberUpdatedState(onSelectWords)
    val pickColor by rememberUpdatedState(onPickColor)
    val boxes by rememberUpdatedState(textBoxes)
    val text by rememberUpdatedState(layout)
    val range by rememberUpdatedState(words)
    val imageBitmap = remember(image) { image.asImageBitmap() }
    val imageSize = remember(image) { Size(image.width.toFloat(), image.height.toFloat()) }
    val backdrop by produceState<ImageBitmap?>(null, image) {
        value = withContext(Dispatchers.Default) { blurredBackdrop(image) }
    }
    val subjectBitmap = remember(subject) { subject?.image?.asImageBitmap() }
    var viewSize by remember { mutableStateOf(Size.Zero) }
    var zoom by remember(image) { mutableStateOf(Zoom()) }

    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(420, easing = EmphasizedDecelerate)) }
    val base = remember(viewSize, imageSize, enter.value) { previewFit(imageSize, viewSize, enter.value) }
    val transform = zoom.apply(base)
    LaunchedEffect(viewSize) { zoom = zoom.clamped(base, imageSize, viewSize) }
    val current by rememberUpdatedState(transform)
    val currentBase by rememberUpdatedState(base)

    val colors = MaterialTheme.colorScheme
    val glowColors = listOf(colors.primary, colors.tertiary, colors.secondary, colors.primary)
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val strokeWidth = with(density) { 5.dp.toPx() }
    val minSelection = with(density) { 24.dp.toPx() }
    val tapSlop = with(density) { 8.dp.toPx() }
    val wordSlop = with(density) { 6.dp.toPx() }
    val handleRadius = with(density) { 7.dp.toPx() }
    val handleTouch = with(density) { 26.dp.toPx() }
    val loupeRadius = with(density) { 32.dp.toPx() }
    val loupeGap = with(density) { 72.dp.toPx() }
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val textMeasurer = rememberTextMeasurer()

    val spin by rememberInfiniteTransition(label = "glow").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(6_000, easing = LinearEasing), RepeatMode.Restart),
        label = "glow-angle",
    )
    val lift by rememberInfiniteTransition(label = "lift").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_400), RepeatMode.Reverse),
        label = "lift-amount",
    )

    val trail = remember { mutableStateListOf<Offset>() }
    var boxStart by remember { mutableStateOf<Offset?>(null) }
    var boxEnd by remember { mutableStateOf<Offset?>(null) }
    var loupe by remember { mutableStateOf<Offset?>(null) }

    val shown = remember { Animatable(0f) }
    var from by remember { mutableStateOf(Rect.Zero) }
    val target = selection?.let { transform.toView(it.bounds) }
    LaunchedEffect(selection) {
        if (selection != null) {
            shown.snapTo(0f)
            shown.animateTo(1f, tween(durationMillis = 350))
        }
    }

    val measured = remember(translations, styles, layout) {
        translations.mapValues { (line, value) ->
            val box = layout.lines[line]
            val ink = styles.getOrNull(line)?.ink?.let(::Color) ?: Color.Black
            val size = box.height * 0.72f / density.density / density.fontScale
            textMeasurer.measure(value, TextStyle(color = ink, fontSize = size.sp), softWrap = false, maxLines = 1, overflow = TextOverflow.Clip)
        }
    }

    fun handles(t: FitTransform): Pair<Offset, Offset>? {
        if (range.isEmpty()) return null
        val runs = text.runs(range)
        val first = t.toView(runs.first())
        val last = t.toView(runs.last())
        return Offset(first.left, first.top - handleRadius * 0.7f) to Offset(last.right, last.bottom + handleRadius * 0.7f)
    }

    Box(
        modifier
            .fillMaxSize()
            .onSizeChanged { viewSize = Size(it.width.toFloat(), it.height.toFloat()) }
            .semantics { contentDescription = description }
            .pointerInput(tool, image) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val start = down.position
                    val t = current
                    var gesture: Gesture = Gesture.Pending
                    var dragging = false
                    val ends = if (tool == Tool.Text) handles(t) else null
                    if (ends != null) {
                        val r = text.runs(range)
                        when {
                            near(start, ends.first, handleTouch) ->
                                gesture = Gesture.Handle(range.last, t.toView(r.first()).centerLeft - start)
                            near(start, ends.second, handleTouch) ->
                                gesture = Gesture.Handle(range.first, t.toView(r.last()).centerRight - start)
                        }
                    }
                    if (tool == Tool.Color) loupe = start
                    trail.clear()
                    trail += start
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.count { it.pressed } >= 2) {
                            gesture = Gesture.Pinch
                            dragging = false
                            trail.clear(); boxStart = null; boxEnd = null; loupe = null
                            zoom = zoom.by(event.calculateZoom(), event.calculateCentroid(), event.calculatePan(), currentBase, imageSize, viewSize)
                            event.changes.forEach { if (it.positionChange() != Offset.Zero) it.consume() }
                            continue
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (gesture == Gesture.Pinch) continue
                        val position = change.position
                        if (!dragging && (position - start).getDistance() > touchSlop) {
                            dragging = true
                            if (tool == Tool.Box) boxStart = start
                            if (tool == Tool.Text && gesture == Gesture.Pending) {
                                text.nearestWord(current.toImage(start))?.let { gesture = Gesture.Sweep(it) }
                            }
                        }
                        if (dragging) {
                            when (tool) {
                                Tool.Draw -> trail += position
                                Tool.Box -> boxEnd = position
                                Tool.Color -> loupe = position
                                Tool.Text -> {
                                    val (fixed, point) = when (val g = gesture) {
                                        is Gesture.Sweep -> g.anchor to position
                                        is Gesture.Handle -> g.fixed to position + g.grip
                                        else -> null to position
                                    }
                                    val moving = text.nearestWord(current.toImage(point))
                                    if (fixed != null && moving != null) {
                                        val next = min(fixed, moving)..max(fixed, moving)
                                        if (next != range) {
                                            selectWords(next)
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                            }
                            if (change.positionChange() != Offset.Zero) change.consume()
                        } else if (tool == Tool.Color) {
                            loupe = position
                        }
                    }
                    val end = loupe
                    loupe = null
                    if (gesture != Gesture.Pinch) {
                        val t2 = current
                        val imageRect = Rect(Offset.Zero, imageSize)
                        val gestureBounds = when {
                            !dragging -> null
                            tool == Tool.Draw -> boundsOf(trail)
                            else -> boundsOf(listOfNotNull(boxStart, boxEnd))
                        }
                        when {
                            tool == Tool.Color -> {
                                val point = end?.let(t2::toImage)
                                if (point != null && imageRect.contains(point)) {
                                    runCatching { image[point.x.toInt(), point.y.toInt()] }.onSuccess(pickColor)
                                }
                            }
                            tool == Tool.Text -> if (!dragging && gesture == Gesture.Pending) {
                                val hit = text.wordAt(t2.toImage(start), wordSlop / t2.scale)
                                selectWords(if (hit == null) IntRange.EMPTY else hit..hit)
                            }
                            gestureBounds == null || SelectionGeometry.isTooSmall(gestureBounds, minSelection) -> {
                                val point = t2.toImage(gestureBounds?.center ?: start)
                                if (imageRect.contains(point)) {
                                    val bounds = SelectionGeometry.tapBounds(point, boxes, imageSize, tapSlop / t2.scale)
                                    from = Rect(center = gestureBounds?.center ?: start, radius = 1f)
                                    select(Selection.Tap(point, bounds))
                                }
                            }
                            Rect(t2.toImage(gestureBounds.topLeft), t2.toImage(gestureBounds.bottomRight)).overlaps(imageRect) -> {
                                from = gestureBounds
                                select(
                                    if (tool == Tool.Draw) {
                                        Selection.Lasso(trail.map(t2::toImage))
                                    } else {
                                        Selection.Box(Rect(t2.toImage(gestureBounds.topLeft), t2.toImage(gestureBounds.bottomRight)))
                                    },
                                )
                            }
                        }
                    }
                    trail.clear()
                    boxStart = null
                    boxEnd = null
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val p = enter.value
            backdrop?.let { blur ->
                val cover = max(size.width / blur.width, size.height / blur.height)
                val w = blur.width * cover
                val h = blur.height * cover
                drawImage(
                    blur,
                    dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), ((size.height - h) / 2).roundToInt()),
                    dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                    alpha = p,
                    filterQuality = FilterQuality.Low,
                )
                drawRect(Color.Black.copy(alpha = BACKDROP_TINT * p))
            }

            val frame = transform.toView(Rect(Offset.Zero, imageSize))
            val frameRadius = CornerRadius(24.dp.toPx() * p)
            clipPath(Path().apply { addRoundRect(RoundRect(frame, frameRadius)) }) {
                drawImage(
                    image = imageBitmap,
                    dstOffset = IntOffset(frame.left.roundToInt(), frame.top.roundToInt()),
                    dstSize = IntSize(frame.width.roundToInt(), frame.height.roundToInt()),
                    filterQuality = if (transform.scale > 2f) FilterQuality.None else FilterQuality.Low,
                )
            }

            val cut = target?.let { lerp(from, it, shown.value) }
            val radius = CornerRadius(16.dp.toPx())
            if (cut != null) {
                val hole = Path().apply { addRoundRect(RoundRect(cut, radius)) }
                clipPath(hole, ClipOp.Difference) { drawRect(Color.Black.copy(alpha = SCRIM_SELECTED * shown.value)) }
                if (subject == null) drawSelectionFrame(cut, radius, glowColors, strokeWidth)
            } else if (tool != Tool.Text && tool != Tool.Color) {
                drawFrameGlow(frame, frameRadius, glowColors, spin, p, strokeWidth)
            }

            if (subject != null && subjectBitmap != null) {
                val at = transform.toView(Rect(
                    subject.left.toFloat(), subject.top.toFloat(),
                    (subject.left + subject.image.width).toFloat(), (subject.top + subject.image.height).toFloat(),
                ))
                val grow = 1f + LIFT * lift
                withTransform({ scale(grow, grow, at.center) }) {
                    val halo = 8.dp.toPx()
                    drawImage(
                        subjectBitmap,
                        dstOffset = IntOffset((at.left - halo).roundToInt(), (at.top - halo).roundToInt()),
                        dstSize = IntSize((at.width + 2 * halo).roundToInt(), (at.height + 2 * halo).roundToInt()),
                        alpha = 0.45f + 0.25f * lift,
                        colorFilter = ColorFilter.tint(colors.primary),
                    )
                    drawImage(
                        subjectBitmap,
                        dstOffset = IntOffset(at.left.roundToInt(), at.top.roundToInt()),
                        dstSize = IntSize(at.width.roundToInt(), at.height.roundToInt()),
                    )
                }
            }

            if (tool == Tool.Text) {
                val pad = 2.dp.toPx()
                val corner = CornerRadius(4.dp.toPx())
                val hints = layout.lines.ifEmpty { textBoxes }
                hints.forEachIndexed { i, box ->
                    if (i in measured) return@forEachIndexed
                    val r = transform.toView(box).inflate(pad)
                    val ink = styles.getOrNull(i)?.ink?.let(::Color) ?: Color.White
                    drawRoundRect(Color.White.copy(alpha = 0.16f * p), r.topLeft, r.size, corner)
                    drawRoundRect(ink.copy(alpha = 0.35f * p), r.topLeft, r.size, corner, style = Stroke(1.2.dp.toPx()))
                }
                measured.forEach { (line, result) ->
                    val box = layout.lines[line]
                    val paper = styles.getOrNull(line)?.paper?.let(::Color) ?: Color.White
                    val r = transform.toView(box).inflate(pad)
                    drawRoundRect(paper, r.topLeft, r.size, corner)
                    clipRect(r.left, r.top, r.right, r.bottom) { drawFitted(result, transform.toView(box), transform.scale) }
                }
                if (!words.isEmpty()) {
                    val fill = colors.primary.copy(alpha = 0.4f)
                    layout.runs(words).forEach { run ->
                        val r = transform.toView(run).inflate(3.dp.toPx())
                        drawRoundRect(fill, r.topLeft, r.size, corner)
                    }
                    handles(transform)?.let { (a, b) ->
                        val runs = layout.runs(words)
                        val first = transform.toView(runs.first())
                        val last = transform.toView(runs.last())
                        val stem = 2.dp.toPx()
                        drawLine(colors.primary, Offset(first.left, first.bottom), a, stem)
                        drawLine(colors.primary, Offset(last.right, last.top), b, stem)
                        drawCircle(colors.primary, handleRadius, a)
                        drawCircle(colors.primary, handleRadius, b)
                    }
                }
            }

            if (trail.size > 1) drawTrail(trail, glowColors, strokeWidth)
            val a = boxStart
            val b = boxEnd
            if (a != null && b != null) drawSelectionFrame(boundsOf(listOf(a, b)), radius, glowColors, strokeWidth)

            loupe?.let { at ->
                val point = transform.toImage(at)
                if (!Rect(Offset.Zero, imageSize).contains(point)) return@let
                val picked = Color(image[point.x.toInt(), point.y.toInt()])
                val above = at.y - loupeGap - loupeRadius >= 0f
                val center = Offset(at.x, if (above) at.y - loupeGap else at.y + loupeGap)
                val side = (2 * loupeRadius / (transform.scale * LOUPE_ZOOM)).roundToInt().coerceIn(1, min(image.width, image.height))
                val sourceX = (point.x.roundToInt() - side / 2).coerceIn(0, image.width - side)
                val sourceY = (point.y.roundToInt() - side / 2).coerceIn(0, image.height - side)
                clipPath(Path().apply { addOval(Rect(center, loupeRadius)) }) {
                    drawImage(
                        imageBitmap,
                        srcOffset = IntOffset(sourceX, sourceY),
                        srcSize = IntSize(side, side),
                        dstOffset = IntOffset((center.x - loupeRadius).roundToInt(), (center.y - loupeRadius).roundToInt()),
                        dstSize = IntSize((2 * loupeRadius).roundToInt(), (2 * loupeRadius).roundToInt()),
                        filterQuality = FilterQuality.None,
                    )
                }
                val contrast = if (picked.luminance() > 0.5f) Color.Black else Color.White
                drawCircle(picked, loupeRadius + 2.5.dp.toPx(), center, style = Stroke(5.dp.toPx()))
                drawCircle(contrast, loupeRadius, center, style = Stroke(1.5.dp.toPx()))
                drawCircle(contrast.copy(alpha = 0.5f), loupeRadius + 5.dp.toPx(), center, style = Stroke(1.dp.toPx()))
                drawCircle(contrast, 3.dp.toPx(), center, style = Stroke(1.dp.toPx()))
            }
        }
        if (tool == Tool.Text && !words.isEmpty()) {
            val picked = layout.runs(words).map(transform::toView)
            val top = picked.minOf { it.top }
            val bottom = picked.maxOf { it.bottom }
            val center = (picked.minOf { it.left } + picked.maxOf { it.right }) / 2f
            Box(
                Modifier.layout { measurable, constraints ->
                    val bar = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    val margin = 16.dp.toPx()
                    val gap = 12.dp.toPx() + handleRadius * 2
                    val x = (center - bar.width / 2f).coerceIn(margin, (constraints.maxWidth - bar.width - margin).coerceAtLeast(margin))
                    val above = top - gap - bar.height
                    val y = if (above >= ACTIONS_TOP_LIMIT.dp.toPx()) above else bottom + gap
                    layout(constraints.maxWidth, constraints.maxHeight) { bar.place(x.roundToInt(), y.roundToInt()) }
                },
            ) { wordActions() }
        }
    }
}

private const val ACTIONS_TOP_LIMIT = 96

private fun near(a: Offset, b: Offset, reach: Float) = abs(a.x - b.x) < reach && abs(a.y - b.y) < reach

private fun previewFit(image: Size, view: Size, progress: Float): FitTransform {
    if (view.width <= 0f || view.height <= 0f) return FitTransform(1f, Offset.Zero)
    val full = FitTransform.of(image, view)
    val small = FitTransform.of(image, view * INSET).let {
        FitTransform(it.scale, it.offset + Offset(view.width, view.height) * ((1f - INSET) / 2f))
    }
    return FitTransform(
        full.scale + (small.scale - full.scale) * progress,
        full.offset + (small.offset - full.offset) * progress,
    )
}

private fun blurredBackdrop(image: Bitmap): ImageBitmap {
    val w = (image.width / BACKDROP_DOWNSCALE).coerceAtLeast(1)
    val h = (image.height / BACKDROP_DOWNSCALE).coerceAtLeast(1)
    val small = image.scale(w, h)
    val pixels = IntArray(w * h).also { small.getPixels(it, 0, w, 0, 0, w, h) }
    if (small !== image) small.recycle()
    return Bitmap.createBitmap(Pixels.blur(pixels, w, h), w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
}

private fun DrawScope.drawFitted(result: TextLayoutResult, box: Rect, scale: Float) {
    val width = result.size.width * scale
    val height = result.size.height * scale
    val fit = if (width > box.width) box.width / width else 1f
    val uniform = max(MIN_TEXT_SHRINK, fit)
    val stretch = max(MIN_TEXT_SCALE_X, fit / uniform)
    val top = box.top + (box.height - height * uniform) / 2f
    translate(box.left, top) {
        withTransform({ scale(scale * uniform * stretch, scale * uniform, Offset.Zero) }) { drawText(result) }
    }
}

private const val MIN_TEXT_SHRINK = 0.6f
private const val MIN_TEXT_SCALE_X = 0.7f

private fun DrawScope.drawFrameGlow(frame: Rect, radius: CornerRadius, colors: List<Color>, angle: Float, alpha: Float, width: Float) {
    val brush = rotatingSweep(colors, angle, frame.center)
    drawRoundRect(brush, frame.topLeft, frame.size, radius, alpha = alpha * 0.18f, style = Stroke(width * 5f))
    drawRoundRect(brush, frame.topLeft, frame.size, radius, alpha = alpha * 0.85f, style = Stroke(width * 1.6f))
}

private fun rotatingSweep(colors: List<Color>, angle: Float, center: Offset) = object : ShaderBrush() {
    override fun createShader(size: Size): Shader =
        SweepGradient(center.x, center.y, colors.map { it.toArgb() }.toIntArray(), null).apply {
            setLocalMatrix(Matrix().apply { setRotate(angle, center.x, center.y) })
        }
}

private fun DrawScope.drawTrail(points: List<Offset>, colors: List<Color>, width: Float) {
    val path = Path().apply {
        moveTo(points.first().x, points.first().y)
        for (i in 1 until points.size) {
            val p = points[i - 1]
            val q = points[i]
            quadraticTo(p.x, p.y, (p.x + q.x) / 2f, (p.y + q.y) / 2f)
        }
    }
    val brush = Brush.linearGradient(colors, start = points.first(), end = points.last())
    drawPath(path, brush, alpha = 0.25f, style = Stroke(width * 4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, Color.White, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawSelectionFrame(rect: Rect, radius: CornerRadius, colors: List<Color>, width: Float) {
    val brush = Brush.linearGradient(colors, start = rect.topLeft, end = rect.bottomRight)
    drawRoundRect(brush, rect.topLeft, rect.size, radius, alpha = 0.3f, style = Stroke(width * 3f))
    drawRoundRect(Color.White, rect.topLeft, rect.size, radius, style = Stroke(width * 0.6f))
}

private fun lerp(a: Rect, b: Rect, t: Float) = Rect(
    a.left + (b.left - a.left) * t,
    a.top + (b.top - a.top) * t,
    a.right + (b.right - a.right) * t,
    a.bottom + (b.bottom - a.bottom) * t,
)
