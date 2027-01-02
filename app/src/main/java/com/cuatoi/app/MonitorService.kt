package com.cuatoi.app

import android.app.KeyguardManager
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Bộ theo dõi chạy nền (dịch vụ nền có thông báo), không phụ thuộc dịch vụ trợ năng.
 * Biết app đang mở nhờ dữ liệu sử dụng, vẽ ô thời gian và màn hình chặn bằng quyền
 * "hiển thị trên app khác", tắt tiếng khi đang chặn.
 */
class MonitorService : Service() {
    companion object {
        @Volatile
        var inst: MonitorService? = null

        fun start(c: Context) {
            try {
                val i = Intent(c, MonitorService::class.java)
                if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
            } catch (t: Throwable) {
                Store.setErr(c, "Không khởi động được bộ theo dõi: $t")
            }
        }

        fun fmtSec(n: Int): String =
            if (n >= 60 && n % 60 == 0) "${n / 60} phút" else "$n giây"
    }

    private val h = Handler(Looper.getMainLooper())
    private var running = false

    // App đang ở màn hình
    private var fg = ""
    private var emptySince = 0L
    private var current = ""
    private var evFrom = 0L
    private var home: String? = null
    private var imes: Set<String> = emptySet()
    private var sysAt = 0L
    private val launchable = HashMap<String, Boolean>()
    private var lastBeat = 0L
    private var lastTickAt = 0L
    private var lastMemAt = 0L
    private var lastVis = ""
    private var lastState = ""
    private var demoUntil = 0L

    // Lớp phủ
    private var pill: TextView? = null
    private var pillPos = -1
    private var blockRoot: View? = null
    private var blockPkg = ""
    private var cdView: TextView? = null
    private var lastBounce = 0L
    private val gates = HashMap<String, Gate>()

    // Số liệu của app đang mở, làm mới mỗi 5 giây
    private var stPkg = ""
    private var stAt = 0L
    private var stUsed = 0L
    private var stLim = 0
    private var stEnt = false
    private var stEntUsed = 0L
    private var stEntLim = 0
    private var stDay = 0L
    private var floorDay = 0L
    private val floorUsed = HashMap<String, Long>()
    private var floorEnt = 0L
    private var liveMs = 0L
    private var liveAt = 0L
    private var pillHideAt = 0L
    private var pillAddedAt = 0L

    // Âm thanh
    private var muted = false
    private var focusReq: AudioFocusRequest? = null
    private var stickers: StickerOverlay? = null

    private var lastLinkAt = 0L

