package onemony

import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Puts an app's texts into another language where the app has them in its code and not in its resources. An .abc file (OpenHarmony's arkcompiler_runtime_core, libpandafile) keeps each text once:
 * its length in UTF-16 units times two, plus one if it is ASCII, as a LEB128 number, then the text, then a zero. Code names it by its place in a list of offsets. So the new texts go to the end of the file, and the list points there.
 */
object Words {
    private fun text(t: String): ByteArray { var n = t.length * 2 + if (t.all { it.code in 1..127 }) 1 else 0; val o = java.io.ByteArrayOutputStream(); while (n > 127) { o.write(n and 127 or 128); n = n shr 7 }; o.write(n); o.write(t.toByteArray()); o.write(0); return o.toByteArray() }
    private fun find(b: ByteArray, what: ByteArray, from: Int = 0): Int { var i = from; while (i <= b.size - what.size) { var k = 0; while (k < what.size && b[i + k] == what[k]) k++; if (k == what.size) return i; i++ }; return -1 }
    private fun sum(b: ByteArray) = java.util.zip.Adler32().run { update(b, 12, b.size - 12); value.toInt() }

    /** One text and what it becomes per line, a tab between them, \n for a new line inside of one. */
    fun list(t: String): Map<String, String> = t.lines().filter { '\t' in it }.associate { val l = it.replace("\\n", "\n"); l.substringBefore('\t') to l.substringAfter('\t') }

    /** A package's module.json, with phones among the devices it is for. */
    fun phones(json: ByteArray): ByteArray { val t = String(json); return Regex("\"deviceTypes\"\\s*:\\s*\\[(?![^\\]]*\"phone\")").replace(t, "\"deviceTypes\":[\"phone\",").toByteArray() }

    /** The file with the texts of `words` exchanged. A text that is not in it, or that is used in a way not known here, stays as it is. */
    fun put(abc: ByteArray, words: Map<String, String>): ByteArray {
        val b = ByteBuffer.wrap(abc).order(ByteOrder.LITTLE_ENDIAN); if (abc.size < 64 || String(abc, 0, 5) != "PANDA" || b.getInt(16) != abc.size || b.getInt(8) != sum(abc)) throw IOException("not a program of HarmonyOS, or a damaged one")
        val places = HashMap<Int, ArrayList<Int>>(); val regions = b.getInt(56); val count = b.getInt(52)
        for (r in 0 until count) { val h = regions + 40 * r; val n = b.getInt(h + 16); val at = b.getInt(h + 20); for (k in 0 until n) places.getOrPut(b.getInt(at + 4 * k)) { ArrayList() } += at + 4 * k }
        val more = java.io.ByteArrayOutputStream(); val to = HashMap<Int, Int>()
        for ((old, new) in words) { val t = text(old); val at = find(abc, t); if (at < 0 || find(abc, t, at + 1) >= 0) continue
            // a field's first value names its text directly, outside of the list; so do ready-made arrays, where a 5 stands before each text
            val listed = places[at].orEmpty(); val v = ByteArray(4) { (at ushr 8 * it).toByte() }; val direct = generateSequence(find(abc, v)) { find(abc, v, it + 1) }.takeWhile { it >= 0 }.filter { it !in listed }.toList()
            val use = listed + if (direct.all { abc[it - 1].toInt() == 5 } || listed.isEmpty() && direct.size == 1) direct else emptyList(); if (use.isEmpty()) continue
            for (p in use) to[p] = abc.size + more.size(); more.write(text(new)) }
        val o = abc + more.toByteArray(); val w = ByteBuffer.wrap(o).order(ByteOrder.LITTLE_ENDIAN); for ((p, v) in to) w.putInt(p, v)
        for (r in 0 until count) if (w.getInt(regions + 40 * r + 4) == abc.size) w.putInt(regions + 40 * r + 4, o.size)
        w.putInt(16, o.size); w.putInt(8, sum(o)); return o }
}
