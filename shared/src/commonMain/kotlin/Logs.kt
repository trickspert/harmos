package onemony

enum class Level(val sign: Char) { DEBUG('D'), INFO('I'), WARN('W'), ERROR('E'), FATAL('F') }

/** A line of a log, taken apart as far as it can be. */
data class LogLine(val text: String, val level: Level, val time: String = "", val tag: String = "", val body: String = text) {
    fun matches(least: Level, words: String) = level >= least && (words.isBlank() || words.trim().split(' ').all { text.contains(it, ignoreCase = true) })

    companion object {
        private val hilog = Regex("^(\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d\\.\\d+)\\s+(\\d+)\\s+(\\d+) ([DIWEF]) ([0-9A-Za-z]+/)?(.*?): (.*)$")
        private val android = Regex("^(\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d\\.\\d+)\\s+(\\d+)\\s+(\\d+) ([VDIWEF]) (.*?)\\s*: (.*)$")
        private val init = Regex("^(?:\\[\\s*([\\d.]+)])?.*?\\[(DEBUG|INFO|WARNING|ERROR|FATAL)](.*)$")
        private val signs = Level.entries.associateBy { it.sign }

        fun parse(l: String): LogLine {
            hilog.find(l)?.let { val g = it.groupValues; return LogLine(l, signs[g[4][0]] ?: Level.INFO, g[1].substring(6), g[6].trim(), g[7]) }
            android.find(l)?.let { val g = it.groupValues; return LogLine(l, signs[g[4][0]] ?: Level.DEBUG, g[1].substring(6), g[5], g[6]) }
            init.find(l)?.let { val g = it.groupValues; return LogLine(l, when (g[2]) { "DEBUG" -> Level.DEBUG; "INFO" -> Level.INFO; "WARNING" -> Level.WARN; "ERROR" -> Level.ERROR; else -> Level.FATAL }, g[1], "init", g[3].trim()) }
            val low = l.lowercase(); return LogLine(l, if ("error" in low || "failed" in low) Level.ERROR else if ("warn" in low) Level.WARN else Level.INFO)
        }
    }
}

/** HarmonyOS' own switches ("const.product.name=..."), as `param get` lists them and as files hold them. */
object Params {
    private val key = Regex("[A-Za-z0-9_-]+(\\.[A-Za-z0-9_-]+)+")
    fun valid(k: String, v: String) = k.length <= 96 && key.matches(k) && v.length <= 1024 && v.none { it < ' ' }
    fun parse(t: String): List<Pair<String, String>> = t.lineSequence().mapNotNull { l -> val i = l.indexOf('='); if (i < 1 || l.trimStart().startsWith("#")) null else l.substring(0, i).trim().let { k -> if (key.matches(k)) k to l.substring(i + 1).trim() else null } }.toList()
    /** The number HarmonyOS gave the shell of its own developer tool, out of nativetoken.json: with it bm, aa and the like do what they are asked. */
    fun token(json: String, name: String = "hdcd"): Long? { for (o in json.split('}')) if (Regex("\"processName\"\\s*:\\s*\"${Regex.escape(name)}\"").containsMatchIn(o)) return Regex("\"tokenId\"\\s*:\\s*(\\d+)").find(o)?.groupValues?.get(1)?.toLongOrNull(); return null }
}