    private val loop = object : Runnable {
        override fun run() {
            try {
                if (stickers == null) stickers = StickerOverlay(this@MonitorService)
                stickers?.sync()
            } catch (_: Throwable) {}
            try {
                tick()
            } catch (t: Throwable) {
                Store.setErr(this@MonitorService, t.toString())
                Store.dbg(this@MonitorService, "LỖI vòng lặp: ${t.javaClass.simpleName} ${t.message} @${t.stackTrace.firstOrNull()?.lineNumber}")
                pillState("lỗi: ${t.javaClass.simpleName} ${t.message}")
            }
            if (running) h.postDelayed(this, if (blockRoot != null || current.isNotEmpty()) 250L else 500L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = android.os.Binder()

    override fun onCreate() {
        super.onCreate()
        inst = this
        Store.logSvc(this, "bộ theo dõi khởi động (pid ${Process.myPid()})")
        Store.dbg(this, "DỊCH VỤ KHỞI ĐỘNG pid ${Process.myPid()}")
        logExits()
        val prevH = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { th, ex ->
            try {
                val st = ex.stackTrace.take(6).joinToString(" < ") { it.className.substringAfterLast('.') + "." + it.methodName + ":" + it.lineNumber }
                Store.dbg(this, "SẬP APP ở luồng ${th.name}: $ex | $st")
            } catch (e: Throwable) {
            }
            prevH?.uncaughtException(th, ex)
        }
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel("tau_keep", "Bộ theo dõi Tau", NotificationManager.IMPORTANCE_MIN))
            val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            val n = Notification.Builder(this, "tau_keep")
                .setSmallIcon(R.drawable.ic_tau_fg)
                .setContentTitle("Tau đang chạy")
                .setContentText("Theo dõi thời gian dùng app")
                .setContentIntent(open)
                .setOngoing(true)
                .build()
            startForeground(77, n)
            startGuard()
        } catch (t: Throwable) {
            Store.logSvc(this, "giữ chạy nền: lỗi ${t.javaClass.simpleName}")
        }
        try {
            val rx = object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) {
                    try {
                        onBattery(i)
                    } catch (t: Throwable) {
                    }
                }
            }
            registerReceiver(rx, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            batRx = rx
        } catch (t: Throwable) {
            Store.setErr(this, "pin: $t")
        }
        try {
            val rx2 = object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) {
                    try { onWake(i.action == Intent.ACTION_USER_PRESENT) } catch (t: Throwable) { Store.dbg(c, "hỏi tập trung lỗi: ${t.message}") }
                }
            }
            val f = IntentFilter(Intent.ACTION_USER_PRESENT)
            f.addAction(Intent.ACTION_SCREEN_ON)
            registerReceiver(rx2, f)
            wakeRx = rx2
        } catch (t: Throwable) {
            Store.setErr(this, "wake: $t")
        }
        // Nếu lần trước bị tắt giữa lúc đang tắt tiếng thì trả âm lượng lại
        if (Store.p(this).getBoolean("we_muted", false)) {
            muted = true
            unmute()
        }
        try {
            seed(System.currentTimeMillis())
        } catch (t: Throwable) {
            Store.setErr(this, "seed: $t")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!running) {
            running = true
            h.removeCallbacks(loop)
            h.post(loop)
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        Store.logSvc(this, "Tau bị vuốt khỏi đa nhiệm")
        Store.dbg(this, "Tau bị vuốt khỏi đa nhiệm")
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        running = false
        try { stickers?.hide() } catch (_: Throwable) {}
        inst = null
        Store.logSvc(this, "bộ theo dõi bị huỷ")
        Store.dbg(this, "DỊCH VỤ BỊ HUỶ")
        try {
            if (guardBound) unbindService(guardConn)
        } catch (t: Throwable) {
        }
        h.removeCallbacks(loop)
        unmute()
        removePill()
        hideBlock()
        try {
            batRx?.let { unregisterReceiver(it) }
        } catch (e: Exception) {
        }
        try { wakeRx?.let { unregisterReceiver(it) } } catch (e: Exception) {}
        super.onDestroy()
    }

    /** Hiện thử ô thời gian khoảng 8 giây, bất kể đang ở app nào. */
    fun demo() {
        demoUntil = System.currentTimeMillis() + 8000L
        h.post { loop.run() }
    }

    /* ---------- Biết app nào đang mở ---------- */
    // Theo dõi từng màn hình (activity) đang mở. Một app như TikTok chuyển qua lại nhiều màn hình,
    // nếu chỉ theo dõi theo tên app thì sự kiện "tạm dừng" của màn hình cũ làm app tưởng đã thoát.
    private val act = LinkedHashSet<String>()

    private fun handle(type: Int, pkg: String, cls: String) {
        val k = "$pkg/$cls"
        when (type) {
            1 -> {
                act.remove(k)
                act.add(k)
            }
            2, 23, 24 -> act.remove(k)
            16, 17, 26 -> act.clear()
        }
        val nf = act.lastOrNull()?.substringBefore('/') ?: ""
        if (nf != fg && !seeding) Store.dbg(this, "fg: '$fg' -> '$nf' (sự kiện $type ${cls.substringAfterLast('.')})")
        fg = nf
    }

    private fun usm(): UsageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    private var seeding = false

    private fun seed(now: Long) {
        seeding = true
        try {
            seed2(now)
        } finally {
            seeding = false
        }
    }

    private fun seed2(now: Long) {
        if (!Usage.hasAccess(this)) return
        val ev = usm().queryEvents(now - 30 * 60000L, now) ?: return
        val e = UsageEvents.Event()
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e)
            handle(e.eventType, e.packageName, e.className ?: "")
        }
        evFrom = now - 1000L
    }

    private fun poll(now: Long) {
        if (!Usage.hasAccess(this)) return
        if (evFrom == 0L) evFrom = now - 3000L
        val ev = usm().queryEvents(evFrom, now) ?: return
        // Đọc lại 2,5 giây gần nhất: một số máy báo sự kiện chuyển app (vuốt lên, đa nhiệm) trễ hơn 1 giây
        evFrom = now - 2500L
        val e = UsageEvents.Event()
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e)
            handle(e.eventType, e.packageName, e.className ?: "")
        }
    }

    private fun refreshSys(now: Long) {
        if (now - sysAt < 60000L && home != null) return
        sysAt = now
        home = packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0
        )?.activityInfo?.packageName
        try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imes = imm.enabledInputMethodList.map { it.packageName }.toSet()
        } catch (e: Exception) {
        }
    }

    private fun isLaunchable(pkg: String): Boolean =
        launchable.getOrPut(pkg) { packageManager.getLaunchIntentForPackage(pkg) != null }

    private var fgOk = true

    private fun applyForeground(now: Long) {
        refreshSys(now)
        fgOk = true
        // Có trợ năng thì dùng tên app do hệ thống báo (nhanh và chắc hơn), nếu không thì dùng sự kiện thống kê
        val ap = AccessService.pkg
        val pkg = if (AccessService.inst != null && ap.isNotEmpty()) ap else fg
        if (pkg.isEmpty()) {
            // Trống là "chưa rõ", không phải "đã thoát": thoát thật luôn có sự kiện màn hình chính hiện ra.
            // Giữ nguyên app hiện tại tối đa 6 giây (đề phòng thiếu sự kiện) rồi mới coi là đã rời.
            fgOk = false
            if (emptySince == 0L) emptySince = now
            if (now - emptySince >= 6000L) setCurrent("")
            return
        }
        emptySince = 0L
        if (pkg == packageName && BlockActivity.inst != null && current.isNotEmpty()) {
            // Trang chặn của Tau đang ở trước app bị chặn: vẫn tính là đang ở app đó
            wantPkg = current
            return
        }
        if (pkg == packageName || pkg == home) {
            requestCurrent("", now)
            return
        }
        // Bàn phím và cửa sổ hệ thống không có biểu tượng app thì không đổi app hiện tại
        if (imes.contains(pkg)) return
        if (!isLaunchable(pkg)) return
        requestCurrent(pkg, now)
    }

    private var wantPkg = ""
    private var wantSince = 0L

    /**
     * Đổi app hiện tại. Từ màn hình chính vào app thì đổi ngay (để chặn kịp); đang ở trong một app mà
     * thấy app/màn hình khác thoáng qua (YouTube, TikTok mở trình duyệt, chia sẻ, quảng cáo...) thì phải
     * ổn định ít nhất 0,5 giây mới tính là đã rời, tránh làm mất đếm ngược và ô thời gian.
     */
    private fun requestCurrent(p: String, now: Long) {
        if (p == current) {
            wantPkg = p
            return
        }
        if (current.isEmpty()) {
            setCurrent(p)
            return
        }
        fgOk = false
        if (p != wantPkg) {
            wantPkg = p
            wantSince = now
            return
        }
        if (now - wantSince >= 500L) {
            setCurrent(p)
            fgOk = true
        }
    }

    private fun setCurrent(p: String) {
        if (p == current) return
        Store.dbg(this, "app hiện tại: '$current' -> '$p'")
        gates[current]?.leave()
        current = p
        entPkg = ""
        stPkg = ""
        liveMs = 0L
        liveAt = 0L
        if (p.isNotEmpty()) Store.setLast(this, p)
        hideBlock()
        unmute()
        if (p.isEmpty()) hidePill()
    }

    private fun gate(pkg: String): Gate = gates.getOrPut(pkg) {
        val g = Gate()
        try {
            val p = Store.p(this)
            val ms = p.getLong("unl_ms_$pkg", 0L)
            val t = p.getLong("unl_t_$pkg", 0L)
            if (ms > 0L && System.currentTimeMillis() - t < 10 * 60000L) {
                g.restoreUnlock(ms)
                Store.dbg(this, "khôi phục giờ mở khoá $pkg còn ${ms / 1000}s")
            }
        } catch (e: Exception) {
        }
        g
    }

    private var unlSaveAt = 0L

    /** Lưu giờ mở khoá còn lại (mỗi giây một lần) để bị tắt giữa chừng cũng không mất. */
    private fun saveUnlock(pkg: String, g: Gate, now: Long) {
        val left = g.unlockLeft()
        if (left <= 0L) {
            val p = Store.p(this)
            if (p.getLong("unl_ms_$pkg", 0L) != 0L) p.edit().remove("unl_ms_$pkg").remove("unl_t_$pkg").apply()
            return
        }
        if (now - unlSaveAt < 1000L) return
        unlSaveAt = now
        Store.p(this).edit().putLong("unl_ms_$pkg", left).putLong("unl_t_$pkg", now).apply()
    }

    private fun launchApp(pkg: String) {
        try {
            val i = packageManager.getLaunchIntentForPackage(pkg) ?: return
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            startActivity(i)
        } catch (t: Throwable) {
        }
    }

    private fun exitName(r: Int) = when (r) {
        1 -> "tự thoát"; 2 -> "bị tín hiệu kill"; 3 -> "THIẾU RAM"; 4 -> "SẬP (crash)"; 5 -> "SẬP native"
        6 -> "treo (ANR)"; 7 -> "lỗi khởi tạo"; 8 -> "đổi quyền"; 9 -> "dùng tài nguyên quá mức"
        10 -> "người dùng yêu cầu"; 11 -> "người dùng buộc dừng"; 12 -> "phụ thuộc chết"; 14 -> "BỊ ĐÓNG BĂNG"
        else -> "khác($r)"
    }

    private var guardBound = false
    private val guardConn = object : android.content.ServiceConnection {
        override fun onServiceConnected(name: android.content.ComponentName?, service: IBinder?) {}
        override fun onServiceDisconnected(name: android.content.ComponentName?) {
            guardBound = false
            Store.dbg(this@MonitorService, "canh gác bị tắt, bật lại")
            startGuard()
        }
    }

    /** Bật tiến trình canh gác (tiến trình riêng, bật lại bộ theo dõi ngay khi nó bị hệ thống tắt). */
    private fun startGuard() {
        try {
            val i = Intent(this, GuardService::class.java)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
            if (!guardBound) guardBound = bindService(i, guardConn, Context.BIND_AUTO_CREATE)
        } catch (t: Throwable) {
            Store.dbg(this, "không bật được canh gác: $t")
        }
    }

    /** Ghi lý do các lần app bị hệ thống tắt gần đây (Android 11 trở lên). */
    private fun logExits() {
        if (Build.VERSION.SDK_INT < 30) return
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val lastLogged = Store.p(this).getLong("exit_logged", 0L)
            var maxT = lastLogged
            for (x in am.getHistoricalProcessExitReasons(packageName, 0, 6)) {
                if (x.timestamp <= lastLogged) continue
                if (x.timestamp > maxT) maxT = x.timestamp
                Store.dbg(this, "Lần tắt trước (pid ${x.pid}, lúc ${T.hms(x.timestamp)}): lý do ${exitName(x.reason)}, ${x.description ?: ""}, trạng thái ${x.status}, mức ${x.importance}")
            }
            Store.p(this).edit().putLong("exit_logged", maxT).apply()
        } catch (t: Throwable) {
            Store.dbg(this, "không đọc được lý do tắt: $t")
        }
    }

    /** Một bước phụ bị lỗi không được làm hỏng việc chặn/hiện ô thời gian. */
    private fun safe(name: String, f: () -> Unit) {
        try {
            f()
        } catch (t: Throwable) {
            Store.setErr(this, "$name: $t")
            Store.dbg(this, "LỖI $name: ${t.javaClass.simpleName} ${t.message}")
        }
    }

    private fun screenOn(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        return pm.isInteractive && !km.isKeyguardLocked
    }

    private fun pillState(s: String) {
        if (s == lastState) return
        lastState = s
        Store.p(this).edit().putString("pill_state", T.hms(System.currentTimeMillis()) + " · " + s).apply()
    }

    /* ---------- Hạn chế ---------- */
    /** 0 = không hạn chế, 1 = hết thời gian giới hạn, 2 = đang tập trung. */
    private fun reasonFor(pkg: String, now: Long): Int {
        if (now < Store.focusEnd(this) && Store.focusApps(this).contains(pkg)) return 2
        if (Store.bedActive(this, now) && Ent.set(this).contains(pkg) && !listenAllowed(pkg, now)) return 3
        if (Store.inWin(this, pkg, now)) return 4
        if (!Usage.hasAccess(this)) return 0
        // Số liệu nền chỉ tính một lần khi vào app. Sau đó cộng dồn đúng thời gian app thật sự ở trên màn hình,
        // không cộng thời gian đã rời app (lỗi cũ: thoát rồi vào lại nhanh bị tính như dùng liên tục).
        if (pkg != stPkg || stDay != T.dayStart(now)) refreshStats(pkg, now)
        stLim = Store.limitMin(this, pkg)
        stEntLim = Store.entLimit(this)
        stEnt = stEntLim > 0 && Ent.set(this).contains(pkg)
        val el = liveMs
        // Thời gian dùng trong ngày chỉ tăng, không bao giờ giảm: số liệu hệ thống thoáng thấp hơn
        // (thiếu sự kiện) sẽ không làm mất trạng thái khoá giữa chừng.
        if (floorDay != stDay) {
            floorDay = stDay
            floorUsed.clear()
            floorEnt = 0L
        }
        val u = Math.max(stUsed + el, floorUsed[pkg] ?: 0L)
        floorUsed[pkg] = u
        val eu = Math.max(stEntUsed + el, floorEnt)
        if (stEnt) floorEnt = eu
        val hitApp = stLim > 0 && u / 60000L >= stLim
        val hitEnt = stEnt && eu / 60000L >= stEntLim
        return if (hitApp || hitEnt) 1 else 0
    }

    private fun refreshStats(pkg: String, now: Long) {
        stPkg = pkg
        stAt = now
        stDay = T.dayStart(now)
        liveMs = 0L
        stLim = Store.limitMin(this, pkg)
        stEntLim = Store.entLimit(this)
        val ent = Ent.set(this)
        stEnt = stEntLim > 0 && ent.contains(pkg)
        var u = 0L
        var eu = 0L
        for (s in Usage.sessions(this, T.dayStart(now), now)) {
            val d = Math.min(s.end, now) - s.start
            if (d <= 0L) continue
            if (s.pkg == pkg) u += d
            if (stEnt && ent.contains(s.pkg)) eu += d
        }
        stUsed = u
        stEntUsed = eu
    }

    private fun pillText(pkg: String, now: Long): String {
        val el = if (pkg == stPkg) liveMs else 0L
        val u = Math.max(stUsed + el, floorUsed[pkg] ?: 0L)
        if (stLim > 0) return "${T.fmt(u)} / ${stLim}p"
        if (stEnt) return "Giải trí ${T.fmt(Math.max(stEntUsed + el, floorEnt))} / ${stEntLim}p"
        return T.fmt(u)
    }

    /* ---------- Vòng lặp chính ---------- */
    private var licAt = 0L
    private var licV = true
    private var licIdle = false

    private fun licOk(now: Long): Boolean {
        if (now - licAt > 30000L) {
            licAt = now
            licV = LicenseGate.valid(this)
        }
        return licV
    }

    /* ---------- Chế độ nghe trước khi ngủ (YouTube) ---------- */
    private val ytSet = setOf("com.google.android.youtube", "com.google.android.apps.youtube.music")
    private var listenFg = false
    private var listenAt = 0L
    private var listenPauseAt = 0L

    fun stickerPlace() { stickers?.place() }
    fun stickerShown(): Boolean = stickers?.shown() == true
    fun stickerReset() { stickers?.hide() }

    private fun nightKey(now: Long): Long = T.dayStart(now - 6 * 3600000L)

    private fun listenUsed(now: Long): Long {
        val pr = Store.p(this)
        return if (pr.getLong("listen_night", 0L) == nightKey(now)) pr.getLong("listen_used", 0L) else 0L
    }

    private fun listenMaxMs(): Long = Store.p(this).getInt("listen_max", 45) * 60000L

    private fun listenAllowed(pkg: String, now: Long): Boolean =
        Store.p(this).getBoolean("listen_on", false) && pkg in ytSet && listenUsed(now) < listenMaxMs()

    private fun listenTick(now: Long) {
        val pr = Store.p(this)
        val dt = if (listenAt > 0L) Math.min(now - listenAt, 5000L) else 0L
        listenAt = now
        if (!pr.getBoolean("listen_on", false) || !Store.bedActive(this, now)) { listenFg = false; return }
        if (screenOn()) listenFg = current in ytSet
        if (!listenFg) return
        val used = listenUsed(now) + dt
        pr.edit().putLong("listen_night", nightKey(now)).putLong("listen_used", used).apply()
        if (used >= listenMaxMs() && !screenOn() && now - listenPauseAt > 10000L) {
            listenPauseAt = now
            try {
                val a = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                a.dispatchMediaKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_MEDIA_PAUSE))
                a.dispatchMediaKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_MEDIA_PAUSE))
                Notif.show(this, 91, "Hết giờ nghe", "Đã dừng YouTube. Chúc bạn ngủ ngon.")
                Store.dbg(this, "nghe trước ngủ: hết giờ, đã gửi lệnh dừng")
            } catch (_: Throwable) {}
        }
    }

    private fun tick() {
        val now = System.currentTimeMillis()
        if (lastTickAt > 0L && now - lastTickAt > 2500L) Store.dbg(this, "vòng lặp bị đứng ${(now - lastTickAt) / 1000.0}s")
        lastTickAt = now
        if (now - lastMemAt >= 10000L) {
            lastMemAt = now
            try {
                val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val mi = ActivityManager.MemoryInfo()
                am.getMemoryInfo(mi)
                val pm = am.getProcessMemoryInfo(intArrayOf(Process.myPid()))[0]
                Store.dbg(this, "RAM: Tau ${pm.totalPss / 1024}MB (heap java ${(Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576}MB) · máy còn ${mi.availMem / 1048576}MB / ${mi.totalMem / 1048576}MB, ngưỡng ${mi.threshold / 1048576}MB, ${if (mi.lowMemory) "ĐANG THIẾU RAM" else "ổn"}")
            } catch (t: Throwable) {
            }
            try { Ram.auto(this, now, screenOn()) } catch (_: Throwable) {}
        }
        if (now - lastLinkAt >= 30000L) {
            lastLinkAt = now
            try { FocusQuick.bar(this) } catch (_: Throwable) {}
            if (Link.syncOn(this)) { val app = applicationContext; Thread { Link.sync(app) }.start() }
        }
        if (now - lastBeat >= 2000L) {
            lastBeat = now
            Store.p(this).edit().putLong("mon_beat", now).apply()
        }
        val t0 = System.nanoTime()
        safe("poll") { poll(now) }
        val t1 = System.nanoTime()
        safe("applyForeground") {
            if (licOk(now)) {
                licIdle = false
                applyForeground(now)
            } else if (!licIdle) {
                licIdle = true
                Store.dbg(this, "chưa có key hợp lệ: tạm dừng chặn app")
                hideBlock()
                hidePillNow()
            }
        }
        safe("listen") { listenTick(now) }
        safe("checkGoal") { checkGoal(now) }
        safe("housekeeping") { housekeeping(now) }
        val dt = (System.nanoTime() - t0) / 1000000L
        if (dt > 400L) Store.dbg(this, "vòng lặp chậm ${dt}ms (poll ${(t1 - t0) / 1000000L}ms)")
        val fe = Store.focusEnd(this)
        if (fe > 0L && now >= fe) {
            Store.focusFinish(this, fe)
            Store.setFocusEnd(this, 0L)
            Notif.show(this, 90, "Hết giờ tập trung", "Làm tốt lắm! Các app đã được mở lại.")
        }
        val on = screenOn()
        if (current.isNotEmpty() && on) {
            if (liveAt > 0L) liveMs += Math.min(Math.max(now - liveAt, 0L), 2000L)
            liveAt = now
        } else {
            liveAt = 0L
        }
        if (pillHideAt > 0L && now - pillHideAt >= 900L) {
            pillHideAt = 0L
            hidePillNow()
        }

        if (now < demoUntil) {
            showPill("Ô thời gian đang hoạt động")
            pillState("đang chạy thử")
            return
        }
        val pkg = current
        if (pkg.isEmpty()) {
            hidePill()
            hideBlock()
            unmute()
            pillState("ẩn: đang ở màn hình chính hoặc trong Tau")
            return
        }
        if (!on) {
            hidePill()
            hideBlock()
            unmute()
            gates[pkg]?.leave()
            pillState("ẩn: màn hình đang tắt hoặc khoá")
            return
        }
        val tr = System.nanoTime()
        val reason = reasonFor(pkg, now)
        val trd = (System.nanoTime() - tr) / 1000000L
        if (trd > 300L) Store.dbg(this, "tính số liệu chậm ${trd}ms")
        val g = gate(pkg)
        g.countdownMs = Store.waitSec(this) * 1000L
        g.unlockMs = Store.openSec(this) * 1000L
        // Khi chưa chắc app còn ở trên màn hình (đang ở đa nhiệm, màn hình chính, app khác thoáng qua)
        // thì đứng im, không cho đồng hồ đếm ngược hoặc giờ mở khoá chạy.
        val st = if (fgOk) g.step(now, reason != 0, on) else g.hold()
        saveUnlock(pkg, g, now)
        val prevPh = lastPh[pkg]
        if (st.phase == Gate.Phase.COUNTDOWN && prevPh != Gate.Phase.COUNTDOWN) Store.blkAdd(this, pkg)
        if (prevPh != st.phase) Store.dbg(this, "$pkg: ${prevPh ?: "-"} -> ${st.phase} (lý do $reason, fgOk=$fgOk)")
        lastPh[pkg] = st.phase
        val br = blockRoot
        if (br != null) {
            val vis = "${br.isAttachedToWindow}/${br.windowVisibility}/${br.isShown}"
            if (vis != lastVis) {
                lastVis = vis
                Store.dbg(this, "cửa sổ chặn gắn/hiển thị/thấy = $vis")
            }
        }
        warnLong(pkg, now)
        when (st.phase) {
            Gate.Phase.FREE -> {
                hideBlock()
                unmute()
                if (!Store.p(this).getBoolean("overlay_on", true)) {
                    hidePill()
                    pillState("ẩn: đã tắt trong cài đặt")
                } else if (!Usage.hasAccess(this)) {
                    hidePill()
                    pillState("ẩn: chưa cấp quyền xem thời gian dùng")
                } else if (!canDraw()) {
                    pillState("ẩn: chưa cấp quyền hiển thị trên app khác")
                } else {
                    showPill(if (now < flashUntil) flashText else pillText(pkg, now))
                    pillState("đang hiện cho $pkg")
                }
            }
            Gate.Phase.COUNTDOWN -> {
                if (!canDraw()) {
                    // Không có quyền vẽ thì đưa người dùng về màn hình chính
                    pillState("không chặn được: chưa cấp quyền hiển thị trên app khác")
                    if (now - lastBounce > 1500L) {
                        lastBounce = now
                        goHome()
                    }
                } else {
                    if (BlockActivity.inst != null) {
                        // Trang chặn của Tau đã lên: bỏ lớp phủ để hai cái không giành nhau
                        removeOverlayOnly()
                    } else {
                        showBlock(pkg, reason)
                        launchBlockAct(pkg, reason, now)
                    }
                    mute()
                    cdView?.text = ((st.leftMs + 999L) / 1000L).toString()
                    pillState("đang hiện màn hình chặn cho $pkg")
                }
            }
            Gate.Phase.UNLOCKED -> {
                val hadAct = BlockActivity.inst != null
                hideBlock()
                if (hadAct) launchApp(pkg)
                unmute()
                if (canDraw()) showPill("Khoá lại sau ${(st.leftMs + 999L) / 1000L}s")
                pillState("đang mở khoá ${MonitorService.fmtSec(Store.openSec(this))} cho $pkg")
            }
        }
    }

    private var goalAt = 0L
    private var entPkg = ""
    private var nextWarn = 0L
    private var flashText = ""
    private var flashUntil = 0L
    private var lastPh = HashMap<String, Gate.Phase>()
    private var syncAt = 0L
    private var updAt = 0L
    private var batRx: BroadcastReceiver? = null
    private var wakeRx: BroadcastReceiver? = null

    /** Mở máy: hỏi "tập trung bao nhiêu phút?" (sau khi mở khoá, hoặc ngay trên màn hình khoá). */
    private fun onWake(unlocked: Boolean) {
        val pr = Store.p(this)
        val mode = pr.getInt("lock_ask", 0)
        if (mode == 0 || (mode == 1 && !unlocked) || (mode == 2 && unlocked)) return
        val now = System.currentTimeMillis()
        val why = when {
            Store.focusEnd(this) > now -> "đang tập trung"
            pr.getString("lock_ask_off", "") == T.key(T.dayStart(now)) -> "hôm nay đã chọn đừng hỏi"
            now - pr.getLong("lock_ask_at", 0L) < pr.getInt("lock_ask_gap", 20) * 60000L -> "chưa đủ ${pr.getInt("lock_ask_gap", 20)} phút kể từ lần hỏi trước"
            else -> ""
        }
        if (why.isNotEmpty()) { Store.dbg(this, "Hỏi tập trung: bỏ qua ($why)"); return }
        pr.edit().putLong("lock_ask_at", now).apply()
        val overlay = android.provider.Settings.canDrawOverlays(this)
        Store.dbg(this, "Hỏi tập trung: hiện (${if (unlocked) "sau mở khoá" else "màn hình khoá"}, quyền phủ=$overlay)")
        // Thông báo có nút 15/25/45 phút luôn hiện (dự phòng khi hệ thống chặn mở hộp thoại từ nền); hộp thoại mở thêm nếu được phép
        try { FocusQuick.ask(this) } catch (t: Throwable) { Store.dbg(this, "thông báo hỏi tập trung lỗi: ${t.message}") }
        if (overlay) h.postDelayed({ FocusAskActivity.launch(this, "unlock") }, 600)
    }
    private var chgNotified = false
    private var hotAt = 0L

    private fun onBattery(i: Intent) {
        val lv = i.getIntExtra("level", -1)
        val sc = i.getIntExtra("scale", 100)
        val pct = if (lv >= 0 && sc > 0) lv * 100 / sc else -1
        val plugged = i.getIntExtra("plugged", 0) != 0
        val temp = i.getIntExtra("temperature", 0) / 10.0
        if (!plugged) chgNotified = false
        if (!Store.p(this).getBoolean("charge_alert", true)) return
        val now = System.currentTimeMillis()
        if (plugged && pct >= 80 && !chgNotified) {
            chgNotified = true
            Notif.show(this, 92, "Pin đã $pct%", "Rút sạc khoảng 80% giúp pin bền hơn.")
        }
        if (temp >= 42.0 && now - hotAt > 600000L) {
            hotAt = now
            Notif.show(this, 93, "Máy đang nóng ${temp.toInt()}°C", "Tạm ngừng sạc hoặc chơi game, tháo ốp cho máy nguội.")
        }
    }

    /** Mỗi 30 phút lưu số liệu từng ngày và từng khung giờ, Chủ nhật 20h báo cáo tuần. */
    private fun housekeeping(now: Long) {
        if (now - updAt >= 3600000L) {
            updAt = now
            Thread {
                try {
                    Updater.check(applicationContext, false)
                } catch (t: Throwable) {
                }
            }.start()
        }
        if (now - syncAt >= 1800000L && Usage.hasAccess(this)) {
            syncAt = now
            Thread {
                try {
                    Usage.syncDays(applicationContext, Usage.launcherSet(applicationContext), 2)
                } catch (t: Throwable) {
                }
            }.start()
        }
        val c = java.util.Calendar.getInstance()
        c.timeInMillis = now
        if (c.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.SUNDAY && c.get(java.util.Calendar.HOUR_OF_DAY) >= 20) {
            val key = T.key(now)
            if (Store.p(this).getString("week_notified", "") != key) {
                Store.p(this).edit().putString("week_notified", key).apply()
                Notif.show(this, 94, "Báo cáo tuần của bạn", "Mở Tau, mục Bản thân, tab Báo cáo để xem tuần này bạn dùng điện thoại thế nào.")
            }
        }
    }

    /** Mỗi phút kiểm tra tổng thời gian hôm nay so với mục tiêu, báo một lần khi vượt. */
    private fun checkGoal(now: Long) {
        val goal = Store.goalMin(this)
        if (goal <= 0 || now - goalAt < 60000L || !Usage.hasAccess(this)) return
        goalAt = now
        val key = T.key(now)
        if (Store.p(this).getString("goal_notified", "") == key) return
        var tot = 0L
        refreshSys(now)
        for (s in Usage.sessions(this, T.dayStart(now), now)) {
            if (s.pkg == packageName || s.pkg == home || imes.contains(s.pkg) || !isLaunchable(s.pkg)) continue
            tot += s.end - s.start
        }
        if (tot >= goal * 60000L) {
            Store.p(this).edit().putString("goal_notified", key).apply()
            Notif.show(this, 91, "Đã đủ mục tiêu hôm nay", "Bạn đã dùng điện thoại ${T.fmt(tot)}, vượt mục tiêu $goal phút.")
        }
    }

    /** Cảnh báo khi dùng liên tục một app giải trí quá số phút đã đặt, lặp lại sau mỗi chừng đó phút. */
    private fun warnLong(pkg: String, now: Long) {
        val wm = Store.warnMin(this)
        if (now < Store.p(this).getLong("ent_end", 0L)) {
            entPkg = ""
            return
        }
        if (wm <= 0 || !Ent.set(this).contains(pkg)) {
            entPkg = ""
            return
        }
        if (entPkg != pkg) {
            entPkg = pkg
            nextWarn = now + wm * 60000L
            return
        }
        if (now >= nextWarn) {
            val total = (now - (nextWarn - wm * 60000L)) / 60000L
            nextWarn += wm * 60000L
            // Đang xem/nghe có chủ đích (người dùng đã chọn "đừng nhắc N phút") thì bỏ qua
            if (now < Store.p(this).getLong("watch_until", 0L)) return
            val label = try {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
            } catch (e: Exception) {
                pkg
            }
            if (Store.p(this).getBoolean("warn_dialog", true) && android.provider.Settings.canDrawOverlays(this) && screenOn() && Store.focusEnd(this) <= now) {
                FocusAskActivity.launch(this, "long", label, total.toInt())
                flashText = "⚠ $total phút liên tục"
                flashUntil = now + 10000L
                return
            }
            Notif.show(this, 95, "Dùng $label khá lâu rồi", "Bạn đã dùng liên tục khoảng $total phút. Hãy nghỉ tay, uống nước hoặc đứng dậy một chút.")
            flashText = "⚠ $total phút liên tục"
            flashUntil = now + 10000L
        }
    }

    fun blockView(pkg: String, reason: Int): View = buildBlock(pkg, reason)

    fun goHomePublic() = goHome()

    private var lastActLaunch = 0L

    /** Đưa trang chặn của Tau lên trước app bị chặn (cần quyền hiển thị trên app khác). */
    private fun launchBlockAct(pkg: String, reason: Int, now: Long) {
        if (now - lastActLaunch < 1500L) return
        lastActLaunch = now
        try {
            val i = Intent(this, BlockActivity::class.java)
                .putExtra("pkg", pkg).putExtra("reason", reason)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
            startActivity(i)
            Store.dbg(this, "mở trang chặn của Tau cho $pkg")
        } catch (t: Throwable) {
            Store.dbg(this, "không mở được trang chặn: $t")
        }
    }

    /** Chỉ gỡ lớp phủ, giữ nguyên bộ đếm của trang chặn. */
    private fun removeOverlayOnly() {
        val v = blockRoot ?: return
        try {
            wm().removeView(v)
        } catch (e: Exception) {
        }
        blockRoot = null
    }

    private fun goHome() {
        try {
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (t: Throwable) {
            Store.setErr(this, "Không về được màn hình chính: $t")
        }
    }

    /* ---------- Âm thanh ---------- */
    private fun am(): AudioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private fun mute() {
        try {
            val a = am()
            if (!muted) {
                if (!a.isStreamMute(AudioManager.STREAM_MUSIC)) {
                    a.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
                    muted = true
                    Store.p(this).edit().putBoolean("we_muted", true).apply()
                }
                if (Build.VERSION.SDK_INT >= 26 && focusReq == null) {
                    val r = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        .setOnAudioFocusChangeListener { }
                        .build()
                    a.requestAudioFocus(r)
                    focusReq = r
                }
            } else if (!a.isStreamMute(AudioManager.STREAM_MUSIC)) {
                // Người dùng bấm tăng âm lượng trong lúc khoá: tắt lại
                a.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
            }
        } catch (t: Throwable) {
            Store.setErr(this, "Tắt tiếng lỗi: $t")
        }
    }

    private fun unmute() {
        if (!muted && focusReq == null) return
        try {
            val a = am()
            if (muted) a.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
            val r = focusReq
            if (r != null && Build.VERSION.SDK_INT >= 26) a.abandonAudioFocusRequest(r)
        } catch (t: Throwable) {
            Store.setErr(this, "Bật lại tiếng lỗi: $t")
        }
        muted = false
        focusReq = null
        Store.p(this).edit().putBoolean("we_muted", false).apply()
    }

    /* ---------- Lớp phủ ---------- */
    private fun canDraw(): Boolean = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this)

    private fun wm(): WindowManager = applicationContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private fun blockParams(): WindowManager.LayoutParams {
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        return lp
    }

    private fun buildBlock(pkg: String, reason: Int): View {
        val d = resources.displayMetrics.density
        fun px(v: Int): Int = (v * d).toInt()
        val label = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            pkg
        }
        val root = FrameLayout(this)
        root.isClickable = true // nuốt mọi chạm, không cho thao tác app bên dưới
        root.addView(TauBg(this), FrameLayout.LayoutParams(-1, -1))

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER
        col.setPadding(px(28), px(56), px(28), px(56))
        root.addView(col, FrameLayout.LayoutParams(-1, -1))

        fun text(t: String, size: Float, bold: Boolean, alpha: Float): TextView {
            val v = TextView(this)
            v.text = t
            v.textSize = size
            v.setTextColor(Color.WHITE)
            v.alpha = alpha
            v.gravity = Gravity.CENTER
            if (bold) v.typeface = Typeface.DEFAULT_BOLD
            return v
        }

        col.addView(
            text(
                when (reason) {
                    2 -> "Bạn đang trong chế độ tập trung"
                    3 -> "Đã đến giờ đi ngủ, hãy cất điện thoại"
                    4 -> "Ứng dụng này đang trong khung giờ bị chặn"
                    else -> "Bạn đã sử dụng hết thời gian giới hạn"
                },
                24f, true, 1f
            )
        )
        val name = text(label, 16f, false, 0.85f)
        name.setPadding(0, px(8), 0, 0)
        col.addView(name)
        val cd = text(Store.waitSec(this).toString(), 96f, true, 1f)
        cd.setPadding(0, px(24), 0, px(24))
        col.addView(cd)
        cdView = cd
        col.addView(text("Hết đếm ngược, bạn được dùng app đúng ${fmtSec(Store.openSec(this))} rồi app tự khoá lại.", 14f, false, 0.9f))

        val b = Button(this)
        b.text = "Về màn hình chính"
        b.isAllCaps = false
        b.setTextColor(Color.parseColor("#C2410C"))
        val g = GradientDrawable()
        g.setColor(Color.WHITE)
        g.cornerRadius = px(24).toFloat()
        b.background = g
        b.setOnClickListener { goHome() }
        val lp = LinearLayout.LayoutParams(-2, -2)
        lp.topMargin = px(28)
        col.addView(b, lp)

        if (reason == 2) {
            val sb = Button(this)
            sb.isAllCaps = false
            sb.setTextColor(Color.WHITE)
            val sg = GradientDrawable()
            sg.setColor(Color.parseColor("#33FFFFFF"))
            sg.setStroke(px(1), Color.WHITE)
            sg.cornerRadius = px(24).toFloat()
            sb.background = sg
            sb.text = "Tắt chế độ tập trung"
            val note = text("", 13f, false, 0.9f)
            note.setPadding(0, px(8), 0, 0)
            var started = 0L
            var ready = false
            val strictOn = Store.p(this).getBoolean("strict", false)
            val wait = if (strictOn) Store.p(this).getInt("strict_wait", 180) else Store.p(this).getInt("stop_wait", 30)
            val tickR = object : Runnable {
                override fun run() {
                    if (!sb.isAttachedToWindow) return
                    val left = wait - (System.currentTimeMillis() - started) / 1000
                    if (left > 0) {
                        sb.text = "Chờ ${left} giây để tắt…"
                        h.postDelayed(this, 250)
                    } else {
                        ready = true
                        sb.text = "Bấm lần nữa để tắt tập trung"
                        note.text = "Đã đủ thời gian chờ. Bạn chắc chắn muốn dừng?"
                    }
                }
            }
            sb.setOnClickListener {
                val now = System.currentTimeMillis()
                if (Store.focusEnd(this) <= now) { goHome(); return@setOnClickListener }
                if (ready) {
                    Store.focusFinish(this, now)
                    Store.setFocusEnd(this, 0L)
                    BlockActivity.inst?.finish()
                    removeOverlayOnly()
                } else if (started == 0L) {
                    started = now
                    note.text = if (strictOn) "Chế độ nghiêm ngặt nên chờ lâu hơn. Hít thở một chút." else "Hít thở một chút. Hết giờ chờ bạn mới tắt được."
                    sb.isEnabled = true
                    h.post(tickR)
                }
            }
            val lp2 = LinearLayout.LayoutParams(-2, -2)
            lp2.topMargin = px(14)
            col.addView(sb, lp2)
            col.addView(note)
        }
        return root
    }

    private fun showBlock(pkg: String, reason: Int) {
        val cur = blockRoot
        if (cur != null && blockPkg == pkg && cur.isAttachedToWindow) return
        removeOverlayOnly()
        hidePillNow()
        try {
            val v = buildBlock(pkg, reason)
            wm().addView(v, blockParams())
            blockRoot = v
            blockPkg = pkg
            Store.dbg(this, "hiện màn hình chặn $pkg lý do $reason")
        } catch (t: Throwable) {
            Store.setErr(this, "Không hiện được màn hình chặn: $t")
            cdView = null
            goHome()
        }
    }

    private fun hideBlock() {
        BlockActivity.inst?.let {
            try {
                it.finish()
            } catch (e: Exception) {
            }
        }
        val v = blockRoot ?: return
        Store.dbg(this, "ẩn màn hình chặn (từ dòng ${Throwable().stackTrace.getOrNull(1)?.lineNumber})")
        try {
            wm().removeView(v)
        } catch (e: Exception) {
        }
        blockRoot = null
        blockPkg = ""
        cdView = null
    }

    private fun pillParams(pos: Int): WindowManager.LayoutParams {
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        val d = resources.displayMetrics.density
        lp.gravity = when (pos) {
            1 -> Gravity.TOP or Gravity.START
            2 -> Gravity.BOTTOM or Gravity.END
            3 -> Gravity.BOTTOM or Gravity.START
            else -> Gravity.TOP or Gravity.END
        }
        lp.x = (8 * d).toInt()
        lp.y = if (pos >= 2) (72 * d).toInt() else (52 * d).toInt()
        return lp
    }

    /** Ô thời gian được giữ cố định trên màn hình, chỉ đổi chữ và ẩn hiện, không vẽ lại liên tục. */
    private fun showPill(txt: String) {
        if (!canDraw()) return
        pillHideAt = 0L
        val pos = Store.p(this).getInt("overlay_pos", 0)
        var v = pill
        if (v != null && !v.isAttachedToWindow && System.currentTimeMillis() - pillAddedAt > 1500L) {
            // Hệ thống đã gỡ cửa sổ mà mình không hay: gỡ hẳn bản cũ rồi tạo lại, tránh để lại ô thừa
            try {
                wm().removeViewImmediate(v)
            } catch (e: Exception) {
            }
            pill = null
            v = null
        }
        if (v == null) {
            val d = resources.displayMetrics.density
            val tv = TextView(this)
            tv.setTextColor(Color.WHITE)
            tv.textSize = 14f
            tv.typeface = Typeface.DEFAULT_BOLD
            tv.setPadding((12 * d).toInt(), (7 * d).toInt(), (12 * d).toInt(), (7 * d).toInt())
            val g = GradientDrawable()
            g.setColor(Color.parseColor("#F26B1D"))
            g.setStroke((2 * d).toInt(), Color.WHITE)
            g.cornerRadius = 18 * d
            tv.background = g
            try {
                wm().addView(tv, pillParams(pos))
            } catch (t: Throwable) {
                Store.setErr(this, "Không vẽ được ô thời gian: $t")
                return
            }
            pill = tv
            Store.dbg(this, "tạo ô thời gian: $txt")
            pillAddedAt = System.currentTimeMillis()
            pillPos = pos
            v = tv
        } else if (pillPos != pos) {
            try {
                wm().updateViewLayout(v, pillParams(pos))
            } catch (e: Exception) {
            }
            pillPos = pos
        }
        if (v.text.toString() != txt) v.text = txt
        if (v.visibility != View.VISIBLE) {
            Store.dbg(this, "hiện lại ô thời gian: $txt")
            v.visibility = View.VISIBLE
        }
    }

    /** Ẩn có độ trễ nhỏ: trạng thái chớp nhoáng (thoát rồi vào lại nhanh) không làm ô thời gian nhấp nháy. */
    private fun hidePill() {
        if (pill == null) return
        if (pillHideAt == 0L) pillHideAt = System.currentTimeMillis()
    }

    private fun hidePillNow() {
        pillHideAt = 0L
        val v = pill ?: return
        if (v.visibility != View.GONE) Store.dbg(this, "ẩn ô thời gian (dòng ${Throwable().stackTrace.getOrNull(1)?.lineNumber})")
        if (v.visibility != View.GONE) v.visibility = View.GONE
    }

    private fun removePill() {
        val v = pill ?: return
        try {
            wm().removeView(v)
        } catch (e: Exception) {
        }
        pill = null
    }
}
