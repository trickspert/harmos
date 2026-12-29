package app.onemony.ui

import android.content.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import app.onemony.*
import app.onemony.R
import app.onemony.Job
import onemony.*
import kotlinx.coroutines.*

/**
 * The first page: a night sky with one ring of light for each HarmonyOS, what the phone has to be like for it, and a slide that hands the phone over.
 * The ring is the same one that is seen while HarmonyOS starts (Host.kt), so the slide leads from one to the other without a break.
 */
@Composable fun StartPage(open: (String) -> Unit) = HarmonyTheme(true) { Bars(true)
    val l = LocalLive.current; val c = LocalContext.current; val jobs = Installer.jobs.filter { it.big }; val places = jobs.map { Place(it, null) } + l.devices.map { Place(null, it) } + if (l.known) listOf(Place(null, null)) else emptyList()
    val pages = rememberPagerState(initialPage = 0) { places.size }; val fit = rememberFit(); var shell by remember { mutableStateOf(false) }; val now = places.getOrNull(pages.currentPage) ?: places.lastOrNull()
    // the last one used comes first to be seen; and a download that has just begun
    var led by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }; val lead = jobs.firstOrNull { it.running }?.let { "job${it.number}" } ?: l.last; LaunchedEffect(lead, places.size) { if (lead != led) places.indexOfFirst { it.key == lead }.let { if (it >= 0) { led = lead; pages.scrollToPage(it) } } }
    var pull by remember { mutableFloatStateOf(0f) }; if (shell) ShellSheet(now?.device) { shell = false }
    val rings: @Composable (Modifier) -> Unit = { m -> Column(m, horizontalAlignment = Alignment.CenterHorizontally) { HorizontalPager(pages, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1, key = { places.getOrNull(it)?.key ?: it }) { i -> places.getOrNull(i)?.let { p -> Orb(p, if (i == pages.currentPage) pull else 0f) { open(p.route) } } }
        if (places.size > 1) Row(Modifier.padding(vertical = 8.dp).clearAndSetSemantics { }, Arrangement.spacedBy(6.dp)) { repeat(places.size) { i -> val on = i == pages.currentPage; val w by animateDpAsState(if (on) 18.dp else 6.dp, tween(300), label = "dot"); Box(Modifier.size(w, 6.dp).background(Color.White.copy(alpha = if (on) .9f else .25f), CircleShape)) } } } }
    val controls: @Composable (Modifier) -> Unit = { m -> Column(m, Arrangement.spacedBy(12.dp)) { val d = now?.device
        if (d != null) { val why = remember(l.root, d.id) { if (Takeover.failed(c)) Takeover.said(c) else "" }; if (why.isNotEmpty() && !l.on(d.id)) Last(why) { open("device/${d.id}/logs") }; Checks(fit) { shell = true }; if (!fit.wifi && !l.on(d.id)) Offline(); if (l.on(d.id)) PowerButtons(d, rememberPower()) else if (fit.root == false) Pill(t(R.string.start_from_a_root_shell), R.drawable.ic_terminal) { shell = true } else Slide(t(R.string.slide_to_start), fit.wrong(l), { pull = it }) { l.start(d.id) }
            Text(t(R.string.to_come_back), Modifier.fillMaxWidth().padding(horizontal = 12.dp), Color.White.copy(alpha = .62f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) { Way(t(R.string.apps), R.drawable.ic_apps) { open("device/${d.id}/apps") }; Way(t(R.string.logs), R.drawable.ic_description) { open("device/${d.id}/logs") } } }
        else if (now?.job != null) Pill(t(R.string.see_the_details), R.drawable.ic_description) { open(now.route) }
        else if (now != null) { Pill(t(R.string.install_harmonyos), R.drawable.ic_download) { open("new") }; if (l.devices.isEmpty()) Text(t(R.string.comes_from_huaweis_servers), Modifier.fillMaxWidth().padding(horizontal = 12.dp), Color.White.copy(alpha = .62f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall) } } }
    BoxWithConstraints(Modifier.fillMaxSize().sky()) { val wide = maxWidth > maxHeight; Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) { Logo(28.dp); Spacer(Modifier.width(10.dp)); Text("Onemony", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
            IconButton({ open("app") }) { BadgedBox({ if (l.updates.isNotEmpty()) Badge() }) { Sign(R.drawable.ic_settings, t(R.string.settings)) } } }
        if (wide) Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp), Arrangement.spacedBy(20.dp), Alignment.CenterVertically) { rings(Modifier.weight(1f).fillMaxHeight()); controls(Modifier.widthIn(max = 400.dp).weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) }
        else Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { rings(Modifier.weight(1f).fillMaxWidth()); controls(Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(20.dp, 8.dp, 20.dp, 16.dp)) } } } }

