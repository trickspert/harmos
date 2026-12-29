package app.onemony
import android.os.IBinder
import android.os.Parcel
import android.os.Process
import java.io.File
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.TimeUnit

/**
 * Keeps the phone on its Wi-Fi when Android's framework ends. The program that speaks with the router (wpa_supplicant) ends with the framework, its client, and the addresses go with it. takeover.sh starts this one as root while
 * the framework is still there: it asks for the network the phone is on, and its password, and joins it again afterwards through the same interface as the framework (AIDL android.hardware.wifi.supplicant, whose calls keep
 * their numbers in every version). HarmonyOS notices nothing: its sockets are the phone's, and the address stays the same.
 * The name and the password stay in this program's memory; neither is written to a file or a log.
 */
object Wifi {
    /** `kind`, as Android counts them: 0 open, 2 WPA2 with a password, 4 WPA3 with a password, 6 enhanced open. */
    private class Net(val name: ByteArray, val kind: Int, val key: String, val hidden: Boolean)
    private class Way(val on: String, val address: String, val prefix: Int, val gate: String, val server: String, val mac: String)

    private fun log(t: String) { println("${java.time.LocalTime.now().withNano(0)} $t"); System.out.flush() }
    private fun run(vararg a: String): String { val p = ProcessBuilder(*a).redirectErrorStream(true).redirectInput(File("/dev/null")).start(); val t = StringBuilder(); val r = Thread { t.append(p.inputStream.bufferedReader().readText()) }.apply { start() }; if (!p.waitFor(8, TimeUnit.SECONDS)) p.destroyForcibly(); r.join(1000); return t.toString() }
    private fun ip(vararg a: String) = run("/system/bin/ip", *a).trim().also { if (it.isNotEmpty() && a[0] != "-4") log("ip ${a[0]} ${a[1]}: ${it.lines().first()}") }
    private fun of(on: String, n: String) = try { File("/sys/class/net/$on/$n").readText().trim() } catch (_: IOException) { "" }
    private fun service(n: String) = Class.forName("android.os.ServiceManager").getMethod("checkService", String::class.java).invoke(null, n) as IBinder?

