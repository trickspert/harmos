package moe.n4tsu.ash.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.core.view.WindowCompat
import moe.n4tsu.ash.R
import moe.n4tsu.ash.Ring
import kotlin.math.*

/**
 * The manner of the first HarmonyOS (2.0, 2021) for the setup: a light ground with white cards, blue pills, everything in the middle of the page, and devices that come together as bubbles.
 * The shapes and movements are drawn here; no picture, icon or typeface of HUAWEI's is in it. Steps, Question, Onward and Group ask `LocalHarmony` and change their form, so the pages themselves stay as they are.
 */
val LocalHarmony = staticCompositionLocalOf { false }
// its blue was #007DFF: white words on that have a contrast of 3.9 only, so it is a shade deeper here (4.7)
private val day = lightColorScheme(primary = Color(0xff0070e8), onPrimary = Color.White, primaryContainer = Color(0xffe0edfd), onPrimaryContainer = Color(0xff00407f), secondaryContainer = Color(0xffe3e6e9), onSecondaryContainer = Color(0xff182431), background = Color(0xfff1f3f5), surface = Color(0xfff1f3f5), surfaceContainer = Color(0xfff1f3f5), surfaceContainerHigh = Color(0xffe8ebee), surfaceBright = Color.White, onSurface = Color(0xff182431), onBackground = Color(0xff182431), onSurfaceVariant = Color(0xff5d666f), outlineVariant = Color(0xffe3e6e9), error = Color(0xffc93a17), errorContainer = Color(0xfffde9e3), onErrorContainer = Color(0xff7d1f08))
private val night = darkColorScheme(primary = Color(0xff5ea8ff), onPrimary = Color(0xff001a33), primaryContainer = Color(0xff10294a), onPrimaryContainer = Color(0xffcfe4ff), secondaryContainer = Color(0xff2b2f33), onSecondaryContainer = Color(0xffe5e7e9), background = Color.Black, surface = Color.Black, surfaceContainer = Color.Black, surfaceContainerHigh = Color(0xff17191b), surfaceBright = Color(0xff202224), onSurface = Color(0xffe5e7e9), onBackground = Color(0xffe5e7e9), onSurfaceVariant = Color(0xffa3a9af), outlineVariant = Color(0xff34383c), error = Color(0xffff8a65), errorContainer = Color(0xff48190a), onErrorContainer = Color(0xffffdbcf))
@Composable fun HarmonyTheme(dark: Boolean, content: @Composable () -> Unit) = MaterialExpressiveTheme(colorScheme = if (dark) night else day, motionScheme = MotionScheme.standard()) { CompositionLocalProvider(LocalHarmony provides true, LocalContentColor provides MaterialTheme.colorScheme.onSurface, content = content) }

/** The clock and the signs beside it stay readable on a page that is dark while the rest of the app is not. */
@Composable private fun Bars(dark: Boolean) { val w = androidx.activity.compose.LocalActivity.current?.window; val usual = isSystemInDarkTheme(); DisposableEffect(w, dark) { val c = w?.let { WindowCompat.getInsetsController(it, it.decorView) }; fun set(d: Boolean) { c?.isAppearanceLightStatusBars = !d; c?.isAppearanceLightNavigationBars = !d }; set(dark); onDispose { set(usual) } } }

