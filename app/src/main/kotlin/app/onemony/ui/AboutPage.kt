package app.onemony.ui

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
import java.text.DateFormat
import java.util.Date

/** Where a container comes from and what was done to it: its record (shared/.../Upgrade.kt). */
@Composable fun AboutPage(d: Device, back: () -> Unit, open: (Int) -> Unit) { val l = LocalLive.current; val c = LocalContext.current; val g = l.stage(d.id)
    val r by produceState<Settings?>(null, d.id, g) { value = withContext(Dispatchers.IO) { Record.read(Store.folder(c, d.id)) } }; val due by produceState(false, d.id, g) { value = withContext(Dispatchers.IO) { Installer.due(c, d) } }; val version by produceState("", d.id) { value = withContext(Dispatchers.IO) { Store.version(c, d) } }
    val unknown = t(R.string.not_recorded); fun day(x: String) = x.toLongOrNull()?.let { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it)) }
    Page(t(R.string.about_this_container), back, d.name) { p -> Column(p) { val s = r ?: return@Column; fun or(k: String) = s[k].ifEmpty { unknown }
        val failed = s[Record.FAILED].split('|', limit = 3); val newer = Record.level(s) > Upgrade.LEVEL
        Group(t(R.string.state), if (newer) t(R.string.update_onemony_to_start_this) else if (due) t(R.string.the_next_start_upgrades_the) else null) {
            info(R.drawable.ic_check_circle, t(R.string.system_files), if (newer) l.t(R.string.from_a_newer_onemony) else if (due) l.t(R.string.upgrade_waiting) else l.t(R.string.up_to_date))
            info(R.drawable.ic_build, t(R.string.for_onemony), or(Record.APP)); info(R.drawable.ic_account_tree, t(R.string.format_of_the_container), l.t(R.string.version, Record.level(s))) }
        if (failed.size == 3) Group(t(R.string.last_upgrade), Installer.cause(failed[2], l.say) + "\n" + Installer.plain(c, failed[2])) { info(R.drawable.ic_warning, t(R.string.result), l.t(R.string.failed)); info(R.drawable.ic_schedule, t(R.string.time), day(failed[0]) ?: unknown) }
        Group(t(R.string.creation)) { info(R.drawable.ic_schedule, t(R.string.created), day(s[Record.MADE]) ?: unknown); info(R.drawable.ic_info, t(R.string.onemony_at_that_time), or(Record.MADE_APP))
            val from = s[Record.FROM].let { l.device(it)?.name ?: it }; info(R.drawable.ic_layers, t(R.string.made_by), when (s[Record.WAY]) { "net" -> l.t(R.string.download); "file" -> l.t(R.string.package_file); "shared" -> l.t(R.string.system_of, from); "copy" -> l.t(R.string.copy_of_about, from); else -> unknown })
            info(R.drawable.ic_phone_android, t(R.string.android_at_that_time), or(Record.ANDROID)); info(R.drawable.ic_memory, t(R.string.its_kernel), or(Record.KERNEL)) }
        Group(t(R.string.firmware)) { info(R.drawable.ic_sell, t(R.string.model_about), s[Record.MODEL].ifEmpty { d.conf[Fleet.MODEL] }.ifEmpty { unknown }); info(R.drawable.ic_badge, t(R.string.model_numbers), s[Record.CODES].replace(";", ", ").ifEmpty { unknown }); info(R.drawable.ic_info, "HarmonyOS", s[Record.VERSION].ifEmpty { version }.ifEmpty { unknown }); info(R.drawable.ic_description, t(R.string.package_it), or(Record.PACKAGE)) }
        val e = Record.events(s).withIndex().reversed(); Group(t(R.string.upgrades), if (e.isEmpty()) t(R.string.there_has_been_no_upgrade) else null) { for ((i, x) in e) tap(R.drawable.ic_refresh, (if (x.from.isEmpty()) "" else x.from + " → ") + x.to, day("${x.at}"), end = { Sign(R.drawable.ic_expand_more, null, Modifier.turned(), MaterialTheme.colorScheme.onSurfaceVariant) }) { open(i + 1) } }
    } } }
