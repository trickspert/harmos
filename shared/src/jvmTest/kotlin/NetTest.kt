import com.sun.net.httpserver.HttpServer
import onemony.NetSource
import java.io.IOException
import java.io.InterruptedIOException
import java.net.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlin.test.*

/** The download in parts, against a server that breaks connections, refuses and is slow. */
class NetTest {
    private val data = Random(7).nextBytes(41_234_567); private val asked = AtomicInteger(); private val now = AtomicInteger(); private val most = AtomicInteger(); @Volatile private var tag = "\"a\""; @Volatile private var bad = false; @Volatile private var down = false
    /** Large parts wait here for each other: how many come side by side must not depend on how quickly the computer answers itself. */
    @Volatile private var meet: CountDownLatch? = null
    private val pool = Executors.newCachedThreadPool(); private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply { executor = pool; createContext("/") { x -> val k = asked.incrementAndGet(); most.accumulateAndGet(now.incrementAndGet(), ::maxOf); try {
        val (a, b) = Regex("bytes=(\\d+)-(\\d*)").find(x.requestHeaders.getFirst("Range"))!!.destructured.let { (a, b) -> a.toInt() to (b.toIntOrNull() ?: (data.size - 1)) }
        if (down || bad && k % 7 == 3) { x.sendResponseHeaders(503, -1) } else { x.responseHeaders.add("ETag", tag); x.responseHeaders.add("Content-Range", "bytes $a-$b/${data.size}"); val n = b - a + 1; if (n > 1 shl 20) meet?.let { it.countDown(); it.await(5, TimeUnit.SECONDS) }; x.sendResponseHeaders(206, n.toLong()); if (bad) Thread.sleep(Random.nextLong(30)); x.responseBody.write(data, a, if (bad && k % 5 == 1) n / 3 else n) } } catch (e: IOException) { } finally { now.decrementAndGet(); try { x.close() } catch (e: Exception) { } } }; start() }
    private fun source(stop: () -> Boolean = { false }, wait: (Boolean) -> Unit = {}, patience: Long = 20_000) = NetSource("https://update.dbankcdn.com/x.zip", stop, wait, patience, dial = { URL("http://127.0.0.1:${server.address.port}${it.file}").openConnection() as HttpURLConnection })
    @AfterTest fun end() { server.stop(0); pool.shutdownNow() }

    @Test fun whole() { val s = source(); assertEquals(data.size.toLong(), s.size); meet = CountDownLatch(5); assertContentEquals(data, s.open(0).use { it.readBytes() }); assertTrue(most.get() > 4, "side by side: $most"); assertContentEquals(data.copyOfRange(12_345_678, data.size), s.open(12_345_678).use { it.readBytes() }) }
    @Test fun broken() { val s = source(); bad = true; assertContentEquals(data, s.open(0).use { it.readBytes() }) }
    @Test fun littleLook() { val s = source(); val k = asked.get(); val b = ByteArray(56); s.open(20_000_000).use { var n = 0; while (n < 56) n += it.read(b, n, 56 - n) }; Thread.sleep(300); assertEquals(1, asked.get() - k); assertContentEquals(data.copyOfRange(20_000_000, 20_000_056), b) }
    @Test fun changed() { val s = source(); s.open(0).use { it.read(ByteArray(300_000)); tag = "\"b\""; assertFailsWith<IOException> { it.readBytes() } } }
    @Test fun stopped() { var x = false; val s = source({ x }); s.open(0).use { it.read(ByteArray(1000)); x = true; assertFailsWith<InterruptedIOException> { it.readBytes() } }; Thread.sleep(700); assertEquals(0, Thread.getAllStackTraces().keys.count { it.name == "part" && it.isAlive }) }
    @Test fun outage() { val told = mutableListOf<Boolean>(); val s = source(wait = { told.add(it) }); s.open(0).use { i -> val n = i.read(ByteArray(1000)); down = true; Thread { Thread.sleep(2500); down = false }.start(); assertEquals(data.size - n, i.readBytes().size) }; assertEquals(listOf(true, false), told) }
    @Test fun gone() { val s = source(patience = 1500); s.open(0).use { it.read(ByteArray(1000)); down = true; assertFailsWith<IOException> { it.readBytes() } } }
}
