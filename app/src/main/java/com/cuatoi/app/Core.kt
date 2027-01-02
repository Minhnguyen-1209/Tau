package com.cuatoi.app

import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.app.KeyguardManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.PowerManager
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.Manifest
import android.provider.Settings
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

/* ---------- Tiện ích thời gian ---------- */
object T {
    private fun cal(ms: Long): Calendar {
        val c = Calendar.getInstance()
        c.timeInMillis = ms
        return c
    }

    fun dayStart(ms: Long): Long {
        val c = cal(ms)
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun addDays(ms: Long, d: Int): Long {
        val c = cal(ms)
        c.add(Calendar.DAY_OF_YEAR, d)
        return c.timeInMillis
    }

    fun key(ms: Long): String {
        val c = cal(ms)
        return String.format(Locale.US, "%04d%02d%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    fun hm(ms: Long): String {
        val c = cal(ms)
        return String.format(Locale.US, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
    }

    fun hms(ms: Long): String {
        val c = cal(ms)
        return String.format(Locale.US, "%02d:%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.SECOND))
    }

    fun mm(minOfDay: Int): String = String.format(Locale.US, "%02d:%02d", minOfDay / 60, minOfDay % 60)

    fun dow(ms: Long): String =
        arrayOf("CN", "T2", "T3", "T4", "T5", "T6", "T7")[cal(ms).get(Calendar.DAY_OF_WEEK) - 1]

    fun dom(ms: Long): String = cal(ms).get(Calendar.DAY_OF_MONTH).toString()

    fun month(ms: Long): String = (cal(ms).get(Calendar.MONTH) + 1).toString()

    fun fmt(ms: Long): String {
        val m = ms / 60000
        return if (m >= 60) "${m / 60}h ${m % 60}p" else if (m == 0L && ms >= 1000) "<1p" else "${m}p"
    }

    fun delta(cur: Long, prev: Long): String {
        if (prev <= 0L) return "mới"
        val d = (cur - prev) * 100 / prev
        return if (d >= 0) "+$d%" else "$d%"
    }
}

/* ---------- Lưu cài đặt ---------- */
object Store {
    fun p(c: Context): SharedPreferences = c.getSharedPreferences("tau", Context.MODE_PRIVATE)

    fun limitMin(c: Context, pkg: String): Int = p(c).getInt("lim_$pkg", 0)

    fun setLimit(c: Context, pkg: String, m: Int) {
        val e = p(c).edit()
        if (m <= 0) e.remove("lim_$pkg") else e.putInt("lim_$pkg", m)
        e.apply()
    }

    fun focusApps(c: Context): Set<String> =
        p(c).getStringSet("focus_apps", emptySet()) ?: emptySet()

    fun setFocusApp(c: Context, pkg: String, on: Boolean) {
        val s = focusApps(c).toMutableSet()
        if (on) s.add(pkg) else s.remove(pkg)
        p(c).edit().putStringSet("focus_apps", s).apply()
    }

    fun focusEnd(c: Context): Long = p(c).getLong("focus_end", 0L)

    fun setFocusEnd(c: Context, t: Long, fromLink: Boolean = false, fv: Long = 0L) {
        val now = System.currentTimeMillis()
        val natural = !fromLink && t == 0L && focusEnd(c) <= now   // hết giờ tự nhiên: cả hai bên tự hết, không cần đồng bộ
        val e = p(c).edit().putLong("focus_end", t)
        if (fromLink) e.putLong("focus_fv", fv) else if (!natural) e.putLong("focus_fv", now)
        e.apply()
        if (!fromLink && !natural) Link.pushAsync(c, "focus")
        try { FocusQuick.bar(c) } catch (_: Throwable) {}
    }

    fun entLimit(c: Context): Int = p(c).getInt("ent_lim", 0)

    fun setEntLimit(c: Context, m: Int) {
        p(c).edit().putInt("ent_lim", Math.max(0, m)).apply()
    }

    fun entOn(c: Context): Set<String> = p(c).getStringSet("ent_on", emptySet()) ?: emptySet()

    fun entOff(c: Context): Set<String> = p(c).getStringSet("ent_off", emptySet()) ?: emptySet()

    fun bedOn(c: Context): Boolean = p(c).getBoolean("bed_on", false)

    fun bedStart(c: Context): Int = p(c).getInt("bed_s", 23 * 60)

    fun bedEnd(c: Context): Int = p(c).getInt("bed_e", 6 * 60)

    /** Đang trong giờ đi ngủ (qua nửa đêm cũng đúng). */
    fun bedActive(c: Context, now: Long): Boolean {
        if (!bedOn(c)) return false
        val m = ((now - T.dayStart(now)) / 60000L).toInt()
        val s = bedStart(c)
        val e = bedEnd(c)
        return if (s <= e) m in s until e else (m >= s || m < e)
    }

    fun goalMin(c: Context): Int = p(c).getInt("goal_min", 0)

    /* ----- Nhóm app: ent, study, work hoặc custom:<tên>; rỗng là mặc định ----- */
    fun cat(c: Context, pkg: String): String = p(c).getString("cat_$pkg", "") ?: ""

    fun setCat(c: Context, pkg: String, v: String) {
        val e = p(c).edit()
        if (v.isEmpty()) e.remove("cat_$pkg") else e.putString("cat_$pkg", v)
        e.apply()
    }

    fun catLabel(v: String): String = when {
        v == "ent" -> "Giải trí"
        v == "study" -> "Học tập"
        v == "work" -> "Công việc"
        v.startsWith("custom:") -> v.substring(7)
        else -> "Chưa phân loại"
    }

    /* ----- Khung giờ bị chặn của từng app: "bắt đầu-kết thúc" tính bằng phút trong ngày ----- */
    fun win(c: Context, pkg: String): IntArray? {
        val s = p(c).getString("win_$pkg", null) ?: return null
        val a = s.split("-")
        if (a.size != 2) return null
        return intArrayOf(a[0].toIntOrNull() ?: return null, a[1].toIntOrNull() ?: return null)
    }

    fun setWin(c: Context, pkg: String, s: Int, e: Int) {
        val ed = p(c).edit()
        if (s < 0) ed.remove("win_$pkg") else ed.putString("win_$pkg", "$s-$e")
        ed.apply()
    }

    fun inWin(c: Context, pkg: String, now: Long): Boolean {
        val w = win(c, pkg) ?: return false
        val m = ((now - T.dayStart(now)) / 60000L).toInt()
        return if (w[0] <= w[1]) m in w[0] until w[1] else (m >= w[0] || m < w[1])
    }

    fun warnMin(c: Context): Int = p(c).getInt("warn_min", 10)

    /* ----- Số lần bị chặn mỗi ngày ----- */
    fun blkAdd(c: Context, pkg: String) {
        val k = "blk_" + T.key(System.currentTimeMillis())
        val o = try { JSONObject(p(c).getString(k, "{}") ?: "{}") } catch (e: Exception) { JSONObject() }
        o.put(pkg, o.optInt(pkg, 0) + 1)
        p(c).edit().putString(k, o.toString()).apply()
    }

    fun blkDay(c: Context, key: String): Map<String, Int> {
        val out = HashMap<String, Int>()
        try {
            val o = JSONObject(p(c).getString("blk_$key", "{}") ?: "{}")
            val it = o.keys()
            while (it.hasNext()) {
                val k = it.next()
                out[k] = o.getInt(k)
            }
        } catch (e: Exception) {
        }
        return out
    }

    /* ----- Lịch sử tập trung ----- */
    /** Bắt đầu một phiên tập trung từ ngoài giao diện chính (hộp thoại hỏi). Trả về false nếu chưa chọn app cần chặn. */
    fun startFocusNow(c: Context, minutes: Int): Boolean {
        if (focusEnd(c) > System.currentTimeMillis()) return true
        if (focusApps(c).isEmpty()) return false
        p(c).edit().putLong("stop_req", 0L).apply()
        focusBegin(c, System.currentTimeMillis(), minutes)
        setFocusEnd(c, System.currentTimeMillis() + minutes * 60000L)
        return true
    }

    fun focusBegin(c: Context, start: Long, planned: Int) {
        p(c).edit().putLong("fc_start", start).putInt("fc_plan", planned).apply()
    }

    /** Ghi một phiên tập trung đã kết thúc (tự hết giờ hoặc bị dừng) vào lịch sử, giữ 40 phiên. */
    fun focusFinish(c: Context, endAt: Long) {
        val s = p(c).getLong("fc_start", 0L)
        if (s <= 0L) return
        val plan = p(c).getInt("fc_plan", 0)
        val done = Math.max(0L, Math.min(endAt - s, plan * 60000L)) / 60000L
        val a = try { JSONArray(p(c).getString("fc_hist", "[]") ?: "[]") } catch (e: Exception) { JSONArray() }
        a.put(JSONObject().put("s", s).put("p", plan).put("d", done))
        val keep = JSONArray()
        for (i in Math.max(0, a.length() - 40) until a.length()) keep.put(a.get(i))
        p(c).edit().putString("fc_hist", keep.toString()).remove("fc_start").apply()
        if (done >= 1L) dayAdd(c, T.key(T.dayStart(s)), done.toInt())
    }

    /** Phút tập trung theo từng ngày, giữ vĩnh viễn (khác với fc_hist chỉ giữ 40 phiên gần nhất). */
    fun days(c: Context): JSONObject {
        val raw = p(c).getString("fc_days", null)
        if (raw != null) return try { JSONObject(raw) } catch (e: Exception) { JSONObject() }
        val o = JSONObject()
        val h = focusHist(c)
        for (i in 0 until h.length()) {
            val x = h.getJSONObject(i)
            if (x.optLong("d") >= 1L) {
                val k = T.key(T.dayStart(x.getLong("s")))
                o.put(k, o.optInt(k, 0) + x.getLong("d").toInt())
            }
        }
        p(c).edit().putString("fc_days", o.toString()).apply()
        return o
    }

    fun dayAdd(c: Context, key: String, min: Int) {
        val o = days(c)
        o.put(key, o.optInt(key, 0) + min)
        p(c).edit().putString("fc_days", o.toString()).apply()
    }

    /** Tổng số lần chặn từ trước đến nay. */
    fun blkTotal(c: Context): Int {
        var n = 0
        for ((k, v) in p(c).all) {
            if (k.startsWith("blk_") && v is String) {
                try {
                    val o = JSONObject(v)
                    val it = o.keys()
                    while (it.hasNext()) n += o.optInt(it.next(), 0)
                } catch (_: Exception) {}
            }
        }
        return n
    }

    fun focusHist(c: Context): JSONArray = try { JSONArray(p(c).getString("fc_hist", "[]") ?: "[]") } catch (e: Exception) { JSONArray() }

    fun waitSec(c: Context): Int = p(c).getInt("wait_sec", 15)

    fun openSec(c: Context): Int = p(c).getInt("open_sec", 60)

    fun setWaitSec(c: Context, v: Int) {
        p(c).edit().putInt("wait_sec", v).apply()
    }

    fun setOpenSec(c: Context, v: Int) {
        p(c).edit().putInt("open_sec", v).apply()
    }

    fun setLast(c: Context, pkg: String) {
        p(c).edit().putString("last_pkg", pkg).putLong("last_t", System.currentTimeMillis()).apply()
    }

    fun setErr(c: Context, msg: String) {
        p(c).edit().putString("last_err", msg).apply()
    }

    /** Nhật ký ngắn về vòng đời dịch vụ (giữ 6 dòng gần nhất) để biết dịch vụ bị tắt lúc nào. */
    fun logSvc(c: Context, msg: String) {
        val old = p(c).getString("svc_log", "") ?: ""
        val lines = (old.split("\n").filter { it.isNotEmpty() } + (T.hms(System.currentTimeMillis()) + " " + msg)).takeLast(6)
        p(c).edit().putString("svc_log", lines.joinToString("\n")).apply()
    }

    private val dbgBuf = ArrayList<String>()

    /** Nhật ký chi tiết cho việc chặn/ô thời gian (giữ 120 dòng cuối, lưu lại để xem sau khi dịch vụ bị tắt). */
    @Synchronized
    fun dbg(c: Context, msg: String) {
        if (dbgBuf.isEmpty()) {
            val old = p(c).getString("dbg_log", "") ?: ""
            dbgBuf.addAll(old.split("\n").filter { it.isNotEmpty() })
        }
        val t = System.currentTimeMillis()
        dbgBuf.add(T.hms(t) + "." + (t % 1000).toString().padStart(3, '0') + " " + msg)
        while (dbgBuf.size > 250) dbgBuf.removeAt(0)
        p(c).edit().putString("dbg_log", dbgBuf.joinToString("\n")).apply()
    }

    @Synchronized
    fun dbgClear(c: Context) {
        dbgBuf.clear()
        p(c).edit().remove("dbg_log").apply()
    }

    fun dbgText(c: Context): String = p(c).getString("dbg_log", "") ?: ""

    /** Lưu chi tiết từng khung 30 phút của một ngày, giữ 3 tuần. */
    fun saveSlots(c: Context, key: String, sl: Array<HashMap<String, Long>>) {
        val o = JSONObject()
        for (i in 0 until 48) {
            if (sl[i].isEmpty()) continue
            val a = JSONObject()
            for ((k, v) in sl[i]) a.put(k, v)
            o.put(i.toString(), a)
        }
        p(c).edit().putString("slot_$key", o.toString()).apply()
    }

    fun loadSlots(c: Context, key: String): Array<HashMap<String, Long>> {
        val out = Array(48) { HashMap<String, Long>() }
        val s = p(c).getString("slot_$key", null) ?: return out
        try {
            val o = JSONObject(s)
            val it = o.keys()
            while (it.hasNext()) {
                val k = it.next()
                val a = o.getJSONObject(k)
                val ak = a.keys()
                while (ak.hasNext()) {
                    val pk = ak.next()
                    out[k.toInt()][pk] = a.getLong(pk)
                }
            }
        } catch (e: Exception) {
        }
        return out
    }

    fun pruneSlots(c: Context, olderThanKey: String) {
        val e = p(c).edit()
        for (k in p(c).all.keys) if (k.startsWith("slot_") && k.substring(5) < olderThanKey) e.remove(k)
        e.apply()
    }

    fun saveDay(c: Context, key: String, m: Map<String, Long>) {
        val o = JSONObject()
        for ((k, v) in m) o.put(k, v)
        p(c).edit().putString("day_$key", o.toString()).apply()
    }

    fun loadDay(c: Context, key: String): Map<String, Long> {
        val s = p(c).getString("day_$key", null) ?: return emptyMap()
        return try {
            val o = JSONObject(s)
            val out = HashMap<String, Long>()
            val it = o.keys()
            while (it.hasNext()) {
                val k = it.next()
                out[k] = o.getLong(k)
            }
            out
        } catch (e: Exception) {
            emptyMap()
        }
    }
}

/* ---------- Đọc thời gian dùng app ---------- */
class Session(val pkg: String, val start: Long, var end: Long)

object Usage {
    fun hasAccess(c: Context): Boolean {
        val ops = c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            c.packageName
        )
        if (mode == AppOpsManager.MODE_DEFAULT) {
            return c.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Ghép các sự kiện của hệ thống thành các phiên dùng app. */
    fun sessions(c: Context, from: Long, to: Long): List<Session> {
        val usm = c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val ev = usm.queryEvents(from, to) ?: return emptyList()
        val out = ArrayList<Session>()
        val e = UsageEvents.Event()
        var cur: String? = null
        var st = 0L
        val act = HashSet<String>()

        fun close(t: Long) {
            val p = cur
            if (p != null && t > st) out.add(Session(p, st, t))
            cur = null
        }

        while (ev.hasNextEvent()) {
            ev.getNextEvent(e)
            val k = e.packageName + "/" + (e.className ?: "")
            when (e.eventType) {
                1 -> {
                    val p = e.packageName
                    act.add(k)
                    if (cur != p) {
                        close(e.timeStamp)
                        cur = p
                        st = e.timeStamp
                    }
                }
                2, 23, 24 -> {
                    act.remove(k)
                    // Chỉ kết thúc phiên khi app không còn màn hình nào đang mở
                    val p = e.packageName
                    if (cur == p && act.none { it.startsWith("$p/") }) close(e.timeStamp)
                }
                16, 17, 26 -> {
                    act.clear()
                    close(e.timeStamp)
                }
            }
        }
        close(to)

        val merged = ArrayList<Session>()
        for (s in out) {
            val l = if (merged.isEmpty()) null else merged[merged.size - 1]
            if (l != null && l.pkg == s.pkg && s.start - l.end <= 3000) l.end = s.end else merged.add(s)
        }
        return merged.filter { it.end - it.start >= 1000 }
    }

    fun totals(l: List<Session>, from: Long, to: Long, ok: Set<String>): HashMap<String, Long> {
        val out = HashMap<String, Long>()
        for (s in l) {
            if (!ok.contains(s.pkg)) continue
            val a = Math.max(s.start, from)
            val b = Math.min(s.end, to)
            if (b > a) out[s.pkg] = (out[s.pkg] ?: 0L) + (b - a)
        }
        return out
    }

    fun hourly(l: List<Session>, dayStart: Long, ok: Set<String>): DoubleArray {
        val out = DoubleArray(24)
        for (s in l) {
            if (!ok.contains(s.pkg)) continue
            for (h in 0 until 24) {
                val a = Math.max(s.start, dayStart + h * 3600000L)
                val b = Math.min(s.end, dayStart + (h + 1) * 3600000L)
                if (b > a) out[h] += (b - a) / 60000.0
            }
        }
        return out
    }

    /** Chia các phiên dùng vào 48 khung 30 phút của một ngày, mỗi khung là app và số mili giây. */
    fun slots(l: List<Session>, dayStart: Long, ok: Set<String>): Array<HashMap<String, Long>> {
        val out = Array(48) { HashMap<String, Long>() }
        for (s in l) {
            if (!ok.contains(s.pkg)) continue
            var a = Math.max(s.start, dayStart)
            val end = Math.min(s.end, dayStart + 86400000L)
            while (a < end) {
                val i = ((a - dayStart) / 1800000L).toInt()
                if (i > 47) break
                val b = Math.min(end, dayStart + (i + 1) * 1800000L)
                out[i][s.pkg] = (out[i][s.pkg] ?: 0L) + (b - a)
                a = b
            }
        }
        return out
    }

    /** Số lần bật màn hình trong khoảng thời gian. */
    fun screenOns(c: Context, from: Long, to: Long): Int {
        val usm = c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val ev = usm.queryEvents(from, to) ?: return 0
        val e = UsageEvents.Event()
        var n = 0
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e)
            if (e.eventType == 15) n++
        }
        return n
    }

    fun todayMs(c: Context, pkg: String): Long {
        val now = System.currentTimeMillis()
        var t = 0L
        for (s in sessions(c, T.dayStart(now), now)) if (s.pkg == pkg) t += s.end - s.start
        return t
    }

    /** Lưu số liệu từng ngày để so sánh tuần/tháng về sau. */
    fun syncDays(c: Context, ok: Set<String>, days: Int) {
        val now = System.currentTimeMillis()
        val t0 = T.dayStart(now)
        for (i in 0 until days) {
            val ds = T.addDays(t0, -i)
            val to = Math.min(T.addDays(ds, 1), now)
            val ss = sessions(c, ds, to)
            val m = totals(ss, ds, to, ok)
            if (m.isEmpty()) continue
            val saved = Store.loadDay(c, T.key(ds))
            if (m.values.sum() >= saved.values.sum()) {
                Store.saveDay(c, T.key(ds), m)
                Store.saveSlots(c, T.key(ds), slots(ss, ds, ok))
            }
        }
        Store.pruneSlots(c, T.key(T.addDays(t0, -21)))
    }

    /** Các app có biểu tượng trên màn hình (trừ Tau và màn hình chính). */
    fun launcherSet(c: Context): Set<String> {
        val pm = c.packageManager
        val home = pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName
        val out = HashSet<String>()
        for (ri in pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            val p = ri.activityInfo.packageName
            if (p != c.packageName && p != home) out.add(p)
        }
        return out
    }

    fun dayTotal(c: Context, ds: Long): Long = Store.loadDay(c, T.key(ds)).values.sum()

    fun range(c: Context, fromDay: Long, days: Int): HashMap<String, Long> {
        val out = HashMap<String, Long>()
        for (i in 0 until days) {
            val m = Store.loadDay(c, T.key(T.addDays(fromDay, i)))
            for ((k, v) in m) out[k] = (out[k] ?: 0L) + v
        }
        return out
    }

    fun daysWithData(c: Context, fromDay: Long, days: Int): Int {
        var n = 0
        for (i in 0 until days) if (Store.loadDay(c, T.key(T.addDays(fromDay, i))).isNotEmpty()) n++
        return n
    }
}

/* ---------- Thông báo ---------- */
object Notif {
    private const val CH = "tau_main"

    /** Nhắc việc kiểu báo thức: toàn màn hình, chuông và rung. Vẫn có thông báo thường làm dự phòng. */
    fun alarm(c: Context, id: Int, title: String, text: String, force: Boolean = false) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!force && !Store.p(c).getBoolean("big_alert", true)) { show(c, id, title, text); return }
        val ch = NotificationChannel(AlarmActivity.CH_FULL, "Báo thức nhắc việc", NotificationManager.IMPORTANCE_HIGH)
        ch.setSound(null, null)
        ch.enableVibration(false)
        nm.createNotificationChannel(ch)
        val pi = AlarmActivity.pending(c, title, text, id)
        val n = Notification.Builder(c, AlarmActivity.CH_FULL)
            .setSmallIcon(R.drawable.ic_tau_fg)
            .setContentTitle(title)
            .setContentText(if (text.isEmpty()) "Đến giờ rồi" else text)
            .setColor(0xFFC2410C.toInt())
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(false)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setFullScreenIntent(pi, true)
            .build()
        nm.notify(id, n)
        // Có quyền hiển thị trên app khác thì mở thẳng, không phải chờ hệ thống
        try { if (android.provider.Settings.canDrawOverlays(c)) AlarmActivity.launch(c, title, text, id) } catch (_: Throwable) {}
    }

    fun show(c: Context, id: Int, title: String, text: String) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CH, "Nhắc nhở", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(c, CH)
            .setSmallIcon(R.drawable.ic_tau_fg)
            .setContentTitle(title)
            .setContentText(if (text.isEmpty()) "Đến giờ rồi" else text)
            // Kiểu mở rộng: hiện đủ nội dung, không bị cắt thành một dòng
            .setStyle(Notification.BigTextStyle().bigText(if (text.isEmpty()) "Đến giờ rồi" else text).setBigContentTitle(title))
            .setColor(0xFFC2410C.toInt())
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(id, n)
    }
}

