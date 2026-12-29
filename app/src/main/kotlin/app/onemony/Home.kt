package app.onemony

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import app.onemony.ui.*
import onemony.Settings
import kotlinx.coroutines.*

/** Onemony's own pages. They have a process of their own, so that neither side can take the other down. */
class Home : ComponentActivity() {
    private lateinit var live: Live
    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved); enableEdgeToEdge(); live = live(this); Installer.ready(this); Installer.tidy(this); page(intent)
        if (saved == null) lifecycleStart()
        setContent { Theme { CompositionLocalProvider(LocalLive provides live) { androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.surfaceContainer) { Pages() } } } }
    }
    override fun onNewIntent(i: android.content.Intent) { super.onNewIntent(i); page(i) }
    /** From the notification: to the work that goes on. */
    private var wanted by mutableStateOf<String?>(null); private fun page(i: android.content.Intent) { if (i.getStringExtra("page") == "jobs") { i.removeExtra("page"); wanted = Installer.jobs.firstOrNull { it.big }?.let { "job/${it.number}" } }; if (i.getStringExtra("page") == "update") { i.removeExtra("page"); if (live.updates.isNotEmpty()) live.news = true else MainScope().launch { live.check(true) } }; i.getStringExtra("route")?.takeIf { Regex("device/[a-z0-9-]+(/[a-z]+)?").matches(it) }?.let { i.removeExtra("route"); wanted = it } }
    private var front by mutableStateOf(false)
    override fun onStart() { super.onStart(); front = true }
    override fun onStop() { super.onStop(); front = false }

    /** Once for each start of the app. */
    private fun lifecycleStart() { if (started) return; started = true; if (Store.app(this).on(Settings.CHECK)) MainScope().launch { live.check(false) } }

    @Composable private fun Pages() {
        LaunchedEffect(front) { if (front) live.watch() }
        // a route per page: "", "app", "device/ID", "device/ID/logs" ...
        val stack = rememberSaveable(saver = listSaver({ it.toList() }, { mutableStateListOf(*it.toTypedArray()) })) { mutableStateListOf(if (Store.app(this).on(Settings.SETUP)) "" else "setup") }; val hold = rememberSaveableStateHolder()
        val back = { if (stack.size > 1) { hold.removeState(stack.last()); stack.removeAt(stack.size - 1) } }; val open = { r: String -> if (stack.last() != r) stack.add(r) }
        LaunchedEffect(wanted) { wanted?.let { w -> wanted = null; while (stack.size > 1) stack.removeAt(stack.size - 1); val p = w.split('/'); if (p[0] == "device" && p.size > 2) open("device/${p[1]}"); open(w) } }
        if (live.news && stack[0] != "setup") UpdateDialog(live.updates) { live.news = false; Updates.quiet(this) }
        var pulled by remember { mutableFloatStateOf(0f) }
        PredictiveBackHandler(stack.size > 1) { p -> try { p.collect { pulled = it.progress }; back() } finally { pulled = 0f } }
        val m = MaterialTheme.motionScheme; val space = m.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>(); val fade = m.defaultEffectsSpec<Float>()
        AnimatedContent(stack.toList(), transitionSpec = { val s = if (targetState.size >= initialState.size) 1 else -1; (slideInHorizontally(space) { s * it / 4 } + fadeIn(fade)) togetherWith (slideOutHorizontally(space) { -s * it / 4 } + fadeOut(fade)) }, contentKey = { it.last() }, label = "page") { st ->
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.graphicsLayerPulled { pulled }) { hold.SaveableStateProvider(st.last()) { val w = st.last().split('/'); val id = w.getOrElse(1) { "" }
                val d = live.device(id)
                when { w[0] == "" -> StartPage(open); w[0] == "app" -> SettingsPage(back, open); w[0] == "licenses" -> LicensesPage(back, open); w[0] == "license" -> LicensePage(id, back)
                    w[0] == "setup" -> { val first = stack.first() == "setup"; val done = { Store.app(this@Home, Settings.SETUP, "1"); if (first) stack[0] = "" else back() }; SetupPage(first, done, if (live.known && live.devices.isEmpty() && Installer.jobs.isEmpty()) ({ done(); open("new") }) else null) }
                    w[0] == "new" -> CreatePage(live.device(id), back) { j -> back(); open("job/${j.number}") }
                    w[0] == "job" -> { val j = Installer.jobs.firstOrNull { "${it.number}" == id }; if (j == null) LaunchedEffect(Unit) { if (stack.last() == st.last()) back() } else JobPage(j, back) { r -> back(); open(r) } }
                    d == null -> LaunchedEffect(live.devices) { if (live.devices.isNotEmpty() && stack.last() == st.last()) { while (stack.size > 1) stack.removeAt(stack.size - 1) } }
                    else -> when (w.getOrNull(2)) { null -> DevicePage(d, back, open); "net" -> NetPage(d, back); "account" -> AccountPage(d, back); "apps" -> AppsPage(d, back); "logs" -> LogsPage(d, back); "files" -> FilesPage(d, back); "about" -> w.getOrNull(3)?.toIntOrNull()?.let { UpgradePage(d, it, back) } ?: AboutPage(d, back) { open("device/$id/about/$it") }; "system" -> SystemPage(d, back) { open("device/$id/$it") }; "para" -> ParametersPage(d, back) } } } }
        }
    }

    /** What HarmonyOS needs Android's leave for, asked for by the page where it is switched on. */
    fun ask(vararg p: String) { val n = p.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }; if (n.isNotEmpty()) { asked = android.os.SystemClock.uptimeMillis(); requestPermissions(n.toTypedArray(), 1) } }
    private var asked = 0L
    /** Refused twice, Android asks no more and answers at once: then only its settings can change it. */
    override fun onRequestPermissionsResult(code: Int, p: Array<String>, r: IntArray) { super.onRequestPermissionsResult(code, p, r); if (p.isNotEmpty() && r.all { it != PackageManager.PERMISSION_GRANTED } && p.none { shouldShowRequestPermissionRationale(it) } && android.os.SystemClock.uptimeMillis() - asked < 400) Limits.details(this) }
    companion object { private var shared: Live? = null; fun live(c: android.content.Context) = shared ?: Live(c.applicationContext).also { shared = it }; internal var started = false }
}
