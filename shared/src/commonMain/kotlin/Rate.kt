package onemony

/**
 * Frames per second as they are now. Whoever draws leaves one number with each picture: its time in microseconds, shifted by 20 bits, and the count of the pictures below.
 * Asked every tenth of a second; it reckons from picture to picture, so that it does not matter how punctual the asking is.
 */
class Rate {
    private val at = LongArray(4); private val n = IntArray(4); private var k = 0
    var fps = 0; private set

    /** `pulse`: that number, 0 before the first picture; `now` in microseconds of the same clock. True: `fps` is another one. */
    fun ask(pulse: Long, now: Long): Boolean {
        val t = pulse ushr 20; val c = (pulse and 0xfffff).toInt(); val was = fps
        if (pulse == 0L || now - t > 300_000) { k = 0; fps = 0; return was != 0 } // it stands
        if (k > 0 && at[k - 1] == t) return false
        if (k > 0 && t - at[k - 1] > 300_000) k = 0
        if (k == at.size) { at.copyInto(at, 0, 1); n.copyInto(n, 0, 1); k-- }
        at[k] = t; n[k] = c; k++
        if (k > 1) { val d = at[k - 1] - at[0]; fps = if (d <= 0) 0 else ((((n[k - 1] - n[0]) and 0xfffff) * 1_000_000L + d / 2) / d).toInt() }
        return fps != was
    }
}
