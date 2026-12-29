package onemony

/** Just enough JSON for HarmonyOS' configuration files: objects keep their order. Values are Map, List, String, Boolean, null, or Num, which keeps a number as it was written. */
class Num(val text: String) { override fun toString() = text; override fun equals(other: Any?) = other is Num && other.text == text; override fun hashCode() = text.hashCode() }

object Json {
    fun parse(t: String): Any? { val p = At(t); val v = p.value(0); p.space(); if (p.i != t.length) p.bad(); return v }
    private class At(val t: String) {
        var i = 0
        fun bad(): Nothing = throw IllegalArgumentException("JSON, at character $i")
        fun space() { while (i < t.length && t[i] in " \t\r\n\uFEFF") i++ }
        fun next(): Char { space(); return if (i < t.length) t[i] else bad() }
        fun eat(c: Char) { if (next() != c) bad(); i++ }
        fun value(deep: Int): Any? { if (deep > 60) bad(); when (val c = next()) {
            '{' -> { i++; val m = LinkedHashMap<String, Any?>(); if (next() == '}') { i++; return m }; while (true) { space(); val k = string(); eat(':'); m[k] = value(deep + 1); if (next() == ',') i++ else { eat('}'); return m } } }
            '[' -> { i++; val l = ArrayList<Any?>(); if (next() == ']') { i++; return l }; while (true) { l += value(deep + 1); if (next() == ',') i++ else { eat(']'); return l } } }
            '"' -> return string()
            else -> { val s = i; while (i < t.length && (t[i].isLetterOrDigit() || t[i] in "+-.")) i++; return when (val w = t.substring(s, i)) { "true" -> true; "false" -> false; "null" -> null; else -> if (c == '-' || c.isDigit()) Num(w) else bad() } } } }
        fun string(): String { if (i >= t.length || t[i] != '"') bad(); i++; val o = StringBuilder(); while (true) { if (i >= t.length) bad(); when (val c = t[i++]) { '"' -> return o.toString()
            '\\' -> { if (i >= t.length) bad(); when (val e = t[i++]) { 'n' -> o.append('\n'); 't' -> o.append('\t'); 'r' -> o.append('\r'); 'b' -> o.append('\b'); 'f' -> o.append('\u000c'); 'u' -> { if (i + 4 > t.length) bad(); o.append((t.substring(i, i + 4).toIntOrNull(16) ?: bad()).toChar()); i += 4 }; '"', '\\', '/' -> o.append(e); else -> bad() } }
            else -> o.append(c) } } }
    }
    fun write(v: Any?): String = StringBuilder().also { put(it, v, 0) }.toString()
    private fun put(o: StringBuilder, v: Any?, d: Int) { fun line(n: Int) { o.append('\n'); repeat(n) { o.append(' ') } }
        when (v) { null -> o.append("null"); is Map<*, *> -> { if (v.isEmpty()) { o.append("{}"); return }; o.append('{'); var f = true; for ((k, x) in v) { if (!f) o.append(','); f = false; line(d + 1); put(o, k as String, 0); o.append(": "); put(o, x, d + 1) }; line(d); o.append('}') }
            is List<*> -> { if (v.isEmpty()) { o.append("[]"); return }; o.append('['); v.forEachIndexed { i, x -> if (i > 0) o.append(','); line(d + 1); put(o, x, d + 1) }; line(d); o.append(']') }
            is String -> { o.append('"'); for (c in v) when { c == '"' || c == '\\' -> o.append('\\').append(c); c == '\n' -> o.append("\\n"); c < ' ' -> o.append("\\u" + c.code.toString(16).padStart(4, '0')); else -> o.append(c) }; o.append('"') }
            else -> o.append(v.toString()) } }
}