/** One turn after the other, for as long as it is seen. */
@Composable private fun turning(ms: Int) = rememberInfiniteTransition(label = "ring").animateFloat(0f, 360f, infiniteRepeatable(tween(ms, easing = LinearEasing)), label = "turn")
@Composable private fun breathing() = rememberInfiniteTransition(label = "breath").animateFloat(0f, 1f, infiniteRepeatable(tween(2800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
/** 0 to 1, once, when it comes to be seen; not again after the phone was turned. */
@Composable private fun once(ms: Int, wait: Int = 0): State<Float> { var been by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }; val a = remember { Animatable(if (been) 1f else 0f) }; LaunchedEffect(Unit) { been = true; a.animateTo(1f, tween(ms, wait, FastOutSlowInEasing)) }; return a.asState() }

/** The first page: the ring of light rises with its reflection, then come the words. */
@Composable fun Dawn(title: String) { val ring = remember { Ring(true) }; val rise by once(2200); val words by once(900, 1300); val turn by turning(14000); val breath by breathing()
    BoxWithConstraints(Modifier.fillMaxSize()) { val wide = maxWidth > maxHeight; val most = maxHeight * .4f; val r = minOf(maxWidth * .3f, maxHeight * (if (wide) .3f else .24f), 168.dp)
        val sun: @Composable (Modifier) -> Unit = { m -> Canvas(m.clearAndSetSemantics { }) { drawIntoCanvas { ring.draw(it.nativeCanvas, size.width / 2, size.height * .46f, r.toPx(), rise, 180 + turn, breath) } } }
        val text: @Composable (Modifier) -> Unit = { m -> Text(title, m.padding(horizontal = 32.dp).graphicsLayer { alpha = words; translationY = (1 - words) * 24.dp.toPx() }, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, letterSpacing = 0.sp)) }
        if (wide) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) { sun(Modifier.weight(1f).fillMaxHeight()); text(Modifier.weight(1f)) } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) { sun(Modifier.weight(1f).fillMaxWidth()); text(Modifier.padding(bottom = 40.dp).heightIn(max = most)) } } }

/** The sign of a page, inside a small ring of its own. */
@Composable private fun Halo(icon: Int) { val s = MaterialTheme.colorScheme; val dark = s.background == Color.Black; val ring = remember(dark) { Ring(dark) }; val rise by once(900); val turn by turning(9000); val breath by breathing()
    Box(Modifier.size(112.dp).drawBehind { drawIntoCanvas { ring.draw(it.nativeCanvas, size.width / 2, size.height / 2, 38.dp.toPx(), rise, 40 + turn, breath, ground = false) } }, Alignment.Center) { Sign(icon, null, Modifier.size(32.dp), s.primary) } }

/** One of the things that belong together: there and good, or not. */
class Bubble(val icon: Int, val good: Boolean)
/** The phone in the middle, and what it needs around it. What is there moves up and docks, as devices did in the first HarmonyOS; what is missing stays away. */
@Composable fun Together(icon: Int, of: List<Bubble>) { val s = MaterialTheme.colorScheme; val come by once(1500, 250); val breath by breathing()
    Box(Modifier.fillMaxWidth().height(248.dp).clearAndSetSemantics { }, Alignment.Center) {
        Canvas(Modifier.matchParentSize()) { val c = Offset(size.width / 2, size.height / 2); for (k in 0..2) { val r = (62 + 26 * k + 5 * breath).dp.toPx(); drawCircle(s.primary.copy(alpha = (.13f - .04f * k) * come), r, c) } }
        of.forEachIndexed { i, b -> val a = Math.toRadians(-140.0 + 360.0 * i / of.size); val t = FastOutSlowInEasing.transform(((come - .12f * i) / (1 - .12f * (of.size - 1))).coerceIn(0f, 1f)); val far = lerp(150.dp, if (b.good) 70.dp else 104.dp, t) + if (b.good) 0.dp else (5 * breath).dp; val back by animateColorAsState(if (b.good) s.surfaceBright else s.errorContainer, label = "bubble")
            Surface(Modifier.offset(far * cos(a).toFloat() * 1.12f, far * sin(a).toFloat()).size(56.dp).graphicsLayer { alpha = t; val z = .6f + .4f * t; scaleX = z; scaleY = z }, CircleShape, back, shadowElevation = 3.dp) { Box(contentAlignment = Alignment.Center) { Sign(b.icon, null, Modifier.size(26.dp), if (b.good) s.primary else s.error) } } }
        Box(Modifier.size(96.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xff4aa3ff), Color(0xff0064d6)))), Alignment.Center) { Sign(icon, null, Modifier.size(44.dp), Color.White) } } }

