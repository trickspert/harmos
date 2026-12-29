package app.onemony.ui

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.onemony.*
import app.onemony.R
import app.onemony.Job
import onemony.*
import onemony.State
import kotlinx.coroutines.*

@Composable fun DevicePage(d: Device, back: () -> Unit, go: (String) -> Unit) {
    val open = { x: String -> go("device/${d.id}/$x") }
    val l = LocalLive.current; val c = LocalContext.current; val power = rememberPower(); val g = l.stage(d.id)
    val version by produceState("", d.id, d.conf) { value = withContext(Dispatchers.IO) { Store.version(c, d) } }
    val due by produceState(false, d.id, g) { value = withContext(Dispatchers.IO) { Installer.due(c, d) } }
    var menu by remember { mutableStateOf(false) }; var name by remember { mutableStateOf(false) }; var gone by remember { mutableStateOf(false) }; val users = Fleet.users(d.id, l.devices)
    if (name) Ask(t(R.string.name), d.name, check = { if (it.isBlank() || it.length > 40) l.t(R.string.n_1_to_40_characters) else null }, close = { name = false }) { name = false; l.set(d.id, Settings.NAME, it) }
    if (gone) Sure(t(R.string.delete, d.name), t(R.string.all_its_apps_data_and), t(R.string.delete_device), true, { gone = false }) { Installer.remove(c, d, l.say); back() }
    Page(d.name, back, listOfNotNull(d.conf[Fleet.MODEL].takeIf { it.isNotEmpty() && it != d.name }, ("HarmonyOS " + version).trim()).joinToString(" · "), actions = {
        IconButton({ menu = true }, shapes = IconButtonDefaults.shapes()) { Sign(R.drawable.ic_more_vert, t(R.string.more)) }
        DropdownMenu(menu, { menu = false }, shape = MaterialTheme.shapes.large) {
            DropdownMenuItem({ Text(t(R.string.rename)) }, { menu = false; name = true }, leadingIcon = { Sign(R.drawable.ic_edit) })
            DropdownMenuItem({ Text(t(R.string.duplicate)) }, { menu = false; go("new/${d.id}") }, leadingIcon = { Sign(R.drawable.ic_content_copy) })
            DropdownMenuItem({ Text(t(R.string.delete_device)) }, { menu = false; gone = true }, leadingIcon = { Sign(R.drawable.ic_delete) }, enabled = users.isEmpty() && g == Stage.OFF) }
    }) { p -> Column(p) {
        Surface(Modifier.fillMaxWidth(), RoundedCornerShape(24.dp), MaterialTheme.colorScheme.surfaceBright) { Column(Modifier.padding(20.dp), Arrangement.spacedBy(20.dp)) {
            Head(if (g == Stage.OFF) ("HarmonyOS " + version).trim() else l.t(g.text), if (d.base == null) t(R.string.has_its_own_system_files) else t(R.string.shares_the_system_of, l.device(d.base!!)?.name), { Face(d.pc, g != Stage.OFF, 56.dp) })
            if (g != Stage.OFF) PowerButtons(d, power) } }
        for (j in Installer.jobs.filter { it.device == d.id && !(it.big && it.done) }) key(j.number) { JobCard(j) { go("job/${j.number}") } }
        val sim = d.conf["sim.0.type"]; val apps by produceState(0, Installer.jobs.count { it.done }) { value = withContext(Dispatchers.IO) { Installer.apps(c, d.id).size } }; val said = remember { Takeover.said(c) }
        Group(note = if (said.isEmpty()) null else t(R.string.last_time, said)) {
            page(R.drawable.ic_wifi, t(R.string.network), if (d.conf[Settings.NET] == "auto" && sim.isEmpty()) t(R.string.as_androids) else listOfNotNull(modeName(d.conf[Settings.NET]).takeIf { d.conf[Settings.NET] != "auto" }, Link.kinds.firstOrNull { it.first == sim }?.second).joinToString(" · ")) { open("net") }
            page(R.drawable.ic_apps, t(R.string.apps), if (apps > 0) l.say.count(R.plurals.apps_wait, apps) else t(R.string.install_hap)) { open("apps") }
            page(R.drawable.ic_badge, "HUAWEI ID", t(R.string.without_a_chinese_number)) { open("account") }
            page(R.drawable.ic_description, t(R.string.logs), "hilog · kernel · init · runtime") { open("logs") }
            page(R.drawable.ic_folder, t(R.string.files), t(R.string.look_and_edit)) { open("files") }
            page(R.drawable.ic_tune, t(R.string.system_device), d.conf["device.name"].ifEmpty { t(R.string.identity_display) }) { open("system") }
            page(R.drawable.ic_info, t(R.string.about_this_container), if (due) t(R.string.upgraded_at_the_next_start) else t(R.string.origin_versions_upgrades)) { open("about") }
        }
        Storage(d)
    } }
}
@Composable private fun Storage(d: Device) { val c = LocalContext.current; val l = LocalLive.current; var n by remember { mutableStateOf<Pair<Long, Long>?>(null) }; LaunchedEffect(d.id) { n = withContext(Dispatchers.IO) { val r = Store.folder(c, d.id); Installer.size(c, r) to Installer.size(c, java.io.File(r, "root/data")) } }
    Group(t(R.string.storage)) { info(R.drawable.ic_storage, t(R.string.in_all), n?.let { Meter.size(it.first) } ?: "…"); info(R.drawable.ic_apps, t(R.string.apps_and_data), n?.let { Meter.size(it.second) } ?: "…"); info(R.drawable.ic_save, t(R.string.free_in_android), Meter.size(l.free)) } }

@Composable fun modeName(m: String) = when (m) { "wifi" -> "Wi-Fi"; "mobile" -> t(R.string.mobile); "cable" -> t(R.string.cable); "off" -> t(R.string.offline); else -> t(R.string.as_android) }
