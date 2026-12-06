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

    private var lastShortsAt = 0L
    private val shortsIds = listOf("reel_recycler", "reel_player_page_container", "shorts_player_container")

    /** Chỉ tìm xem màn hình Shorts có đang hiện không (theo mã khung giao diện), không đọc chữ hay nội dung video. */
    private fun checkShorts() {
        val now = System.currentTimeMillis()
        if (now - lastShortsAt < 800L) return
        if (!Store.p(this).getBoolean("yt_noshorts", false)) return
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != "com.google.android.youtube") return
        var hit = false
        for (id in shortsIds) {
            val l = root.findAccessibilityNodeInfosByViewId("com.google.android.youtube:id/" + id)
            if (l != null && l.any { it.isVisibleToUser }) { hit = true; break }
        }
        if (hit) {
            lastShortsAt = now
            Store.dbg(this, "Shorts: phát hiện, quay lại")
            performGlobalAction(GLOBAL_ACTION_BACK)
            android.widget.Toast.makeText(this, "Tau đã chặn YouTube Shorts", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e == null) return
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            if (e.packageName?.toString() == "com.google.android.youtube") try { checkShorts() } catch (_: Throwable) {}
            return
        }
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val p = e.packageName?.toString() ?: return
        if (p == "com.google.android.youtube") try { checkShorts() } catch (_: Throwable) {}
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
