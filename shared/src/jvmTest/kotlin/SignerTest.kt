package onemony

import java.io.*
import java.util.zip.*
import kotlin.test.*

/** The signer against OpenSSL and, if ONEMONY_SIGNER names OpenHarmony's hap-sign-tool.jar, against that; ONEMONY_HAP can name a real package. */
class SignerTest {
    private fun sh(d: File, vararg c: String): Pair<Int, String> { val p = ProcessBuilder(*c).directory(d).redirectErrorStream(true).start(); val t = p.inputStream.bufferedReader().readText(); return p.waitFor() to t }
    private fun made(f: File) = ZipOutputStream(f.outputStream()).use { z -> fun put(n: String, b: ByteArray, plain: Boolean) { val e = ZipEntry(n); if (plain) { e.method = ZipEntry.STORED; e.size = b.size.toLong(); e.crc = CRC32().apply { update(b) }.value }; z.putNextEntry(e); z.write(b); z.closeEntry() }
        put("module.json", """{"app":{"bundleName":"dev.msh.test"},"module":{"name":"entry","requestPermissions":[{"name":"ohos.permission.INTERNET"}]}}""".toByteArray(), false); put("resources/base/media/a.png", ByteArray(3001) { it.toByte() }, true); put("libs/arm64-v8a/libx.so", ByteArray(2_500_000) { (it * 7).toByte() }, true); put("ets/modules.abc", ByteArray(5000) { 3 }, true) }
    private fun contents(f: File) = ZipFile(f).use { z -> z.entries().asSequence().associate { it.name to z.getInputStream(it).readBytes().contentHashCode() } }

    @Test fun signs() { val d = File(System.getProperty("java.io.tmpdir"), "sign-test-" + System.nanoTime()); d.mkdirs()
        try { val k = Signer.keys(File(d, "keys")); assertContentEquals(k.leaf, Signer.keys(File(d, "keys")).leaf); val a = File(d, "a.hap"); made(a); assertFalse(Signer.signed(a))
            for (from in listOfNotNull(a, System.getenv("ONEMONY_HAP")?.let { File(it) })) { val b = File(d, "b.hap"); val x = Signer.hap(from, b, k, listOf("ohos.permission.CAMERA")); assertTrue(Signer.signed(b)); assertTrue("ohos.permission.CAMERA" in x.permissions); assertEquals(contents(from), contents(b))
                val again = File(d, "c.hap"); Signer.hap(b, again, k); assertEquals(contents(b), contents(again))
                RandomAccessFile(b, "r").use { r -> val t = ByteArray(r.length().toInt()); r.readFully(t); if (from === a) for (n in listOf("libs/arm64-v8a/libx.so", "ets/modules.abc")) { val i = String(t, Charsets.ISO_8859_1).indexOf(n); val extra = (t[i - 2].toInt() and 255) or (t[i - 1].toInt() and 255 shl 8); assertEquals(0, (i + n.length + extra) % 4096, n) } }
                System.getenv("ONEMONY_SIGNER")?.let { val r = sh(d, "java", "-jar", it, "verify-app", "-inFile", b.path, "-outCertChain", "o.cer", "-outProfile", "o.p7b", "-inForm", "zip"); assertTrue(r.first == 0 && "verify-app success" in r.second.lowercase(), r.second); val v = sh(d, "/usr/bin/openssl", "smime", "-verify", "-inform", "DER", "-in", "o.p7b", "-noverify"); assertEquals(0, v.first, v.second); assertTrue(x.bundle in v.second, v.second) } }
            File(d, "keys/root.der").copyTo(File(d, "root.der")); val v = sh(d, "/bin/sh", "-c", "O=/usr/bin/openssl; \$O x509 -inform DER -in root.der -out r.pem && \$O x509 -inform DER -in keys/app.der -out l.pem && \$O verify -CAfile r.pem l.pem"); assertEquals(0, v.first, v.second)
            // a file in the package can be exchanged, longer or shorter, packed or not
            val e = File(d, "e.hap"); Signer.hap(a, e, k, edits = mapOf("module.json" to { b -> Words.phones(String(b).replace("\"name\":\"entry\"", "\"name\":\"entry\",\"deviceTypes\":[\"tablet\"]").toByteArray()) }, "ets/modules.abc" to { b -> b + ByteArray(9000) { 4 } }))
            ZipFile(e).use { z -> val of = { n: String -> z.getInputStream(z.getEntry(n)).readBytes() }; assertTrue("\"deviceTypes\":[\"phone\",\"tablet\"]" in String(of("module.json"))); assertEquals(14000, of("ets/modules.abc").size) }; assertEquals("dev.msh.test", Signer.about(e).bundle); assertEquals(contents(a) - "module.json" - "ets/modules.abc", contents(e) - "module.json" - "ets/modules.abc")
            System.getenv("ONEMONY_SIGNER")?.let { val r = sh(d, "java", "-jar", it, "verify-app", "-inFile", e.path, "-outCertChain", "o.cer", "-outProfile", "o.p7b", "-inForm", "zip"); assertTrue(r.first == 0 && "verify-app success" in r.second.lowercase(), r.second) }
            val bad = File(d, "bad.hap"); bad.writeBytes(ByteArray(100)); assertFailsWith<IOException> { Signer.hap(bad, File(d, "x.hap"), k) }
        } finally { d.deleteRecursively() } }

    @Test fun trusted() { val d = File(System.getProperty("java.io.tmpdir"), "trust-test-" + System.nanoTime()); d.mkdirs()
        try { val k = Signer.keys(File(d, "keys")); assertFalse(Signer.trusted(d, k)); assertFalse(File(d, "trusted_root_ca.json").exists()); File(d, "trusted_root_ca.json").writeText("{\"C=A\":\"x\"}"); File(d, "trusted_apps_sources.json").writeText("{\"version\":\"1\",\"trust-app-source\":[{\"name\":\"one\"}]}")
            assertFalse(Signer.trusted(d, k)); assertTrue(Signer.trust(d, k)); assertTrue(Signer.trusted(d, k)); assertFalse(Signer.trust(d, k)); val s = (Json.parse(File(d, "trusted_apps_sources.json").readText()) as Map<*, *>)["trust-app-source"] as List<*>; assertEquals(2, s.size); assertEquals("one", (s[0] as Map<*, *>)["name"]); assertEquals("x", (Json.parse(File(d, "trusted_root_ca.json").readText()) as Map<*, *>)["C=A"])
            assertTrue(Signer.trust(d, Signer.keys(File(d, "other")))); assertEquals(2, ((Json.parse(File(d, "trusted_apps_sources.json").readText()) as Map<*, *>)["trust-app-source"] as List<*>).size)
        } finally { d.deleteRecursively() } }
}
