package moe.n4tsu.ash.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import moe.n4tsu.ash.*
import moe.n4tsu.ash.R
import droidmony.*
import droidmony.Settings
import kotlinx.coroutines.*

/** The second tab: what belongs to Droidmony and not to one container. */
@Composable fun SettingsPage(open: (String) -> Unit) { val c = LocalContext.current; val l = LocalLive.current; var s by remember { mutableStateOf(Store.app(c)) }; val home = androidx.activity.compose.LocalActivity.current as? Home; val g = rememberLeave(); val v = remember { c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "" }
    val sizes by produceState(emptyMap<String, Long>(), l.devices.map { it.id }) { val m = LinkedHashMap<String, Long>(); for (d in l.devices) { m[d.id] = withContext(Dispatchers.IO) { Installer.size(c, Store.folder(c, d.id)) }; value = LinkedHashMap(m) } }
    // Android answers at once, without having asked, when it was refused before: then only its settings can change it
    var asked by remember { mutableLongStateOf(0L) }; val front = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { if (!Front.on(c)) { if (android.os.SystemClock.uptimeMillis() - asked < 400) Front.settings(c) else Front.off(c) } }
    var deep by remember { mutableStateOf(false) }; val said = remember { Takeover.said(c) }; if (deep) Sure(t(R.string.deep_title), t(R.string.deep_what), t(R.string.deep_switch_on), close = { deep = false }) { Store.app(c, Settings.DEEP, "1"); s = Store.app(c) }
    val own = remember { Limits.maker(c) }; val yes = allowed(true); val no = allowed(false)
    Page(t(R.string.settings), null, large = true) { p -> Column(p) {
        Surface(Modifier.fillMaxWidth(), RoundedCornerShape(36.dp), MaterialTheme.colorScheme.primaryContainer) { Box(Modifier.padding(24.dp)) { Head("Droidmony", t(R.string.version_settings, v), { Logo(64.dp) }) } }
        val scope = rememberCoroutineScope(); val new = l.updates.firstOrNull(); Group(t(R.string.update_droidmony)) {
            tap(R.drawable.ic_download, if (new != null) l.t(R.string.droidmony_is_available, new.version) else l.t(R.string.check_for_updates), if (new != null) l.t(R.string.see_what_is_new) else when (l.asked) { Live.Asked.NOT -> null; Live.Asked.BUSY -> l.t(R.string.asking_github); Live.Asked.DONE -> l.t(R.string.this_is_the_newest_version); Live.Asked.FAILED -> l.t(R.string.github_could_not_be_reached) }, enabled = l.asked != Live.Asked.BUSY, end = if (l.asked == Live.Asked.BUSY) ({ Busy() }) else null) { if (new != null) l.news = true else scope.launch { l.check(true) } }
            switch(R.drawable.ic_refresh, l.t(R.string.check_when_the_app_starts), null, s.on(Settings.CHECK)) { Store.app(c, Settings.CHECK, if (it) "1" else "0"); s = Store.app(c) } }
        Group(t(R.string.start)) { switch(R.drawable.ic_play_arrow, t(R.string.start_the_last_container_with), null, s.on(Settings.AUTOSTART)) { Store.app(c, Settings.AUTOSTART, if (it) "1" else "0"); s = Store.app(c) }
            switch(R.drawable.ic_home, l.t(R.string.harmonyos_as_home_screen), l.t(R.string.starts_with_the_phone), g.front) { if (it) { asked = android.os.SystemClock.uptimeMillis(); front.launch(Front.ask(c)) } else Front.off(c) }
            if (g.front) tap(R.drawable.ic_phone_android, l.t(R.string.androids_home_screen), l.t(R.string.the_home_key_leads_back)) { Front.android(c) }
            switch(R.drawable.ic_phone_android, l.t(R.string.deep_title), l.t(R.string.deep_needs), s.on(Settings.DEEP)) { if (it) deep = true else { Store.app(c, Settings.DEEP, "0"); s = Store.app(c) } }
            if (said.isNotEmpty() && s.on(Settings.DEEP)) info(R.drawable.ic_info, l.t(R.string.deep_last), said) }
        Group(t(R.string.menu_over_harmonyos), t(R.string.if_three_fingers_already_do_settings)) {
            choice(R.drawable.ic_menu, t(R.string.open_it_with), listOf("swipe" to l.t(R.string.n_3_fingers), "button" to l.t(R.string.button), "both" to l.t(R.string.both)), s[Settings.MENU]) { Store.app(c, Settings.MENU, it); s = Store.app(c) } }
        Group(t(R.string.storage)) { for (d in l.devices) info(if (d.pc) R.drawable.ic_laptop_mac else R.drawable.ic_phone_android, d.name, sizes[d.id]?.let { Meter.size(it) } ?: "…"); info(R.drawable.ic_storage, l.t(R.string.free_in_android), Meter.size(l.free)) }
        Group(t(R.string.androids_permissions), t(R.string.location_is_only_for_the)) {
            tap(R.drawable.ic_battery_full, l.t(R.string.battery_limit), if (g.battery) l.t(R.string.no_limit) else l.t(R.string.limited_harmonyos_can_stop_with)) { Limits.openBattery(c) }
            if (own != null) maker(l) { Limits.openMaker(c) }
            tap(R.drawable.ic_account_tree, l.t(R.string.limit_on_processes), if (g.processes) l.t(R.string.no_limit) else l.t(R.string.limited_harmonyos_can_end_halfway)) { open("processes") }
            tap(R.drawable.ic_notifications, l.t(R.string.notifications), if (g.note) yes else no) { if (g.note) Limits.details(c) else askNotes(home) }; tap(R.drawable.ic_camera, l.t(R.string.camera_and_microphone), if (g.media) yes else no) { if (g.media) Limits.details(c) else askMedia(home) }
            tap(R.drawable.ic_wifi, l.t(R.string.name_of_the_wi_fi), if (g.wifi) yes else no) { if (g.wifi) Limits.details(c) else askWifi(home) }; tap(R.drawable.ic_settings, l.t(R.string.all_in_androids_settings)) { Limits.details(c) } }
        Group(t(R.string.about_droidmony), t(R.string.runs_harmonyos_own_programs_as)) {
            tap(R.drawable.ic_license, l.t(R.string.licenses), "AGPL-3.0") { open("licenses") }
            tap(R.drawable.ic_restart_alt, l.t(R.string.go_through_the_setup_again)) { open("setup") } }
    } } }
