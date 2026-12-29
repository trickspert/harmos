import onemony.Chip
import java.io.File
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import kotlin.test.*

class ChipTest {
    /** The chains hold, checked by Java and by OpenSSL, which also reads the keys as the chip's software does. */
    @Test fun secrets() {
        val d = File(System.getProperty("java.io.tmpdir"), "chip-test-" + System.nanoTime()); val f = File(d, "tee")
        try {
            Chip.provision(f); assertFailsWith<IllegalStateException> { Chip.provision(f) }
            fun c(n: String) = File(f, "huks/$n.der").inputStream().use { CertificateFactory.getInstance("X.509").generateCertificate(it) as X509Certificate }
            for ((a, b) in listOf("device" to "ca", "ca" to "root", "root" to "root", "anon_dev" to "anon_ca", "anon_ca" to "anon_root", "anon_root" to "anon_root")) { c(a).verify(c(b).publicKey); assertEquals(c(b).subjectX500Principal, c(a).issuerX500Principal); assertTrue(c(a).subjectX500Principal.name.contains("not a Huawei device")); assertTrue(c(a).basicConstraints >= 0) }
            fun sh(s: String): Pair<Int, String> { val p = ProcessBuilder("/bin/sh", "-c", s).directory(File(f, "huks")).redirectErrorStream(true).start(); val t = p.inputStream.bufferedReader().readText(); return p.waitFor() to t }
            val r = sh("set -e; O=/usr/bin/openssl; for k in root ca device anon_root anon_ca anon_dev; do \$O x509 -inform DER -in \$k.der -out \$k.pem; done; \$O verify -CAfile root.pem -untrusted ca.pem device.pem; \$O verify -CAfile anon_root.pem -untrusted anon_ca.pem anon_dev.pem; [ \"\$(\$O rsa -inform DER -in device.key -pubout)\" = \"\$(\$O x509 -in device.pem -noout -pubkey)\" ]; for k in anon_ca anon_dev; do [ \"\$(\$O ec -inform DER -in \$k.key -pubout)\" = \"\$(\$O x509 -in \$k.pem -noout -pubkey)\" ]; done; rm *.pem")
            assertEquals(0, r.first, r.second); assertEquals(64, File(f, "huks/token").length()); assertContentEquals(File(f, "huks/token").readBytes(), File(f, "user_auth/token").readBytes()); assertEquals(11, File(f, "huks").list()!!.size)
        } finally { d.deleteRecursively() }
    }
}