/** What one turn of the pages shows: work on a HarmonyOS, one that is there, or the place for a new one. */
private class Place(val job: Job?, val device: Device?) { val key get() = job?.let { "job${it.number}" } ?: device?.id ?: "+"; val route get() = job?.let { "job/${it.number}" } ?: device?.let { "device/${it.id}" } ?: "new" }

/** Night, with a few stars that always stand in the same places, and the light of a morning below. */
private fun Modifier.sky() = drawWithCache { val r = java.util.Random(7); val dots = List(90) { Triple(Offset(r.nextFloat() * size.width, r.nextFloat() * r.nextFloat() * size.height * 1.1f), (.5f + r.nextFloat() * .9f).dp.toPx(), .12f + r.nextFloat() * .5f) }
    val ground = Brush.verticalGradient(listOf(Color(0xff03050c), Color(0xff050b1a), Color(0xff0a1c3d))); val glow = Brush.radialGradient(listOf(Color(0x553d8bff), Color(0x1f2f6bff), Color.Transparent), Offset(size.width / 2, size.height * 1.12f), size.maxDimension * .62f)
    onDrawBehind { drawRect(ground); drawRect(glow); for ((p, s, a) in dots) drawCircle(Color.White, s, p, a) } }

/** One HarmonyOS: the ring of light and in it what it is. `pull`: how far the slide below has come; the ring fills with it. A tap leads to all about it. */
@Composable private fun Orb(p: Place, pull: Float, tap: () -> Unit) { val l = LocalLive.current; val c = LocalContext.current; val ring = remember { Ring(true) }; val rise by once(1500); val turn by turning(16000); val breath by breathing(); val d = p.device; val j = p.job
    val dim = d == null && j?.running != true; val version by produceState("", d?.id, d?.conf) { if (d != null) value = withContext(Dispatchers.IO) { Store.version(c, d) } }; val work by animateFloatAsState(j?.whole ?: 0f, label = "job"); val whole = if (j?.running == true) work else if (pull > 0) pull else -1f
    BoxWithConstraints(Modifier.fillMaxSize(), Alignment.Center) { val r = minOf(maxWidth * .33f, maxHeight * .34f, 168.dp); val y = maxHeight * .46f; val here = MutableInteractionSourceOf()
        Canvas(Modifier.matchParentSize().alpha(if (dim) .45f else 1f)) { drawIntoCanvas { ring.draw(it.nativeCanvas, size.width / 2, y.toPx(), r.toPx(), rise, if (whole >= 0) 360 * whole else 180 + turn, breath, whole) } }
        Column(Modifier.offset(y = y - maxHeight / 2).size(r * 2).clip(CircleShape).clickable(here, ripple(color = Color.White), role = Role.Button, onClick = tap).padding(r * .24f), Arrangement.spacedBy(4.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) { val quiet = Color.White.copy(alpha = .66f)
            if (j != null) { if (j.running) Text("${(j.whole * 100).toInt()} %", style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Light)) else Sign(if (j.error != null) R.drawable.ic_error else R.drawable.ic_check_circle, null, Modifier.size(40.dp)); Text(j.title, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium); Text(listOfNotNull(if (j.running && j.waiting) t(R.string.waiting_for_the_network) else jobLeft(j) ?: jobLine(j)).joinToString(), color = quiet, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall) }
            else if (d != null) { Sign(if (d.pc) R.drawable.ic_laptop_mac else R.drawable.ic_phone_android, null, Modifier.size(24.dp), quiet); Text(d.name, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium)); Text(if (l.on(d.id)) l.t(l.stage(d.id).text) else ("HarmonyOS $version").trim(), color = quiet, textAlign = TextAlign.Center, maxLines = 2, style = MaterialTheme.typography.bodyMedium)
                Row(Modifier.padding(top = 6.dp).background(Color.White.copy(alpha = .1f), CircleShape).padding(12.dp, 5.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) { Sign(R.drawable.ic_tune, null, Modifier.size(14.dp)); Text(t(R.string.manage), style = MaterialTheme.typography.labelLarge, maxLines = 1) } }
            else { Sign(R.drawable.ic_add, null, Modifier.size(36.dp)); Text(if (l.devices.isEmpty()) t(R.string.no_harmonyos_yet) else t(R.string.another_harmonyos), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium) } } } }
@Composable private fun MutableInteractionSourceOf() = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }

/** The last run ended by itself: why, and the way to what was written meanwhile. */
@Composable private fun Last(why: String, tap: () -> Unit) = Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.error.copy(alpha = .16f)).clickable(role = Role.Button, onClick = tap).padding(16.dp, 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Sign(R.drawable.ic_error, null, Modifier.size(22.dp), MaterialTheme.colorScheme.error); Text(t(R.string.last_time, why), Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium); Text(t(R.string.logs), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge) }

