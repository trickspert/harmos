package app.onemony.ui

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.onemony.*
import app.onemony.R
import app.onemony.Job
import onemony.*
import onemony.State
import kotlinx.coroutines.*

/** Starting, showing, stopping, with the question it takes when another one runs. */
class Power(private val l: Live, private val scope: CoroutineScope) { var ask by mutableStateOf<Pair<String, Boolean>?>(null)
    fun start(id: String, menu: Boolean = false) { if (l.other(id) != null) ask = id to menu else l.start(id, menu) }
    fun go() { val (id, m) = ask ?: return; ask = null; scope.launch { l.instead(id, m) } } }
@Composable fun rememberPower(): Power { val l = LocalLive.current; val s = rememberCoroutineScope(); val p = remember { Power(l, s) }
    p.ask?.let { (id, _) -> val o = l.other(id); Sure(t(R.string.switch_to, l.device(id)?.name), t(R.string.is_running_it_will_be, o?.name), t(R.string.switch_it), close = { p.ask = null }) { p.go() } }; return p }

/** 0 to 1; the page may already know that a container starts before it says so itself. */
fun part(g: Stage, s: State?) = if (s != null && s.stage == g) s.part else if (g == Stage.PREPARE) 0f else g.part
@Composable fun StageBar(g: Stage, s: State?) { if (g == Stage.STOPPING) LinearWavyProgressIndicator(Modifier.fillMaxWidth()) else { val p by androidx.compose.animation.core.animateFloatAsState(part(g, s), WavyProgressIndicatorDefaults.ProgressAnimationSpec, label = "start"); LinearWavyProgressIndicator({ p }, Modifier.fillMaxWidth()) } }

/** For one that runs in a window: only HUAWEI's recovery does. */
@Composable fun PowerButtons(d: Device, power: Power) {
    val l = LocalLive.current; val g = l.stage(d.id); val scope = rememberCoroutineScope(); var force by remember { mutableStateOf(false) }; val h = ButtonDefaults.MediumContainerHeight
    if (force) Sure(t(R.string.force_it_to_stop), t(R.string.what_has_not_been_saved), t(R.string.force_stop), true, { force = false }) { scope.launch { l.force(d.id) } }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (g == Stage.OFF) { Button({ power.start(d.id) }, shapes = ButtonDefaults.shapesFor(h), modifier = Modifier.weight(1f).heightIn(h), contentPadding = ButtonDefaults.contentPaddingFor(h)) { Sign(R.drawable.ic_play_arrow, modifier = Modifier.size(ButtonDefaults.iconSizeFor(h))); Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(h))); Text(t(R.string.start)) } }
        else { Button({ l.show(d.id) }, shapes = ButtonDefaults.shapesFor(h), enabled = g != Stage.STOPPING, modifier = Modifier.weight(1f).heightIn(h), contentPadding = ButtonDefaults.contentPaddingFor(h)) { Sign(R.drawable.ic_open_in_full, modifier = Modifier.size(ButtonDefaults.iconSizeFor(h))); Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(h))); Text(t(R.string.show)) }
            FilledTonalButton({ if (g == Stage.STOPPING) force = true else l.stop(d.id) }, shapes = ButtonDefaults.shapesFor(h), modifier = Modifier.heightIn(h), contentPadding = ButtonDefaults.contentPaddingFor(h)) { Sign(R.drawable.ic_power_settings_new, modifier = Modifier.size(ButtonDefaults.iconSizeFor(h))); Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(h))); Text(if (g == Stage.STOPPING) t(R.string.force) else t(R.string.off)) } }
    }
}

@Composable fun jobLine(j: Job): String = if (j.error == "stopped") t(R.string.stopped) else j.error ?: if (j.done) t(R.string.done_containers) else j.steps.getOrElse(j.step) { "" }
@Composable fun JobCard(j: Job, modifier: Modifier = Modifier, open: (() -> Unit)? = null) { val s = MaterialTheme.colorScheme; val back = if (j.error != null) s.errorContainer else s.primaryContainer; val fore = if (j.error != null) s.onErrorContainer else s.onPrimaryContainer
    Card({ open?.invoke() }, modifier.fillMaxWidth(), enabled = open != null, shape = RoundedCornerShape(36.dp), colors = CardDefaults.cardColors(back, fore, back, fore)) { Column(Modifier.padding(24.dp), Arrangement.spacedBy(16.dp)) {
        Head(j.title, listOfNotNull(if (j.running && j.waiting) t(R.string.waiting_for_the_network) else jobLine(j), jobLeft(j)).joinToString(" · "), { if (j.running) Ring(j.whole, 64.dp) else Sign(if (j.error != null) R.drawable.ic_error else R.drawable.ic_check_circle, modifier = Modifier.size(48.dp)) }) { if (!j.running) IconButton({ Installer.jobs.remove(j) }, shapes = IconButtonDefaults.shapes()) { Sign(R.drawable.ic_close, t(R.string.close)) } }
    } } }
@Composable fun jobLeft(j: Job): String? = j.left?.takeIf { j.running && !j.waiting }?.let { if (it < 60) t(R.string.under_a_minute_left) else t(R.string.about_min_left, (it + 59) / 60) }