    // ---- while Android is there ----
    /** The way out that Android has given this interface. */
    private fun way(on: String): Way? { val a = Regex("inet (\\d+\\.\\d+\\.\\d+\\.\\d+)/(\\d+)").find(ip("-4", "addr", "show", "dev", on)) ?: run { log("$on has no address (${of(on, "operstate").ifEmpty { "there is no $on" }})"); return null }; val gate = Regex("default via (\\S+) dev ${Regex.escape(on)}\\b").find(ip("-4", "route", "show", "table", "all"))?.groupValues?.get(1) ?: run { log("$on has an address, but no way out of it"); return null }
        val server = Regex("serverAddress: /?(\\d+\\.\\d+\\.\\d+\\.\\d+)").findAll(run("/system/bin/dumpsys", "wifi")).lastOrNull()?.groupValues?.get(1) ?: gate; return Way(on, a.groupValues[1], a.groupValues[2].toInt(), gate, server, of(on, "address")) }
    private fun bare(s: String) = if (s.length > 1 && s.startsWith('"') && s.endsWith('"')) s.substring(1, s.length - 1) else null
    private fun bytes(s: String) = bare(s)?.toByteArray() ?: s.chunked(2).map { it.toInt(16).toByte() }.toByteArray() // a name that is no text is written as numbers
    /** Every network Android knows, with its password: from its Wi-Fi service, which gives them to root, or else out of its file. */
    private fun known(): List<Net> = try { val m = Class.forName("android.net.wifi.IWifiManager\$Stub").getMethod("asInterface", IBinder::class.java).invoke(null, service("wifi"))!!; val ask = m.javaClass.methods.first { it.name == "getPrivilegedConfiguredNetworks" }
        val who = android.os.Bundle().apply { putParcelable("EXTRA_PARAM_KEY_ATTRIBUTION_SOURCE", android.content.AttributionSource.Builder(0).setPackageName("root").build()) }
        val l = ask.invoke(m, *ask.parameterTypes.mapIndexed { i, t -> if (t == android.os.Bundle::class.java) who else if (i == 0) "root" else null }.toTypedArray()) ?: throw IOException("it says nothing"); (l.javaClass.getMethod("getList").invoke(l) as List<*>).map { @Suppress("DEPRECATION") val c = it as android.net.wifi.WifiConfiguration; @Suppress("DEPRECATION") val k = c.allowedKeyManagement; Net(bytes(c.SSID), if (k[8]) 4 else if (k[9]) 6 else if (k[1]) 2 else if (k[0]) 0 else -1, c.preSharedKey ?: "", c.hiddenSSID) }.ifEmpty { throw IOException("it knows none") }
    } catch (e: Exception) { log("Android's Wi-Fi service does not tell: ${e.cause ?: e}"); file() }
    private fun file(): List<Net> = try { val d = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("/data/misc/apexdata/com.android.wifi/WifiConfigStore.xml")); val l = d.getElementsByTagName("WifiConfiguration"); (0 until l.length).flatMap { i -> val e = l.item(i) as org.w3c.dom.Element; val s = e.getElementsByTagName("string"); val t = (0 until s.length).map { s.item(it) as org.w3c.dom.Element }.associate { it.getAttribute("name") to it.textContent }; val n = e.getElementsByTagName("int"); val b = e.getElementsByTagName("boolean")
            (0 until n.length).map { n.item(it) as org.w3c.dom.Element }.filter { it.getAttribute("name") == "SecurityType" }.map { it.getAttribute("value").toInt() }.map { k -> Net(bytes(t["SSID"]!!), k, t["PreSharedKey"] ?: "", (0 until b.length).map { x -> b.item(x) as org.w3c.dom.Element }.any { x -> x.getAttribute("name") == "HiddenSSID" && x.getAttribute("value") == "true" }) } } } catch (e: Exception) { log("its file cannot be read: $e"); emptyList() }
    private fun current(): Net? { val t = run("/system/bin/cmd", "wifi", "status"); val name = Regex("(?m)^WifiInfo: SSID: (.*?), BSSID: ").find(t)?.groupValues?.get(1)?.let { bytes(it) } ?: return null; val kind = Regex("Security type: (-?\\d+)").find(t)?.groupValues?.get(1)?.toInt() ?: -1
        val l = known().filter { it.name.contentEquals(name) }; return (l.firstOrNull { it.kind == kind } ?: l.firstOrNull { it.key.isNotEmpty() } ?: l.firstOrNull())?.let { if (it.kind in listOf(0, 2, 4, 6)) it else { log("its kind of login (${it.kind}) cannot be done without Android"); null } } }

    // ---- without it ----
    /** One of the supplicant's objects. */
    private class Desk(val b: IBinder, val type: String) { fun <T> ask(call: Int, read: (Parcel) -> T, put: (Parcel) -> Unit): T { val d = Parcel.obtain(); val r = Parcel.obtain(); try { d.writeInterfaceToken(type); put(d); if (!b.transact(call, d, r, 0)) throw IOException("it does not know call $call"); r.readException(); return read(r) } finally { d.recycle(); r.recycle() } }
        fun tell(call: Int, put: (Parcel) -> Unit = {}) = ask(call, {}, put) }
    private const val SUPPLICANT = "android.hardware.wifi.supplicant.ISupplicant"
    /** Asks for the network as the framework does. The numbers are those of the calls in the interface's versions 1 to 5. */
    private fun join(on: String, n: Net) { Class.forName("android.os.ServiceManager").getMethod("waitForService", String::class.java).invoke(null, "$SUPPLICANT/default").let { b -> val top = Desk(b as? IBinder ?: throw IOException("there is no supplicant"), SUPPLICANT)
        val card = Desk(top.ask(2, { it.readStrongBinder() }) { it.writeString(on) }, "${SUPPLICANT}StaIface"); val x = Desk(card.ask(3, { it.readStrongBinder() }) {}, "${SUPPLICANT}StaNetwork"); x.tell(88) { it.writeByteArray(n.name) }; if (n.hidden) x.tell(87) { it.writeInt(1) }
        x.tell(75) { it.writeInt(when (n.kind) { 0 -> 4; 2 -> 2 or 256; 4 -> 1024; else -> 4194304 }) }; if (n.kind == 4 || n.kind == 6) x.tell(83) { it.writeInt(1) }; val word = bare(n.key)
        if (n.kind == 2) { if (word != null) x.tell(82) { it.writeString(word) } else x.tell(81) { it.writeByteArray(bytes(n.key)) } } else if (n.kind == 4) x.tell(85) { it.writeString(word ?: n.key) }
        x.tell(45); card.tell(7) { it.writeInt(1) } } }
    private const val TABLE = "1097"; private const val RULE = "17950" // before the last of Android's rules, which refuses all that has no network; takeover.sh takes it away
    private fun ways(w: Way) { val net = "${InetAddress.getByAddress(InetAddress.getByName(w.address).address.let { a -> val m = if (w.prefix == 0) 0 else -1 shl (32 - w.prefix); ByteArray(4) { i -> (a[i].toInt() and (m ushr (24 - 8 * i))).toByte() } }).hostAddress}/${w.prefix}"
        if ("inet ${w.address}/" !in ip("-4", "addr", "show", "dev", w.on)) ip("addr", "add", "${w.address}/${w.prefix}", "broadcast", "+", "dev", w.on); ip("route", "replace", net, "dev", w.on, "src", w.address, "table", TABLE); ip("route", "replace", "default", "via", w.gate, "dev", w.on, "src", w.address, "table", TABLE)
        if ("lookup $TABLE" !in ip("-4", "rule", "show")) ip("rule", "add", "from", "all", "lookup", TABLE, "pref", RULE) }
    /** Tells the router that the address is still in use, as Android does at half of its time: the router itself, and if it is silent everybody, as after a restart. How many seconds the address has now, or null. */
    private fun renew(w: Way): Long? = asked(w, false) ?: asked(w, true)
    private fun asked(w: Way, all: Boolean): Long? = try { DatagramSocket(null).use { s -> s.reuseAddress = true; s.bind(InetSocketAddress(68)); s.broadcast = true; s.soTimeout = 3000; val mac = w.mac.split(':').map { it.toInt(16).toByte() }.toByteArray(); val id = (System.nanoTime() ushr 7).toInt()
        val q = java.nio.ByteBuffer.allocate(300); q.put(byteArrayOf(1, 1, 6, 0)).putInt(id).putInt(0).put(if (all) ByteArray(4) else InetAddress.getByName(w.address).address); q.position(28); q.put(mac); q.position(236); q.putInt(0x63825363).put(byteArrayOf(53, 1, 3, 61, 7, 1)).put(mac).put(byteArrayOf(55, 4, 1, 3, 6, 51)); if (all) q.put(byteArrayOf(50, 4)).put(InetAddress.getByName(w.address).address); q.put(-1)
        s.send(DatagramPacket(q.array(), 300, InetSocketAddress(if (all) "255.255.255.255" else w.server, 67))); val a = DatagramPacket(ByteArray(1500), 1500); var time: Long? = null; for (i in 0 until 4) { s.receive(a); val b = java.nio.ByteBuffer.wrap(a.data, 0, a.length); if (a.length < 241 || b.getInt(4) != id) continue; var at = 240; var kind = 0; var left = 3600L
            while (at + 1 < a.length && a.data[at].toInt() != -1) { if (a.data[at].toInt() == 0) { at++; continue }; val n = a.data[at + 1].toInt() and 255; if (at + 2 + n > a.length) break; if (a.data[at].toInt() == 53) kind = a.data[at + 2].toInt(); if (a.data[at].toInt() == 51 && n == 4) left = b.getInt(at + 2).toLong() and 0xffffffffL; at += 2 + n }
            if (kind == 6) log("the router does not leave the phone its address"); if (kind == 5) time = left; break }; time } } catch (e: IOException) { null }

    /** FOLDER: takeover.sh's own. The mark `air` says that all is known that has to be asked before Android ends. */
    @JvmStatic fun main(a: Array<String>) { try { if (Process.myUid() != 0) throw SecurityException("this is for takeover.sh, as root"); val dir = File(a[0]); val on = Class.forName("android.os.SystemProperties").getMethod("get", String::class.java, String::class.java).invoke(null, "wifi.interface", "wlan0") as String
            val w = way(on); val n = if (w == null) null else current(); File(dir, "air").writeText("1"); if (w == null || n == null) { log(if (w == null) "the phone is on no Wi-Fi" else "its network is not known: HarmonyOS has no Wi-Fi"); return bye() }
            log("a network of kind ${n.kind} is kept, ${if (n.key.isEmpty()) "no password" else "with its password"}"); while (!File(dir, "stopped").exists() || File("/proc").list()!!.any { it[0].isDigit() && Store.read(File("/proc/$it/cmdline")).startsWith("system_server") }) Thread.sleep(100)
            Thread.sleep(700); var tries = 0; var next = 0L; var was = false
            while (true) { val up = of(on, "carrier") == "1"; if (!up) { if (was) log("the connection is gone"); was = false; if (tries++ < 8) { if (of(on, "address").let { it.isNotEmpty() && it != w.mac }) { ip("link", "set", on, "down"); ip("link", "set", on, "address", w.mac) }; ip("link", "set", on, "up"); try { join(on, n) } catch (e: Exception) { log("not yet: ${e.message ?: e}") } }; var i = 0; while (of(on, "carrier") != "1" && i++ < 60) Thread.sleep(250); continue }
                if (!was) { ways(w); was = true; tries = 0; next = 0; log("the phone is on its Wi-Fi again") }; val now = android.os.SystemClock.elapsedRealtime(); if (now >= next) { val t = renew(w); log(if (t == null) "the router has not confirmed the address" else "the router leaves the phone its address for $t s"); next = now + if (t == null) 300_000L else t.coerceIn(120, 86400) * 500 }; Thread.sleep(2000) }
        } catch (e: Throwable) { println(e.stackTraceToString()); bye() } }
    private fun bye() { System.out.flush(); Runtime.getRuntime().halt(0) }
}