/* ---------- Nhắc sức khoẻ ---------- */
class Hr(val id: Int, val name: String, var msg: String, var on: Boolean, var interval: Int, var start: Int, var end: Int)

object Health {
    private fun defaults(): List<Hr> = listOf(
        Hr(0, "Uống nước", "Uống một ly nước nhé.", false, 90, 7 * 60, 22 * 60),
        Hr(1, "Nghỉ mắt", "Nhìn xa 20 giây và chớp mắt vài lần.", false, 40, 8 * 60, 22 * 60),
        Hr(2, "Đứng dậy vận động", "Đứng dậy, đi lại và vươn vai.", false, 60, 8 * 60, 21 * 60),
        Hr(3, "Đi ngủ", "Đến giờ chuẩn bị ngủ, cất điện thoại thôi.", false, 1440, 22 * 60 + 30, 22 * 60 + 30),
        Hr(4, "Chấm điểm cảm xúc", "Hôm nay bạn thấy thế nào? Mở Tau, mục Bản thân, chạm một khuôn mặt là xong.", true, 1440, 21 * 60 + 30, 21 * 60 + 30)
    )

    fun load(c: Context): List<Hr> {
        val d = defaults()
        val s = Store.p(c).getString("health", null) ?: return d
        try {
            val a = JSONArray(s)
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val r = d.firstOrNull { it.id == o.getInt("id") } ?: continue
                r.on = o.getBoolean("on")
                r.interval = o.getInt("iv")
                r.start = o.getInt("s")
                r.end = o.getInt("e")
                r.msg = o.getString("m")
            }
        } catch (e: Exception) {
        }
        return d
    }

    fun save(c: Context, list: List<Hr>) {
        val a = JSONArray()
        for (r in list) {
            val o = JSONObject()
            o.put("id", r.id)
            o.put("on", r.on)
            o.put("iv", r.interval)
            o.put("s", r.start)
            o.put("e", r.end)
            o.put("m", r.msg)
            a.put(o)
        }
        Store.p(c).edit().putString("health", a.toString()).apply()
    }

    fun next(r: Hr, now: Long): Long {
        val day = T.dayStart(now)
        if (r.interval >= 1440) {
            val t = day + r.start * 60000L
            return if (t > now + 1000) t else T.addDays(day, 1) + r.start * 60000L
        }
        val cand = now + r.interval * 60000L
        val ds = T.dayStart(cand)
        val m = ((cand - ds) / 60000L).toInt()
        if (m >= r.start && m <= r.end) return cand
        return if (m < r.start) ds + r.start * 60000L else T.addDays(ds, 1) + r.start * 60000L
    }

    private fun pi(c: Context, id: Int): PendingIntent {
        val i = Intent(c, HealthReceiver::class.java)
        i.putExtra("id", id)
        return PendingIntent.getBroadcast(c, 100 + id, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun schedule(c: Context, r: Hr) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (!r.on) {
            am.cancel(pi(c, r.id))
            return
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next(r, System.currentTimeMillis()), pi(c, r.id))
    }

    fun scheduleAll(c: Context) {
        for (r in load(c)) schedule(c, r)
    }
}

class HealthReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = i.getIntExtra("id", -1)
        val r = Health.load(c).firstOrNull { it.id == id } ?: return
        if (!r.on) return
        Notif.show(c, 200 + id, r.name, r.msg)
        Health.schedule(c, r)
    }
}

/* ---------- Nhắc việc từ mục Ghi chú ---------- */
object Reminders {
    private fun pi(c: Context, id: String, t: String, b: String): PendingIntent {
        val i = Intent(c, ReminderReceiver::class.java)
        i.putExtra("id", id)
        i.putExtra("t", t)
        i.putExtra("b", b)
        return PendingIntent.getBroadcast(
            c, 1000 + (id.hashCode() and 0xFFFFF), i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun am(c: Context): AlarmManager = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun sync(c: Context, json: String) {
        val old = Store.p(c).getString("rems", "[]") ?: "[]"
        try {
            val a = JSONArray(old)
            for (i in 0 until a.length()) am(c).cancel(pi(c, a.getJSONObject(i).getString("id"), "", ""))
        } catch (e: Exception) {
        }
        val keep = JSONArray()
        try {
            val a = JSONArray(json)
            val now = System.currentTimeMillis()
            val show = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val w = o.getLong("w")
                if (w <= now) continue
                val id = o.getString("id")
                am(c).setAlarmClock(
                    AlarmManager.AlarmClockInfo(w, show),
                    pi(c, id, o.optString("t", "Nhắc việc"), o.optString("b", ""))
                )
                keep.put(o)
            }
        } catch (e: Exception) {
        }
        Store.p(c).edit().putString("rems", keep.toString()).apply()
    }

    fun restore(c: Context) {
        sync(c, Store.p(c).getString("rems", "[]") ?: "[]")
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = i.getStringExtra("id") ?: return
        Notif.alarm(c, 3000 + (id.hashCode() and 0xFFFF), i.getStringExtra("t") ?: "Nhắc việc", i.getStringExtra("b") ?: "")
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Nag.schedule(c)
        Health.scheduleAll(c)
        Reminders.restore(c)
        Notifs.restore(c); EntTimer.restore(c)
        if (i.action == Intent.ACTION_BOOT_COMPLETED || i.action == Intent.ACTION_MY_PACKAGE_REPLACED) MonitorService.start(c)
    }
}

/* ---------- App trò chơi và giải trí ---------- */
object Ent {
    private var cache: Set<String> = emptySet()
    private var at = 0L

