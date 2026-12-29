package onemony

/** Where a movable keyboard lies on the screen and how large it is, in dp. */
data class Pane(val left: Float = 0f, val top: Float = 0f, val width: Float = 0f, val height: Float = 0f) {
    override fun toString() = "$left $top $width $height"

    /** Moved from here, and never off the screen. */
    fun move(x: Float, y: Float, w: Float, h: Float) = copy(left = (left + x).coerceIn(0f, (w - width).coerceAtLeast(0f)), top = (top + y).coerceIn(0f, (h - height).coerceAtLeast(0f)))
    /** Pulled at these sides; the others stay where they are. */
    fun pull(sides: Int, x: Float, y: Float, w: Float, h: Float, wide: Boolean): Pane {
        val least = least(w, h, wide); var l = left; var t = top; var r = left + width; var b = top + height
        if (sides and LEFT != 0) l = (l + x).coerceIn(0f, (r - least.width).coerceAtLeast(0f)); if (sides and RIGHT != 0) r = (r + x).coerceIn((l + least.width).coerceAtMost(w), w)
        if (sides and TOP != 0) t = (t + y).coerceIn(0f, (b - least.height).coerceAtLeast(0f)); if (sides and BOTTOM != 0) b = (b + y).coerceIn((t + least.height).coerceAtMost(h), h)
        return Pane(l, t, r - l, b - t)
    }

    companion object {
        const val LEFT = 1; const val RIGHT = 2; const val TOP = 4; const val BOTTOM = 8
        /** The smallest on which the keys can still be told apart. */
        private fun least(w: Float, h: Float, wide: Boolean) = Pane(0f, 0f, minOf(if (wide) 300f else 220f, w), minOf(if (wide) 130f else 150f, h))
        /** Before anybody has changed it: in the middle of the lower edge, and never more than half as high as the screen; `hole`: what a camera takes away at the sides. */
        fun first(w: Float, h: Float, wide: Boolean, hole: Float = 0f): Pane { val a = minOf(w - 16 - 2 * hole, if (wide) 960f else 560f); val b = minOf(38 + (if (wide) 5 * 52f else 6 * 50f), h * .5f); return Pane((w - a) / 2, h - b - 8, a, b) }
        /** As it was left, fitted to the screen it comes back on. */
        fun read(s: String, w: Float, h: Float, wide: Boolean, hole: Float = 0f): Pane {
            val v = s.split(' ').mapNotNull { it.toFloatOrNull()?.takeIf { x -> x.isFinite() } }; if (v.size != 4) return first(w, h, wide, hole); val least = least(w, h, wide)
            return Pane(v[0], v[1], v[2].coerceIn(least.width, w), v[3].coerceIn(least.height, h)).move(0f, 0f, w, h)
        }
    }
}
