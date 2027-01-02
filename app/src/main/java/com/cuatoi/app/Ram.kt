package com.cuatoi.app

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo

/** Xem RAM của máy và dọn các app đang chạy nền (không đụng tới app nghe nhạc, xem video, bản đồ, bàn phím, màn hình chính). */
object Ram {
    class Info(val total: Long, val avail: Long, val low: Boolean, val tauMb: Int) {
        val pct: Int get() = if (total <= 0L) 0 else (avail * 100 / total).toInt()
    }

    fun info(c: Context): Info {
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val tau = try { am.getProcessMemoryInfo(intArrayOf(android.os.Process.myPid()))[0].totalPss / 1024 } catch (_: Throwable) { 0 }
        return Info(mi.totalMem, mi.availMem, mi.lowMemory, tau)
    }

    /** Các app được phép dọn: app người dùng đang có biểu tượng mở được, trừ những app cần giữ. */
    fun candidates(c: Context): List<String> {
        val pm = c.packageManager
        val skip = HashSet<String>()
        skip.add(c.packageName)
        try { pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName?.let { skip.add(it) } } catch (_: Throwable) {}
        try {
            val ime = android.provider.Settings.Secure.getString(c.contentResolver, android.provider.Settings.Secure.DEFAULT_INPUT_METHOD)
            ime?.substringBefore('/')?.let { skip.add(it) }
        } catch (_: Throwable) {}
        if (AccessService.pkg.isNotEmpty()) skip.add(AccessService.pkg)
        for (k in (Store.p(c).getString("ram_keep", "") ?: "").split(",")) if (k.isNotBlank()) skip.add(k.trim())
        val out = ArrayList<String>()
        val seen = HashSet<String>()
        for (ri in pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            val p = ri.activityInfo.packageName
            if (p in skip || !seen.add(p)) continue
            try {
                val ai = pm.getApplicationInfo(p, 0)
                val sys = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0 && (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                if (sys) continue
                if (android.os.Build.VERSION.SDK_INT >= 26) {
                    val cat = ai.category
                    if (cat == ApplicationInfo.CATEGORY_AUDIO || cat == ApplicationInfo.CATEGORY_VIDEO || cat == ApplicationInfo.CATEGORY_MAPS) continue
                }
                out.add(p)
            } catch (_: Throwable) {}
        }
        return out
    }

    /** Trả về số app đã yêu cầu dọn và ước lượng số MB trống thêm (có thể bằng 0 nếu hệ thống giữ lại). */
    fun clean(c: Context): Pair<Int, Int> {
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val before = info(c).avail
        var n = 0
        for (p in candidates(c)) {
            try { am.killBackgroundProcesses(p); n++ } catch (_: Throwable) {}
        }
        try { Thread.sleep(700) } catch (_: Throwable) {}
        val after = info(c).avail
        val freed = ((after - before) / 1048576L).toInt().coerceAtLeast(0)
        Store.p(c).edit().putLong("ram_last_at", System.currentTimeMillis()).putInt("ram_last_freed", freed).putInt("ram_last_n", n).apply()
        Store.dbg(c, "Dọn RAM: $n app, trống thêm ~${freed}MB")
        return Pair(n, freed)
    }

    /** Gọi từ vòng theo dõi (10 giây một lần): tự dọn khi RAM trống dưới ngưỡng, tối đa 10 phút một lần. */
    fun auto(c: Context, now: Long, screenOn: Boolean) {
        val sp = Store.p(c)
        if (!sp.getBoolean("ram_auto", false) || !screenOn) return
        if (now - sp.getLong("ram_last_at", 0L) < 10 * 60000L) return
        val i = info(c)
        if (i.pct >= sp.getInt("ram_pct", 15) && !i.low) return
        Thread { try { clean(c) } catch (_: Throwable) {} }.start()
    }
}
