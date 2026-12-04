package com.cuatoi.app

import android.content.Context
import java.math.BigInteger
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

/**
 * Key vào app do chủ sở hữu cấp (ký bằng khoá riêng, app chỉ chứa khoá công khai để kiểm tra).
 * Key có ngày hết hạn; hết hạn thì phải nhập key mới. Mọi thứ kiểm tra ngay trên máy, không gửi gì đi.
 * Lưu ý trung thực: đây là rào chắn cho người dùng thông thường, người biết dịch ngược APK vẫn có thể gỡ.
 */
object LicenseGate {
    private const val PUB = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE0ezhdyIVgB2FKAk3BtCnOQk25IU4O3rZsLPqhcjjZeOoMcqDoQ93vyiEOtXyAEV/VEikWPlv1oosf3xrqCpRGg=="
    private const val K_TOKEN = "lic_token"
    private const val K_SEEN = "lic_seen"
    private const val DAY = 86400_000L

    sealed class S {
        object None : S()
        object Bad : S()
        object Expired : S()
        object Revoked : S()
        object ClockBack : S()
        class Ok(val daysLeft: Int) : S()
    }

    private fun b32(s: String): ByteArray? {
        val a = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        val out = java.io.ByteArrayOutputStream()
        var buf = 0
        var bits = 0
        for (ch in s.uppercase()) {
            if (ch == '-' || ch == ' ' || ch == '\n' || ch == '=') continue
            val v = a.indexOf(ch)
            if (v < 0) return null
            buf = (buf shl 5) or v
            bits += 5
            if (bits >= 8) {
                bits -= 8
                out.write((buf shr bits) and 0xFF)
            }
        }
        return out.toByteArray()
    }

    private fun der(raw: ByteArray): ByteArray {
        fun part(b: ByteArray): ByteArray {
            val x = BigInteger(1, b).toByteArray()
            return byteArrayOf(0x02, x.size.toByte()) + x
        }
        val body = part(raw.copyOfRange(0, 32)) + part(raw.copyOfRange(32, 64))
        return byteArrayOf(0x30, body.size.toByte()) + body
    }

    /** Trả về (ngày hết hạn từ 1970, mã key) nếu đúng chữ ký, ngược lại null. */
    private fun parse(token: String): Pair<Long, Long>? = try {
        val raw = b32(token)
        if (raw == null || raw.size != 72) null
        else {
            val head = raw.copyOfRange(0, 8)
            val msg = "TAU2".toByteArray() + head
            val pk = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(android.util.Base64.decode(PUB, android.util.Base64.DEFAULT)))
            val sg = Signature.getInstance("SHA256withECDSA")
            sg.initVerify(pk)
            sg.update(msg)
            if (sg.verify(der(raw.copyOfRange(8, 72)))) Pair(BigInteger(1, head.copyOfRange(0, 4)).toLong(), BigInteger(1, head.copyOfRange(4, 8)).toLong()) else null
        }
    } catch (e: Exception) {
        null
    }

    fun status(c: Context): S {
        val p = Store.p(c)
        val token = p.getString(K_TOKEN, "") ?: ""
        if (token.isEmpty()) return S.None
        val (expDay, id) = parse(token) ?: return S.Bad
        if (RemoteConfig.revoked(c).contains(id)) return S.Revoked
        val now = System.currentTimeMillis()
        val seen = p.getLong(K_SEEN, 0L)
        if (now < seen - 2 * DAY) return S.ClockBack
        if (now > seen) p.edit().putLong(K_SEEN, now).apply()
        val left = expDay - now / DAY
        return if (left < 0) S.Expired else S.Ok(left.toInt())
    }

    fun valid(c: Context): Boolean = status(c) is S.Ok

    /** true nếu key đúng và chưa hết hạn (và đã lưu lại). */
    fun activate(c: Context, token: String): S {
        val (expDay, id) = parse(token) ?: return S.Bad
        if (RemoteConfig.revoked(c).contains(id)) return S.Revoked
        if (expDay - System.currentTimeMillis() / DAY < 0) return S.Expired
        Store.p(c).edit().putString(K_TOKEN, token.trim()).apply()
        return status(c)
    }
}
