package onemony

import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.text.SimpleDateFormat
import java.util.*

/** Certificates and signatures are written in DER; this is the little of it needed here. */
object Der {
    fun tlv(tag: Int, vararg parts: ByteArray): ByteArray {
        val n = parts.sumOf { it.size }; val o = ByteArrayOutputStream(); o.write(tag)
        if (n < 128) o.write(n) else { val l = BigInteger.valueOf(n.toLong()).toByteArray().dropWhile { it == 0.toByte() }; o.write(128 or l.size); l.forEach { o.write(it.toInt()) } }
        for (p in parts) o.write(p); return o.toByteArray()
    }
    fun seq(vararg p: ByteArray) = tlv(0x30, *p)
    fun int(v: BigInteger) = tlv(2, v.toByteArray())
    fun int(v: Int) = int(BigInteger.valueOf(v.toLong()))
    fun bits(b: ByteArray, unused: Int = 0) = tlv(3, byteArrayOf(unused.toByte()), b)
    fun octets(b: ByteArray) = tlv(4, b)
    fun oid(s: String): ByteArray { val p = s.split('.').map { it.toLong() }; val o = ByteArrayOutputStream(); fun put(v: Long) { var k = 63 - v.countLeadingZeroBits(); k = maxOf(0, k) / 7; while (k >= 0) { o.write(((v shr 7 * k and 127) or if (k > 0) 128 else 0).toInt()); k-- } }; put(p[0] * 40 + p[1]); p.drop(2).forEach { put(it) }; return tlv(6, o.toByteArray()) }
    fun utf8(s: String) = tlv(12, s.toByteArray())
    fun time(d: Date): ByteArray { val y = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { time = d }.get(Calendar.YEAR); val f = SimpleDateFormat(if (y < 2050) "yyMMddHHmmss'Z'" else "yyyyMMddHHmmss'Z'", Locale.ROOT); f.timeZone = TimeZone.getTimeZone("UTC"); return tlv(if (y < 2050) 0x17 else 0x18, f.format(d).toByteArray()) }
}
