package app.onemony

import android.os.IBinder
import android.os.Process
import android.view.SurfaceControl
import onemony.Glow
import java.io.File
import java.io.IOException

/** What only Android's framework has, for programs that takeover.sh starts as root. */
internal object Framework {
    private fun path(): String = System.getenv("SYSTEMSERVERCLASSPATH") ?: File("/data/system/environ/classpath").readLines().first { it.startsWith("export SYSTEMSERVERCLASSPATH ") }.substringAfterLast(' ')
    /** The framework's classes with the framework's right to its own libraries, which no other way of loading gives, and its library, from this Android's files. */
    fun load(): ClassLoader { val sdk = android.os.Build.VERSION.SDK_INT; val l = Class.forName("com.android.internal.os.ZygoteInit").declaredMethods.first { it.name == "createPathClassLoader" }.apply { isAccessible = true }.let { m -> m.invoke(null, *m.parameterTypes.map<Class<*>, Any> { if (it == String::class.java) path() else sdk }.toTypedArray()) } as ClassLoader; Thread.currentThread().contextClassLoader = l
        Runtime::class.java.getDeclaredMethod("loadLibrary0", ClassLoader::class.java, Class::class.java, String::class.java).apply { isAccessible = true }.invoke(Runtime.getRuntime(), l, Class.forName("com.android.server.SystemServer", false, l), "android_servers"); return l }
}

/**
 * The panel's light without Android's framework, as the framework itself does it (AOSP 12 to 17, LocalDisplayAdapter.BacklightAdapter): through the compositor, else through the driver for lamps, else through the kernel's
 * files. Those come last: on a Galaxy S25 Ultra the kernel refuses them (ENXIO). A program of its own, because it needs the framework's library, and HarmonyOS must not end with it if that goes wrong.
 * It reads numbers from its input, HarmonyOS' own (Glow.kt), 0 for a screen that is off, and ends with it.
 */
object Light {
    private fun said(t: String) { println("${java.time.LocalTime.now().withNano(0)} $t"); System.out.flush() }
    private fun why(e: Throwable): String = "${e.cause ?: e}".take(200)

    private fun compositor(l: ClassLoader): ((Float) -> Boolean)? { val c = SurfaceControl::class.java
        val token = try { val d = Class.forName("com.android.server.display.DisplayControl", true, l); val ids = d.getMethod("getPhysicalDisplayIds").invoke(null) as LongArray; d.getMethod("getPhysicalDisplayToken", Long::class.java).invoke(null, ids.first()) } catch (_: ClassNotFoundException) { c.getMethod("getInternalDisplayToken").invoke(null) } as? IBinder ?: throw IOException("there is no panel") // before Android 14
        if (c.getMethod("getDisplayBrightnessSupport", IBinder::class.java).invoke(null, token) != true) return null
        val set = c.getMethod("setDisplayBrightness", IBinder::class.java, Float::class.java); return { set.invoke(null, token, it) == true } }

    private fun lamp(l: ClassLoader): ((Float) -> Boolean)? { val n = "android.hardware.light"; val b = Class.forName("android.os.ServiceManager").getMethod("checkService", String::class.java).invoke(null, "$n.ILights/default") as? IBinder ?: return null
        val face = Class.forName("$n.ILights", true, l); val o = Class.forName("$n.ILights\$Stub", true, l).getMethod("asInterface", IBinder::class.java).invoke(null, b); val state = Class.forName("$n.HwLightState", true, l)
        val all = face.getMethod("getLights").invoke(o) as Array<*>; val one = all.firstOrNull { it!!.javaClass.getField("type").getByte(it) == 0.toByte() } ?: return null; val id = one.javaClass.getField("id").getInt(one); val set = face.getMethod("setLightState", Int::class.java, state) // type 0: the panel's
        return { x -> val v = (x * 255 + .5f).toInt().coerceIn(0, 255); val s = state.getConstructor().newInstance(); state.getField("color").setInt(s, 0xff shl 24 or (v shl 16) or (v shl 8) or v); set.invoke(o, id, s); true } }

    private fun files(dir: File): ((Float) -> Boolean)? { val f = Store.read(File(dir, "backlight")).lines().mapNotNull { x -> val p = File(x.substringBefore(' ')); Store.read(File(p.parentFile ?: return@mapNotNull null, "max_brightness")).trim().toIntOrNull()?.let { p to it } }; if (f.isEmpty()) return null
        return { x -> var well = false; for ((p, most) in f) try { p.writeText("${(x * most).toInt()}"); well = true } catch (e: IOException) { if (f.size == 1) throw e }; well } }

    @JvmStatic fun main(a: Array<String>) { try { if (Process.myUid() != 0) throw SecurityException("this is for takeover.sh, as root"); val dir = File(a[0]); val reach = if (Store.read(File(dir, "maker")).trim() == "samsung") Store.read(File(dir, "reach")).trim().toFloatOrNull() ?: 0f else 0f
            val l = try { Framework.load() } catch (e: Throwable) { said("the framework's classes are not to be had: ${why(e)}"); null }; val ways = ArrayList<Pair<String, (Float) -> Boolean>>()
            for ((n, w) in listOf<Pair<String, () -> ((Float) -> Boolean)?>>("Android's compositor" to { l?.let { compositor(it) } }, "the driver for lamps" to { l?.let { lamp(it) } }, "the kernel's files" to { files(dir) })) try { val f = w(); if (f != null) ways.add(n to f) else said("not through $n") } catch (e: Throwable) { said("not through $n: ${why(e)}") }
            said("ready: ${ways.joinToString { it.first }.ifEmpty { "no way to the panel's light" }}; the panel reaches ${if (reach == 0f) "what is not known" else "$reach times its ordinary brightness"}"); var told = 0; var way = 0
            while (true) { var x = readlnOrNull() ?: break; while (System.`in`.available() > 0) x = readlnOrNull() ?: break; val v = x.trim().toIntOrNull() ?: continue; val y = if (v <= 0) 0f else Glow.panel(v, reach) // they come in many small steps: only the last counts
                while (way < ways.size) { val (n, f) = ways[way]; val e = try { if (f(y)) null else "it says no" } catch (e: Throwable) { why(e) }; if (e == null) { if (told++ < 6) said("$v: ${"%.4f".format(java.util.Locale.ROOT, y)} through $n"); break }; said("$n refuses $v: $e"); way++; told = 0 } }
        } catch (e: Throwable) { println(e.stackTraceToString()) }; System.out.flush(); Runtime.getRuntime().halt(0) }

    /** Host's end of it. */
    internal class Way(private val dir: File, private val log: (String) -> Unit) { private var last = 0; private var dark = false
        private val p = try { ProcessBuilder("/system/bin/app_process64", "/system/bin", Light::class.java.name, dir.path).redirectErrorStream(true).redirectOutput(File(dir, "light.log")).start() } catch (e: IOException) { log("nobody sets the panel's light: $e"); null }
        private val out = p?.outputStream
        @Synchronized private fun tell(v: Int) { try { out?.write("$v\n".toByteArray()); out?.flush() } catch (_: IOException) {} } // it has ended: its log says why
        /** Follows HarmonyOS from now on. 0 comes when its screen goes off, and that is told apart from it. */
        fun follow() { if (p != null) Thread { while (true) { val v = Main.brightness(); if (v > 0 && v != last) { last = v; if (!dark) tell(v) }; Thread.sleep(16) } }.apply { isDaemon = true; name = "light" }.start() }
        fun off(on: Boolean) { dark = on; if (on) tell(0) else if (last > 0) tell(last) } }
}
