package app.onemony.ui

import android.content.*
import android.os.*
import android.view.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import app.onemony.Running
import kotlinx.coroutines.*

/** The line to the process HarmonyOS runs in (Running.kt); there only while a container runs. */
private object Line : ServiceConnection { var end by mutableStateOf<IBinder?>(null); private var tied = false
    fun tie(c: Context) { if (!tied) tied = c.applicationContext.bindService(Intent(c.applicationContext, Running::class.java), this, 0) }
    override fun onServiceConnected(n: ComponentName?, b: IBinder?) { end = b }
    override fun onServiceDisconnected(n: ComponentName?) { end = null }
    fun <T> ask(code: Int, put: Parcel.() -> Unit = {}, get: Parcel.() -> T): T? { val e = end ?: return null; val d = Parcel.obtain(); val r = Parcel.obtain(); return try { d.put(); if (e.transact(code, d, r, 0)) r.get() else null } catch (x: RemoteException) { null } finally { d.recycle(); r.recycle() } } }

/** How large the screen of the running HarmonyOS is, once that is known. */
@Composable fun screenSize(): IntSize? { val c = LocalContext.current; SideEffect { Line.tie(c) }; val e = Line.end; val z by produceState<IntSize?>(null, e) { value = null; if (e != null) while (true) { value = withContext(Dispatchers.IO) { Line.ask(1) { IntSize(readInt(), readInt()) } }?.takeIf { it.width > 0 && it.height > 0 }; delay(1000) } }; return z }

/** HarmonyOS' screen itself, small: it draws straight into this view, at 30 pictures a second at most; with the page gone nothing is drawn. Android scales it, nothing is copied. */
@Composable fun Mirrored(size: IntSize, modifier: Modifier, drawn: (Boolean) -> Unit) { var surface by remember { mutableStateOf<Surface?>(null) }
    LaunchedEffect(surface, Line.end) { val s = surface; drawn(false); if (s != null) while (true) { if (withContext(Dispatchers.IO) { s.isValid && Line.ask(2, { s.writeToParcel(this, 0) }) { readInt() } == 1 }) { delay(250); drawn(true); break }; delay(300) } }
    key(size) { AndroidView({ c -> SurfaceView(c).apply { holder.setFixedSize(size.width, size.height); holder.addCallback(object : SurfaceHolder.Callback {
        override fun surfaceCreated(h: SurfaceHolder) { }
        override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, hh: Int) { if (w == size.width && hh == size.height) surface = h.surface }
        override fun surfaceDestroyed(h: SurfaceHolder) { surface = null; Line.ask(3) { } } }) } }, modifier) } }