/** HarmonyOS has the network the phone was on when it began, and only Wi-Fi goes on without Android (Wifi.kt). Better said before than looked for in there. */
@Composable private fun Offline() { val c = LocalContext.current; Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xffffb74d).copy(alpha = .16f)).clickable(role = Role.Button) { try { c.startActivity(Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)) } catch (_: ActivityNotFoundException) {} }.padding(16.dp, 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Sign(R.drawable.ic_wifi, null, Modifier.size(22.dp), Color(0xffffb74d)); Text(t(R.string.no_wifi_no_internet), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium) } }

/** A short way to a page that is wanted often. */
@Composable private fun RowScope.Way(text: String, icon: Int, tap: () -> Unit) = Row(Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape).background(Color.White.copy(alpha = .07f)).clickable(role = Role.Button, onClick = tap).padding(16.dp, 10.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) { Sign(icon, null, Modifier.size(20.dp)); Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge) }

// ---- what the phone has to be like ----
/** `root`: null: not asked yet. The numbers are takeover.sh's own (fit()), which looks once more by itself. */
data class Fit(val root: Boolean?, val asking: Boolean, val battery: Int, val least: Int, val heat: Int, val lock: Boolean, val wifi: Boolean = true) { val charged get() = battery >= least; val cool get() = heat < HOT
    /** Why it cannot begin now, or null. */
    fun wrong(l: Live) = if (!Limits.snapdragon) l.t(R.string.needs_a_snapdragon_phone) else if (lock) l.t(R.string.take_the_screen_lock_off) else if (!charged) l.t(R.string.charge_the_battery_to, least) else if (!cool) l.t(R.string.let_the_phone_cool_down) else null
    companion object {
        const val HOT = 420
        fun of(c: Context, l: Live): Fit { val b = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            fun n(k: String, d: Int): Int { return b?.getIntExtra(k, d) ?: d }
            val s = n("status", 1); val fed = s == android.os.BatteryManager.BATTERY_STATUS_CHARGING || s == android.os.BatteryManager.BATTERY_STATUS_FULL
            return Fit(l.root, l.rooting, n("level", 0) * 100 / n("scale", 100).coerceAtLeast(1), if (fed) 10 else 20, n("temperature", 0), c.getSystemService(android.app.KeyguardManager::class.java).isDeviceSecure, wifi(c)) }
        @Suppress("DEPRECATION") private fun wifi(c: Context): Boolean = c.getSystemService(android.net.ConnectivityManager::class.java).let { m -> m.allNetworks.any { m.getNetworkCapabilities(it)?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true } } } }
@Composable fun rememberFit(): Fit { val c = LocalContext.current; val l = LocalLive.current; var tick by remember { mutableIntStateOf(0) }; LaunchedEffect(Unit) { if (l.root == null && Store.app(c).on(Settings.ROOT)) l.ask(); while (true) { delay(1500); tick++ } }; return remember(tick, l.root, l.rooting) { Fit.of(c, l) } }

/** Four things at a glance; the ones that something can be done about lead there. */
@Composable fun Checks(f: Fit, shell: () -> Unit) { val l = LocalLive.current; val c = LocalContext.current; val scope = rememberCoroutineScope()
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = .07f)).padding(4.dp).height(IntrinsicSize.Max)) {
        Check(R.drawable.ic_key, t(R.string.root), if (f.asking) t(R.string.asking) else when (f.root) { null -> t(R.string.tap_to_check); true -> t(R.string.allowed); false -> t(R.string.not_given) }, f.root) { if (f.root == false) shell() else scope.launch { l.ask() } }
        Check(R.drawable.ic_lock, t(R.string.screen_lock), if (f.lock) t(R.string.on) else t(R.string.off), !f.lock, if (f.lock) ({ Limits.openLock(c) }) else null)
        Check(R.drawable.ic_battery_full, t(R.string.charge_level), "${f.battery} %", f.charged); Check(R.drawable.ic_thermostat, t(R.string.temperature), "${f.heat / 10} °C", f.cool) } }
@Composable private fun RowScope.Check(icon: Int, name: String, value: String, good: Boolean?, tap: (() -> Unit)? = null) { val s = MaterialTheme.colorScheme; val tint by animateColorAsState(when (good) { null -> Color.White; true -> s.primary; false -> s.error }, label = "check")
    Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(20.dp)).then(if (tap != null) Modifier.clickable(role = Role.Button, onClick = tap) else Modifier).semantics(mergeDescendants = true) { }.padding(4.dp, 12.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        Sign(icon, null, Modifier.size(22.dp), tint); Text(value, textAlign = TextAlign.Center, maxLines = 2, style = MaterialTheme.typography.labelLarge, color = if (good == false) s.error else Color.White); Text(name, color = Color.White.copy(alpha = .6f), textAlign = TextAlign.Center, maxLines = 2, style = MaterialTheme.typography.labelSmall) } }

