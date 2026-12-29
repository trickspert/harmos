package app.onemony.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.onemony.*
import app.onemony.R
import onemony.*
import kotlinx.coroutines.*

/** Packages for HarmonyOS: they wait here and are installed when it runs the next time (Host.kt). */
@Composable fun AppsPage(d: Device, back: () -> Unit) { val l = LocalLive.current; val c = LocalContext.current; val scope = rememberCoroutineScope(); val jobs = Installer.jobs.filter { it.device == d.id && !it.done }; var again by remember { mutableIntStateOf(0) }
    val wait by produceState(emptyList<Installer.Waiting>(), again, Installer.jobs.count { it.done }) { value = withContext(Dispatchers.IO) { Installer.apps(c, d.id) } }; val last by produceState(emptyList<String>()) { value = withContext(Dispatchers.IO) { Installer.installed(c, d.id) } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { if (it.isNotEmpty()) Installer.hap(c, d.id, it, l.say) }
    Page(t(R.string.apps), back, d.name, fab = { ExtendedFloatingActionButton({ Text(t(R.string.choose_hap_apps)) }, { Sign(R.drawable.ic_upload_file, t(R.string.choose_hap_apps)) }, { pick.launch(arrayOf("*/*")) }) }) { p -> Column(p) {
        for (j in jobs) key(j.number) { JobCard(j) }
        Group(t(R.string.gifts), t(R.string.gifts_text)) { for (g in Installer.Gift.entries) { val here = wait.any { it.name == g.title }; val busy = jobs.any { it.title == g.title && it.running }
            row { s -> SegmentedListItem(s, colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright), leadingContent = { Sign(if (g.keyboard != null) R.drawable.ic_keyboard else R.drawable.ic_apps) },
                supportingContent = { Text("${t(g.text)}\n${g.license} · GitHub · ${Meter.size(g.size)}") }, trailingContent = { IconButton({ Installer.gift(c, d.id, g, l.say) }, enabled = !here && !busy) { Sign(if (here) R.drawable.ic_check_circle else R.drawable.ic_download, t(if (here) R.string.wait_for_the_next_start else R.string.gift_add, g.title)) } }) { Text(g.title) } } } }
        if (wait.isEmpty()) Nothing(R.drawable.ic_apps, t(R.string.no_apps_wait), t(R.string.chosen_here_installed_by))
        else Group(t(R.string.wait_for_the_next_start), t(R.string.chosen_here_installed_by)) { for (w in wait) row { s -> SegmentedListItem(s, colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright), leadingContent = { Sign(R.drawable.ic_apps) }, trailingContent = { IconButton({ scope.launch { withContext(Dispatchers.IO) { Installer.forget(w) }; again++ } }) { Sign(R.drawable.ic_delete, t(R.string.remove)) } }) { Text(w.name) } } }
        if (last.isNotEmpty()) Group(t(R.string.deep_last)) { for (x in last.takeLast(12)) line(null, x, null) }
        Text(t(R.string.packages_without_a_signature_work), Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.height(72.dp))
    } } }
