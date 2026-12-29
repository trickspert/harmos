package app.onemony.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.*

// The two devices round a container's last picture: drawn here line by line, nothing of it is HUAWEI's artwork and there is no logo on them.
private val black = Color(0xff0b0b0d)
private val metal = listOf(Color(0xfff4f5f7), Color(0xffa9adb5), Color(0xffdfe1e6), Color(0xff8f939c))

private fun DrawScope.picture(p: ImageBitmap, at: RoundRect, dull: Float) = clipPath(Path().apply { addRoundRect(at) }) {
    val k = maxOf(at.width / p.width, at.height / p.height); val w = at.width / k; val h = at.height / k; val f = if (dull > 0) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1 - dull); val v = 1 - .35f * dull; for (y in 0..2) for (x in 0..2) this[y, x] *= v }) else null
    drawImage(p, IntOffset(((p.width - w) / 2).toInt(), ((p.height - h) / 2).toInt()), IntSize(w.toInt(), h.toInt()), IntOffset(at.left.toInt(), at.top.toInt()), IntSize(at.width.toInt() + 1, at.height.toInt() + 1), colorFilter = f, filterQuality = FilterQuality.High)
}

/** The device takes its shape from the picture: any ratio gives a body that fits it, about equally large to the eye, and when the picture changes its shape the device follows. With `live` HarmonyOS itself draws in it (its screen has that size); `grey`: it sleeps or is off. */
@Composable fun DeviceFrame(p: ImageBitmap?, laptop: Boolean, grey: Boolean = false, live: IntSize? = null) { val w = live?.width ?: p!!.width; val h = live?.height ?: p!!.height; val ratio by animateFloatAsState(w.toFloat() / h, MaterialTheme.motionScheme.slowSpatialSpec(), label = "shape")
    val dull by animateFloatAsState(if (grey) 1f else 0f, MaterialTheme.motionScheme.slowEffectsSpec(), label = "grey"); var drawn by remember { mutableStateOf(false) }; if (live == null) drawn = false
    val inside = Inside(if (drawn) null else p, dull, drawn, live?.let { z -> { m -> Mirrored(z, m) { drawn = it } } })
    if (laptop && w > h) LaptopFrame(inside, ratio.coerceIn(1f, 3f)) else HandFrame(inside, ratio.coerceIn(.35f, 2.9f)) }
/** What is on the screen: a picture, or a hole behind which HarmonyOS draws. */
private class Inside(val p: ImageBitmap?, val dull: Float, val hole: Boolean, val screen: (@Composable (Modifier) -> Unit)?)
/** The body, and in it the screen: `at` says where it is. */
@Composable private fun Body(size: DpSize, i: Inside, at: (Size, Density) -> RoundRect, body: DrawScope.() -> Unit, over: DrawScope.() -> Unit = {}) = Box(Modifier.size(size)) {
    i.screen?.let { it(Modifier.layout { m, c -> val r = at(Size(c.maxWidth.toFloat(), c.maxHeight.toFloat()), this); val x = kotlin.math.floor(r.left).toInt(); val y = kotlin.math.floor(r.top).toInt(); val q = m.measure(Constraints.fixed(kotlin.math.ceil(r.right).toInt() - x, kotlin.math.ceil(r.bottom).toInt() - y)); layout(c.maxWidth, c.maxHeight) { q.place(x, y) } }) }
    Canvas(Modifier.fillMaxSize()) { val r = at(this.size, this); if (i.hole) clipPath(Path().apply { addRoundRect(r) }, ClipOp.Difference) { body() } else { body(); i.p?.let { picture(it, r, i.dull) } }; over() } }

