package moe.n4tsu.ash

import android.app.role.RoleManager
import android.content.*
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings.Global
import androidx.activity.ComponentActivity
import droidmony.*
import droidmony.Settings
import kotlinx.coroutines.*
import kotlinx.coroutines.Job

/** Droidmony in the place of Android's home screen: what Android opens after it has started, and at the Home key. It shows nothing itself but leads to HarmonyOS or, when that does not run, to Droidmony's pages. Switched off in the manifest until the user wants it, so that Android does not offer it. */
class Front : ComponentActivity() {
    private var look: Job? = null
    override fun onCreate(saved: Bundle?) { super.onCreate(saved); onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) { override fun handleOnBackPressed() {} }) } // there is nothing behind a home screen
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i) }
    /** Also when what lay over it has ended: HarmonyOS was switched off, or the pages were left. */
    override fun onResume() { super.onResume(); look?.cancel(); look = MainScope().launch { val (way, id) = withContext(Dispatchers.IO) { where() }; val live = Home.live(this@Front)
        when (way) { Way.START -> { Home.started = true; live.start(id) }; Way.SHOW -> live.show(id); Way.PAGES -> startActivity(Intent(this@Front, Home::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } } }
    override fun onPause() { look?.cancel(); super.onPause() }

    private fun where(): Pair<Way, String> {
        val app = Store.app(this); val running = Store.running(); val last = Store.last(this); val id = if (last in running) last else running.keys.firstOrNull { Fleet.valid(it) } ?: last
        val boot = Global.getInt(contentResolver, Global.BOOT_COUNT, 0)
        val way = Way.of(app.on(Settings.SETUP) && Store.installed(this, id), id in running && Store.screen(this), Store.state(this, id).stage, boot, app[Settings.BEGUN].toIntOrNull())
        if (way == Way.START) Store.app(this, Settings.BEGUN, "$boot") // before it is tried: one that takes the phone down is not tried again by itself
        return way to id
    }

    companion object {
        private fun me(c: Context) = ComponentName(c, Front::class.java)
        private fun offer(c: Context, yes: Boolean) = c.packageManager.setComponentEnabledSetting(me(c), if (yes) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        private fun roles(c: Context) = c.getSystemService(RoleManager::class.java)
        private val home get() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)

        /** Droidmony has the place now. */
        fun on(c: Context) = c.packageManager.getComponentEnabledSetting(me(c)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED && roles(c).isRoleHeld(RoleManager.ROLE_HOME)
        /** Android's own question whether Droidmony may have it; to be started for a result, without which Android does not know who asks. The home screen of before is remembered. */
        fun ask(c: Context): Intent { c.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.let { if (it.packageName != c.packageName && it.packageName != "android") Store.app(c, Settings.ANDROID, ComponentName(it.packageName, it.name).flattenToString()) }
            offer(c, true); return roles(c).createRequestRoleIntent(RoleManager.ROLE_HOME) }
        /** Gives the place back: Android takes its own home screen again, or asks if there are several. Also after a no, so that Droidmony does not stay in Android's list. */
        fun off(c: Context) = offer(c, false)
        /** Where the user chooses the home screen in Android's settings. */
        fun settings(c: Context) = try { c.startActivity(Intent(android.provider.Settings.ACTION_HOME_SETTINGS)) } catch (_: ActivityNotFoundException) { }
        /** Android's own home screen for a while, with HarmonyOS going on: the one from before, else any other that is no makeshift (those have a priority below 0). The Home key leads back. */
        fun android(c: Context) {
            val old = ComponentName.unflattenFromString(Store.app(c)[Settings.ANDROID]); val all = c.packageManager.queryIntentActivities(home, 0).filter { it.activityInfo.packageName != c.packageName && it.priority >= 0 }.map { ComponentName(it.activityInfo.packageName, it.activityInfo.name) }
            for (n in listOfNotNull(old) + all) try { c.startActivity(home.setComponent(n).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return } catch (_: ActivityNotFoundException) { } catch (_: SecurityException) { }
            settings(c)
        }
    }
}