    fun invalidate() {
        at = 0L
    }

    /** Tự nhận diện theo danh mục app: trò chơi, video, âm nhạc, mạng xã hội. */
    @Suppress("DEPRECATION")
    fun auto(pm: PackageManager, pkg: String): Boolean {
        return try {
            val ai = pm.getApplicationInfo(pkg, 0)
            val c = ai.category
            c == ApplicationInfo.CATEGORY_GAME || c == ApplicationInfo.CATEGORY_VIDEO ||
                c == ApplicationInfo.CATEGORY_AUDIO || c == ApplicationInfo.CATEGORY_SOCIAL ||
                (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0
        } catch (e: Exception) {
            false
        }
    }

    fun isEnt(c: Context, pkg: String): Boolean {
        val ct = Store.cat(c, pkg)
        if (ct == "ent") return true
        if (ct.isNotEmpty()) return false
        if (Store.entOn(c).contains(pkg)) return true
        if (Store.entOff(c).contains(pkg)) return false
        return auto(c.packageManager, pkg)
    }

    /** Tập các app đang được tính là giải trí (lưu tạm 60 giây). */
    fun set(c: Context): Set<String> {
        val now = System.currentTimeMillis()
        if (now - at < 60000L) return cache
        val out = HashSet<String>()
        val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        for (ri in c.packageManager.queryIntentActivities(q, 0)) {
            val p = ri.activityInfo.packageName
            if (p != c.packageName && isEnt(c, p)) out.add(p)
        }
        cache = out
        at = now
        return out
    }

    /** Lưu lựa chọn của người dùng. Chỉ nhớ những app khác với kết quả tự nhận diện. */
    fun saveChoice(c: Context, pkgs: List<String>, on: BooleanArray) {
        val sOn = HashSet<String>(Store.entOn(c))
        val sOff = HashSet<String>(Store.entOff(c))
        for (i in pkgs.indices) {
            val p = pkgs[i]
            sOn.remove(p)
            sOff.remove(p)
            if (isEnt(c, p) != on[i]) Store.setCat(c, p, "")
            val a = auto(c.packageManager, p)
            if (on[i] && !a) sOn.add(p)
            if (!on[i] && a) sOff.add(p)
        }
        Store.p(c).edit().putStringSet("ent_on", sOn).putStringSet("ent_off", sOff).apply()
        invalidate()
    }
}


/* ---------- Kiểm tra bản cập nhật trên GitHub ---------- */
object Updater {
    private const val API = "https://api.github.com/repos/Minhnguyen-1209/Tau/releases/latest"

