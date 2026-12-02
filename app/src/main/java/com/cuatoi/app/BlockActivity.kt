package com.cuatoi.app

import android.app.Activity
import android.os.Bundle
import android.view.View

/**
 * Màn hình chặn dạng "trang của Tau": khi hết giờ, Tau tự đưa mình lên trước app bị chặn.
 * Tiến trình đang có màn hình ở trước nên hệ thống gần như không tắt được, và app bên dưới bị tạm dừng thật sự.
 * Hết đếm ngược thì màn hình này tự đóng và trả về app bị chặn.
 */
class BlockActivity : Activity() {
    companion object {
        @Volatile var inst: BlockActivity? = null
        @Volatile var resumed: Boolean = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val svc = MonitorService.inst
        val pkg = intent.getStringExtra("pkg") ?: ""
        val reason = intent.getIntExtra("reason", 1)
        if (svc == null || pkg.isEmpty()) {
            finish()
            return
        }
        inst = this
        val v: View = svc.blockView(pkg, reason)
        setContentView(v)
    }

    override fun onResume() {
        super.onResume()
        resumed = true
    }

    override fun onPause() {
        super.onPause()
        resumed = false
    }

    override fun onDestroy() {
        resumed = false
        if (inst === this) inst = null
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        MonitorService.inst?.goHomePublic()
    }
}
