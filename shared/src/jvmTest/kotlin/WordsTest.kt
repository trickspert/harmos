package onemony

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.*

class WordsTest {
    private fun word(n: Int) = ByteArray(4) { (n ushr 8 * it).toByte() }
    private fun coded(t: String, ascii: Int) = byteArrayOf((t.length * 2 + ascii).toByte()) + t.toByteArray() + 0

    /** A small .abc file: a head, one region with a list of three places, a field that names a text by itself, and the texts. */
    private fun made(): ByteArray { val texts = listOf("\u5237\u65b0", "Reload", "\u505c\u6b62", "\u5c0f"); val o = ByteArrayOutputStream(); val at = IntArray(4); var p = 160; for ((i, t) in texts.withIndex()) { at[i] = p; val c = coded(t, if (t[0].code < 128) 1 else 0); o.write(c); p += c.size }
        val b = ByteBuffer.allocate(160).order(ByteOrder.LITTLE_ENDIAN); b.put("PANDA".toByteArray()); b.putInt(12, 24); b.putInt(16, p); b.putInt(52, 1); b.putInt(56, 64); b.putInt(64, 0); b.putInt(68, p); b.putInt(80, 3); b.putInt(84, 120); b.putInt(120, at[0]); b.putInt(124, at[1]); b.putInt(128, at[2]); b.putInt(141, at[3])
        return sealed(b.array() + o.toByteArray()) }
    private fun sealed(f: ByteArray): ByteArray { val s = java.util.zip.Adler32().run { update(f, 12, f.size - 12); value.toInt() }; word(s).copyInto(f, 8); return f }
    private fun read(f: ByteArray, at: Int): String { val p = ByteBuffer.wrap(f).order(ByteOrder.LITTLE_ENDIAN).getInt(at); var q = p; while (f[q].toInt() < 0) q++; q++; var e = q; while (f[e].toInt() != 0) e++; return String(f, q, e - q) }

    @Test fun texts() { val f = made(); val n = Words.put(f, mapOf("\u5237\u65b0" to "Load the page again, all of it, from the very beginning to the end of it", "\u505c\u6b62" to "Stop", "\u5c0f" to "small", "\u6ca1\u6709" to "not there")); assertEquals("Load the page again, all of it, from the very beginning to the end of it", read(n, 120)); assertEquals("Reload", read(n, 124)); assertEquals("Stop", read(n, 128)); assertEquals("small", read(n, 141))
        val b = ByteBuffer.wrap(n).order(ByteOrder.LITTLE_ENDIAN); assertEquals(n.size, b.getInt(16)); assertEquals(n.size, b.getInt(68)); assertContentEquals(n, sealed(n.copyOf())); f[150] = 1; assertFails { Words.put(f, emptyMap()) } }
    @Test fun phones() { assertEquals("""{"deviceTypes":["phone","tablet","2in1"]}""", String(Words.phones("""{"deviceTypes":["tablet","2in1"]}""".toByteArray()))); val has = """{"deviceTypes":["tablet","phone"]}"""; assertEquals(has, String(Words.phones(has.toByteArray()))) }

    /** A text that ready-made arrays name in several places changes in all of them, and stays if one of the places is something else. */
    @Test fun arrays() { fun with(tag: Int): ByteArray { val f = made(); val at = f.copyOfRange(141, 145); f[100] = 5; at.copyInto(f, 101); f[140] = tag.toByte(); return sealed(f) }; val n = Words.put(with(5), mapOf("\u5c0f" to "small")); assertEquals("small", read(n, 101)); assertEquals("small", read(n, 141)); assertContentEquals(with(4), Words.put(with(4), mapOf("\u5c0f" to "small"))) }
    @Test fun lists() = assertEquals(mapOf("a" to "b", "c\nd" to "e\nf"), Words.list("a\tb\nno pair\nc\\nd\te\\nf\n"))

    /** BrowserCat, if ONEMONY_BROWSERCAT names its .abc file: it searches with Google, and Bing is still there to be chosen. */
    @Test fun browser() { val f = java.io.File(System.getenv("ONEMONY_BROWSERCAT") ?: return).readBytes(); val w = Words.list(java.io.File("../app/src/main/assets/browsercat.google").readText()); assertEquals(3, w.size); for ((old, _) in w) assertTrue(Words.put(f, mapOf(old to "x")).size > f.size, "not found: $old")
        val n = Words.put(f, w); System.getenv("ONEMONY_BROWSERCAT_OUT")?.let { java.io.File(it).writeBytes(n) } }

    /** The app the texts are for, if ONEMONY_FENWING names its .abc file: all of them are found and in use. */
    @Test fun real() { val f = java.io.File(System.getenv("ONEMONY_FENWING") ?: return).readBytes(); val w = Words.list(java.io.File("../app/src/main/assets/fenwing.en").readText()); assertTrue(w.size > 100)
        val n = Words.put(f, w); for ((old, _) in w) { val one = Words.put(f, mapOf(old to "x")); assertTrue(one.size > f.size, "not found: $old") }; System.getenv("ONEMONY_OUT")?.let { java.io.File(it).writeBytes(n) } }
}