/** What is held in the hand: a thin metal rim, a thin black edge, the camera's hole, two keys. Upright the hole is above and the keys are on the right; lying, the device is turned to the left. Near to a square it is a foldable, with smaller corners. */
@Composable private fun HandFrame(i: Inside, ratio: Float) { val slim = minOf(ratio, 1 / ratio); val lies = ratio > 1; val long = 96.dp * (1 - .3f * ((slim - .46f) / .54f).coerceIn(0f, 1f)); val rim = 1.15.dp; val edge = 1.45.dp; val key = 1.35.dp; val inner = long - (rim + edge) * 2; val short = inner * slim + (rim + edge) * 2
    val corner = .15f - .07f * ((slim - .46f) / .54f).coerceIn(0f, 1f)
    Body(if (lies) DpSize(long, short + key) else DpSize(short + key, long), i, { z, d -> with(d) { val k = key.toPx(); val e = (rim + edge).toPx(); val w = z.width - if (lies) 0f else k; val h = z.height - if (lies) k else 0f; val y = if (lies) k else 0f; RoundRect(Rect(e, y + e, w - e, y + h - e), CornerRadius(minOf(w, h) * corner - e)) } }, {
        val k = key.toPx(); val w = size.width - if (lies) 0f else k; val h = size.height - if (lies) k else 0f; val r = rim.toPx(); val round = minOf(w, h) * corner; val l = maxOf(w, h)
        translate(0f, if (lies) k else 0f) {
            for ((from, len) in listOf(.215f to .115f, .365f to .065f)) if (lies) drawRoundRect(Brush.horizontalGradient(listOf(metal[1], metal[3]), l * from, l * (from + len)), Offset(l * from, -k), Size(l * len, k * 1.75f), CornerRadius(k * .7f)) else drawRoundRect(Brush.verticalGradient(listOf(metal[1], metal[3]), l * from, l * (from + len)), Offset(w - k * .75f, l * from), Size(k * 1.75f, l * len), CornerRadius(k * .7f))
            drawRoundRect(Brush.linearGradient(metal, Offset.Zero, Offset(w, h)), Offset.Zero, Size(w, h), CornerRadius(round))
            drawRoundRect(black, Offset(r, r), Size(w - 2 * r, h - 2 * r), CornerRadius(round - r)) } }) {
        val k = key.toPx(); val e = (rim + edge).toPx(); val l = size.maxDimension; val hole = if (lies) Offset(e + l * .021f, k + (size.height - k) / 2) else Offset((size.width - k) / 2, e + l * .021f); val c = 1.2.dp.toPx(); drawCircle(black, c, hole); drawCircle(Color(0xff26324a), c * .42f, hole) } }

/** Lying: a black lid with a thin edge, and under it the flat body that reaches far out on both sides and grows thin there. */
@Composable private fun LaptopFrame(i: Inside, ratio: Float) { val width = 96.dp * (1 - .16f * ((1.6f - ratio) / .6f).coerceIn(0f, 1f)); val lid = width * .81f; val edge = width * .011f; val foot = width * .03f; val screen = (lid - edge * 2) * (1 / ratio); val high = screen + edge * 2.6f
    Body(DpSize(width, high + foot), i, { z, d -> with(d) { val x = (z.width - lid.toPx()) / 2; val e = edge.toPx(); val c = CornerRadius(z.width * .024f - e); val b = CornerRadius(z.width * .004f); RoundRect(Rect(x + e, e, z.width - x - e, e + screen.toPx()), c, c, b, b) } }, {
        val w = size.width; val l = lid.toPx(); val x = (w - l) / 2; val y = high.toPx(); val f = foot.toPx(); val round = CornerRadius(w * .024f)
        drawPath(Path().apply { addRoundRect(RoundRect(Rect(x, 0f, x + l, y), round, round, CornerRadius.Zero, CornerRadius.Zero)) }, black)
        val body = Path().apply { moveTo(0f, y); lineTo(w, y); lineTo(w, y + f * .22f); cubicTo(w * .94f, y + f * .8f, w * .86f, y + f, w * .78f, y + f); lineTo(w * .22f, y + f); cubicTo(w * .14f, y + f, w * .06f, y + f * .8f, 0f, y + f * .22f); close() }
        drawPath(body, Brush.verticalGradient(listOf(Color(0xffd3d6dc), Color(0xff9a9fa9), Color(0xff62666f)), y, y + f))
        drawPath(Path().apply { addRoundRect(RoundRect(Rect(w * .43f, y, w * .57f, y + f * .34f), CornerRadius.Zero, CornerRadius.Zero, CornerRadius(f * .3f), CornerRadius(f * .3f))) }, Color(0xff7b808a))  }) }
