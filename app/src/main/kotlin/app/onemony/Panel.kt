package app.onemony

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Process
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Whether the panel shows what HarmonyOS draws. Android's compositor says of every picture that it was shown, even when something else lies over it: on a Galaxy S25 Ultra the maker's boot animation did, and HarmonyOS
 * ran behind it unseen. So some seconds after the start the compositor is asked for the panel's picture, and it is compared with HarmonyOS' own. Both are kept, small, for the logs (takeover.sh, report), with the
 * compositor's list of what lies over what.
 */
internal object Panel {
    private const val ACROSS = 216; private const val CELL = 18
    /** So far apart (of 255, in cells of some millimetres) can the two be when HarmonyOS moves between them. */
    const val APART = 28

    fun run(most: Int, to: File, vararg a: String): Boolean = try { val p = ProcessBuilder(*a).redirectErrorStream(true).redirectOutput(to).redirectInput(File("/dev/null")).start(); if (p.waitFor(most.toLong(), TimeUnit.SECONDS)) p.exitValue() == 0 else { p.destroyForcibly(); false } } catch (e: IOException) { false }
    private fun light(c: Int) = ((c shr 16 and 255) * 3 + (c shr 8 and 255) * 6 + (c and 255)) / 10

    /** The mean distance of two pictures of the same size, cell by cell, so that a line that has moved a little does not count. */
    fun apart(a: IntArray, b: IntArray, w: Int, h: Int): Int { var sum = 0L; var n = 0
        for (y in 0..h - CELL step CELL) for (x in 0..w - CELL step CELL) { var p = 0; var q = 0; for (j in 0 until CELL) for (i in 0 until CELL) { val k = (y + j) * w + x + i; p += light(a[k]); q += light(b[k]) }; sum += abs(p - q) / (CELL * CELL); n++ }
        return if (n == 0) 0 else (sum / n).toInt() }

    /** Look number `k`. null: nothing can be said, `why` tells it. */
    fun look(dir: File, k: Int, w: Int, h: Int, why: (String) -> Unit): Int? { val ow = ACROSS; val oh = h * ACROSS / w; val f = File(dir, "panel.big"); val record = File(dir, "panel.log")
        try { nameless(); layers(record, k, f); val well = run(15, f, "/system/bin/screencap", "-p") // it can end with a complaint and still have given the picture
            val big = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = maxOf(1, w / ACROSS / 2) }) ?: run { why("Android gives no picture of its panel (${if (well) "it cannot be read" else "failed or took too long"}, ${f.length()} bytes)"); return null }
            val seen = Bitmap.createScaledBitmap(big, ow, oh, true); val a = IntArray(ow * oh); seen.getPixels(a, 0, ow, 0, 0, ow, oh); save(seen, File(dir, "panel$k.png"))
            val held = Main.hold(false); if (held == 0L) { why("HarmonyOS has drawn nothing"); return null }; val b = IntArray(ow * oh); Main.shot(held, b, ow, oh); save(Bitmap.createBitmap(b, ow, oh, Bitmap.Config.ARGB_8888), File(dir, "harmony$k.png"))
            return apart(a, b, ow, oh)
        } catch (e: Exception) { why("the panel cannot be compared: $e"); return null } finally { f.delete() } }
    /** Samsung's Android asks its list of apps who reads a picture (seen on a Galaxy S25 Ultra), and that ended with the framework: in this program somebody answers who knows nothing. */
    private fun nameless() { try { val t = Class.forName("android.app.ActivityThread"); val at = t.getDeclaredField("sPackageManager").apply { isAccessible = true }; val c = Class.forName("android.content.pm.IPackageManager")
        if (at.get(null) == null) at.set(null, java.lang.reflect.Proxy.newProxyInstance(c.classLoader, arrayOf(c)) { _, m, _ -> when (m.returnType) { Boolean::class.javaPrimitiveType -> false; Int::class.javaPrimitiveType -> 0; Long::class.javaPrimitiveType -> 0L; String::class.java -> "android"; else -> null } }) } catch (_: ReflectiveOperationException) {} }
    private fun save(b: Bitmap, f: File) = f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    /** What the compositor has, from below to above, and how it puts it on the panel. */
    private fun layers(to: File, k: Int, f: File) { to.appendText("---- look $k, ${java.time.LocalTime.now().withNano(0)}\n"); for (q in listOf("--list", "--hwclayers", "--displays")) if (run(8, f, "/system/bin/dumpsys", "SurfaceFlinger", q)) to.appendText("-- $q\n${f.readText().take(9000)}\n") }
}

