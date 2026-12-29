package app.onemony

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.system.*
import androidx.compose.runtime.*
import onemony.*
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/** Something long that a page shows: its steps, how far it is, how it ended. */
class Job(val title: String, val device: String?, val steps: List<String>, private val shares: List<Float>? = null, val pc: Boolean = false) {
    val number = ++count
    /** Long enough for a page and a notification of its own. */
    val big get() = shares != null
    var speed by mutableLongStateOf(0L); var left by mutableStateOf<Long?>(null); var waiting by mutableStateOf(false); val since = System.currentTimeMillis(); var again: (() -> Job)? = null
    /** How far it is in all, 0 to 1. */
    val whole: Float get() { if (done) return 1f; val p = part ?: 0f; val s = shares ?: return (step + p) / steps.size; return ((s.take(step).sum() + s.getOrElse(step) { 0f } * p) / s.sum()).coerceIn(0f, 1f) }
    var step by mutableIntStateOf(0); var part by mutableStateOf<Float?>(null); var detail by mutableStateOf(""); var error by mutableStateOf<String?>(null); var done by mutableStateOf(false)
    val log = mutableStateListOf<String>(); @Volatile var stop = false
    val running get() = !done && error == null
    companion object { private var count = 0 }
}

/** Where a new container's system comes from: HUAWEI's server, or a package the user has. */
class Firm(val name: String, val url: String? = null, val uri: Uri? = null, val pack: Pack? = null) {
    fun source(c: Context, stop: () -> Boolean, waiting: (Boolean) -> Unit): Source = if (url != null) NetSource(url, stop, waiting) else {
        val f = c.contentResolver.openFileDescriptor(uri!!, "r") ?: throw IOException(name); try { FileSource(android.os.ParcelFileDescriptor.AutoCloseInputStream(f).channel) } catch (e: IOException) { throw IOException(Store.say(c)(R.string.the_zip_cannot_be_read)) } }
}

/** Makes, copies and removes devices, and installs apps. One thing at a time, on a thread of its own. */
object Installer {
    val jobs = mutableStateListOf<Job>()
    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    class Stopped : IOException()
    private var app: Context? = null
    fun ready(c: Context) { app = c.applicationContext }

    private fun go(j: Job, clean: () -> Unit = {}, work: Job.() -> Unit): Job {
        jobs.add(0, j); if (j.big) Work.begin(app!!); while (jobs.size > 12 && !jobs.last().running) jobs.removeAt(jobs.size - 1)
        worker.execute { try { j.work(); main.post { j.part = 1f; j.done = true } } catch (e: Throwable) { android.util.Log.w("msh", j.title, e); try { clean() } catch (x: Exception) { }; main.post { j.error = if (e is Stopped) "stopped" else e.message ?: "$e" } } }
        return j
    }
    private fun Job.at(n: Int, d: String = "") { if (stop) throw Stopped(); main.post { step = n; part = null; detail = d } }
    private fun Job.on(p: Float?, d: String) { if (stop) throw Stopped(); main.post { part = p; detail = d } }

    fun free(c: Context) = StatFs(c.filesDir.path).availableBytes
    private fun link(f: File) = java.nio.file.Files.isSymbolicLink(f.toPath())

