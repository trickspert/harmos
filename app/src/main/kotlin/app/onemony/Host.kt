package app.onemony

import android.graphics.*
import android.os.Looper
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import android.view.Surface
import android.view.SurfaceControl
import onemony.*
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * HarmonyOS' side when it has the phone to itself: no Activity, no window, no system_server. takeover.sh starts it with app_process as root, for only root may put a picture before Android's compositor without a window.
 * It makes two layers, HarmonyOS' and the start's ring of light over it, starts HarmonyOS with the app's rights, and tells the guard by marks in its folder how far it is. Going back is not its business but the guard's.
 * What Main.java prepares for a start, it has prepared already, while Android was there.
 */
object Host {
    private lateinit var dir: File; private lateinit var plan: Map<String, String>
    private fun at(n: String) = File(dir, n).exists(); private fun mark(n: String, t: String = "1") = File(dir, n).writeText(t)
    private fun of(k: String) = plan[k] ?: throw IOException("the plan has no $k"); private fun num(k: String) = of(k).toInt()
    private fun log(t: String) = println("${java.time.LocalTime.now().withNano(0)} $t")

    @JvmStatic fun main(a: Array<String>) {
        try { dir = File(a[0]); if (Os.getuid() != 0) throw IOException("this is for takeover.sh, as root"); plan = File(dir, "plan").readLines().filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') }; if (Looper.getMainLooper() == null) @Suppress("DEPRECATION") Looper.prepareMainLooper(); run() } catch (e: Throwable) { println(e.stackTraceToString()); System.out.flush(); Runtime.getRuntime().halt(1) }
        log("ends"); System.out.flush(); Runtime.getRuntime().halt(0) // threads of the compositor's and of libscreen's go on otherwise
    }

    // ---- layers ----
    /** What Android keeps from apps; a program started by root may use it. */
    private fun call(on: Any, name: String, vararg p: Pair<Class<*>, Any?>): Any? = on.javaClass.getMethod(name, *p.map { it.first }.toTypedArray()).invoke(on, *p.map { it.second }.toTypedArray())
    private fun layer(name: String, z: Int, w: Int, h: Int): SurfaceControl { val c = SurfaceControl.Builder().setName(name).setBufferSize(w, h).setFormat(PixelFormat.RGBA_8888).build()
        SurfaceControl.Transaction().use { t -> t.setLayer(c, z); call(t, "setLayerStack", SurfaceControl::class.java to c, Int::class.javaPrimitiveType!! to 0); t.setVisibility(c, true); t.apply() }; return c } // a layer without a parent is seen only on a display's stack; 0 is the phone's own

    /** The start's picture: the ring of light, how far it is, and which keys lead back. */
    internal class Dawn(private val ww: Int, private val hh: Int, private val dp: Float) { private val ring = Ring(true); private var seen = 0f
        private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xffe5e7e9.toInt(); textSize = 22 * dp; textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }; private val small = Paint(big).apply { color = 0xff9aa1a8.toInt(); textSize = 14 * dp; typeface = Typeface.create("sans-serif", Typeface.NORMAL) }
        private fun lines(t: String, p: Paint, wide: Float): List<String> { val l = ArrayList<String>(); var rest = t; while (rest.isNotEmpty() && l.size < 4) { var n = p.breakText(rest, true, wide, null).coerceAtLeast(1); if (n < rest.length) rest.lastIndexOf(' ', n).let { if (it > 0) n = it }; l += rest.take(n).trim(); rest = rest.drop(n).trim() }; return l }
        private fun put(c: Canvas, t: String, p: Paint, y: Float): Float { var at = y; for (x in lines(t, p, ww - 64 * dp)) { c.drawText(x, ww / 2f, at, p); at += p.textSize * 1.45f }; return at }
        /** `t`: milliseconds since it is seen; `whole`: how far the start is, below 0 when nothing is known. */
        fun paint(c: Canvas, t: Long, title: String, below: String, whole: Float, now: String = "") { c.drawColor(Color.BLACK); val wide = ww > hh; val r = if (wide) hh * .2f else ww * .27f; val y = hh * (if (wide) .34f else .38f); val x = (t / 1600f).coerceIn(0f, 1f); val rise = x * x * (3 - 2 * x); seen = if (whole < 0) whole else maxOf(0f, seen) + (whole - maxOf(0f, seen)) * .12f
            ring.draw(c, ww / 2f, y, r, rise, if (whole < 0) 180 + t * .03f else 360 * seen, .5f - .5f * kotlin.math.cos(t / 900f), seen); if (whole >= 0) c.drawText("${(seen * 100).toInt()} %", ww / 2f, y + big.textSize * .36f, big); val a = (255 * ((t - 900) / 700f).coerceIn(0f, 1f)).toInt(); big.alpha = a; small.alpha = a * 5 / 6; val e = put(c, below, small, put(c, title, big, y + r * (Ring.GROUND + .5f)) + 6 * dp); if (now.isNotEmpty()) { small.alpha = a / 2; put(c, now, small, e + 10 * dp) }; big.alpha = 255 }
        /** Only the way back and how long it has been, at the lower edge; the rest lets HarmonyOS' own picture through. */
        fun note(c: Canvas, below: String, now: String) { c.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR); small.alpha = 255; val l = lines(below, small, ww - 64 * dp) + now; val h = small.textSize * 1.45f; val w = l.maxOf { small.measureText(it) } / 2 + 18 * dp; val top = hh - 40 * dp - h * l.size; c.drawRoundRect(ww / 2f - w, top - h, ww / 2f + w, top + h * (l.size - .5f), 18 * dp, 18 * dp, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xb0000000.toInt() }); l.forEachIndexed { i, x -> c.drawText(x, ww / 2f, top + h * i, small) } } }
    /** The same picture in Onemony's own window, while the app prepares everything; so nothing changes on the screen when Android ends. */
    class Waiting(c: android.content.Context) : android.graphics.drawable.Drawable() { private val dp = c.resources.displayMetrics.density; private val say = Store.say(c); private val title = say(R.string.deep_starting); private val below = say(R.string.deep_keys); private val began = SystemClock.uptimeMillis(); private var dawn: Dawn? = null
        override fun onBoundsChange(b: Rect) { dawn = if (b.isEmpty) null else Dawn(b.width(), b.height(), dp) }
        override fun draw(c: Canvas) { dawn?.paint(c, SystemClock.uptimeMillis() - began, title, below, -1f); invalidateSelf() }
        override fun setAlpha(a: Int) {}
        override fun setColorFilter(f: ColorFilter?) {}
        @Deprecated("") override fun getOpacity() = PixelFormat.OPAQUE }
    /** The layer it is on, over HarmonyOS'. 720 dots across at most: the compositor makes it large, and the ring is soft anyway. */
    private class Veil(w: Int, h: Int, dpi: Int) { private val k = maxOf(1f, minOf(w, h) / 720f); private val ww = (w / k).toInt(); private val hh = (h / k).toInt(); private val dawn = Dawn(ww, hh, dpi / 160f / k)
        private val control = layer("Onemony's start", Int.MAX_VALUE, ww, hh); private val surface = Surface(control); private val began = SystemClock.uptimeMillis(); private var gone = 1f; private var shown = true
        init { SurfaceControl.Transaction().use { t -> t.setGeometry(control, Rect(0, 0, ww, hh), Rect(0, 0, w, h), Surface.ROTATION_0); t.apply() } }
        private fun on(act: (Canvas) -> Unit) { val c = try { surface.lockCanvas(null) } catch (e: RuntimeException) { return }; try { act(c) } finally { surface.unlockCanvasAndPost(c) } }
        fun draw(title: String, below: String, whole: Float, now: String = "") = on { dawn.paint(it, SystemClock.uptimeMillis() - began, title, below, whole, now) }
        fun note(below: String, now: String) = on { dawn.note(it, below, now) }
        /** Black, as a screen that is off. */
        fun black() = on { it.drawColor(Color.BLACK) }
        fun alpha(a: Float) { if (a == gone) return; gone = a; SurfaceControl.Transaction().use { t -> t.setAlpha(control, a); val v = a > 0; if (v != shown) { shown = v; t.setVisibility(control, v) }; t.apply() } } }

    // ---- HarmonyOS' programs ----
    private lateinit var root: File; private lateinit var runs: File; private var helper: java.lang.Process? = null; private var init: java.lang.Process? = null
    /** With the app's rights, which HarmonyOS has when it runs in a window as well; its log is opened with them too. */
    private fun guest(log: String, vararg a: String): java.lang.Process { val b = ProcessBuilder(listOf(of("guard"), "as", of("uid"), of("groups"), if (log == "-") "-" else File(runs, log).path) + a).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(File(dir, "host.log"))).redirectInput(File("/dev/null")); b.environment().apply { clear(); put("PATH", "/system/bin:/bin") }; return b.start() }
    private fun runtime(log: String, vararg a: String) = guest(log, of("runtime"), *a)
    private fun quiet() { for (p in listOf(init, helper, told) + eyed) p?.destroyForcibly(); init = null; helper = null; told = null; eyed.fill(null); for (i in 0 until 40) { val l = left(); if (l.isEmpty()) break; for (p in l) try { Os.kill(p, OsConstants.SIGKILL) } catch (_: android.system.ErrnoException) { }; Thread.sleep(100) } }
    private fun left() = (File("/proc").list() ?: emptyArray()).filter { it[0].isDigit() && Store.read(File("/proc/$it/cmdline")).startsWith("msh\u0000") }.map { it.toInt() }

    // HarmonyOS' own log goes to run/hilog.log from the first second: a start that hangs is mostly ended by force, and then nothing else says why. Its log service is not there at once, so it is asked again until it speaks.
    private var told: java.lang.Process? = null; private var toldAt = 0L
    private fun hear(now: Long, up: Long) { val f = File(runs, "hilog.log"); val p = told; if (p != null && p.isAlive) { if (up != 0L && now - up > 60000 && plan["log"] != "1" || f.length() > 64L shl 20) p.destroyForcibly(); return }
        if (up != 0L || now - toldAt < 1000 || f.length() > 4096) return; toldAt = now; told = runtime("hilog.log", root.path, "/system/bin/hilog", "hilog") }
    // Afterwards only what it says about cameras is kept, in a file of its own: a camera is mostly opened long after the start, and most of that log is gone a few minutes later. While all of it is recorded this is not needed.
    // Two listeners: one for the categories of the camera service, of its driver and of ours, whose lines need not say "camera", and one for everybody else's lines that do.
    private val eyed = arrayOfNulls<java.lang.Process>(2); private var eyedAt = 0L
    private fun film(now: Long, up: Long) { if (up == 0L || plan["log"] == "1") return; val f = File(runs, "hilog-camera.log"); if (f.length() > 8L shl 20) { for (p in eyed) p?.destroyForcibly(); return }
        if (now - eyedAt < 10000 || f.length() > 4L shl 20) return; eyedAt = now; for (i in 0..1) if (eyed[i]?.isAlive != true) eyed[i] = if (i == 0) runtime(f.name, root.path, "/system/bin/hilog", "hilog", "-D", CAMERA) else runtime(f.name, root.path, "/system/bin/hilog", "hilog", "-e", "[Cc]amera|CAMERA") }
    private val CAMERA = "0xD002B00,0xD002B01,0xD002B02,0xD002513,0xD001400" // as HarmonyOS writes them: C02B02 and so on; five at most

    /** The guard's small helpers that need no more than the app's rights: from the installed package, for the guard's own copy lies where only root can look. */
    private fun small(what: String) = guest("-", of("tool"), what, root.path, runs.path)
    private fun begin() { val said = File(runs, "arena"); small("fresh").waitFor().let { if (it != 0) throw IOException("what the run before has left cannot be removed ($it)") }; val p = runtime("d.log", "-d", root.path); helper = p; var m = 0L; val t = SystemClock.elapsedRealtime()
        while (m == 0L) { Thread.sleep(50); if (!p.isAlive) throw IOException("HarmonyOS' runtime has ended with ${p.exitValue()}: ${Store.read(File(runs, "d.log")).trim().takeLast(400)}"); if (SystemClock.elapsedRealtime() - t > 30000) throw IOException("HarmonyOS' runtime does not answer"); if (SystemClock.elapsedRealtime() - t > 400 && said.length() >= 8) m = java.nio.ByteBuffer.wrap(said.inputStream().use { it.readNBytes(8) }).order(java.nio.ByteOrder.LITTLE_ENDIAN).long }
        val e = Main.listen(m); if (e != 0) throw IOException("the screen's address is taken: ${Os.strerror(e)}"); File(runs, "hilog.log").delete(); toldAt = SystemClock.elapsedRealtime(); init = runtime("init.log", "1" + root.path, "/system/bin/init", "/bin/init", "--second-stage", "0") }

    private val DRAWS = setOf("render_service", "composer_host", "allocator_host")
    private val driver get() = File(root, "data/log/mesa.log") // the GPU driver's own log; it goes on over the starts
    private fun more(f: File, from: Long): Pair<String, Long> = try { java.io.RandomAccessFile(f, "r").use { r -> val n = r.length(); if (n <= from) "" to minOf(from, n) else { r.seek(from); val b = ByteArray(minOf(n - from, 1L shl 20).toInt()); r.readFully(b); b.toString(Charsets.ISO_8859_1) to from + b.size } } } catch (_: IOException) { "" to from }

    /** The packages that Onemony has laid ready while Android was there (Installer.hap): first as they came, then with the phone's own signature. What HarmonyOS says goes to run/apps.log. A keyboard among them (its file "keyboard") becomes the one in use; HarmonyOS' own stays and can be chosen again.
     *  Then, once for a container whose HarmonyOS speaks English: HarmonyOS' own keyboard gets its English layout (drivers/helpers/ime.c says why it cannot be added there), and the keyboard that was in use is in use again. */
    private fun apps() { val laid = !(File(root, "data/local/tmp/onemony-apps").list() ?: emptyArray()).isEmpty(); if (!laid && File(root, "data/local/onemony-english").exists()) return; val t = Params.token(Store.read(File(root, "data/service/el0/access_token/nativetoken.json"))); File(runs, "apps.log").delete()
        val install = "cd /data/local/tmp/onemony-apps && { for d in *; do [ -f \$d/name ] || continue; echo \"\$(cat \$d/name):\"; for w in given signed; do set -- \$PWD/\$d/\$w/*; [ -e \"\$1\" ] || continue; [ \$# = 1 ] || set -- \$PWD/\$d/\$w; r=\$(bm install -r -p \$1 2>&1); echo \"\$r\"; case \$r in *successfully*) [ ! -f \$d/keyboard ] || { k=\$(cat \$d/keyboard); for n in 1 2 3 4; do sleep 2; ime -e \$k -b; ime -s \$k; g=\$(ime -g 2>&1); case \$g in *\$k*) break;; esac; done; echo \"\$g\"; }; break;; esac; done; done; cd /; rm -rf /data/local/tmp/onemony-apps; }; "
        val p = runtime("apps.log", (if (t == null) "" else "T$t:") + root.path, "/system/bin/sh", "sh", "-c", "sleep 5; " + (if (laid) install else "") + ENGLISH)
        Thread { log("apps: ${if (p.waitFor(10, TimeUnit.MINUTES)) "ends with ${p.exitValue()}" else "takes too long"}") }.start() }

    /** HarmonyOS lies in the country that was chosen in Onemony, and in China again when that is taken back. Once for each choice: what is chosen later in HarmonyOS' own Settings stays. HarmonyOS starts that service when it is asked for and ends it soon after; a call in between fails (16), so there are several. */
    private fun region() { val want = (plan["region"] ?: "").takeIf { Regex("[A-Z]{2}").matches(it) } ?: ""; if (want == Store.read(File(root, "data/local/onemony-region")).trim()) return
        val t = Params.token(Store.read(File(root, "data/service/el0/access_token/nativetoken.json")), "i18n_service") ?: return log("region: HarmonyOS has no i18n_service"); File(runs, "region.log").delete()
        val p = runtime("region.log", "T$t:" + root.path, "/system/bin/sh", "sh", "-c", "for n in 1 2 3 4 5 6 7 8 9 10; do sleep 3; if /vendor/bin/msh_region ${want.ifEmpty { "CN" }}; then echo '$want' > /data/local/onemony-region; param get persist.global.locale; exit 0; fi; done; exit 1")
        Thread { log("region ${want.ifEmpty { "as HarmonyOS has it" }}: ${if (p.waitFor(4, TimeUnit.MINUTES)) "ends with ${p.exitValue()}" else "takes too long"}") }.start() }

    private val ENGLISH = "m=/data/local/onemony-english; c=com.huawei.hmos.inputmethod; if [ ! -e \$m ]; then case \$(param get persist.global.language) in en*) g=\$(ime -g 2>&1); if /vendor/bin/msh_ime \$c InputEnUsService; then : > \$m; fi; case \$g in *\$c*) ;; *) for k in \$g; do case \$k in *.*.*) ime -s \${k%,}; break;; esac; done;; esac; ime -g;; esac; fi"

    // ---- the panel's light ----
    /** A program of its own sets it (Light.kt): HarmonyOS says how bright, and while its screen is off it is as dark as it can be. */
    private lateinit var light: Light.Way

    private fun run() {
        try { Typeface::class.java.getMethod("loadPreinstalledSystemFontMap").invoke(null) } catch (e: ReflectiveOperationException) { log("no fonts of the system's: $e") }
        root = File(of("root")); runs = File(of("run")); val w = num("width"); val h = num("height"); val hz = num("hz"); val dpi = num("dpi"); val veil = Veil(w, h, dpi)
        val starting = plan["text.starting"] ?: ""; val keys = plan["text.keys"] ?: ""; val again = plan["text.again"] ?: ""; val leaving = plan["text.leaving"] ?: ""; veil.draw(starting, keys, -1f)
        val under = layer("HarmonyOS", Int.MAX_VALUE - 1, w, h); anew = { SurfaceControl.Transaction().use { t -> t.setLayer(under, Int.MAX_VALUE - 1); t.setVisibility(under, true); t.apply() }; Main.layer(under, w, h, hz, dpi) }; Main.guest(num("uid")); Main.deaf(num("mic") == 0); Main.cameras(File(dir, "camera.look").path); if (num("pc") == 1) Main.lies(num("turn") * 90); if (!Main.layer(under, w, h, hz, dpi)) Main.surface(Surface(under), w, h, hz, dpi); Main.unseen(true)
        mark("host.armed"); log("the screen is taken: ${w}x$h, $hz Hz, $dpi dots an inch")
        while (!at("go") && !at("end")) { veil.draw(starting, keys, -1f); Thread.sleep(16) }
        if (!at("stopped")) return // it was called off, Android is still there
        light = Light.Way(dir, ::log); light.follow()
        if (!at("end")) { log("HarmonyOS may begin"); small("cell") } // the battery, which Android told until now
        var quick = 0; var first = true
        while (!at("end")) { val t = SystemClock.elapsedRealtime(); val from = File(runs, "kmsg").length(); val drawn = driver.length(); begin(); val end = follow(veil, if (first) starting else again, keys, from, drawn); first = false; if (at("end")) break
            log("HarmonyOS has ended${end?.let { " with $it" } ?: ""}"); quiet(); Main.forget(); light.off(false); File(dir, "asleep").delete(); if (end == 43) { mark("ask", "HarmonyOS was switched off"); break }
            quick = if (SystemClock.elapsedRealtime() - t < 60000) quick + 1 else 0; if (quick == 3) { mark("ask", "HarmonyOS has ended three times in a row"); break } }
        leave(veil, leaving)
    }

    // ---- is it seen? ----
    /** HarmonyOS' picture on layers of its own once more. */
    private var anew: () -> Unit = {}; private val eyes = java.util.concurrent.Executors.newSingleThreadExecutor { Thread(it).apply { isDaemon = true } }
    /** Compares the panel with what HarmonyOS draws, twice; when something else is seen, HarmonyOS' layers are made anew in between. */
    private fun look(k: Int) = eyes.execute { val far = Panel.look(dir, k, num("width"), num("height")) { log(it) }; if (far != null) { if (far <= Panel.APART) log("the panel shows HarmonyOS ($far)") else { log("the panel shows something else than HarmonyOS draws ($far)"); if (k == 1) try { anew(); log("its layers are made anew") } catch (e: Exception) { log("its layers cannot be made anew: $e") } } } }

    // ---- the camera ----
    private var asked = 0; private var askedAt = 0L; private var renewed = 0L
    /** What happened to the camera goes into the log; when it does not open or does not answer, Android's camera service is asked what it is about (Lens in Panel.kt). */
    private fun camera(now: Long) { var bad: String? = null; while (true) { val x = Main.cameraSays() ?: break; log(x); if (" fails after " in x || " reports error " in x || " is taken away" in x) bad = x }; val still = Main.cameraWaits(); if (bad == null && still > 3000) bad = "no answer for three seconds"
        if (still > 20000 && (renewed == 0L || now - renewed > 60000)) { renewed = now; log("Android's camera has not answered for ${still / 1000} s: ${Lens.anew()} of its programs begin anew") }
        if (bad != null && asked < 3 && (asked == 0 || now - askedAt > 8000)) { askedAt = now; val k = ++asked; eyes.execute { try { Lens.look(dir, k, bad); if (k == 1) { val l = runtime("hilog-camera.log", root.path, "/system/bin/hilog", "hilog", "-x"); if (!l.waitFor(5, TimeUnit.SECONDS)) l.destroyForcibly() } } catch (e: Exception) { log("Android's camera service cannot be asked: $e") } } } }

    /** One run of HarmonyOS; its exit code, or null when it is to end. */
    private fun follow(veil: Veil, title: String, keys: String, from: Long, drawn: Long): Int? { val s = Startup(); var read = from; var gpu = drawn; var step = ""; var looked = 0L; var drew = 0L; var clear = 0L; var dark = 0L; var up = 0L; var noted = ""; var off = false; var looks = 0; var counted = 0L; val t = SystemClock.elapsedRealtime()
        while (!at("end")) { val now = SystemClock.elapsedRealtime(); val p = init ?: return null; if (!p.isAlive) return p.exitValue(); hear(now, up); film(now, up); camera(now)
            if ((up == 0L || clear == 0L) && now - looked > 400) { looked = now; more(File(runs, "kmsg"), read).let { (x, n) -> read = n; s.feed(x) }; more(driver, gpu).let { (x, n) -> gpu = n; s.driver(x) }; if (up == 0L) s.load?.program?.let { if (it != step) { step = it; log("${(s.load!!.part * 100).toInt()} % after ${(now - t) / 1000} s: $it") } }; s.fault?.let { f -> log("${f.kind} ${f.program} ${f.how}"); if (f.kind != Fault.Kind.KILLED) { mark("ask", "${f.program.ifEmpty { "HarmonyOS" }} does not start (${listOf(f.how, if (f.how.isEmpty()) f.lines.firstOrNull() ?: "" else if (f.program in DRAWS) more(driver, drawn).first.lines().lastOrNull { "error:" in it } ?: "" else "").filter { it.isNotEmpty() }.joinToString(": ").take(160)})"); return null } }; if (s.up && up == 0L) { log("its home or lock screen stands after ${(now - t) / 1000} s"); mark("ready"); up = now; Main.unseen(false); region(); apps() } }
            if (Main.frames() > 0 && drew == 0L) { drew = now; log("its first picture after ${(now - t) / 1000} s"); mark("picture") }
            // The ring stays until HarmonyOS' own boot animation is over, not only until its first picture: behind that animation it can take a minute more, and it looked as if it had stopped. If its end is never told, some seconds
            // after the home screen, or after three minutes, for a page of its recovery may be waiting for somebody
            if (drew != 0L && clear == 0L && (up != 0L && (s.clear || now - up > 25000) || now - drew > 180000)) { clear = now; log("HarmonyOS is seen after ${(now - t) / 1000} s${if (s.clear) "" else ", though its boot animation is not over"}") }
            if (up != 0L && now - counted > (if (now - up < 60000) 10000 else 60000)) { counted = now; log("pictures: ${Main.frames()} from HarmonyOS, ${Main.taken()} taken by Android") }
            if (clear != 0L && !off && dark == 0L && looks < 2 && now - clear > (if (looks == 0) 3500 else 15000)) look(++looks)
            // HarmonyOS darkens its screen by itself; then the panel's light goes too, and fingers are not heard until the power key
            val sleeps = clear != 0L && Main.asleep() != 0; if (!sleeps) dark = 0L else if (dark == 0L) dark = now; if ((dark != 0L && now - dark > 700) != off) { off = !off; if (off) { veil.black(); veil.alpha(1f); light.off(true); mark("asleep") } else { File(dir, "asleep").delete(); light.off(false); veil.alpha(0f) }; log("HarmonyOS' screen is ${if (off) "off" else "on"}") }
            if (off) Thread.sleep(60) else { val a = if (clear == 0L) 1f else (1 - (now - clear) / 600f).coerceIn(0f, 1f); val line = ((now - t) / 1000).let { x -> "%d:%02d".format(java.util.Locale.ROOT, x / 60, x % 60) } + if (step.isEmpty()) "" else "  ·  $step"
                // its own picture of the start can stay for minutes the first time: then it is said again how to get back, and that time goes on
                val late = a == 0f && !s.up && now - t > 40000; if (a > 0) veil.draw(title, keys, s.load?.part ?: -1f, line) else if (late && line != noted) { noted = line; veil.note(keys, line) }; veil.alpha(if (late) 1f else a); Thread.sleep(if (a > 0) 16 else 100) } }
        return null }

    /** Android comes back: HarmonyOS switches itself off as with its own power menu, and the ring stays over all of it until Android's home screen stands. */
    private fun leave(veil: Veil, text: String) { light.off(false); veil.alpha(1f); val off = Thread { try { val p = init; if (p != null && p.isAlive) { if (told?.isAlive != true) { val l = runtime("hilog.log", root.path, "/system/bin/hilog", "hilog", "-x"); if (!l.waitFor(3, TimeUnit.SECONDS)) l.destroyForcibly() }; if (Main.frames() > 0) { runtime("off.log", root.path, "/system/bin/reboot", "reboot", "shutdown"); p.waitFor(8, TimeUnit.SECONDS) } } } catch (e: Exception) { log("$e") }; quiet(); mark("ended") }.apply { start() }
        val t = SystemClock.elapsedRealtime(); while ((off.isAlive || !at("home")) && SystemClock.elapsedRealtime() - t < 200000) { veil.draw(text, "", -1f); Thread.sleep(16) }
        for (i in 10 downTo 0) { veil.alpha(i / 10f); Thread.sleep(30) } }
}
