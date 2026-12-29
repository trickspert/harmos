package app.onemony.ui

import android.Manifest
import android.content.*
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import app.onemony.*
import app.onemony.R
import onemony.*
import kotlinx.coroutines.*

/** Onemony's own setup, before the first HarmonyOS: what the phone is, what happens to Android, whether there is root, and the three keys that lead back. `first`: nobody has been through it yet. */
@Composable fun SetupPage(first: Boolean, close: () -> Unit, create: (() -> Unit)?) {
    val l = LocalLive.current; val fit = rememberFit(); val scope = rememberCoroutineScope(); var shell by remember { mutableStateOf(false) }; if (shell) ShellSheet { shell = false }
    val steps = listOf("hello", "phone", "what", "root", "keys"); var step by rememberSaveable { mutableIntStateOf(0) }; val at = steps[step]; val on = { if (step < steps.lastIndex) step++ }; BackHandler(step > 0) { step-- }
    val dark = isSystemInDarkTheme(); HarmonyTheme(dark || at == "hello") { Steps(step - 1, steps.size - 1, if (first) null else close, if (step > 0) ({ step-- }) else null, if (at == "root" && fit.root != true) on else null, { h -> when {
        at == "hello" -> Onward(t(R.string.begin), h) { on() }
        at == "root" && fit.root != true -> Onward(if (fit.asking) t(R.string.asking) else t(R.string.ask_for_root), h, R.drawable.ic_key, !fit.asking) { scope.launch { l.ask() } }
        at == "keys" -> if (create != null) Onward(t(R.string.install_harmonyos), h, R.drawable.ic_download) { create() } else Onward(t(R.string.done), h) { close() }
        else -> Onward(t(R.string.next), h) { on() } } }) { i -> HarmonyTheme(dark || i < 0) { when (steps[i + 1]) {
        "hello" -> Dawn(t(R.string.welcome_to_onemony))
        "phone" -> { val room = Firmware.room("phone").first; val much = l.free == 0L || l.free > room; Question(R.drawable.ic_phone_android, t(R.string.requirements), t(R.string.what_it_takes_to_run), { Together(R.drawable.ic_phone_android, listOf(Bubble(R.drawable.ic_memory, Limits.snapdragon), Bubble(R.drawable.ic_settings, true), Bubble(R.drawable.ic_storage, much), Bubble(R.drawable.ic_terminal, Limits.kernelGood))) }) {
            Group { line(R.drawable.ic_memory, l.t(R.string.chip), l.t(R.string.needs_snapdragon, listOf(Build.SOC_MANUFACTURER.replace("QTI", "Qualcomm"), Build.SOC_MODEL).filter { it != Build.UNKNOWN }.joinToString(" ").ifEmpty { "—" })) { State(Limits.snapdragon) }; line(R.drawable.ic_settings, "Android", l.t(R.string.needs_12_or_newer, Build.VERSION.RELEASE)) { State(true) }; line(R.drawable.ic_terminal, l.t(R.string.kernel), l.t(R.string.needs_4_19_or_newer, Limits.kernel.substringBefore('-'))) { State(Limits.kernelGood) }; line(R.drawable.ic_storage, l.t(R.string.free_space), l.t(R.string.needs, Meter.size(l.free), Meter.size(room))) { State(much) } }
            if (!Limits.snapdragon) Notice(R.drawable.ic_error, t(R.string.only_snapdragon_phones_are_supported), true)
            if (!Limits.kernelGood) Notice(R.drawable.ic_error, t(R.string.linux_4_19_or_newer), true)
            if (!much) Notice(R.drawable.ic_warning, t(R.string.creating_a_container_takes_make, Meter.size(room)), true) } }
        "what" -> Question(R.drawable.ic_layers, t(R.string.deep_title), t(R.string.android_sleeps_meanwhile)) {
            Group { line(R.drawable.ic_fullscreen, l.t(R.string.harmonyos_gets_the_phone), l.t(R.string.screen_touch_sound_camera)); line(R.drawable.ic_save, l.t(R.string.nothing_is_flashed), l.t(R.string.a_restart_brings_android_back)) }
            Notice(R.drawable.ic_warning, t(R.string.no_calls_meanwhile), true) }
        "root" -> Question(R.drawable.ic_key, t(R.string.root), t(R.string.root_why)) {
            Standing(fit.root == true, t(R.string.allowed), if (fit.asking) t(R.string.asking) else if (fit.root == null) t(R.string.not_asked_yet) else t(R.string.not_given), if (fit.root == true) t(R.string.onemony_may_take_over) else t(R.string.allow_it_in_your_root_manager))
            if (fit.root == false) Group(note = t(R.string.type_id_first)) { tap(R.drawable.ic_terminal, l.t(R.string.start_from_a_root_shell), l.t(R.string.for_a_phone_whose_root)) { shell = true } } }
        else -> Question(R.drawable.ic_power_settings_new, t(R.string.the_way_back), t(R.string.hold_the_three_keys), { ThreeKeys() }) {
            Group { line(R.drawable.ic_restart_alt, l.t(R.string.if_nothing_answers), l.t(R.string.hold_power_and_volume_down)); line(R.drawable.ic_bolt, l.t(R.string.back_by_itself), l.t(R.string.when_harmonyos_does_not_come_up)) }
            Notice(R.drawable.ic_save, t(R.string.make_a_backup_first))
            if (create != null) TextButton(close, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(t(R.string.install_it_later)) } }
    } } } }
}
/** The phone from the front, with the three keys on its right side alight, as on a Galaxy. */
@Composable private fun ThreeKeys() { val s = MaterialTheme.colorScheme; val breath by breathing(); val ring = remember(s.background) { app.onemony.Ring(s.background == Color.Black) }; val turn by turning(12000)
    Canvas(Modifier.fillMaxWidth().height(248.dp).clearAndSetSemantics { }) { val h = size.height * .9f; val w = h * .48f; val x = size.width / 2 - w / 2; val y = size.height * .05f; val r = CornerRadius(w * .13f)
        fun key(from: Float, to: Float) { val a = Offset(x + w, y + h * from); val k = Size(7.dp.toPx(), h * (to - from)); drawRoundRect(s.primary.copy(alpha = .12f + .25f * breath), a - Offset(9.dp.toPx(), 9.dp.toPx()), Size(k.width + 18.dp.toPx(), k.height + 18.dp.toPx()), CornerRadius(12.dp.toPx())); drawRoundRect(s.primary, a, k, CornerRadius(3.dp.toPx())) }
        key(.2f, .295f); key(.31f, .405f); key(.46f, .55f)
        drawRoundRect(Color(0xff05070d), Offset(x, y), Size(w, h), r); drawRoundRect(s.onSurface.copy(alpha = .28f), Offset(x, y), Size(w, h), r, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
        drawContext.canvas.nativeCanvas.let { ring.draw(it, size.width / 2, y + h * .46f, w * .27f, 1f, turn, breath) } } }
@Composable private fun State(good: Boolean) = Sign(if (good) R.drawable.ic_check_circle else R.drawable.ic_warning, null, tint = if (good) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
private fun Rows.line(icon: Int, title: String, below: String, end: @Composable () -> Unit) = row { s -> SegmentedListItem(s, colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright), leadingContent = { Sign(icon, tint = MaterialTheme.colorScheme.onSurfaceVariant) }, supportingContent = { Text(below) }, trailingContent = end) { Text(title) } }
/** How something stands, large. */
@Composable fun Standing(good: Boolean, yes: String, no: String, below: String, icon: Int = R.drawable.ic_lock) = Surface(Modifier.fillMaxWidth(), RoundedCornerShape(24.dp), if (good) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceBright) { Box(Modifier.padding(20.dp)) { Head(if (good) yes else no, below, { Art(if (good) R.drawable.ic_check_circle else icon, 56.dp, good) }) } }
