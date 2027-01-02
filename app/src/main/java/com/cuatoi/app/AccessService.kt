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
    private var lastLockCheck = 0L
    private val shortsIds = listOf("reel_recycler", "reel_player_page_container", "shorts_player_container")
    private val uiH = android.os.Handler(android.os.Looper.getMainLooper())
    private var lockV: android.view.View? = null
    private var lockLp: android.view.WindowManager.LayoutParams? = null

    private fun shortsVisible(): Boolean {
        val root = rootInActiveWindow ?: return false
        if (root.packageName?.toString() != "com.google.android.youtube") return false
        for (id in shortsIds) {
            val l = root.findAccessibilityNodeInfosByViewId("com.google.android.youtube:id/" + id)
            if (l != null && l.any { it.isVisibleToUser }) return true
        }
        return false
    }

    /** Chỉ tìm xem màn hình Shorts có đang hiện không (theo mã khung giao diện), không đọc chữ hay nội dung video. */
    private fun checkShorts() {
        val pr = Store.p(this)
        val now = System.currentTimeMillis()
        if (pr.getBoolean("yt_shorts_lock", false)) {
            if (now - lastLockCheck < 400L) {
                // Sự kiện bị bỏ qua vì dồn dập: kiểm tra lại một lần sau đó để không lỡ lúc Shorts vừa hiện
                uiH.removeCallbacks(trail); uiH.postDelayed(trail, 450L)
                return
            }
            lastLockCheck = now
            if (shortsVisible()) showLock() else hideLock()
            return
        }
        if (lockV != null) hideLock()
        if (now - lastShortsAt < 800L) return
        if (!pr.getBoolean("yt_noshorts", false)) return
        if (shortsVisible()) {
            lastShortsAt = now
            Store.dbg(this, "Shorts: phát hiện, quay lại")
            performGlobalAction(GLOBAL_ACTION_BACK)
            android.widget.Toast.makeText(this, "Tau đã chặn YouTube Shorts", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private val trail = Runnable { try { checkShorts() } catch (_: Throwable) {} }

    private val recheck = object : Runnable {
        override fun run() {
            if (lockV == null) return
            try {
                if (!Store.p(this@AccessService).getBoolean("yt_shorts_lock", false) || !shortsVisible()) { hideLock(); return }
            } catch (_: Throwable) { hideLock(); return }
            uiH.postDelayed(this, 1200)
        }
    }

    /** Khoá lướt: phủ một lớp trong suốt lên vùng video, chặn vuốt, nhưng vẫn chuyển tiếp cú chạm xuống YouTube. */
    private fun showLock() {
        if (lockV != null) return
        val wm = getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager
        val dm = resources.displayMetrics
        val v = android.view.View(this)
        val lp = android.view.WindowManager.LayoutParams(dm.widthPixels, (dm.heightPixels * 0.68f).toInt(),
            android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            android.graphics.PixelFormat.TRANSLUCENT)
        lp.gravity = android.view.Gravity.TOP or android.view.Gravity.START
        lp.x = 0; lp.y = (dm.heightPixels * 0.12f).toInt()
        var dx = 0f; var dy = 0f; var t0 = 0L
        val slop = android.view.ViewConfiguration.get(this).scaledTouchSlop
        v.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> { dx = ev.rawX; dy = ev.rawY; t0 = System.currentTimeMillis() }
                android.view.MotionEvent.ACTION_UP -> {
                    val moved = Math.hypot((ev.rawX - dx).toDouble(), (ev.rawY - dy).toDouble())
                    if (moved < slop && System.currentTimeMillis() - t0 < 450L) tapThrough(ev.rawX, ev.rawY)
                }
            }
            true
        }
        try {
            wm.addView(v, lp)
            lockV = v; lockLp = lp
            Store.dbg(this, "Khoá lướt Shorts: bật")
            uiH.postDelayed(recheck, 1200)
        } catch (t: Throwable) { Store.dbg(this, "Khoá lướt lỗi: ${t.message}") }
    }

    private fun hideLock() {
        uiH.removeCallbacks(recheck)
        val v = lockV ?: return
        try { (getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager).removeView(v) } catch (_: Throwable) {}
        lockV = null; lockLp = null
    }

    /** Cho lớp chặn "trong suốt với cú chạm" trong chốc lát rồi bấm giả tại đúng toạ độ (cần quyền thực hiện cử chỉ). */
    private fun tapThrough(x: Float, y: Float) {
        val v = lockV ?: return
        val lp = lockLp ?: return
        val wm = getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager
        val restore = Runnable {
            try { lp.flags = lp.flags and android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv(); if (lockV === v) wm.updateViewLayout(v, lp) } catch (_: Throwable) {}
        }
        try {
            lp.flags = lp.flags or android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            wm.updateViewLayout(v, lp)
            val path = android.graphics.Path(); path.moveTo(x, y)
            val g = android.accessibilityservice.GestureDescription.Builder()
                .addStroke(android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, 60)).build()
            val ok = dispatchGesture(g, object : GestureResultCallback() {
                override fun onCompleted(d: android.accessibilityservice.GestureDescription?) { uiH.post(restore) }
                override fun onCancelled(d: android.accessibilityservice.GestureDescription?) { uiH.post(restore) }
            }, null)
            if (!ok) uiH.post(restore)
            uiH.postDelayed(restore, 600)
        } catch (t: Throwable) { uiH.post(restore) }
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
        else if (p !in ignore && lockV != null) hideLock()
        if (p in ignore) return
        // Hộp thoại, bàn phím, menu của chính app đó vẫn mang tên app; chỉ ghi nhận khi đổi app
        if (p != pkg) {
            pkg = p
            at = System.currentTimeMillis()
        }
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        hideLock()
        inst = null
        pkg = ""
        try {
            Store.dbg(this, "TRỢ NĂNG bị ngắt")
        } catch (t: Throwable) {
        }
        return super.onUnbind(intent)
    }
}