    @Suppress("DEPRECATION")
    fun cur(c: Context): Long = try {
        val pi = c.packageManager.getPackageInfo(c.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
    } catch (e: Exception) {
        0L
    }

    fun newVer(c: Context): Long = Store.p(c).getLong("upd_ver", 0L)

    fun url(c: Context): String = Store.p(c).getString("upd_url", "") ?: ""

    fun available(c: Context): Boolean = newVer(c) > cur(c) && url(c).isNotEmpty()

    /** Gọi trên luồng nền. Tối đa mỗi 6 giờ một lần trừ khi [force]. Trả về true nếu có bản mới. */
    fun check(c: Context, force: Boolean): Boolean {
        val now = System.currentTimeMillis()
        if (!force && now - Store.p(c).getLong("upd_at", 0L) < 6 * 3600000L) return available(c)
        try {
            val cn = java.net.URL(API).openConnection() as java.net.HttpURLConnection
            cn.connectTimeout = 8000
            cn.readTimeout = 8000
            cn.setRequestProperty("Accept", "application/vnd.github+json")
            val body = cn.inputStream.bufferedReader().use { it.readText() }
            val o = JSONObject(body)
            val ver = o.getString("tag_name").filter { it.isDigit() }.toLongOrNull() ?: 0L
            val assets = o.getJSONArray("assets")
            var u = ""
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.getString("name").endsWith(".apk")) u = a.getString("browser_download_url")
            }
            Store.p(c).edit().putLong("upd_ver", ver).putString("upd_url", u).putLong("upd_at", now).putString("upd_err", "").apply()
            if (ver > cur(c) && u.isNotEmpty() && Store.p(c).getLong("upd_notified", 0L) != ver) {
                Store.p(c).edit().putLong("upd_notified", ver).apply()
                Notif.show(c, 96, "Có bản Tau mới (v$ver)", "Mở Tau để tải và cài. Dữ liệu của bạn được giữ nguyên.")
            }
        } catch (e: Exception) {
            Store.p(c).edit().putString("upd_err", e.javaClass.simpleName).putLong("upd_at", now).apply()
        }
        return available(c)
    }
}


/* ---------- Nhắc lặp lại việc chưa làm ---------- */
object Nag {
    private fun pi(c: Context): PendingIntent =
        PendingIntent.getBroadcast(c, 4801, Intent(c, NagReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** Tên các việc chưa làm: việc ở trang chủ (hôm nay và các ngày trước) và ghi chú chưa xong. */
    fun pending(c: Context): List<String> {
        val out = ArrayList<String>()
        val today = T.key(T.dayStart(System.currentTimeMillis()))
        try {
            val a = org.json.JSONArray(Store.p(c).getString("tasks", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                if (!o.optBoolean("done") && o.optString("day") <= today) out.add(o.optString("title"))
            }
        } catch (_: Exception) {}
        try {
            val j = org.json.JSONObject(Store.p(c).getString("home_data", "{}") ?: "{}")
            val o = j.optJSONArray("open")
            if (o != null) for (i in 0 until o.length()) out.add(o.getJSONObject(i).optString("t"))
        } catch (_: Exception) {}
        return out.filter { it.isNotBlank() }
    }

    fun schedule(c: Context) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val m = Store.p(c).getInt("nag_min", 0)
        am.cancel(pi(c))
        if (m <= 0) return
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + m * 60000L, pi(c))
    }
}

class NagReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        try {
            val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            val p = Nag.pending(c)
            if (h in 7..22 && p.isNotEmpty()) {
                Notif.show(c, 4801, "Còn ${p.size} việc chưa làm", p.take(3).joinToString(" · "))
            }
        } catch (_: Throwable) {}
        Nag.schedule(c)
    }
}