// ---- the forms that the shared parts of Look.kt take ----
@Composable internal fun HarmonySteps(step: Int, count: Int, close: (() -> Unit)?, back: (() -> Unit)?, skip: (() -> Unit)?, next: @Composable RowScope.(Dp) -> Unit, content: @Composable (Int) -> Unit) { val s = MaterialTheme.colorScheme; val dark = s.background == Color.Black; Bars(dark); val ground by animateColorAsState(s.background, tween(500), label = "ground"); val slide = tween<IntOffset>(420, easing = FastOutSlowInEasing); val fade = tween<Float>(300)
    Column(Modifier.fillMaxSize().background(ground).systemBarsPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) { if (back != null) IconButton(back) { Sign(R.drawable.ic_arrow_back, t(R.string.back), tint = s.onSurface) }; Spacer(Modifier.weight(1f)); if (skip != null) TextButton(skip) { Text(t(R.string.later), style = MaterialTheme.typography.titleMedium) }; if (close != null) IconButton(close) { Sign(R.drawable.ic_close, t(R.string.close), tint = s.onSurface) } }
        AnimatedContent(step, Modifier.weight(1f).fillMaxWidth(), transitionSpec = { val d = if (targetState >= initialState) 1 else -1; (slideInHorizontally(slide) { d * it / 4 } + fadeIn(fade)) togetherWith (slideOutHorizontally(slide) { -d * it / 4 } + fadeOut(fade)) }, label = "step") { content(it) }
        if (step >= 0) Row(Modifier.padding(top = 12.dp).semantics(mergeDescendants = true) { contentDescription = "${step + 1} / $count" }, Arrangement.spacedBy(6.dp)) { repeat(count) { i -> val w by animateDpAsState(if (i == step) 18.dp else 6.dp, tween(300), label = "dot"); Box(Modifier.size(w, 6.dp).background(if (i == step) s.primary else s.onSurface.copy(alpha = .2f), CircleShape)) } }
        Row(Modifier.widthIn(max = 400.dp).fillMaxWidth().padding(24.dp, 16.dp), Arrangement.Center) { next(48.dp) } } }
@Composable internal fun RowScope.HarmonyOnward(text: String, h: Dp, icon: Int?, enabled: Boolean, onClick: () -> Unit) = Button(onClick, Modifier.widthIn(min = 200.dp).heightIn(h), enabled, CircleShape, contentPadding = PaddingValues(28.dp, 8.dp)) { if (icon != null) { Sign(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }; Text(text, style = MaterialTheme.typography.titleMedium, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis) }
@Composable internal fun HarmonyQuestion(icon: Int, title: String, below: String, art: (@Composable () -> Unit)?, content: @Composable ColumnScope.() -> Unit) = Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Alignment.TopCenter) { Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) { if (art != null) art() else Halo(icon)
    Text(title, Modifier.padding(horizontal = 12.dp).semantics { heading() }, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)); if (below.isNotEmpty()) Text(below, Modifier.padding(horizontal = 12.dp), MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium); Spacer(Modifier.height(4.dp)); content() } }
/** One white card with fine lines between its rows, not a card for each. */
@Composable internal fun HarmonyRows(r: Rows) = Surface(Modifier.fillMaxWidth(), RoundedCornerShape(24.dp), MaterialTheme.colorScheme.surfaceBright) { Column(Modifier.padding(vertical = 4.dp)) { r.l.forEachIndexed { i, x -> if (i > 0) HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp), .5.dp, MaterialTheme.colorScheme.outlineVariant); x(ListItemDefaults.segmentedShapes(i, r.l.size).copy(shape = RectangleShape, selectedShape = RectangleShape, pressedShape = RectangleShape, focusedShape = RectangleShape, hoveredShape = RectangleShape, draggedShape = RectangleShape)) } } }
