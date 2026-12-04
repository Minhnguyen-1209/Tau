package com.cuatoi.app

import android.content.Context
import org.json.JSONObject

/**
 * Cấu hình do chủ sở hữu công bố công khai (một file JSON nhỏ trên GitHub).
 * Chỉ TẢI XUỐNG, không gửi dữ liệu gì của người dùng đi. Cho phép: gửi thông báo, nhắc cập nhật,
 * tạm tắt từng tính năng (có hiện lý do rõ ràng). Mất mạng hoặc lỗi thì mọi thứ vẫn chạy bình thường.
 */
object RemoteConfig {
    private const val URL = "https://raw.githubusercontent.com/Minhnguyen-1209/Tau/main/tau-config.json"
    private const val KEY = "remote_cfg"
    private const val KEY_AT = "remote_cfg_at"

    private fun cfg(c: Context): JSONObject = try {
        JSONObject(Store.p(c).getString(KEY, "{}") ?: "{}")
    } catch (e: Exception) {
        JSONObject()
    }

    /** Gọi trong luồng nền. Tối đa 1 giờ một lần. */
    fun refresh(c: Context, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - Store.p(c).getLong(KEY_AT, 0L) < 3600_000L) return
        try {
            val con = java.net.URL(URL).openConnection() as java.net.HttpURLConnection
            con.connectTimeout = 6000
            con.readTimeout = 6000
            if (con.responseCode == 200) {
                val txt = con.inputStream.bufferedReader().use { it.readText() }
                JSONObject(txt) // kiểm tra hợp lệ
                Store.p(c).edit().putString(KEY, txt).putLong(KEY_AT, now).apply()
            }
        } catch (e: Exception) {
        }
    }

    /** Danh sách mã key bị chủ sở hữu thu hồi (đọc từ bản đã lưu, offline vẫn dùng được). */
    fun revoked(c: Context): List<Long> {
        val a = cfg(c).optJSONArray("revoked") ?: return emptyList()
        return (0 until a.length()).map { a.optLong(it, -1L) }
    }

    fun notice(c: Context): String = cfg(c).optString("notice", "")

    fun minVersion(c: Context): Int = cfg(c).optInt("minVersion", 0)

    fun isOff(c: Context, feature: String): Boolean {
        val a = cfg(c).optJSONArray("disabled") ?: return false
        for (i in 0 until a.length()) if (a.optString(i) == feature) return true
        return false
    }

    fun offMessage(c: Context): String {
        val m = cfg(c).optString("disabledMessage", "")
        return if (m.isNotEmpty()) m else "Chủ sở hữu tạm tắt tính năng này."
    }
}
