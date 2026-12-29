package moe.n4tsu.ash

import android.app.KeyguardManager
import android.content.Context
import android.provider.Settings.Global
import droidmony.Settings
import java.io.File
import java.io.IOException

/**
 * HarmonyOS in the place of Android's whole surface: the app's part of it. Main.java prepares a container as for a start in a window; then this writes down what the screen is like and calls root, which ends Android's framework and this app with it (assets/takeover.sh, native/guard.cc, Host.kt; docs/root.md).
 * Without a root manager the same can be entered in any root shell.
 */
object Takeover {
    private fun folder(c: Context) = File(c.filesDir, "takeover")
    /** The user wants every start this way. */
    fun wanted(c: Context) = Store.app(c).on(Settings.DEEP)
    /** Which start of the phone this is. Not Android's count of them: that also goes up when its framework comes back from HarmonyOS, and the way back would lead round in a circle. */
    fun boot(c: Context): Int = try { File("/proc/sys/kernel/random/boot_id").readText().trim().hashCode() } catch (e: IOException) { Global.getInt(c.contentResolver, Global.BOOT_COUNT, 0) }
    /** Phones started this way once already in this start of the phone: not again by itself. */
    fun begun(c: Context) = Store.app(c)[Settings.BEGUN].toIntOrNull() == boot(c)
    /** What came of the last time, as takeover.sh says it: "back", "refused" or "restarted", and why. */
    fun said(c: Context): String = Store.read(File(folder(c), "said")).trim().substringAfter(' ', "")

    /** For a root shell. The script comes out of the installed package, which only Android can write to, into a folder that is root's. */
    fun command(c: Context) = "umask 077; mkdir -p /data/local/droidmony && unzip -p '${c.applicationInfo.sourceDir}' assets/takeover.sh > /data/local/droidmony/takeover.sh && sh /data/local/droidmony/takeover.sh start"

    /** Everything is prepared. It does not come back from here when it succeeds. `shell`: takeover.sh was started by the user in a root shell and waits for the plan. */
    @JvmStatic fun go(m: Main, id: String, w: Int, h: Int, shell: Boolean): Refusal { val say = Store.say(m); val d = m.display; val secure = m.getSystemService(KeyguardManager::class.java).isDeviceSecure
        Store.app(m, Settings.BEGUN, "${boot(m)}") // before it is tried: one that takes the phone down is not tried again by itself
        Store.write(File(folder(m), "plan"), "at=${System.currentTimeMillis() / 1000}\nid=$id\nwidth=$w\nheight=$h\nhz=${Math.round(d?.mode?.refreshRate ?: 60f)}\ndpi=${m.resources.displayMetrics.densityDpi}\nturn=${d?.rotation ?: 0}\nsecure=${if (secure) 1 else 0}\n" +
            "text.starting=${say(R.string.deep_starting)}\ntext.keys=${say(R.string.deep_keys)}\ntext.again=${say(R.string.deep_again)}\ntext.leaving=${say(R.string.deep_leaving)}\n")
        val title = say(R.string.deep_refused); val none = Refusal(title, say(R.string.deep_no_root), say(R.string.deep_root_shell), command(m), true)
        if (shell) { Thread.sleep(60000); return Refusal(title, say(R.string.deep_untouched), null, null, true) }
        val p = try { ProcessBuilder("su", "-c", command(m)).redirectErrorStream(true).start() } catch (e: IOException) { return none }
        val out = p.inputStream.bufferedReader().use { it.readText() }.trim(); val code = p.waitFor(); android.util.Log.i("msh", "takeover: $code $out")
        if (code == 0) { Thread.sleep(30000); return Refusal(title, say(R.string.deep_untouched), null, out, true) }
        val why = out.lines().lastOrNull { "refused: " in it || "called off" in it } ?: return if (code == 3 || code == 4) Refusal(title, say(R.string.deep_untouched), say(R.string.cause), out.takeLast(600), true) else none
        return Refusal(title, say(R.string.deep_untouched), if (secure) say(R.string.deep_lock) else why.substringAfter(": "), out.takeLast(600), true) }
}