// ---- the way over ----
/** A knob to be drawn from one end to the other, so that nobody ends Android by a slip of the finger. `wrong`: why it cannot be moved now. For a screen reader it is a button. */
@Composable fun Slide(text: String, wrong: String?, pull: (Float) -> Unit, done: () -> Unit) { val scope = rememberCoroutineScope(); val at = remember { Animatable(0f) }; val touch = LocalHapticFeedback.current; val on = wrong == null; val shine by rememberInfiniteTransition(label = "shine").animateFloat(-.4f, 1.4f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "shine")
    LaunchedEffect(Unit) { snapshotFlow { at.value }.collect(pull) }; LaunchedEffect(on) { if (!on) at.snapTo(0f) }
    BoxWithConstraints(Modifier.fillMaxWidth().height(72.dp).clip(CircleShape).background(Color.White.copy(alpha = .1f)).border(1.dp, Color.White.copy(alpha = .14f), CircleShape).clearAndSetSemantics { role = Role.Button; contentDescription = if (on) text else "$text. $wrong"; if (on) onClick { done(); true } else disabled() }, Alignment.CenterStart) {
        val far = with(LocalDensity.current) { (maxWidth - 72.dp).toPx() }.coerceAtLeast(1f); val blue = Brush.horizontalGradient(listOf(Color(0xff0064d6), Color(0xff4aa3ff)))
        Box(Modifier.fillMaxHeight().width(72.dp + (maxWidth - 72.dp) * at.value).alpha((at.value * 3).coerceIn(0f, .85f)).background(blue, CircleShape))
        val words = if (on) Brush.horizontalGradient((shine - .25f).coerceIn(0f, .98f) to Color.White.copy(alpha = .62f), shine.coerceIn(.01f, .99f) to Color.White, (shine + .25f).coerceIn(.02f, 1f) to Color.White.copy(alpha = .62f)) else SolidColor(MaterialTheme.colorScheme.error)
        Text(wrong ?: text, Modifier.fillMaxWidth().padding(start = 80.dp, end = 24.dp).alpha(1 - (at.value * 2).coerceIn(0f, 1f)), textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium.copy(brush = words))
        Box(Modifier.offset { IntOffset((at.value * far).toInt(), 0) }.padding(6.dp).size(60.dp).background(if (on) blue else SolidColor(Color.White.copy(alpha = .14f)), CircleShape)
            .draggable(rememberDraggableState { x -> scope.launch { at.snapTo((at.value + x / far).coerceIn(0f, 1f)) } }, Orientation.Horizontal, on, onDragStopped = { v -> if (at.value > .86f || at.value > .5f && v > 2400) { at.animateTo(1f, tween(120)); touch.performHapticFeedback(HapticFeedbackType.LongPress); done(); delay(900); at.snapTo(0f) } else at.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }), Alignment.Center) { Sign(R.drawable.ic_power_settings_new, null, Modifier.size(28.dp), if (on) Color.White else Color.White.copy(alpha = .4f)) } } }
/** The other thing this place can hold: one plain button of the slide's size. */
@Composable private fun Pill(text: String, icon: Int, tap: () -> Unit) = Button(tap, Modifier.fillMaxWidth().heightIn(min = 72.dp), shape = CircleShape, colors = ButtonDefaults.buttonColors(Color(0xff0070e8), Color.White)) { Sign(icon); Spacer(Modifier.width(10.dp)); Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center) }

/** For a phone whose root is a shell and gives apps nothing: the line that starts everything from there. */
@Composable fun ShellSheet(d: Device? = null, close: () -> Unit) { val c = LocalContext.current; val l = LocalLive.current; val scope = rememberCoroutineScope(); LaunchedEffect(d?.id) { if (d != null) l.choose(d.id) }; val line = remember { Takeover.command(c) }; var copied by remember { mutableStateOf(false) }
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(true)) { Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp), Arrangement.spacedBy(16.dp)) { Text(t(R.string.start_from_a_root_shell), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall); Text(t(R.string.paste_this_line), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Surface({ copy(c, line); copied = true }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceBright) { Row(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Text(line, Modifier.weight(1f), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall); Sign(if (copied) R.drawable.ic_check_circle else R.drawable.ic_content_copy, t(R.string.copy), tint = MaterialTheme.colorScheme.primary) } }
        Text(t(R.string.type_id_first), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { FilledTonalButton({ scope.launch { l.ask(); if (l.root == true) close() } }, Modifier.weight(1f).heightIn(48.dp), enabled = !l.rooting) { Text(if (l.rooting) t(R.string.asking) else t(R.string.ask_for_root_again), textAlign = TextAlign.Center) }; Button({ copy(c, line); copied = true }, Modifier.weight(1f).heightIn(48.dp)) { Text(t(R.string.copy)) } } } } }
