package onemony

/** One part of Onemony that others made, as a line of assets/licenses/list.txt says. */
data class Part(val name: String, val version: String, val licence: String, val holder: String, val url: String, val file: String, val about: String)
class Parts(val name: String, val list: List<Part>)

object Licences {
    fun read(text: String): List<Parts> { val r = ArrayList<Parts>()
        for (l in text.lines()) when { l.isBlank() || l.startsWith("#") -> {}
            l.startsWith("= ") -> r += Parts(l.substring(2), ArrayList())
            else -> { val p = l.split('|'); require(p.size == 7) { l }; (r.last().list as ArrayList) += Part(p[0], p[1], p[2], p[3], p[4], p[5], p[6]) } }
        return r }

    /** Licences are broken for 72 letters a line; a phone breaks lines itself. A line that ends early ends there on purpose. */
    fun flow(text: String): List<String> { val r = ArrayList<String>()
        for (p in text.replace("\r", "").replace('\u000c', '\n').split(Regex("\n[ \t]*\n"))) { val b = StringBuilder(); var before = ""
            for (raw in p.lines()) { val l = raw.trim(); if (l.isEmpty()) continue
                if (b.isNotEmpty()) b.append(if (before.length < 52 || wide(before) || wide(l)) '\n' else ' '); b.append(l.replace(Regex("[ \t]+"), " ")); before = l }
            if (b.isNotEmpty()) r += b.toString() }
        return r }
    private fun wide(l: String) = l.any { it.code > 0x2e80 }
}
