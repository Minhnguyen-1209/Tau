package com.cuatoi.app

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

/**
 * Dấu hiệu nhận biết bản chính thức. Đây là bằng chứng phát hiện chỉnh sửa, KHÔNG phải khoá ngăn chặn:
 * ai có file APK vẫn có thể tự sửa, nhưng bản bị sửa hoặc ký lại sẽ báo "không phải bản chính thức".
 */
object OwnerGuard {
    // SHA-256 của tên chủ sở hữu "Nguyễn Tuấn Minh" (UTF-8)
    private const val NAME_SHA256 = "2d295ffdf472c69dcda3771d469bf0e884ea4404c38b192aa46cf35cdb7e2bd7"

    // SHA-256 chứng chỉ ký của bản chính thức
    private const val CERT_SHA256 = "35f5d7755261b92b794de51ee4c64d0570d99312afbca4464496d8e8d2c73a95"

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

    fun nameOk(): Boolean = try {
        hex(MessageDigest.getInstance("SHA-256").digest(MainActivity.OWNER_NAME.toByteArray(Charsets.UTF_8))) == NAME_SHA256
    } catch (e: Exception) {
        false
    }

    @Suppress("DEPRECATION")
    fun signatureOk(c: Context): Boolean = try {
        val sigs = if (Build.VERSION.SDK_INT >= 28) {
            val si = c.packageManager.getPackageInfo(c.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo
            if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory
        } else {
            c.packageManager.getPackageInfo(c.packageName, PackageManager.GET_SIGNATURES).signatures
        }
        sigs.any { hex(MessageDigest.getInstance("SHA-256").digest(it.toByteArray())) == CERT_SHA256 }
    } catch (e: Exception) {
        false
    }

    fun official(c: Context): Boolean = nameOk() && signatureOk(c)
}
