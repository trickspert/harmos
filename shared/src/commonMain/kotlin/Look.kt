package onemony

import kotlin.math.*

/**
 * The camera's colours. These are looks of our own, made in the direction of what Huawei calls XMAGE: clear middle tones, soft bright parts, rich but calm colours.
 * Nothing of Huawei's processing is in here. A look is a table of 17 x 17 x 17 colours, which the camera bridge applies to every picture.
 */
class Look(val id: String, val contrast: Double, val lift: Double, val shoulder: Double, val colour: Double, val warmth: Double, val blue: Double, val green: Double, val fade: Double) {
    /** Colour after the look, all from 0 to 1. */
    fun apply(r0: Double, g0: Double, b0: Double, strength: Double): DoubleArray {
        val y0 = luma(r0, g0, b0); var y = y0 + lift * 4 * y0 * (1 - y0) * (1 - y0)
        y += contrast * (y - 0.5) * 4 * y * (1 - y) // steeper in the middle, unchanged at both ends
        if (y > 0.7) { val x = (y - 0.7) / 0.3; y = 0.7 + 0.3 * (x - shoulder * x * x * (1 - x)) } // bright parts come in softly
        y = fade + y * (1 - fade)
        var u = b0 - y0; var v = r0 - y0; val sat = max(r0, max(g0, b0)) - min(r0, min(g0, b0))
        val k = 1 + colour * (1 - sat) * smooth(sat / 0.12) // pale colours gain more than rich ones, and grey stays grey
        u *= k; v *= k; if (u > 0) u *= 1 + blue * smooth(sat / 0.12); val greenish = max(0.0, -(u + v)); u -= greenish * green * 0.5; v -= greenish * green * 0.5
        v += warmth * y0 * (1 - y0); u -= warmth * y0 * (1 - y0)
        val gain = if (y0 > 1e-4) sqrt(y / y0).coerceIn(0.6, 1.5) else 1.0; u *= gain; v *= gain
        val r = y + v; val b = y + u; val g = (y - 0.2126 * r - 0.0722 * b) / 0.7152
        return doubleArrayOf(mix(r0, r, strength), mix(g0, g, strength), mix(b0, b, strength))
    }
    /** The table: red runs fastest, then green, then blue; four bytes a colour. */
    fun table(strength: Double): ByteArray { val o = ByteArray(N * N * N * 4); var i = 0; for (b in 0 until N) for (g in 0 until N) for (r in 0 until N) { val c = apply(r / (N - 1.0), g / (N - 1.0), b / (N - 1.0), strength); for (x in c) o[i++] = (x * 255).roundToInt().coerceIn(0, 255).toByte(); o[i++] = -1 }; return o }

    companion object {
        const val N = 17
        private fun luma(r: Double, g: Double, b: Double) = 0.2126 * r + 0.7152 * g + 0.0722 * b
        private fun smooth(x: Double): Double { val t = x.coerceIn(0.0, 1.0); return t * t * (3 - 2 * t) }
        private fun mix(a: Double, b: Double, k: Double) = (a + (b - a) * k).coerceIn(0.0, 1.0)
        val all = listOf(
            Look("off", 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
            Look("natural", 0.14, 0.05, 0.25, 0.10, 0.010, 0.04, 0.05, 0.0),
            Look("vivid", 0.26, 0.03, 0.20, 0.32, 0.005, 0.12, 0.10, 0.0),
            Look("bright", 0.06, 0.16, 0.35, 0.14, -0.008, 0.05, 0.03, 0.0),
            Look("film", 0.20, 0.02, 0.45, -0.12, 0.045, -0.10, -0.05, 0.03),
        )
        fun of(id: String) = all.firstOrNull { it.id == id } ?: all[1]
    }
}