/* ---------- Thông báo tự tạo (kèm ghi chú, việc con, lặp lại, ghim) ---------- */
object Notifs {
    private fun pr(c: Context) = Store.p(c)

    fun load(c: Context): JSONArray = try { JSONArray(pr(c).getString("notifs", "[]") ?: "[]") } catch (e: Exception) { JSONArray() }

    fun save(c: Context, a: JSONArray) { pr(c).edit().putString("notifs", a.toString()).apply() }

    fun find(c: Context, id: String): JSONObject? {
        val a = load(c)
        for (i in 0 until a.length()) if (a.getJSONObject(i).optString("id") == id) return a.getJSONObject(i)
        return null
    }

    /** Thời điểm kế tiếp (sau mốc `after`) thông báo sẽ kêu, 0 nếu không còn. */
    fun next(n: JSONObject, after: Long): Long {
        val w = n.optLong("w", 0L)
        if (w <= 0L) return 0L
        val rep = n.optInt("rep", 0)
        if (rep == 0) return if (w > after) w else 0L
        val base = java.util.Calendar.getInstance(); base.timeInMillis = w
        val hh = base.get(java.util.Calendar.HOUR_OF_DAY); val mm = base.get(java.util.Calendar.MINUTE)
        val mask = n.optInt("days", 0)
        val d = java.util.Calendar.getInstance(); d.timeInMillis = after
        for (i in 0..8) {
            val x = java.util.Calendar.getInstance()
            x.timeInMillis = d.timeInMillis
            x.add(java.util.Calendar.DAY_OF_YEAR, i)
            x.set(java.util.Calendar.HOUR_OF_DAY, hh); x.set(java.util.Calendar.MINUTE, mm); x.set(java.util.Calendar.SECOND, 0); x.set(java.util.Calendar.MILLISECOND, 0)
            val dow = x.get(java.util.Calendar.DAY_OF_WEEK) - 1
            if (x.timeInMillis > after && x.timeInMillis >= w - 60000L && (rep == 1 || (mask shr dow) and 1 == 1)) return x.timeInMillis
        }
        return 0L
    }

