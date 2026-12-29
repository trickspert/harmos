package moe.n4tsu.ash

import android.graphics.*
import kotlin.math.cos
import kotlin.math.sin

/**
 * The ring of light: what one sees while HarmonyOS is on its way. A sun walks along a ring over its own reflection; as a sign of progress the ring fills behind it.
 * Drawn with Android's plain canvas, because it is needed in two places: the app's setup (Harmony.kt) and the start in One UI's place, where there is no Compose (Host.java).
 */
class Ring(private val dark: Boolean) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG); private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }; private val box = RectF(); private val turned = Matrix()
    private val blue = if (dark) 0x2f8bff else 0x0070e8; private val pale = if (dark) 0x9fd0ff else 0x4aa3ff; private val core = if (dark) 0xffffff else 0x0070e8
    private fun of(c: Int, a: Float) = (a.coerceIn(0f, 1f) * 255 + .5f).toInt() shl 24 or c
    // the brushes belong to a place and a size, which hardly ever change
    private var x = Float.NaN; private var y = 0f; private var r = 0f; private lateinit var halo: Shader; private lateinit var sun: Shader; private lateinit var sweep: SweepGradient; private lateinit var floor: Shader; private lateinit var edge: Shader
    private fun at(cx: Float, cy: Float, radius: Float) { if (cx == x && cy == y && radius == r) return; x = cx; y = cy; r = radius; val out = WIDE
        halo = RadialGradient(0f, 0f, r * out, intArrayOf(0, of(blue, .02f), of(blue, .16f), of(blue, if (dark) .6f else .34f), of(blue, .17f), of(blue, .05f), 0), floatArrayOf(0f, .55f / out, .88f / out, 1f / out, 1.13f / out, 1.32f / out, 1f), Shader.TileMode.CLAMP)
        sun = RadialGradient(0f, 0f, r * .55f, intArrayOf(of(core, 1f), of(pale, .85f), of(blue, .38f), of(blue, .1f), 0), floatArrayOf(0f, .07f, .24f, .55f, 1f), Shader.TileMode.CLAMP)
        // from the sun on, once around: bright behind it and before it, faint on the other side
        sweep = SweepGradient(x, y, intArrayOf(of(core, 1f), of(pale, .9f), of(blue, .45f), of(blue, .16f), of(blue, .45f), of(pale, .9f), of(core, 1f)), floatArrayOf(0f, .1f, .28f, .5f, .72f, .9f, 1f))
        floor = RadialGradient(0f, 0f, r * 1.25f, intArrayOf(of(blue, .5f), of(blue, .14f), 0), floatArrayOf(0f, .4f, 1f), Shader.TileMode.CLAMP); edge = LinearGradient(-r * 1.15f, 0f, r * 1.15f, 0f, intArrayOf(0, of(pale, .8f), of(core, 1f), of(pale, .8f), 0), floatArrayOf(0f, .3f, .5f, .7f, 1f), Shader.TileMode.CLAMP) }

    /** `rise`: 0 nothing yet, 1 all of it; `turn`: where the sun stands, in degrees from the top; `breath`: 0 to 1 and back; `whole`: how far the start is, or below 0 when the ring stands for nothing; `ground`: with the reflection under it. */
    fun draw(c: Canvas, cx: Float, cy: Float, radius: Float, rise: Float, turn: Float, breath: Float, whole: Float = -1f, ground: Boolean = true) { if (radius <= 0f || rise <= 0f) return; at(cx, cy, radius)
        val at = turn - 90; val glow = rise * (.78f + .22f * breath); val thick = r * .022f; box.set(cx - r, cy - r, cx + r, cy + r)
        fill.shader = halo; fill.alpha = (255 * glow).toInt(); c.save(); c.translate(cx, cy); c.drawCircle(0f, 0f, r * WIDE, fill); c.restore()
        if (whole < 0) { turned.setRotate(at, cx, cy); sweep.setLocalMatrix(turned); line.shader = sweep; line.alpha = 255; line.strokeWidth = thick; c.drawArc(box, at - 180 * rise, 360 * rise, false, line) }
        else { line.shader = null; line.color = of(blue, .22f * rise); line.strokeWidth = thick; c.drawCircle(cx, cy, r, line); turned.setRotate(at, cx, cy); line.color = of(pale, rise); if (whole > 0) c.drawArc(box, -90f, 360 * whole.coerceIn(0f, 1f), false, line) }
        val a = Math.toRadians(at.toDouble()); fill.shader = sun; fill.alpha = (255 * glow).toInt(); c.save(); c.translate(cx + r * cos(a).toFloat(), cy + r * sin(a).toFloat()); c.drawCircle(0f, 0f, r * .55f, fill); c.restore()
        if (ground) { c.save(); c.translate(cx, cy + r * GROUND); fill.shader = floor; fill.alpha = (200 * glow).toInt(); c.save(); c.scale(rise, .1f); c.drawCircle(0f, 0f, r * 1.25f, fill); c.restore(); line.shader = edge; line.alpha = (255 * rise).toInt(); line.strokeWidth = r * .009f; c.drawLine(-r * 1.15f * rise, 0f, r * 1.15f * rise, 0f, line); c.restore() } }
    companion object { private const val WIDE = 1.6f; /** Where the reflection lies, in radii below the middle. */ const val GROUND = 1.4f }
}
