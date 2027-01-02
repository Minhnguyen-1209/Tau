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

    class Row(val pkg: String, val label: String, val mb: Int, val lastUsed: Long, val kept: Boolean)

    fun hasDump(c: Context): Boolean = c.checkSelfPermission("android.permission.DUMP") == android.content.pm.PackageManager.PERMISSION_GRANTED

    /** RAM thật của từng tiến trình, chỉ đọc được khi đã cấp quyền DUMP bằng adb một lần. Trả về tên tiến trình → MB. */
    private fun dump(c: Context): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        if (!hasDump(c)) return out
        try {
            val p = Runtime.getRuntime().exec(arrayOf("dumpsys", "meminfo"))
            val text = p.inputStream.bufferedReader().readText()
            val i = text.indexOf("Total PSS by process:")
            if (i < 0) return out
            val re = Regex("^\\s*([\\d.,]+)K: (\\S+?) \\(pid")
            for (line in text.substring(i).lines().drop(1)) {
                if (line.isBlank()) break
                val m = re.find(line) ?: continue
                val kb = m.groupValues[1].replace(",", "").replace(".", "").toLongOrNull() ?: continue
                val name = m.groupValues[2].substringBefore(':')
                out[name] = (out[name] ?: 0) + (kb / 1024).toInt()
            }
        } catch (_: Throwable) {}
        return out
    }

    /**
     * Các app người dùng đang có thể đang chạy nền. Có quyền DUMP thì xếp theo RAM thật,
     * không thì xếp theo lần dùng gần nhất trong 6 giờ qua (Android không cho app đọc RAM của app khác).
     */
    fun running(c: Context): List<Row> {
        val pm = c.packageManager
        val keep = (Store.p(c).getString("ram_keep", "") ?: "").split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val cand = candidates(c).toHashSet()
        val mem = dump(c)
        val last = HashMap<String, Long>()
        try {
            val usm = c.getSystemService(Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
            val now = System.currentTimeMillis()
            val ev = usm.queryEvents(now - 6 * 3600_000L, now)
            val e = android.app.usage.UsageEvents.Event()
            while (ev != null && ev.hasNextEvent()) {
                ev.getNextEvent(e)
                if (e.eventType == android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND || e.eventType == android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED)
                    last[e.packageName] = Math.max(last[e.packageName] ?: 0L, e.timeStamp)
            }
        } catch (_: Throwable) {}
        val pk = HashSet<String>()
        pk.addAll(mem.keys.filter { it in cand || it in keep })
        if (mem.isEmpty()) pk.addAll(last.keys.filter { it in cand || it in keep })
        val rows = pk.map { p ->
            val label = try { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString() } catch (_: Throwable) { p }
            Row(p, label, mem[p] ?: 0, last[p] ?: 0L, p in keep)
        }
        return if (mem.isNotEmpty()) rows.sortedByDescending { it.mb } else rows.sortedByDescending { it.lastUsed }
    }

    fun kill(c: Context, pkg: String) {
        try { (c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).killBackgroundProcesses(pkg) } catch (_: Throwable) {}
    }

    fun setKeep(c: Context, pkg: String, keep: Boolean) {
        val cur = (Store.p(c).getString("ram_keep", "") ?: "").split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
        if (keep) cur.add(pkg) else cur.remove(pkg)
        Store.p(c).edit().putString("ram_keep", cur.joinToString(",")).apply()
    }
}