    private fun alarmPi(c: Context, id: String): PendingIntent {
        val i = Intent(c, NotifReceiver::class.java).putExtra("id", id)
        return PendingIntent.getBroadcast(c, 20000 + (id.hashCode() and 0xFFFFF), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun am(c: Context) = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun pinId(id: String) = 6000 + (id.hashCode() and 0xFFFF)

    fun schedule(c: Context, n: JSONObject) {
        val id = n.getString("id")
        am(c).cancel(alarmPi(c, id))
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!n.optBoolean("on", true)) { nm.cancel(pinId(id)); return }
        val t = next(n, System.currentTimeMillis())
        if (t > 0L) {
            val show = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            try { am(c).setAlarmClock(AlarmManager.AlarmClockInfo(t, show), alarmPi(c, id)) } catch (e: Exception) { Store.dbg(c, "đặt giờ thông báo lỗi: ${e.message}") }
        }
        if (n.optBoolean("pin", false)) pin(c, n) else nm.cancel(pinId(id))
    }

    fun cancel(c: Context, id: String) {
        am(c).cancel(alarmPi(c, id))
        (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(pinId(id))
    }

    fun restore(c: Context) {
        val a = load(c)
        for (i in 0 until a.length()) try { schedule(c, a.getJSONObject(i)) } catch (_: Exception) {}
    }

    private fun bodyText(n: JSONObject): String {
        val sb = StringBuilder(n.optString("b", ""))
        val s = n.optJSONArray("subs")
        if (s != null) for (i in 0 until s.length()) {
            val o = s.getJSONObject(i)
            if (sb.isNotEmpty()) sb.append('\n')
            sb.append(if (o.optBoolean("d")) "☑ " else "☐ ").append(o.optString("t"))
        }
        return sb.toString()
    }

    /** Ghim ghi chú lên khay thông báo (không tự mất, xem nhanh khi kéo xuống). */
    fun pin(c: Context, n: JSONObject) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("tau_pin", "Ghi chú ghim", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(c, 1, Intent(c, NotifsActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val txt = bodyText(n).ifEmpty { "Ghi chú" }
        val b = Notification.Builder(c, "tau_pin")
            .setSmallIcon(R.drawable.ic_tau_fg)
            .setContentTitle(n.optString("t", "Ghi chú"))
            .setContentText(txt.lineSequence().firstOrNull() ?: "")
            .setStyle(Notification.BigTextStyle().bigText(txt))
            .setColor(0xFFC2410C.toInt())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
        nm.notify(pinId(n.getString("id")), b.build())
    }

    /** Đến giờ: báo (thường hoặc báo thức toàn màn hình), rồi hẹn lần kế tiếp nếu có lặp. */
    fun fire(c: Context, id: String) {
        val a = load(c)
        for (i in 0 until a.length()) {
            val n = a.getJSONObject(i)
            if (n.optString("id") != id) continue
            if (!n.optBoolean("on", true)) return
            val title = n.optString("t", "Thông báo")
            val text = bodyText(n)
            val nid = 3000 + (id.hashCode() and 0xFFFF)
            if (n.optBoolean("alarm", false)) Notif.alarm(c, nid, title, text, true) else Notif.show(c, nid, title, text)
            if (n.optInt("rep", 0) == 0) { n.put("on", false); n.put("fired", System.currentTimeMillis()) }
            save(c, a)
            schedule(c, n)
            return
        }
    }
}

class NotifReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = i.getStringExtra("id") ?: return
        try { Notifs.fire(c, id) } catch (e: Exception) { Store.dbg(c, "thông báo lỗi: ${e.message}") }
    }
}


/* ---------- Hẹn giờ giải trí ---------- */
object EntTimer {
    private fun pi(c: Context): PendingIntent =
        PendingIntent.getBroadcast(c, 31001, Intent(c, EntReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun endAt(c: Context): Long = Store.p(c).getLong("ent_end", 0L)
    fun running(c: Context): Boolean = endAt(c) > System.currentTimeMillis()

    private fun arm(c: Context, end: Long) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            val show = PendingIntent.getActivity(c, 31002, Intent(c, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            am.setAlarmClock(AlarmManager.AlarmClockInfo(end, show), pi(c))
        } catch (e: Exception) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pi(c))
        }
    }

    /** Bắt đầu (hoặc cộng thêm nếu đang chạy) [min] phút giải trí. */
    fun start(c: Context, min: Int, add: Boolean = false) {
        val now = System.currentTimeMillis()
        val running = add && endAt(c) > now
        val end = (if (running) endAt(c) else now) + min * 60000L
        val sp = Store.p(c)
        sp.edit().putLong("ent_end", end).putLong("ent_start", if (running) sp.getLong("ent_start", now) else now).putLong("ent_fv", now).apply()
        arm(c, end)
        Link.pushAsync(c, "ent")
    }

    fun cancel(c: Context) {
        Store.p(c).edit().putLong("ent_end", 0L).putLong("ent_fv", System.currentTimeMillis()).apply()
        (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi(c))
        Link.pushAsync(c, "ent")
    }

    /** Áp dụng thay đổi từ máy tính (không đẩy ngược lại). */
    fun setRemote(c: Context, end: Long, ev: Long) {
        val sp = Store.p(c)
        if (end > System.currentTimeMillis()) {
            sp.edit().putLong("ent_end", end).putLong("ent_start", System.currentTimeMillis()).putLong("ent_fv", ev).apply()
            arm(c, end)
        } else {
            sp.edit().putLong("ent_end", 0L).putLong("ent_fv", ev).apply()
            (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi(c))
        }
        Store.dbg(c, "Đồng bộ: hẹn giờ giải trí theo máy tính (${if (end > System.currentTimeMillis()) "còn ${(end - System.currentTimeMillis()) / 60000L} phút" else "đã dừng"})")
    }

    /** Gọi lại sau khi khởi động máy hoặc mở app để đặt lại báo hết giờ. */
    fun restore(c: Context) {
        val e = endAt(c)
        if (e <= 0L) return
        if (e > System.currentTimeMillis()) {
            val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            try { am.setAlarmClock(AlarmManager.AlarmClockInfo(e, null), pi(c)) } catch (_: Exception) {}
        } else if (System.currentTimeMillis() - e < 60 * 60000L) {
            finish(c)
        } else cancel(c)
    }

    fun finish(c: Context) {
        val sp = Store.p(c)
        val st = sp.getLong("ent_start", 0L)
        val mins = if (st > 0) ((System.currentTimeMillis() - st) / 60000L).toInt().coerceAtLeast(1) else 0
        sp.edit().putLong("ent_end", 0L).putLong("ent_start", 0L).apply()
        Notif.show(c, 96, "⏰ Hết giờ giải trí", "Bạn đã giải trí khoảng $mins phút. Tập trung hay nghỉ một chút nhé.")
        val ok = try { android.provider.Settings.canDrawOverlays(c) } catch (_: Throwable) { false }
        if (ok) FocusAskActivity.launch(c, "entend", "", mins)
    }
}

class EntReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        try { if (EntTimer.endAt(c) > 0L) EntTimer.finish(c) } catch (e: Exception) { Store.dbg(c, "hẹn giờ giải trí lỗi: ${e.message}") }
    }
}


