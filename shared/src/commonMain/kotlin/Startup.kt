package onemony

/** How far HarmonyOS' start is: 0 to 1, the program started last, programs started so far, and its own milestones reached out of those it waits for. */
data class Load(val part: Float, val program: String, val programs: Int, val steps: Int, val of: Int)

/** Why a start cannot succeed. `program`: which one ended; `how`: "signal 11", "code 1"; `lines`: what the system said, as it stands. */
class Fault(val kind: Kind, val program: String, val how: String, val lines: List<String>) {
    enum class Kind {
        /** The driver does not know this GPU, or there is none it could drive. */ GPU,
        /** A program without which there is no picture has ended by itself, was started again, and has ended again. */ CRASH,
        /** The same, but ended from outside: Android does that to apps with many processes. */ KILLED,
        /** HarmonyOS' first program did not get going. */ RUNTIME,
        /** The main user, whose home screen it is, is made, taken back and made anew without end: an app that belongs to it, mostly the home screen itself, cannot be installed. */ USER,
    }
}

/**
 * Follows a start in the kernel's log (run/kmsg), in which HarmonyOS' init tells what it starts, what has ended, and which of its milestones ("bootevent") are reached; and in the GPU driver's log.
 * Only what the system itself says makes a fault, never how long something takes: the first start of a new container, or its setup, may take as long as it likes.
 */
class Startup {
    private val started = LinkedHashSet<String>(); private val wanted = HashSet<String>(); private val reached = HashSet<String>(); private var rest = ""; private var program = ""; private var top = 0f
    private val own = HashMap<String, Int>(); private val shot = HashMap<String, Int>(); private val quit = HashMap<String, Int>(); private val made = HashMap<String, Int>()
    /** HarmonyOS has said that it is up, or its lock screen or home screen stands: what ends after that is no matter of the start. */
    var up = false; private set
    /** Its own boot animation is over, so its home screen or setup can be seen. */
    var clear = false; private set
    /** The start cannot succeed; the first such reason. */
    var fault: Fault? = null; private set
    /** The last program needed for a picture that ended by itself, also if it was only once. */
    var last: Fault? = null; private set

    /** More of the kernel's log. Its entries are not always lines of their own; the last one may be incomplete and waits for the next call. */
    fun feed(more: String) {
        val t = rest + more; val at = entry.findAll(t).map { it.range.first }.toList()
        if (at.isEmpty()) { rest = t.takeLast(MOST); return }
        val whole = if (more.isEmpty()) t.length else at.last(); for (i in at.indices) { val end = if (i + 1 < at.size) at[i + 1] else t.length; if (end <= whole) one(t.substring(at[i], end)) }
        rest = if (whole == t.length) "" else t.substring(whole).take(MOST)
    }
    private fun one(e: String) {
        begun.find(e)?.let { program = it.groupValues[1]; started += program; return }
        awaited.find(e)?.let { wanted += it.groupValues[1]; return }
        if ("All boot events are fired" in e) { up = true; clear = true; return }
        mark.find(e)?.let { val n = it.groupValues[1]; reached += n; if (n == "bootanimation.finished") clear = true; if (n == "lockscreen.ready" || n == "launcher.ready") up = true; return }
        user.find(e)?.let { val n = it.groupValues[1]; val c = (made[n] ?: 0) + 1; made[n] = c; if (c >= AGAIN && !up && fault == null) fault = Fault(Fault.Kind.USER, "", "its main user was made $c times over", listOf(e.trim())); return }
        val x = ended.find(e) ?: return; val (n, how, k) = x.destructured; if (up || n !in vital || how == "signal" && k == "15") return
        // it says that all is well, but it is one that never ends in a good start: the one that draws does this when it finds no GPU, and init starts it for ever
        if (how == "code" && k == "0") { val c = (quit[n] ?: 0) + 1; quit[n] = c; if (c >= 3 && fault == null) fault = Fault(Fault.Kind.CRASH, n, "code 0", listOf("$n: code 0")); return }
        val line = "$n: $how $k"; val killed = how == "signal" && k == "9"; val c = (if (killed) shot else own).let { m -> ((m[n] ?: 0) + 1).also { m[n] = it } }; val f = Fault(if (killed) Fault.Kind.KILLED else Fault.Kind.CRASH, n, "$how $k", listOf(line))
        // init itself ends the others when one of them has ended, so being killed counts only where none ended by itself
        if (!killed) last = f; if (fault == null && (if (killed) c >= 3 && own.isEmpty() else c >= 2)) fault = f
    }
    /** What the GPU driver has written in this start. */
    fun driver(log: String) { if (up || fault != null) return; val l = log.lines().firstOrNull { unknown.containsMatchIn(it) } ?: return; fault = Fault(Fault.Kind.GPU, "render_service", "", listOf(l.trim())) }
    /** There is no GPU of the kind the driver is for, and the program that draws has been started. */
    fun without(gpu: String) { if (!up && fault == null && "render_service" in started) fault = Fault(Fault.Kind.GPU, "render_service", "", listOf(gpu)) }
    /** init has ended with this code, without HarmonyOS having asked for it (`asked`). `said`: what it and the runtime wrote. */
    fun over(code: Int, asked: Boolean, said: List<String>) { feed(""); if (up || fault != null) return
        fault = last ?: if (asked) null else if (code == 128 + 9) Fault(Fault.Kind.KILLED, "init", "signal 9", emptyList()) else if (started.size < 10) Fault(Fault.Kind.RUNTIME, "init", if (code > 128) "signal ${code - 128}" else "code $code", said) else null }

    /** null: nothing known yet. */
    val load: Load? get() { if (started.isEmpty()) return null; val k = wanted.count { it in reached }; val s = minOf(1f, started.size / ABOUT.toFloat()); top = maxOf(top, if (up) .99f else minOf(.99f, FROM + (1 - FROM) * (if (wanted.isEmpty()) s else (s + k.toFloat() / wanted.size) / 2)))
        return Load(top, program, started.size, k, wanted.size) }

    companion object {
        /** Services started until HarmonyOS is up (124 to 146 were counted). */ private const val ABOUT = 140
        /** Where the part before init ends. */ const val FROM = .05f
        private const val MOST = 4096
        /** HarmonyOS itself tries fifty times; what fails three times has failed the same way each time. */ private const val AGAIN = 4
        /** Without these there is no picture. */
        val vital = setOf("render_service", "composer_host", "allocator_host", "samgr", "hdf_devmgr", "foundation", "appspawn", "param_watcher")
        private val entry = Regex("<\\d>"); private val begun = Regex("ServiceStart started info (\\S+?)\\(pid"); private val awaited = Regex("ServiceLaunch name: bootevent\\.([\\w.]+)")
        private val mark = Regex("Handle set param .*key: bootevent\\.([\\w.]+)"); private val ended = Regex("Child process (\\S+?)\\(pid \\d+\\) exit with (signal|code) : (\\d+)"); private val user = Regex("GenerateUserKeys: >>> ENTER <<< \\[user=(\\d+)"); private val unknown = Regex("device \\(.*\\) is unsupported")
    }
}
