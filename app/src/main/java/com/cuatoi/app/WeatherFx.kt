package com.cuatoi.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import org.json.JSONObject
import java.util.Random

/** Hiệu ứng thời tiết vẽ bằng Canvas, chỉ chạy khi đang hiện. Không nhận chạm (chạm xuyên xuống trang chủ). */
class WeatherFx(ctx: Context) : View(ctx) {
    var mode = "off"
        set(v) { if (field != v) { field = v; seed() }; applyRun() }
    private val rnd = Random(7)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var xs = FloatArray(0); private var ys = FloatArray(0); private var zs = FloatArray(0)
    private var t = 0f
    private var running = false
    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            t += 0.033f
            invalidate()
            postDelayed(this, 33)
        }
    }

    private fun n() = when (mode) { "rain" -> 70; "snow" -> 55; "stars" -> 40; "cloud" -> 5; else -> 0 }

    private fun seed() {
        val k = n()
        xs = FloatArray(k) { rnd.nextFloat() }; ys = FloatArray(k) { rnd.nextFloat() }; zs = FloatArray(k) { 0.4f + rnd.nextFloat() * 0.6f }
    }

    private fun applyRun() {
        val want = mode != "off" && isShown && isAttachedToWindow
        if (want && !running) { running = true; post(tick) }
        else if (!want) { running = false; removeCallbacks(tick) }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); applyRun() }
    override fun onDetachedFromWindow() { running = false; removeCallbacks(tick); super.onDetachedFromWindow() }
    override fun onVisibilityChanged(changedView: View, visibility: Int) { super.onVisibilityChanged(changedView, visibility); applyRun() }
    override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(visibility); applyRun() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0 || mode == "off") return
        if (xs.size != n()) seed()
        val d = resources.displayMetrics.density
        when (mode) {
            "rain" -> {
                p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
                for (i in xs.indices) {
                    val y = ((ys[i] + t * (0.9f + zs[i])) % 1f) * (h + 40 * d) - 20 * d
                    val x = ((xs[i] - (y / h) * 0.06f) % 1f + 1f) % 1f * w
                    p.strokeWidth = (1f + zs[i]) * d; p.color = Color.argb((50 + 70 * zs[i]).toInt(), 70, 130, 200)
                    c.drawLine(x, y, x - 3 * d, y + (12 + 10 * zs[i]) * d, p)
                }
            }
            "snow" -> {
                p.style = Paint.Style.FILL
                for (i in xs.indices) {
                    val y = ((ys[i] + t * 0.08f * (0.5f + zs[i])) % 1f) * (h + 20 * d) - 10 * d
                    val x = (xs[i] * w + Math.sin((t * 1.2f + i).toDouble()).toFloat() * 14 * d)
                    p.color = Color.argb((120 + 100 * zs[i]).toInt(), 255, 255, 255)
                    c.drawCircle(x, y, (2f + 3f * zs[i]) * d, p)
                    p.color = Color.argb(40, 120, 160, 210); p.style = Paint.Style.STROKE; p.strokeWidth = d
                    c.drawCircle(x, y, (2f + 3f * zs[i]) * d, p); p.style = Paint.Style.FILL
                }
            }
            "sun" -> {
                p.style = Paint.Style.FILL
                val cx = w - 56 * d; val cy = 70 * d
                for (k in 4 downTo 1) { p.color = Color.argb(22, 255, 190, 60); c.drawCircle(cx, cy, (28 + k * 22 + 4 * Math.sin((t * 1.5f).toDouble()).toFloat()) * d, p) }
                p.color = Color.argb(150, 255, 176, 40); c.drawCircle(cx, cy, 26 * d, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 3 * d; p.strokeCap = Paint.Cap.ROUND; p.color = Color.argb(110, 255, 176, 40)
                for (r in 0 until 12) {
                    val a = r * Math.PI / 6 + t * 0.25
                    c.drawLine(cx + (36 * Math.cos(a)).toFloat() * d, cy + (36 * Math.sin(a)).toFloat() * d, cx + (48 * Math.cos(a)).toFloat() * d, cy + (48 * Math.sin(a)).toFloat() * d, p)
                }
            }
            "cloud" -> {
                p.style = Paint.Style.FILL
                for (i in xs.indices) {
                    val sp = 0.012f + 0.012f * zs[i]
                    val x = (((xs[i] + t * sp) % 1.4f) - 0.2f) * w
                    val y = (0.04f + ys[i] * 0.45f) * h
                    val s = (38 + 50 * zs[i]) * d
                    p.color = Color.argb((50 + 40 * zs[i]).toInt(), 150, 165, 185)
                    c.drawCircle(x, y, s * 0.5f, p); c.drawCircle(x + s * 0.5f, y - s * 0.2f, s * 0.6f, p)
                    c.drawCircle(x + s, y, s * 0.5f, p); c.drawRect(x, y, x + s, y + s * 0.5f, p)
                }
            }
            "stars" -> {
                p.style = Paint.Style.FILL
                p.color = Color.argb(28, 20, 30, 80); c.drawRect(0f, 0f, w, h, p)
                for (i in xs.indices) {
                    val a = 0.35f + 0.65f * (0.5f + 0.5f * Math.sin((t * (1f + zs[i]) * 1.6f + i * 2f).toDouble()).toFloat())
                    p.color = Color.argb((190 * a).toInt(), 255, 214, 120)
                    c.drawCircle(xs[i] * w, ys[i] * h, (1f + 2f * zs[i]) * d, p)
                }
                p.color = Color.argb(150, 255, 240, 200); c.drawCircle(w - 50 * d, 64 * d, 16 * d, p)
                p.color = Color.argb(255, 250, 244, 234); c.drawCircle(w - 44 * d, 60 * d, 14 * d, p)
            }
        }
    }

    companion object {
        /** Đổi mã thời tiết Open-Meteo sang kiểu hiệu ứng. */
        fun fromCode(code: Int, day: Boolean): String = when (code) {
            0, 1 -> if (day) "sun" else "stars"
            2, 3, 45, 48 -> "cloud"
            in 71..77, 85, 86 -> "snow"
            in 51..67, in 80..82, in 95..99 -> "rain"
            else -> "cloud"
        }

        /** Gọi trong luồng nền. Trả về {mode,temp,city} hoặc null nếu lỗi mạng. */
        fun fetch(ctx: Context, city: String): JSONObject? {
            val sp = Store.p(ctx)
            try {
                val old = JSONObject(sp.getString("wx_cache", "{}") ?: "{}")
                if (old.optString("q") == city && System.currentTimeMillis() - old.optLong("at") < 30 * 60000L && old.has("mode")) return old
                val g = JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?count=1&language=vi&name=" + java.net.URLEncoder.encode(city, "UTF-8")))
                val r = g.optJSONArray("results")?.optJSONObject(0) ?: return null
                val f = JSONObject(get("https://api.open-meteo.com/v1/forecast?current=temperature_2m,weather_code,is_day&latitude=${r.getDouble("latitude")}&longitude=${r.getDouble("longitude")}"))
                val cur = f.getJSONObject("current")
                val o = JSONObject()
                o.put("q", city).put("city", r.optString("name", city)).put("temp", Math.round(cur.getDouble("temperature_2m")).toInt())
                o.put("mode", fromCode(cur.getInt("weather_code"), cur.optInt("is_day", 1) == 1)).put("at", System.currentTimeMillis())
                sp.edit().putString("wx_cache", o.toString()).apply()
                return o
            } catch (e: Exception) { return null }
        }

        private fun get(u: String): String {
            val c = java.net.URL(u).openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 8000; c.readTimeout = 8000
            return c.inputStream.bufferedReader().use { it.readText() }
        }
    }
}
