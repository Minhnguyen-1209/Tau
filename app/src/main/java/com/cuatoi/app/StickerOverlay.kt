package com.cuatoi.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import java.io.File

/** Nút nhãn dán nổi trên mọi app: kéo để đổi chỗ, giữ rồi lướt lên để chọn nhãn dán. */
class StickerOverlay(private val ctx: Context) {
    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val h = Handler(Looper.getMainLooper())
    private var fab: TextView? = null
    private var fabLp: WindowManager.LayoutParams? = null
    private var bar: LinearLayout? = null
    private var emote: ImageView? = null
    private var holding = false
    private var hover = -1

    private fun dp(v: Int) = (v * ctx.resources.displayMetrics.density).toInt()
    private fun pr() = Store.p(ctx)
    private fun type() = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
    private fun lp(w: Int, hh: Int, touch: Boolean): WindowManager.LayoutParams {
        var f = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (!touch) f = f or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val p = WindowManager.LayoutParams(w, hh, type(), f, PixelFormat.TRANSLUCENT)
        p.gravity = Gravity.TOP or Gravity.START
        return p
    }

    fun shown(): Boolean = fab != null

    fun wanted(): Boolean = pr().getBoolean("st_global", true) && (Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(ctx))

    /** Gọi định kỳ: bật, tắt hoặc đổi cỡ nút theo cài đặt. */
    private var wfx: WeatherFx? = null
    private var wfxHide: Runnable? = null

    private fun dropFx() {
        wfxHide?.let { h.removeCallbacks(it) }; wfxHide = null
        wfx?.let { try { wm.removeView(it) } catch (_: Throwable) {} }; wfx = null
    }

    /** Hiệu ứng thời tiết toàn màn hình, chỉ hiện vài giây cùng lúc với nhãn dán. */
    private fun showFx() {
        if (!pr().getBoolean("wx_global", false)) return
        dropFx()
        val m0 = pr().getString("wx_mode", "auto") ?: "auto"
        var m = m0
        val city = pr().getString("wx_city", "Hà Nội") ?: "Hà Nội"
        if (m == "auto" || m == "off") {
            val c0 = try { org.json.JSONObject(pr().getString("wx_cache", "{}") ?: "{}") } catch (e: Exception) { org.json.JSONObject() }
            val hr = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            m = if (c0.optString("q") == city && c0.has("mode")) c0.optString("mode") else if (hr in 6..17) "sun" else "stars"
            if (System.currentTimeMillis() - wfxAt > 30 * 60000L) { wfxAt = System.currentTimeMillis(); Thread { WeatherFx.fetch(ctx, city) }.start() }
        }
        val v = WeatherFx(ctx); v.mode = m; v.alpha = 0f
        try { wm.addView(v, lp(-1, -1, false)); wfx = v } catch (t: Throwable) { Store.dbg(ctx, "hiệu ứng thời tiết lỗi: ${t.message}"); return }
        v.animate().alpha(0.85f).setDuration(300).start()
        val secs = pr().getInt("wx_secs", 3)
        val r = Runnable { v.animate().alpha(0f).setDuration(500).withEndAction { if (wfx === v) dropFx() }.start() }
        wfxHide = r
        h.postDelayed(r, secs * 1000L)
    }
    private var wfxAt = 0L

    fun sync() {
        if (!pr().getBoolean("wx_global", false)) dropFx()
        if (!wanted()) { hide(); return }
        val size = dp(pr().getInt("st_fab", 46))
        if (fab == null) show(size) else if (fabLp?.width != size) { fabLp?.width = size; fabLp?.height = size; try { wm.updateViewLayout(fab, fabLp) } catch (_: Throwable) {} }
    }

    private fun slots(): Array<String> {
        val a = try { JSONArray(pr().getString("st_slots", "[]")) } catch (e: Exception) { JSONArray() }
        return Array(5) { a.optString(it, "") }
    }