    /** toybox' cp keeps links, times and the labels of HarmonyOS (extended attributes). */
    private fun Job.copy(from: File, to: File) { val p = ProcessBuilder("/system/bin/cp", "-a", from.path, to.path).redirectErrorStream(true).start(); val o = StringBuilder(); val t = Thread { try { p.inputStream.bufferedReader().forEachLine { if (o.length < 2000) o.append(it).append('\n') } } catch (e: IOException) { } }; t.start(); while (!p.waitFor(200, TimeUnit.MILLISECONDS)) if (stop) { p.destroyForcibly(); throw Stopped() }; t.join(300)
        if (p.exitValue() != 0) throw IOException("cp ${from.name}: " + o.toString().trim().lines().lastOrNull().orEmpty().take(200)) }
    fun size(c: Context, f: File): Long = try { val p = ProcessBuilder("/system/bin/du", "-s", "-k", f.path).redirectErrorStream(false).start(); val t = p.inputStream.bufferedReader().readText(); p.waitFor(); t.trim().substringBefore('\t').substringBefore(' ').toLongOrNull()?.times(1024) ?: 0 } catch (e: IOException) { 0 }

/** HarmonyOS leaves folders that not even their owner may enter (0000, 0555); as the owner the app may open them. */
    private fun enter(f: File) { val m = Os.lstat(f.path).st_mode; if (OsConstants.S_ISDIR(m) && m and 0x1c0 != 0x1c0) Os.chmod(f.path, m and 0xfff or 0x1c0) else if (OsConstants.S_ISREG(m) && m and 0x100 == 0) Os.chmod(f.path, m and 0xfff or 0x100) }
    private fun reach(f: File) { if (link(f)) return; enter(f); if (f.isDirectory) f.listFiles()?.forEach { reach(it) } }
    /** Removes all it can, and only then says what would not go. */
    private fun wipe(f: File) { var bad: IOException? = null; if (!link(f) && f.isDirectory) { try { enter(f) } catch (e: ErrnoException) { }; f.listFiles()?.forEach { try { wipe(it) } catch (e: IOException) { bad = bad ?: e } } }; if (!f.delete() && (f.exists() || link(f))) throw bad ?: IOException("cannot delete ${f.name}") }

    /** What an interrupted creation or removal has left: folders that never became a device, or no longer are one. */
    fun tidy(c: Context) { if (jobs.any { it.running }) return; val rest = c.filesDir.listFiles()?.filter { it.name.startsWith("part.") || it.name.startsWith("gone.") } ?: return; if (rest.isNotEmpty()) worker.execute { rest.forEach { try { wipe(it) } catch (e: IOException) { } } } }

    /**
     * A new container out of an update package. The package is read once from front to back, from the server or the file, and never stored: each image lies on the phone only until its files are taken out,
     * and while that happens the next one already comes in.
     */
    fun install(c: Context, from: Firm, name: String, kind: String, say: Say): Job {
        val id = Fleet.fresh(Store.all(c).map { it.id } + jobs.filter { it.running }.mapNotNull { it.device } + (c.filesDir.list()?.toList() ?: emptyList())); val part = File(c.filesDir, "part.$id"); val net = from.url != null
        val j = Job(name, id, listOf(say(R.string.check_the_firmware), if (net) say(R.string.download_and_unpack) else say(R.string.unpack), say(R.string.unpack_the_rest), say(R.string.adapt_it_to_the_phone), say(R.string.make_the_security_chip), say(R.string.finish)), if (net) listOf(1f, 90f, 5f, 2f, 1f, 1f) else listOf(1f, 80f, 15f, 2f, 1f, 1f), kind == "pc")
        j.again = { install(c, from, name, kind, say) }; val hands = java.util.concurrent.Executors.newSingleThreadExecutor()
        return go(j, { hands.shutdownNow(); hands.awaitTermination(60, TimeUnit.SECONDS); if (part.exists()) wipe(part) }) {
            at(0); val s = from.source(c, { stop }) { w -> main.post { waiting = w } }; val pack = Firmware.look(s); val need = Firmware.room(pack.offer?.kind ?: kind).first; if (free(c) < need) throw IOException(say(R.string.not_enough_space_needed, Meter.size(need)))
            val root = File(part, "root"); if (!root.mkdirs()) throw IOException("$root"); var now: java.util.concurrent.Future<*>? = null; var what = ""
            fun take(n: String, f: File) { if (stop) throw Stopped(); if (n.startsWith("updater")) Firmware.ramdisk(f, File(part, "recovery").also { it.mkdirs() })
                else { val all = n == "system"; val e = android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { Image.unpack(it.fd, if (all) "system" else "", if (all) "" else "/$n", root.path, "/sys_prod/variant/region_comm/china/ai_model/llm", object : Image.Ear { override fun at(bytes: Long, name: String): Boolean { what = "$n  ${Meter.size(bytes)}"; return !stop } }) }; if (stop) throw Stopped(); if (e.isNotEmpty()) throw IOException("$n: $e") }; if (!f.delete()) throw IOException("$f"); what = "" }
            fun rest() { try { now?.get() } catch (e: java.util.concurrent.ExecutionException) { throw e.cause ?: e } }
            at(1); var seen = 0L; var then = System.nanoTime(); var pace = 0.0
            Firmware.unpack(s, pack, part, { n -> if (stop) throw Stopped(); val t = System.nanoTime(); if (t - then > 700_000_000L) { val v = (n - seen) / ((t - then) / 1e9); pace = if (pace == 0.0) v else pace * .8 + v * .2; seen = n; then = t; val v2 = pace; main.post { speed = v2.toLong(); left = if (v2 > 1) ((pack.packed - n) / v2).toLong() else null }; on(n.toFloat() / pack.packed, "${Meter.size(n)} / ${Meter.size(pack.packed)}") } }) { n, f -> rest(); now = hands.submit { take(n, f) } }
            main.post { speed = 0; left = null }; at(2); while (now?.isDone == false) { on(null, what); Thread.sleep(300) }; rest(); hands.shutdown(); if (!File(part, "recovery/bin/updater").exists()) log("no recovery program")
            at(3); val k = pack.offer?.kind ?: Firmware.kind(root); val mine = { java.util.zip.GZIPInputStream(c.assets.open("msh.bin").buffered()) }; Firmware.adjust(part, k, mine).forEach { log(it) }; mine().use { Firmware.lay(it, "recovery", File(part, "recovery")) }
            at(4); Chip.provision(File(root, "dev/msh_tee"))
            at(5); val conf = Fleet.adopt("", k, name); conf[Fleet.VERSION] = pack.offer?.version ?: pack.version; conf[Fleet.MODEL] = pack.offer?.name ?: pack.model.substringBefore(';'); val r = born(c, k, if (net) "net" else "file"); r[Record.VERSION] = conf[Fleet.VERSION]; r[Record.MODEL] = conf[Fleet.MODEL]; r[Record.PACKAGE] = pack.version; r[Record.CODES] = pack.model; r[Record.SOURCE] = pack.offer?.id ?: from.name; r[Record.SIZE] = "${pack.size}"; Record.write(part, r); val to = Store.folder(c, id); if (!part.renameTo(to)) throw IOException("$to"); Store.write(Store.confFile(c, id), conf.toString())
        }
    }
    private fun Job.log(t: String) { main.post { log.add(t) } }

