package onemony

/** Speed and load, from what the kernel tells an app about its own processes. */
object Meter {
    data class Sample(val fps: Float = 0f, val cpu: Float = 0f, val memory: Long = 0, val free: Long = 0, val programs: Int = 0, val heat: Float = 0f, val watts: Float = 0f, val down: Long = 0, val up: Long = 0, val chip: Float = 0f) {
        /** `watts` when the phone is fed from outside: what it takes then nobody measures, the battery only tells what flows into it. */
        val fed get() = watts < 0
        fun lines() = "fps=$fps\ncpu=$cpu\nmemory=$memory\nfree=$free\nprograms=$programs\nheat=$heat\nwatts=$watts\ndown=$down\nup=$up\nchip=$chip\n"

        companion object {
            fun parse(s: Settings) = Sample(s["fps"].toFloatOrNull() ?: 0f, s["cpu"].toFloatOrNull() ?: 0f, s["memory"].toLongOrNull() ?: 0, s["free"].toLongOrNull() ?: 0, s["programs"].toIntOrNull() ?: 0, s["heat"].toFloatOrNull() ?: 0f, s["watts"].toFloatOrNull() ?: 0f, s["down"].toLongOrNull() ?: 0, s["up"].toLongOrNull() ?: 0, s["chip"].toFloatOrNull() ?: 0f)
        }
    }

    /** What the phone takes, from the battery's current. Android wants it in µA, some phones say mA: one large value tells µA, ten small ones in a row mA; until then 0, not a guess. Fed from outside: -1. */
    class Power { private var micro = false; private var small = 0; private var mean = 0f
        fun watts(current: Int, millivolts: Int, plugged: Boolean): Float { val a = if (current == Int.MIN_VALUE) 0.0 else kotlin.math.abs(current.toDouble()); if (a >= 20000) micro = true else if (a > 0) small++
            if (plugged) { mean = 0f; return -1f }; if (a == 0.0 || !micro && small < 10) return mean; val w = (a / (if (micro) 1e6 else 1e3) * millivolts / 1000).toFloat(); mean = if (mean == 0f) w else mean * .6f + w * .4f; return mean } }

    /** Whether a heat sensor of the kernel's sits in the processor: 0 no, 1 beside a CPU core, 2 in the GPU. The ones named "trip" are limits, not sensors. */
    fun sensor(name: String): Int = if ("trip" in name) 0 else if (Regex("cpu-?\\d.*|mtktscpu.*|soc_max|big|mid|little", RegexOption.IGNORE_CASE).matches(name)) 1 else if (Regex("gpu(ss)?-?\\d*(-usr)?|g3d", RegexOption.IGNORE_CASE).matches(name)) 2 else 0
    /** The processor's heat: the mean of its CPU's sensors or of its GPU's, whichever is hotter. Values are in thousandths of a degree, on some phones in degrees; impossible ones are of parts that are off. */
    fun chip(v: List<Pair<Int, Long>>): Float { fun mean(k: Int) = v.filter { it.first == k }.map { if (it.second > 1000) it.second / 1000f else it.second.toFloat() }.filter { it in 5f..130f }.let { if (it.isEmpty()) 0f else it.sum() / it.size }
        return maxOf(mean(1), mean(2)) }

    /** User and system time of a process in ticks, out of /proc/PID/stat. The name in brackets may hold anything, also brackets. */
    fun ticks(stat: String): Long { val f = stat.substringAfterLast(") ", "").split(' '); return if (f.size < 13) 0 else (f[11].toLongOrNull() ?: 0) + (f[12].toLongOrNull() ?: 0) }

    /** Memory a process has to itself (its own pages, and what is swapped out), in bytes, out of /proc/PID/status. */
    fun own(status: String): Long { var n = 0L; for (l in status.lineSequence()) if (l.startsWith("RssAnon:") || l.startsWith("VmSwap:")) n += l.filter { it.isDigit() }.toLongOrNull() ?: 0; return n * 1024 }

    /** Per cent of all processors: `last` and `now` are ticks by process. A process that has ended takes its ticks with it, so each is compared with itself. */
    fun load(last: Map<Int, Long>, now: Map<Int, Long>, millis: Long, cores: Int, hz: Int = 100): Float {
        if (millis <= 0 || cores <= 0) return 0f
        val d = now.entries.sumOf { (p, t) -> val w = last[p]; if (w == null || w > t) 0L else t - w }
        return (d * 1000f / hz / millis / cores * 100).coerceIn(0f, 100f)
    }

    fun size(bytes: Long): String { if (bytes < 1024) return "$bytes B"; var v = bytes / 1024.0; for (u in listOf("KB", "MB", "GB")) { if (v < 1000 || u == "GB") { val t = (v * 10).toLong(); return if (v >= 100 || t % 10 == 0L) "${v.toLong()} $u" else "${t / 10}.${t % 10} $u" }; v /= 1024 }; return "" }
}
