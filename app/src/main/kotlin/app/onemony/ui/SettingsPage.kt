package app.onemony.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.onemony.*
import app.onemony.R
import onemony.*
import onemony.Settings
import kotlinx.coroutines.*

/** What belongs to Onemony and not to one HarmonyOS. */
@Composable fun SettingsPage(back: () -> Unit, open: (String) -> Unit) { val c = LocalContext.current; val l = LocalLive.current; var s by remember { mutableStateOf(Store.app(c)) };  val v = remember { c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "" }
    val sizes by produceState(emptyMap<String, Long>(), l.devices.map { it.id }) { val m = LinkedHashMap<String, Long>(); for (d in l.devices) { m[d.id] = withContext(Dispatchers.IO) { Installer.size(c, Store.folder(c, d.id)) }; value = LinkedHashMap(m) } }
    // Android answers at once, without having asked, when it was refused before: then only its settings can change it
    var asked by remember { mutableLongStateOf(0L) }; val front = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { if (!Front.on(c)) { if (android.os.SystemClock.uptimeMillis() - asked < 400) Front.settings(c) else Front.off(c) } }
    var held by remember { mutableStateOf(Front.on(c)) }; LaunchedEffect(Unit) { while (true) { delay(1000); held = Front.on(c) } }
    val fit = rememberFit(); var shell by remember { mutableStateOf(false) }; if (shell) ShellSheet { shell = false }; val scope = rememberCoroutineScope(); val said = remember { Takeover.said(c) }
    Page(t(R.string.settings), back, large = true) { p -> Column(p) {
        Surface(Modifier.fillMaxWidth(), RoundedCornerShape(24.dp), MaterialTheme.colorScheme.surfaceBright) { Box(Modifier.padding(20.dp)) { Head("Onemony", t(R.string.version_settings, v), { Logo(56.dp) }) } }
        Group(t(R.string.root), t(R.string.root_why)) {
            tap(R.drawable.ic_key, if (fit.asking) l.t(R.string.asking) else when (fit.root) { null -> l.t(R.string.not_asked_yet); true -> l.t(R.string.allowed); false -> l.t(R.string.not_given) }, l.t(if (fit.root == null) R.string.tap_to_check else R.string.ask_for_root_again), enabled = !fit.asking) { scope.launch { l.ask() } }
            tap(R.drawable.ic_terminal, l.t(R.string.start_from_a_root_shell)) { shell = true }
            if (said.isNotEmpty()) info(R.drawable.ic_info, l.t(R.string.deep_last), said) }
        val new = l.updates.firstOrNull(); Group(t(R.string.update_onemony)) {
            tap(R.drawable.ic_download, if (new != null) l.t(R.string.onemony_is_available, new.version) else l.t(R.string.check_for_updates), if (new != null) l.t(R.string.see_what_is_new) else when (l.asked) { Live.Asked.NOT -> null; Live.Asked.BUSY -> l.t(R.string.asking_github); Live.Asked.DONE -> l.t(R.string.this_is_the_newest_version); Live.Asked.FAILED -> l.t(R.string.github_could_not_be_reached) }, enabled = l.asked != Live.Asked.BUSY, end = if (l.asked == Live.Asked.BUSY) ({ Busy() }) else null) { if (new != null) l.news = true else scope.launch { l.check(true) } }
            switch(R.drawable.ic_refresh, l.t(R.string.check_when_the_app_starts), null, s.on(Settings.CHECK)) { Store.app(c, Settings.CHECK, if (it) "1" else "0"); s = Store.app(c) } }
        Group(t(R.string.start), t(R.string.once_after_each_restart)) {
            switch(R.drawable.ic_home, l.t(R.string.harmonyos_as_home_screen), l.t(R.string.starts_with_the_phone), held) { if (it) { asked = android.os.SystemClock.uptimeMillis(); front.launch(Front.ask(c)) } else Front.off(c) }
            if (held) tap(R.drawable.ic_phone_android, l.t(R.string.androids_home_screen), l.t(R.string.the_home_key_leads_back)) { Front.android(c) } }
        Group(t(R.string.storage)) { for (d in l.devices) info(if (d.pc) R.drawable.ic_laptop_mac else R.drawable.ic_phone_android, d.name, sizes[d.id]?.let { Meter.size(it) } ?: "…"); info(R.drawable.ic_storage, l.t(R.string.free_in_android), Meter.size(l.free)) }
        Group(t(R.string.about_onemony), t(R.string.runs_harmonyos_own_programs_as)) {
            tap(R.drawable.ic_license, l.t(R.string.licenses_and_thanks), l.t(R.string.based_on_droidmony)) { open("licenses") }
            tap(R.drawable.ic_restart_alt, l.t(R.string.go_through_the_setup_again)) { open("setup") } }
    } } }