    /**
     * A new device. The system files are the ones of `from`, through links; what is changed for each device is copied. Without `data` it starts with the setup guide and gets a security chip of its own;
     * with `data` it is a copy of `from` as it is now, and then the copy of the chip's secrets has to go with it: they open what is stored there.
     */
    fun create(c: Context, from: Device, name: String, data: Boolean, say: Say): Job {
        val all = Store.all(c); val id = Fleet.fresh(all.map { it.id } + (c.filesDir.list()?.toList() ?: emptyList())); val base = all.first { it.id == (from.base ?: from.id) }; val part = File(c.filesDir, "part.$id")
        val j = Job(name, id, listOf(say(R.string.check), say(R.string.link_the_system), say(R.string.prepare_its_own_files), if (data) say(R.string.copy_apps_and_data) else say(R.string.make_the_security_chip), say(R.string.finish)))
        return go(j, { if (part.exists()) wipe(part) }) {
            at(0); val source = Store.folder(c, base.id); val mine = Store.folder(c, from.id); if (!File(source, "root/system/bin/init").exists()) throw IOException(say(R.string.the_system_to_build_on))
            if (data && Store.running().containsKey(from.id)) throw IOException(say(R.string.switch_the_device_off_first))
            val need = (if (data) size(c, File(mine, "root/data")) else 0L) + (400L shl 20); if (free(c) < need) throw IOException(say(R.string.not_enough_space_needed, Meter.size(need)))
            val root = File(part, "root"); if (!root.mkdirs()) throw IOException("$root"); Os.symlink(File(source, "root").path, File(part, "base").path)
            at(1); val copies = ArrayList<String>(); var links = 0
            fun lay(path: String) { val dir = File(source, if (path.isEmpty()) "root" else "root/$path"); val to = if (path.isEmpty()) root else File(root, path); if (path.isNotEmpty() && !to.isDirectory && !to.mkdirs()) throw IOException("$to")
                for (f in dir.listFiles() ?: throw IOException("$dir")) { val p = if (path.isEmpty()) f.name else "$path/${f.name}"; if (link(f)) { Os.symlink(Os.readlink(f.path), File(root, p).path); continue }
                    when (Fleet.how(p, f.isDirectory)) { Fleet.How.SKIP -> {}; Fleet.How.DESCEND -> lay(p); Fleet.How.COPY -> copies += p; Fleet.How.LINK -> { Os.symlink(f.path, File(root, p).path); links++ } } } }
            lay(""); on(1f, "$links")
            at(2); copies.forEachIndexed { i, p -> on(i / copies.size.toFloat(), p.substringAfterLast('/')); val f = File(source, "root/$p"); if (f.isDirectory) copy(f, File(root, p).parentFile!!) else { copy(f, File(root, p)) } }
            // the firmware's untouched files, kept beside the root folder, and the recovery program
            for (n in listOf("hw_defaults.para", "display_manager_config.xml")) File(source, n).let { if (it.exists()) { copy(it, File(part, n)); copy(it, File(root, if (n.endsWith(".para")) "sys_prod/etc/param/$n" else "sys_prod/etc/window/resources/$n")) } }
            File(source, "recovery").let { if (it.isDirectory) { on(null, "recovery"); copy(it, part); for (n in listOf("log", "tmp")) File(part, "recovery/$n").listFiles()?.forEach { x -> wipe(x) } } }
            for (d in listOf("sys/class/input", "sys/dev/char", "sys/devices/virtual/input")) File(root, d).listFiles()?.forEach { wipe(it) } // the devices of the running one
            at(3)
            if (data) { val was = free(c); val full = need - (400L shl 20); val t = java.util.Timer(true); t.schedule(object : java.util.TimerTask() { override fun run() { try { val n = was - free(c); on(if (full > 0) (n.toFloat() / full).coerceIn(0f, .99f) else null, "${Meter.size(n.coerceAtLeast(0))} / ${Meter.size(full)}") } catch (e: Stopped) { cancel() } } }, 500, 500)
                try { reach(File(mine, "root/data")); copy(File(mine, "root/data"), root); File(root, "dev").mkdirs(); copy(File(mine, "root/dev/msh_tee"), File(root, "dev")) } finally { t.cancel() } }
            else { on(null, ""); File(root, "data").mkdirs(); File(root, "dev").mkdirs(); File(root, ".fake/proc/dsmm/developer").delete(); Chip.provision(File(root, "dev/msh_tee")); for (n in listOf("dev/bus/usb/001")) File(root, n).mkdirs() }
            at(4); val conf = Fleet.beside(Device(from.id, Store.conf(c, from.id)), name)
            // its files are those of the container it is built on, and so is their state
            val r = born(c, conf[Settings.KIND], if (data) "copy" else "shared"); val b = Record.read(source); r[Record.FROM] = from.id; for (k in listOf(Record.LEVEL, Record.PARTS, Record.APP, Record.VERSION, Record.MODEL, Record.PACKAGE, Record.CODES, Record.SOURCE, Record.SIZE)) r[k] = b[k]; for (n in listOf("laid", "original")) File(source, n).let { if (it.exists()) copy(it, part) }; Record.write(part, r); val to = Store.folder(c, id); if (!part.renameTo(to)) throw IOException("$to"); Store.write(Store.confFile(c, id), conf.toString())
        }
    }