    private fun thumb(f: String, sample: Int): Bitmap? {
        if (f.isEmpty()) return null
        val file = File(File(ctx.filesDir, "stickers"), f)
        if (!file.isFile) return null
        val o = BitmapFactory.Options(); o.inSampleSize = sample
        return BitmapFactory.decodeFile(file.path, o)
    }

    private fun show(size: Int) {
        val dm = ctx.resources.displayMetrics
        val v = TextView(ctx)
        v.text = "✿"; v.textSize = size / ctx.resources.displayMetrics.density * 0.48f
        v.setTextColor(Color.WHITE); v.gravity = Gravity.CENTER
        val g = GradientDrawable(); g.shape = GradientDrawable.OVAL; g.setColor(Color.parseColor("#E96824"))
        v.background = g; v.alpha = 0.92f
        val p = lp(size, size, true)
        p.x = pr().getInt("st_x", dm.widthPixels - size - dp(10))
        p.y = pr().getInt("st_y", (dm.heightPixels * 0.6f).toInt())
        fabLp = p
        val slop = ViewConfiguration.get(ctx).scaledTouchSlop
        var dx = 0f; var dy = 0f; var sx = 0; var sy = 0; var moved = false
        val openRun = Runnable { holding = true; openBar() }
        var slid = false; var opened = false
        val appRun = Runnable {
            if (holding && !slid) {
                opened = true
                closeBar(); holding = false; hover = -1
                try { v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS) } catch (_: Throwable) {}
                try {
                    val i = android.content.Intent(ctx, MainActivity::class.java)
                    i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP or android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                    ctx.startActivity(i)
                } catch (t: Throwable) { Store.dbg(ctx, "mở Tau từ nút lỗi: ${t.message}") }
            }
        }
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dx = e.rawX; dy = e.rawY; sx = p.x; sy = p.y; moved = false; holding = false; slid = false; opened = false
                    h.postDelayed(openRun, 300)
                    h.postDelayed(appRun, 1300)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (holding) {
                        val i = slotAt(e.rawY)
                        if (i != -1) slid = true
                        if (i != hover) { hover = i; paintBar() }
                    } else if (moved || Math.abs(e.rawX - dx) > slop || Math.abs(e.rawY - dy) > slop) {
                        moved = true
                        h.removeCallbacks(openRun); h.removeCallbacks(appRun)
                        val dm2 = ctx.resources.displayMetrics
                        p.x = (sx + (e.rawX - dx)).toInt().coerceIn(0, dm2.widthPixels - p.width)
                        p.y = (sy + (e.rawY - dy)).toInt().coerceIn(0, dm2.heightPixels - p.height)
                        try { wm.updateViewLayout(v, p) } catch (_: Throwable) {}
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    h.removeCallbacks(openRun); h.removeCallbacks(appRun)
                    if (opened) { opened = false }
                    else if (holding) {
                        val pick = hover
                        closeBar(); holding = false; hover = -1
                        if (e.actionMasked == MotionEvent.ACTION_UP) {
                            val sl = slots()
                            if (pick in 0..4 && sl[pick].isNotEmpty()) showEmote(sl[pick])
                            else if (pick in 0..4) Toast.makeText(ctx, "Ô ${pick + 1} đang trống.", Toast.LENGTH_SHORT).show()
                        }
                    } else if (moved) {
                        pr().edit().putInt("st_x", p.x).putInt("st_y", p.y).apply()
                    } else if (e.actionMasked == MotionEvent.ACTION_UP) {
                        val all = slots().filter { it.isNotEmpty() }
                        if (all.isEmpty()) Toast.makeText(ctx, "Chưa có nhãn dán nào trong 5 ô. Thêm trong Cuộc sống → Nhãn dán.", Toast.LENGTH_LONG).show()
                        else showEmote(all.random())
                    }
                }
            }
            true
        }
        try { wm.addView(v, p); fab = v } catch (t: Throwable) { Store.dbg(ctx, "nhãn dán nổi lỗi: ${t.message}") }
    }

    private fun openBar() {
        closeBar()
        val b = LinearLayout(ctx)
        b.orientation = LinearLayout.VERTICAL; b.gravity = Gravity.CENTER
        b.setPadding(dp(6), dp(6), dp(6), dp(6))
        val bg = GradientDrawable(); bg.setColor(Color.parseColor("#F2FFFDF9")); bg.setStroke(dp(1), Color.parseColor("#EAD9C7")); bg.cornerRadius = dp(26).toFloat()
        b.background = bg
        val sl = slots()
        val cell = dp(54)
        for (i in 0 until 5) {
            val iv = ImageView(ctx)
            thumb(sl[i], 3)?.let { iv.setImageBitmap(it) }
            iv.setPadding(dp(3), dp(3), dp(3), dp(3))
            b.addView(iv, LinearLayout.LayoutParams(cell, cell).also { it.topMargin = dp(2); it.bottomMargin = dp(2) })
        }
        val fp = fabLp ?: return
        val hh = 5 * (cell + dp(4)) + dp(12)
        val p = lp(-2, -2, false)
        p.x = (fp.x + fp.width / 2 - (cell + dp(12)) / 2).coerceAtLeast(0)
        p.y = (fp.y - hh - dp(8)).coerceAtLeast(dp(8))
        try { wm.addView(b, p); bar = b; hover = -1; paintBar() } catch (_: Throwable) {}
    }

    private fun closeBar() {
        bar?.let { try { wm.removeView(it) } catch (_: Throwable) {} }
        bar = null
    }

    private fun slotAt(rawY: Float): Int {
        val b = bar ?: return -1
        val loc = IntArray(2)
        for (i in 0 until b.childCount) {
            val c = b.getChildAt(i)
            c.getLocationOnScreen(loc)
            if (rawY >= loc[1] - dp(3) && rawY <= loc[1] + c.height + dp(3)) return i
        }
        return -1
    }

    private fun paintBar() {
        val b = bar ?: return
        val sl = slots()
        for (i in 0 until b.childCount) {
            val iv = b.getChildAt(i)
            val g = GradientDrawable(); g.cornerRadius = dp(16).toFloat()
            g.setColor(Color.parseColor(if (i == hover) "#F5DFC9" else if (sl[i].isNotEmpty()) "#FFF6EC" else "#F4EAE2"))
            if (i == hover) g.setStroke(dp(2), Color.parseColor("#E96824"))
            iv.background = g
            iv.scaleX = if (i == hover) 1.18f else 1f; iv.scaleY = iv.scaleX
        }
    }

    private var emoteHide: Runnable? = null

    private fun scheduleHide(iv: ImageView) {
        emoteHide?.let { h.removeCallbacks(it) }
        val r = Runnable {
            iv.animate().alpha(0f).scaleX(0.7f).scaleY(0.7f).setDuration(350).withEndAction {
                try { wm.removeView(iv) } catch (_: Throwable) {}
                if (emote === iv) emote = null
            }.start()
        }
        emoteHide = r
        h.postDelayed(r, pr().getInt("st_secs", 4) * 1000L)
    }

    /** Nhãn dán hiện ra: kéo thẳng nó tới chỗ muốn, vị trí được nhớ cho lần sau. */
    fun showEmote(f: String) {
        val bm = thumb(f, 1) ?: return
        showFx()
        emote?.let { try { wm.removeView(it) } catch (_: Throwable) {} }
        val size = dp(pr().getInt("st_big", 170))
        val iv = ImageView(ctx); iv.setImageBitmap(bm)
        iv.scaleX = 0.2f; iv.scaleY = 0.2f; iv.alpha = 0f
        val dm = ctx.resources.displayMetrics
        val p = lp(size, size, true)
        p.x = pr().getInt("st_ex", (dm.widthPixels - size) / 2).coerceIn(0, Math.max(0, dm.widthPixels - size))
        p.y = pr().getInt("st_ey", (dm.heightPixels - size) / 2).coerceIn(0, Math.max(0, dm.heightPixels - size))
        var dx = 0f; var dy = 0f; var sx = 0; var sy = 0
        iv.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dx = e.rawX; dy = e.rawY; sx = p.x; sy = p.y
                    emoteHide?.let { h.removeCallbacks(it) }
                }
                MotionEvent.ACTION_MOVE -> {
                    p.x = (sx + (e.rawX - dx)).toInt().coerceIn(0, Math.max(0, dm.widthPixels - size))
                    p.y = (sy + (e.rawY - dy)).toInt().coerceIn(0, Math.max(0, dm.heightPixels - size))
                    try { wm.updateViewLayout(v, p) } catch (_: Throwable) {}
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    pr().edit().putInt("st_ex", p.x).putInt("st_ey", p.y).apply()
                    scheduleHide(iv)
                }
            }
            true
        }
        try { wm.addView(iv, p) } catch (_: Throwable) { return }
        emote = iv
        iv.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(220).setInterpolator(android.view.animation.OvershootInterpolator(2f)).start()
        scheduleHide(iv)
    }

    private var placeViews: List<View> = emptyList()

    /** Chế độ chỉnh vị trí: kéo nhãn dán mẫu tới chỗ muốn nhãn dán hiện ra, rồi bấm Xong. */
    fun place() {
        endPlace()
        val dm = ctx.resources.displayMetrics
        val size = dp(pr().getInt("st_big", 170))
        val sl = slots()
        val iv = ImageView(ctx)
        val bm = sl.firstOrNull { it.isNotEmpty() }?.let { thumb(it, 1) }
        if (bm != null) iv.setImageBitmap(bm) else iv.setBackgroundColor(Color.parseColor("#55E96824"))
        val frame = GradientDrawable(); frame.setStroke(dp(2), Color.parseColor("#E96824")); frame.cornerRadius = dp(12).toFloat()
        iv.foreground = frame
        val p = lp(size, size, true)
        p.x = pr().getInt("st_ex", (dm.widthPixels - size) / 2).coerceIn(0, Math.max(0, dm.widthPixels - size))
        p.y = pr().getInt("st_ey", (dm.heightPixels - size) / 2).coerceIn(0, Math.max(0, dm.heightPixels - size))
        var dx = 0f; var dy = 0f; var sx = 0; var sy = 0
        iv.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; sx = p.x; sy = p.y }
                MotionEvent.ACTION_MOVE -> {
                    p.x = (sx + (e.rawX - dx)).toInt().coerceIn(0, Math.max(0, dm.widthPixels - size))
                    p.y = (sy + (e.rawY - dy)).toInt().coerceIn(0, Math.max(0, dm.heightPixels - size))
                    try { wm.updateViewLayout(v, p) } catch (_: Throwable) {}
                }
            }
            true
        }
        val ok = TextView(ctx)
        ok.text = "Xong · lưu vị trí"; ok.setTextColor(Color.WHITE); ok.textSize = 15f; ok.gravity = Gravity.CENTER
        ok.setPadding(dp(22), dp(12), dp(22), dp(12))
        val bg = GradientDrawable(); bg.setColor(Color.parseColor("#E96824")); bg.cornerRadius = dp(24).toFloat()
        ok.background = bg
        val op = lp(-2, -2, true)
        op.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        op.y = dp(80)
        ok.setOnClickListener {
            pr().edit().putInt("st_ex", p.x).putInt("st_ey", p.y).apply()
            endPlace()
            Toast.makeText(ctx, "Đã lưu vị trí nhãn dán.", Toast.LENGTH_SHORT).show()
        }
        try { wm.addView(iv, p); wm.addView(ok, op); placeViews = listOf(iv, ok) } catch (t: Throwable) { endPlace() }
    }

    private fun endPlace() {
        for (v in placeViews) try { wm.removeView(v) } catch (_: Throwable) {}
        placeViews = emptyList()
    }

    fun hide() {
        dropFx()
        endPlace()
        closeBar()
        emote?.let { try { wm.removeView(it) } catch (_: Throwable) {} }; emote = null
        fab?.let { try { wm.removeView(it) } catch (_: Throwable) {} }; fab = null; fabLp = null
    }
}