/* ---------- Tập trung nhanh ngay trên màn hình khoá ---------- */
object FocusQuick {
    private const val CH_ASK = "tau_focus_ask"
    private const val CH_BAR = "tau_focus_bar"
    const val ID_ASK = 97
    const val ID_BAR = 98

    private fun nm(c: Context) = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun quickPi(c: Context, m: Int): PendingIntent {
        val i = Intent(c, FocusQuickReceiver::class.java).putExtra("m", m)
        return PendingIntent.getBroadcast(c, 40000 + m, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun askPi(c: Context): PendingIntent {
        val i = Intent(c, FocusAskActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
            .putExtra("mode", "unlock")
        return PendingIntent.getActivity(c, 40100, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Thông báo nổi có sẵn nút 15/25/45 phút, mở được cả khi màn hình khoá, dự phòng khi hệ thống chặn hộp thoại. */
    fun ask(c: Context) {
        val n = nm(c)
        val ch = NotificationChannel(CH_ASK, "Hỏi tập trung", NotificationManager.IMPORTANCE_HIGH)
        ch.setSound(null, null); ch.enableVibration(false); ch.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        n.createNotificationChannel(ch)
        val pi = askPi(c)
        val b = Notification.Builder(c, CH_ASK)
            .setSmallIcon(R.drawable.ic_tau_fg)
            .setContentTitle("🎯 Bạn muốn tập trung bao nhiêu phút?")
            .setContentText("Chạm để chọn số phút khác, hoặc bấm nhanh bên dưới.")
            .setColor(0xFFC2410C.toInt())
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setTimeoutAfter(120_000L)
            .setContentIntent(pi)
            .setFullScreenIntent(pi, true)
        for (m in intArrayOf(15, 25, 45)) b.addAction(Notification.Action.Builder(null, "$m phút", quickPi(c, m)).build())
        n.notify(ID_ASK, b.build())
    }

    fun cancelAsk(c: Context) { try { nm(c).cancel(ID_ASK) } catch (_: Throwable) {} }

    /** Thẻ luôn nằm trên màn hình khoá: bắt đầu tập trung nhanh, hoặc cho biết còn bao lâu. */
    fun bar(c: Context) {
        val n = nm(c)
        if (!Store.p(c).getBoolean("lock_btn", true)) { try { n.cancel(ID_BAR) } catch (_: Throwable) {}; return }
        val ch = NotificationChannel(CH_BAR, "Tập trung trên màn hình khoá", NotificationManager.IMPORTANCE_LOW)
        ch.lockscreenVisibility = Notification.VISIBILITY_PUBLIC; ch.setShowBadge(false)
        n.createNotificationChannel(ch)
        val now = System.currentTimeMillis()
        val end = Store.focusEnd(c)
        val open = PendingIntent.getActivity(c, 40200, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val b = Notification.Builder(c, CH_BAR)
            .setSmallIcon(R.drawable.ic_tau_fg)
            .setColor(0xFFC2410C.toInt())
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
            .setContentIntent(open)
        if (end > now) {
            b.setContentTitle("🎯 Đang tập trung")
            b.setContentText("Còn khoảng ${(end - now + 59_999L) / 60_000L} phút")
        } else {
            b.setContentTitle("🎯 Tập trung")
            b.setContentText("Bấm số phút để bắt đầu ngay")
            for (m in intArrayOf(15, 25, 45)) b.addAction(Notification.Action.Builder(null, "$m phút", quickPi(c, m)).build())
            b.setContentIntent(askPi(c))
        }
        n.notify(ID_BAR, b.build())
    }
}

class FocusQuickReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val m = i.getIntExtra("m", 0)
        if (m <= 0) return
        FocusQuick.cancelAsk(c)
        if (Store.startFocusNow(c, m)) {
            android.widget.Toast.makeText(c, "Bắt đầu tập trung $m phút", android.widget.Toast.LENGTH_SHORT).show()
            FocusQuick.bar(c)
        } else {
            android.widget.Toast.makeText(c, "Hãy chọn ít nhất một app cần chặn trong tab Tập trung", android.widget.Toast.LENGTH_LONG).show()
            try { c.startActivity(Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Throwable) {}
        }
    }
}