/**
 * Why a camera does not open. Without Android's framework its camera service can wait for somebody who is not there, or refuse, and says so only in Android's own log. So that is kept (takeover.sh, report), with what
 * the service tells about itself and where its threads stand. Which apps have used a camera before is nobody's business: those lines are left out.
 */
internal object Lens {
    private val ABOUT = Regex("cam|chi|msh|sensor|avc:", RegexOption.IGNORE_CASE); private val NOBODY = Regex("package|client|uid|pid", RegexOption.IGNORE_CASE)
    private val FIRST = Regex("unihal|SensorListener|AsyncTask|configureStreams|openSession|disconnect|close", RegexOption.IGNORE_CASE)
    /** Android's camera service and its drivers begin anew (its init starts what ends): the last way out when one hangs, for as long as it does no camera opens. How many were ended. */
    fun anew(): Int = programs { it == "cameraserver" || "camera.provider" in it }.onEach { Process.killProcess(it.first) }.size
    private fun programs(which: (String) -> Boolean): List<Pair<Int, String>> = (File("/proc").list() ?: emptyArray()).filter { x -> x.all { it.isDigit() } }.mapNotNull { x -> val n = try { File("/proc/$x/cmdline").readText().substringBefore('\u0000').substringAfterLast('/') } catch (e: IOException) { return@mapNotNull null }; if (which(n)) x.toInt() to n else null }
    private fun ask(f: File, most: Int, vararg a: String): List<String> { Panel.run(most, f, *a); return try { f.useLines { it.map { l -> l.take(220) }.take(20000).toList() } } catch (e: IOException) { emptyList() } }
    /** Of all threads those that do something, the camera's own first: most only wait for the next call. */
    private fun busy(l: List<String>): List<String> { val all = ArrayList<ArrayList<String>>(); for (x in l) if ("sysTid" in x) all.add(arrayListOf(x)) else if ("#" in x && all.isNotEmpty()) all.last().add(x.substringBefore(" (BuildId")); return all.filterNot { t -> t.any { "joinThreadPool" in it } && t.none { "executeCommand" in it } }.sortedByDescending { t -> t.count { FIRST.containsMatchIn(it) } }.flatMap { it.take(13) } }
    fun look(dir: File, k: Int, why: String) { val f = File(dir, "camera.big"); val o = StringBuilder("---- look $k, ${java.time.LocalTime.now().withNano(0)}: $why\n")
        try { o.append("-- Android's log\n"); ask(f, 8, "/system/bin/logcat", "-d", "-v", "time", "-t", "4000").filter { ABOUT.containsMatchIn(it) }.takeLast(if (k == 1) 130 else 40).forEach { o.append(it).append('\n') }
            if (k == 1) { for ((p, n) in programs { it == "cameraserver" || "camera.provider" in it }) { o.append("-- where $n stands\n"); busy(ask(f, 10, "/system/bin/debuggerd", "-b", "$p")).take(130).forEach { o.append(it).append('\n') } }
                o.append("-- its camera service\n"); ask(f, 8, "/system/bin/dumpsys", "-t", "6", "media.camera").filterNot { NOBODY.containsMatchIn(it) }.take(60).forEach { o.append(it).append('\n') } }
        } finally { f.delete(); File(dir, "camera.log").appendText(o.toString()) } }
}