    /** Takes a device away, all of it. The page has asked before; a device others are built on, and the two old ones, stay. */
    fun remove(c: Context, d: Device, say: Say): Job { val id = d.id
        return go(Job(d.name, null, listOf(say(R.string.deleting)))) { if (Fleet.users(id, Store.all(c)).isNotEmpty()) throw IOException(say(R.string.other_containers_use_this_system)); if (Store.running().containsKey(id)) throw IOException(say(R.string.switch_it_off_first))
            at(0, d.name); val gone = File(c.filesDir, "gone.$id." + System.currentTimeMillis()); if (!Store.folder(c, id).renameTo(gone)) throw IOException(id); Store.confFile(c, id).delete(); Store.parameters(c, id).delete(); Store.picture(c, id).delete(); Tree(c, id).forget(); wipe(gone) } }

    // ---- apps ----
    fun name(c: Context, u: Uri): String = try { c.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } } catch (e: Exception) { null } ?: u.lastPathSegment ?: "app.hap"

    /** Where packages wait for HarmonyOS: only its own bundle manager can install them, and while it runs there is no Android, so no Onemony either. Host.kt hands them over when the home screen has come. */
    private fun waiting(c: Context, id: String) = File(Store.root(c, id), "data/local/tmp/onemony-apps")
    class Waiting(val folder: File, val name: String)
    fun apps(c: Context, id: String): List<Waiting> = (waiting(c, id).listFiles() ?: emptyArray()).filter { File(it, "name").isFile }.sortedBy { it.name }.map { Waiting(it, Store.read(File(it, "name"))) }
    fun forget(w: Waiting) = wipe(w.folder)
    /** What HarmonyOS said of the last ones. */
    fun installed(c: Context, id: String) = Store.read(File(Store.folder(c, id), "run/apps.log")).lines().filterNot { it.isBlank() || it.startsWith("HiLogBase:") || it.startsWith("HiLogAdapter_init") }

    /** One package: its name, where it comes from, and its SHA-256 if that is known beforehand. */
    private class Piece(val name: String, val sha: String? = null, val size: Long = 0, val open: () -> java.io.InputStream)
    /**
     * Apps for HarmonyOS that Onemony can fetch by itself, each from the page of those who make it, in exactly the version that was looked at: another file is refused. They are not part of Onemony.
     * keyboard: the bundle that becomes HarmonyOS' keyboard once it is installed (Host.kt). words: a file with texts of the app's that are exchanged (Words.kt), and it is told to run on phones too. Fenwing was made for tablets, with its texts in Chinese alone; BrowserCat searches with Bing unless told otherwise, here with Google.
     */
    class Part(val url: String, val sha: String, val size: Long)
    enum class Gift(val title: String, val text: Int, val license: String, val keyboard: String?, val words: String?, vararg val parts: Part) {
        BROWSER("BrowserCat 2.1.1", R.string.gift_browser, "MIT", null, "browsercat.google", Part("https://github.com/awaLiny2333/LinysBrowser_NEXT/releases/download/v2.1.1-beta/home-default-unsigned.hap", "6440174bfc5a7cf3724453fc5ee1e2b5fdbe1ea527818096e9240b4685e9d5c3", 1983120)),
        FENWING("Fenwing 1.4.0-dev.29", R.string.gift_fenwing, "MPL-2.0", null, "fenwing.en",
            Part("https://github.com/qiorz/fenwing/releases/download/v1.4.0-dev.29/fenwing-1.4.0-dev.29-entry-unsigned.hap", "4efb6194bcaf447070b71f5a7b3b655d1f4df8a9c0cba385cf52d22e60859dfb", 4715508),
            Part("https://github.com/qiorz/fenwing/releases/download/v1.4.0-dev.29/fenwing-1.4.0-dev.29-gecko-unsigned.hsp", "00fbfe1440bda29e396a6097e3a4128020bcedf507706680ce73e4576926b2dd", 295581179)),
        KEYBOARD("Fcitx5 1.0.0", R.string.gift_keyboard, "GPL-3.0", "org.fcitx.fcitx5.harmony", null, Part("https://github.com/fcitx-contrib/fcitx5-harmony/releases/download/latest/fcitx5-harmony-arm64-v8a.hap", "21ad3877682fa307bfdce27ffd4a5a3a122457829948b5affc5d7962cce182e5", 64744332));
        val size get() = parts.sumOf { it.size } }
    fun gift(c: Context, id: String, g: Gift, say: Say) = lay(c, id, g.parts.map { p -> Piece(if (g.parts.size == 1) g.title + ".hap" else p.url.substringAfterLast('/'), p.sha, p.size) { val u = java.net.URL(p.url).openConnection() as java.net.HttpURLConnection; u.connectTimeout = 15000; u.readTimeout = 30000; if (u.responseCode != 200) { u.disconnect(); throw IOException(say(R.string.gift_not_there, "${u.responseCode}")) }; if (u.url.protocol != "https") throw IOException("${u.url}"); u.inputStream } }, g.title, g.keyboard, say,
        if (g.words == null) emptyMap() else Words.list(c.assets.open(g.words).use { String(it.readBytes()) }).let { w -> mapOf("module.json" to { b -> Words.phones(b) }, "ets/modules.abc" to { b -> Words.put(b, w) }) })

    /** HAP and HSP files, or an .app package, which is a zip of them. What nobody has signed is signed here. What somebody has signed is laid ready twice, as it is and with the phone's own key, for the case that this HarmonyOS does not accept theirs. */
    fun hap(c: Context, id: String, files: List<Uri>, say: Say): Job { val p = files.map { u -> val n = name(c, u); Piece(n) { c.contentResolver.openInputStream(u) ?: throw IOException(n) } }; return lay(c, id, p, p.joinToString { it.name }, null, say, emptyMap()) }
    private fun lay(c: Context, id: String, files: List<Piece>, title: String, keyboard: String?, say: Say, edits: Map<String, (ByteArray) -> ByteArray>): Job {
        val part = File(waiting(c, id), System.currentTimeMillis().toString(36)); val given = File(part, "given"); val signed = File(part, "signed")
        return go(Job(title, id, listOf(say(if (files.any { it.sha != null }) R.string.gift_fetch else R.string.hand_over_the_files), say(R.string.check_the_signature))), { if (part.exists()) wipe(part) }) {
            at(0); if (!given.mkdirs()) throw IOException("$given"); for (f in listOf(part.parentFile!!, part, given)) Os.chmod(f.path, 511); var n = 0
            fun put(i: java.io.InputStream, as_: String, of: Long = 0) { val f = File(given, "${n++}-" + as_.substringAfterLast('/').filter { it.isLetterOrDigit() || it in "._-" }.takeLast(80)); f.outputStream().use { o -> val b = ByteArray(1 shl 16); var all = 0L; while (true) { val k = i.read(b); if (k < 0) break; o.write(b, 0, k); all += k; if (of in 1 until all) throw IOException(say(R.string.gift_other_file)); if (all and 0xfffff < b.size) on(if (of > 0) all.toFloat() / of else null, "${f.name}  ${Meter.size(all)}") } }; Os.chmod(f.path, 420) }
            for (x in files) x.open().use { i ->
                if (x.sha != null) { val m = java.security.MessageDigest.getInstance("SHA-256"); put(java.security.DigestInputStream(i, m), x.name, x.size); if (m.digest().joinToString("") { "%02x".format(it) } != x.sha) throw IOException(say(R.string.gift_other_file)) }
                else if (x.name.endsWith(".app", true)) ZipInputStream(i.buffered()).use { z -> while (true) { val e = z.nextEntry ?: break; if (!e.isDirectory && (e.name.endsWith(".hap", true) || e.name.endsWith(".hsp", true))) put(z, e.name) } } else put(i, x.name.let { if (it.endsWith(".hap", true) || it.endsWith(".hsp", true)) it else "$it.hap" }) }
            if (n == 0) throw IOException(say(R.string.no_hap_inside))
            at(1); val key = keys(c); val known = Signer.trusted(security(c, id), key); val all = given.listFiles()!!.sortedBy { it.name }; val own = all.any { !Signer.signed(it) }; if (own && !known) throw IOException(say(R.string.packages_without_a_signature_need))
            if (known) { if (!signed.mkdirs()) throw IOException("$signed"); Os.chmod(signed.path, 511); val may = all.groupBy({ Signer.about(it).bundle }, { Signer.about(it).permissions }).mapValues { it.value.flatten().distinct() }
                all.forEachIndexed { k, f -> val t = File(signed, f.name); Signer.hap(f, t, key, may[Signer.about(f).bundle]!!, edits) { on((k + it) / all.size, f.name) }; Os.chmod(t.path, 420) }; if (own) wipe(given) }
            if (keyboard != null) { Store.write(File(part, "keyboard"), keyboard); Os.chmod(File(part, "keyboard").path, 420) }; Store.write(File(part, "name"), title); Os.chmod(File(part, "name").path, 420) } }
    private fun keys(c: Context) = Signer.keys(File(c.filesDir, "devices/sign")); private fun security(c: Context, id: String) = File(Store.root(c, id), "system/etc/security")
    // ---- what a container is made of, and bringing it up to date (shared/.../Upgrade.kt) ----
    fun version(c: Context): String { val p = c.packageManager.getPackageInfo(c.packageName, 0); return "${p.versionName} (${p.longVersionCode})" }
    private fun archive(c: Context) = java.util.zip.GZIPInputStream(c.assets.open("msh.bin").buffered(1 shl 16), 1 shl 16)
    @Volatile private var hash: String? = null
    /** The name of the files this app lays into containers. */
    fun parts(c: Context): String = hash ?: java.security.MessageDigest.getInstance("SHA-256").let { m -> c.assets.open("msh.bin").use { i -> val b = ByteArray(1 shl 16); while (true) { val k = i.read(b); if (k < 0) break; m.update(b, 0, k) } }; m.digest().take(8).joinToString("") { "%02x".format(it) } }.also { hash = it }
    private fun born(c: Context, kind: String, way: String): Settings { val r = Settings(); val app = version(c); r[Record.MADE] = "${System.currentTimeMillis()}"; r[Record.MADE_APP] = app; r[Record.MADE_LEVEL] = "${Upgrade.LEVEL}"; r[Record.MADE_PARTS] = parts(c); r[Record.ANDROID] = "${android.os.Build.VERSION.RELEASE} (${android.os.Build.VERSION.SDK_INT})"; r[Record.KERNEL] = Os.uname().release; r[Record.WAY] = way; r[Record.KIND] = kind
        r[Record.LEVEL] = "${Upgrade.LEVEL}"; r[Record.PARTS] = parts(c); r[Record.APP] = app; return r }
    /** Whether the next start brings this container, or the one it is built on, up to date. */
    fun due(c: Context, d: Device) = listOfNotNull(d.id, d.base).any { Upgrade.due(Record.read(Store.folder(c, it)), parts(c)) }
    /** How far an upgrade is: the container (this one, or the one it is built on), the part, files done and in all, the whole from 0 to 1. */
    fun interface Eye { /** An upgrade is about to begin; false: the user does not want it now. */ fun may(name: String): Boolean = true
        fun see(name: String, part: Upgrade.Part, done: Int, of: Int, whole: Float) }
    /** What went wrong, in words, out of what the system said (Record.FAILED keeps that). */
    fun cause(m: String, say: Say) = when { "ENOSPC" in m || "No space" in m -> say(R.string.android_has_too_little_free)
        "ENOENT" in m || "NoSuchFile" in m -> say(R.string.a_file_the_container_needs); "cut off" in m || "ZipException" in m || "gzip" in m -> say(R.string.the_files_onemony_brings_cannot); else -> say(R.string.an_error_came_up_during) }
    fun plain(c: Context, m: String) = m.replace(c.filesDir.path + "/", "")
    /** Before HarmonyOS starts: the container becomes what this app expects, first the one it is built on; and HarmonyOS learns whose apps it takes. Gives what is to be told if it must not start; NOT_NOW if the user has called the upgrade off: then nothing has been touched. */
    @JvmField val NOT_NOW = Refusal("", "", null, null, false)
    @JvmStatic fun before(c: Context, id: String, conf: Settings, eye: Eye): Refusal? { val say = Store.say(c); val app = version(c)
        try { val all = listOfNotNull(conf[Settings.BASE].ifEmpty { null }, id).filter { Upgrade.due(Record.read(Store.folder(c, it)), parts(c)) }
            if (all.isNotEmpty() && !eye.may(Store.conf(c, id)[Settings.NAME].ifEmpty { id })) return NOT_NOW
            all.forEachIndexed { k, x -> val dir = Store.folder(c, x); val name = Store.conf(c, x)[Settings.NAME].ifEmpty { x }; if (free(c) < 200L shl 20) throw IOException("No space left")
                Upgrade.run(Upgrade.Box(dir, conf[Settings.KIND], Store.confFile(c, x)), File(c.filesDir, "devices/$x.backup"), app, parts(c), System.currentTimeMillis(), ear = { p, n, of -> eye.see(name, p, n, of, (k + p.whole(n, of)) / all.size) }) { archive(c) }; android.util.Log.i("msh", "$x upgraded") }
        } catch (e: Upgrade.Newer) { val a = e.app.substringBefore(' '); val b = app.substringBefore(' ')
            return Refusal(say(R.string.onemony_needs_an_update), say(R.string.this_container_was_used_with, a, b), null, null, false)
        } catch (e: Exception) { android.util.Log.w("msh", "upgrade", e); val m = e.message ?: "$e"
            return Refusal(say(R.string.the_container_could_not_be), say(R.string.harmonyos_was_not_started_its), cause(m, say), plain(c, m), true) }
        try { Signer.trust(security(c, id), keys(c)) } catch (e: Exception) { android.util.Log.w("msh", "trust", e) }; return null }

}
