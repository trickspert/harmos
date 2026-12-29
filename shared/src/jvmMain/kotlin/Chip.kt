package onemony

import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.security.*
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.interfaces.RSAPrivateCrtKey
import java.security.spec.ECGenParameterSpec
import java.text.SimpleDateFormat
import java.util.*
import onemony.Der.bits
import onemony.Der.int
import onemony.Der.octets
import onemony.Der.oid
import onemony.Der.seq
import onemony.Der.time
import onemony.Der.tlv
import onemony.Der.utf8

/**
 * The secrets of a new device's security chip, made on the phone. Once per device, never replaced and never taken from another one.
 * The certificates are Onemony's own and say so in every name.
 */
object Chip {
    const val WHO = "msh software attestation (not a Huawei device)"
    private val random = SecureRandom()

    private fun name(cn: String) = seq(tlv(0x31, seq(oid("2.5.4.10"), utf8(WHO))), tlv(0x31, seq(oid("2.5.4.3"), utf8(cn))))
    /** The number of a key as OpenSSL makes it: SHA-1 of the bits of the public key. */
    private fun keyId(k: PublicKey): ByteArray { val e = k.encoded; var i = if (e[1] < 0) 2 + (e[1].toInt() and 127) else 2; fun len(at: Int): Pair<Int, Int> { val b = e[at + 1].toInt() and 255; if (b < 128) return at + 2 to b; var n = 0; for (j in 1..(b and 127)) n = n shl 8 or (e[at + 1 + j].toInt() and 255); return at + 2 + (b and 127) to n }; val (a, n) = len(i); i = a + n; val (b, m) = len(i); return MessageDigest.getInstance("SHA-1").digest(e.copyOfRange(b + 1, b + m)) }

    private fun certificate(cn: String, key: PublicKey, issuer: String, by: KeyPair, root: Boolean, days: Int): ByteArray {
        val ec = by.private is ECPrivateKey; val big = ec && (by.public as ECPublicKey).params.curve.field.fieldSize > 256
        val how = if (!ec) seq(oid("1.2.840.113549.1.1.11"), tlv(5)) else seq(oid(if (big) "1.2.840.10045.4.3.3" else "1.2.840.10045.4.3.2"))
        val from = Date(System.currentTimeMillis() - 60_000); val to = Date(from.time + days * 86_400_000L); val yes = tlv(1, byteArrayOf(-1))
        val ext = mutableListOf(seq(oid("2.5.29.19"), yes, octets(seq(yes))), seq(oid("2.5.29.15"), yes, octets(bits(byteArrayOf(6), 1))), seq(oid("2.5.29.14"), octets(octets(keyId(key)))))
        if (!root) ext += seq(oid("2.5.29.35"), octets(seq(tlv(0x80, keyId(by.public)))))
        val serial = BigInteger(119, random).setBit(118)
        val body = seq(tlv(0xa0, int(2)), int(serial), how, name(issuer), seq(time(from), time(to)), name(cn), key.encoded, tlv(0xa3, seq(*ext.toTypedArray())))
        val s = Signature.getInstance(if (!ec) "SHA256withRSA" else if (big) "SHA384withECDSA" else "SHA256withECDSA"); s.initSign(by.private); s.update(body); return seq(body, how, bits(s.sign()))
    }

    /** The private keys in the old forms OpenSSL writes (PKCS#1, SEC1): the chip's software reads those. */
    private fun rsa(k: RSAPrivateCrtKey) = seq(int(0), int(k.modulus), int(k.publicExponent), int(k.privateExponent), int(k.primeP), int(k.primeQ), int(k.primeExponentP), int(k.primeExponentQ), int(k.crtCoefficient))
    private fun ec(p: KeyPair): ByteArray { val k = p.private as ECPrivateKey; val w = (p.public as ECPublicKey).w; fun f(v: BigInteger): ByteArray { val b = v.toByteArray(); return ByteArray(32) { val i = b.size - 32 + it; if (i < 0) 0 else b[i] } }
        return seq(int(1), octets(f(k.s)), tlv(0xa0, oid("1.2.840.10045.3.1.7")), tlv(0xa1, bits(byteArrayOf(4) + f(w.affineX) + f(w.affineY)))) }

    /** Makes them in `dir` (root/dev/msh_tee of a new device). Refuses if there is anything already. The private keys of the certifying steps are thrown away. */
    fun provision(dir: File) {
        if (dir.exists()) throw IllegalStateException("$dir exists")
        val t = File(dir.path + ".new"); t.deleteRecursively(); val h = File(t, "huks"); for (d in listOf("huks", "user_auth", "pin_auth")) if (!File(t, d).mkdirs()) throw IllegalStateException("$t")
        h.resolve("root").writeBytes(ByteArray(32).also { random.nextBytes(it) }); val token = ByteArray(64).also { random.nextBytes(it) }; h.resolve("token").writeBytes(token); t.resolve("user_auth/token").writeBytes(token)
        val r = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }; fun curve(n: String) = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec(n)) }.generateKeyPair()
        val root = r.generateKeyPair(); val ca = r.generateKeyPair(); val device = r.generateKeyPair(); val aroot = curve("secp384r1"); val aca = curve("secp256r1"); val adev = curve("secp256r1")
        val R = "msh Attestation Root"; val C = "msh Attestation CA"; val AR = "msh ECC Attestation Root"; val AC = "msh ECC Anonymous Attestation CA"
        h.resolve("root.der").writeBytes(certificate(R, root.public, R, root, true, 7300)); h.resolve("ca.der").writeBytes(certificate(C, ca.public, R, root, false, 7200)); h.resolve("device.der").writeBytes(certificate("msh Software Device", device.public, C, ca, false, 7200))
        h.resolve("anon_root.der").writeBytes(certificate(AR, aroot.public, AR, aroot, true, 7300)); h.resolve("anon_ca.der").writeBytes(certificate(AC, aca.public, AR, aroot, false, 7200)); h.resolve("anon_dev.der").writeBytes(certificate("msh Attestation Service", adev.public, AC, aca, false, 7200))
        h.resolve("device.key").writeBytes(rsa(device.private as RSAPrivateCrtKey)); h.resolve("anon_ca.key").writeBytes(ec(aca)); h.resolve("anon_dev.key").writeBytes(ec(adev))
        dir.parentFile.mkdirs(); if (!t.renameTo(dir)) throw IllegalStateException("$dir")
    }
}
