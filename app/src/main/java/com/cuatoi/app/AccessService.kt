package com.cuatoi.app

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * Dịch vụ trợ năng tuỳ chọn: chỉ đọc TÊN app đang mở (không đọc nội dung màn hình).
 * Hệ thống bảo vệ tiến trình của dịch vụ trợ năng tốt hơn, nên Tau ít bị tắt khi mở app nặng như TikTok.
 */
class AccessService : AccessibilityService() {
    companion object {
        @Volatile var inst: AccessService? = null
        @Volatile var pkg: String = ""
        @Volatile var at: Long = 0L
        private val ignore = setOf("com.android.systemui", "android", "com.miui.systemui", "com.miui.securitycenter")
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        inst = this
        pkg = ""
        try {
            Store.dbg(this, "TRỢ NĂNG đã kết nối")
            MonitorService.start(this)
        } catch (t: Throwable) {
        }
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e == null || e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val p = e.packageName?.toString() ?: return
        if (p in ignore) return
        // Hộp thoại, bàn phím, menu của chính app đó vẫn mang tên app; chỉ ghi nhận khi đổi app
        if (p != pkg) {
            pkg = p
            at = System.currentTimeMillis()
        }
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        inst = null
        pkg = ""
        try {
            Store.dbg(this, "TRỢ NĂNG bị ngắt")
        } catch (t: Throwable) {
        }
        return super.onUnbind(intent)
    }
}
