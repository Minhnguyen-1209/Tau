package com.cuatoi.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.ComponentName
import android.content.Context
import android.app.ActivityManager
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.content.Intent
import android.content.IntentFilter
import android.os.Environment
import android.os.StatFs
import android.view.WindowManager
import org.json.JSONArray
import org.json.JSONObject
import android.content.pm.PackageManager
import android.net.Uri
import android.graphics.Canvas
import android.graphics.Outline
import android.view.ViewOutlineProvider
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.ProgressBar
import android.content.res.ColorStateList
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class AppInfo(val pkg: String, val label: String, loader: () -> Drawable) {
    /** Biểu tượng chỉ được nạp khi thật sự vẽ ra, để mở app không phải nạp hàng trăm biểu tượng. */
    val icon: Drawable by lazy(loader)
}

/* Nền cam với chữ τ (hằng số thời gian) */
class TauBg(c: Context) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(cv: Canvas) {
        cv.drawColor(Color.parseColor("#F26B1D"))
        p.color = Color.WHITE
        p.alpha = 46
        p.textAlign = Paint.Align.CENTER
        p.textSize = Math.min(width, height) * 1.25f
        cv.drawText("τ", width / 2f, height * 0.78f, p)
    }
}

/* Biểu đồ cột đơn giản */
class BarChart(c: Context) : View(c) {
    var vals = DoubleArray(0)
    var labels: Array<String> = emptyArray()
    var hi = -1
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(w: Int, h: Int) {
        setMeasuredDimension(MeasureSpec.getSize(w), (150 * resources.displayMetrics.density).toInt())
    }

    override fun onDraw(cv: Canvas) {
        if (vals.isEmpty()) return
        val d = resources.displayMetrics.density
        val top = 8 * d
        val bot = 20 * d
        val ch = height - top - bot
        var mx = 1.0
        for (v in vals) if (v > mx) mx = v
        val n = vals.size
        val gw = width.toFloat() / n
        val bw = gw * 0.62f
        p.textSize = 10 * d
        p.textAlign = Paint.Align.CENTER
        for (i in 0 until n) {
            val bh = (vals[i] / mx * ch).toFloat()
            val x = i * gw + (gw - bw) / 2
            p.color = if (i == hi) Color.parseColor("#C2410C") else Color.parseColor("#F5A26B")
            cv.drawRoundRect(x, top + ch - bh, x + bw, top + ch, 3 * d, 3 * d, p)
            if (i < labels.size && labels[i].isNotEmpty()) {
                p.color = Color.parseColor("#6B7280")
                cv.drawText(labels[i], i * gw + gw / 2, height - 5 * d, p)
            }
        }
    }
}

class MainActivity : Activity() {
    private val orange = Color.parseColor("#E98242")
    private val deep = Color.parseColor("#C9682D")
    private val ink = Color.parseColor("#573D2D")
    private val mut = Color.parseColor("#95745D")
    private val cream = Color.parseColor("#FBF4E8")
    private val line = Color.parseColor("#EAD9C7")
    private val folds = HashMap<String, Boolean>()
    private val groupPages = arrayOf(intArrayOf(0, 1, 2), intArrayOf(5, 3, 4, 8), intArrayOf(7, 6))
    private val groupNames = arrayOf(arrayOf("Màn hình", "Tập trung", "Nhắc việc"), arrayOf("Sức khỏe", "Ghi chú", "Giải trí", "Thiết bị"), arrayOf("Tiếng Anh", "Toán & Lý"))
    private val lastPage = intArrayOf(0, 5, 7)
    private val navRoot = intArrayOf(10, 1, 11)
    private lateinit var subRow: LinearLayout
    private lateinit var hdrStatus: TextView

    private var apps: List<AppInfo> = emptyList()
    private var appMap: Map<String, AppInfo> = emptyMap()
    private lateinit var sTime: ScrollView
    private lateinit var sFocus: ScrollView
    private lateinit var sHealth: ScrollView
    private lateinit var lTime: LinearLayout
    private lateinit var lFocus: LinearLayout
    private lateinit var lHealth: LinearLayout
    // Các trang web dựng khi cần và được giải phóng sau một lúc không dùng, để đỡ lag và đỡ tốn RAM.
    private var _web: WebView? = null
    private var _gameWeb: WebView? = null
    private var _wellWeb: WebView? = null
    private var _sciWeb: WebView? = null
    private var gameInitTab = "g"
    private fun mount(w: WebView): WebView {
        contentF?.addView(w, FrameLayout.LayoutParams(-1, -1))
        return w
    }
    private val web: WebView get() = _web ?: mount(makeWeb()).also { _web = it }
    private val gameWeb: WebView get() = _gameWeb ?: mount(makeGames()).also { _gameWeb = it }
    private val wellWeb: WebView get() = _wellWeb ?: mount(makeWell()).also { _wellWeb = it }
    private val sciWeb: WebView get() = _sciWeb ?: mount(makeSci()).also { _sciWeb = it }
    private fun dropWeb(w: WebView?) {
        if (w == null) return
        try {
            (w.parent as? android.view.ViewGroup)?.removeView(w)
            w.loadUrl("about:blank")
            w.destroy()
        } catch (e: Exception) {}
    }
    /** Huỷ các trang web không đang xem. Gọi sau khi rời trang một lúc và khi Tau ra nền. */
    private fun releaseIdleWebs() {
        if (tab != 3 && tab != 7) { dropWeb(_web); _web = null }
        if (tab != 4) { dropWeb(_gameWeb); _gameWeb = null }
        if (tab != 5) { dropWeb(_wellWeb); _wellWeb = null }
        if (tab != 6) { dropWeb(_sciWeb); _sciWeb = null }
    }
    private lateinit var sDown: ScrollView
    private lateinit var sSet: ScrollView
    private lateinit var lSet: LinearLayout
    private var prevTab = 0
    private lateinit var lDown: LinearLayout
    private var dlQuery = ""
    private var dlType = 0
    private var dlSort = 0
    private val chrome = ArrayList<View>()
    private var selDay = 0L
    private lateinit var navItems: Array<TextView>
    private var tab = 0
    private var webMode = "life"
    private var stopBtn: Button? = null
    private fun applyWebMode() {
        try { _web?.evaluateJavascript("window.setMode&&setMode('$webMode')", null) } catch (e: Exception) {}
    }
    private var timeMode = 0
    private var gen = 0
    private var focusLabel: TextView? = null
    private val h = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            updateFocusLabel()
            val on = monitorOn()
            hdrStatus.text = if (on) "● Đang bảo vệ" else "● Chưa chạy"
            hdrStatus.setTextColor(if (on) Color.parseColor("#15803D") else Color.RED)
            h.postDelayed(this, 1000)
        }
    }

    /* ---------- Cầu nối cho phần web (ghi chú nhắc việc) ---------- */
    inner class Bridge {
        @JavascriptInterface
        fun homeData(json: String) {
            try {
                JSONObject(json)
                Store.p(applicationContext).edit().putString("home_data", json).apply()
            } catch (e: Exception) {
            }
        }

        @JavascriptInterface
        fun syncReminders(json: String) {
            Reminders.sync(applicationContext, json)
        }

        @JavascriptInterface
        fun startFocus(minutes: Int): String {
            val c = applicationContext
            if (Store.focusEnd(c) > System.currentTimeMillis()) return "Chế độ tập trung đang chạy rồi"
            if (Store.focusApps(c).isEmpty()) return "Hãy vào tab Tập trung và tick ít nhất một app cần chặn trước"
            runOnUiThread { startFocus(minutes) }
            return "ok"
        }
    }

    /* ---------- Cầu nối cho tab Bản thân ---------- */
    inner class Bridge2 {
        @JavascriptInterface
        fun moodGet(): String = Store.p(applicationContext).getString("mood_all", "{}") ?: "{}"

        @JavascriptInterface
        fun moodSet(j: String) {
            try {
                JSONObject(j)
                Store.p(applicationContext).edit().putString("mood_all", j).apply()
            } catch (e: Exception) {
            }
        }

        @JavascriptInterface
        fun profJson(): String = Store.p(applicationContext).getString("prof", "{}") ?: "{}"

        @JavascriptInterface
        fun setProf(j: String) {
            try {
                JSONObject(j)
                Store.p(applicationContext).edit().putString("prof", j).apply()
            } catch (e: Exception) {
            }
        }

        @JavascriptInterface
        fun openSettings() {
            runOnUiThread { showTab(9) }
        }

        @JavascriptInterface
        fun waterState(): String {
            val r = Health.load(applicationContext).firstOrNull { it.id == 0 } ?: return "{}"
            return JSONObject().put("on", r.on).put("interval", r.interval).toString()
        }

        @JavascriptInterface
        fun waterRemind(on: Boolean, interval: Int) {
            val c = applicationContext
            val list = Health.load(c)
            val r = list.firstOrNull { it.id == 0 } ?: return
            r.on = on
            r.interval = interval.coerceIn(20, 480)
            Health.save(c, list)
            Health.schedule(c, r)
            runOnUiThread { if (on) askNotif() }
        }

        @JavascriptInterface
        fun weekJson(): String {
            val c = applicationContext
            val now = System.currentTimeMillis()
            val t0 = T.dayStart(now)
            try {
                Usage.syncDays(c, Usage.launcherSet(c), 8)
            } catch (e: Exception) {
            }
            val ent = Ent.set(c)
            val days = JSONArray()
            for (i in 0 until 21) {
                val ds = T.addDays(t0, -i)
                val m = Store.loadDay(c, T.key(ds))
                var t = 0L
                var e = 0L
                for ((k, v) in m) {
                    t += v
                    if (ent.contains(k)) e += v
                }
                val best = m.entries.maxByOrNull { it.value }
                days.put(
                    JSONObject().put("k", T.key(ds)).put("t", t).put("e", e)
                        .put("a", if (best == null) "" else (appMap[best.key]?.label ?: best.key))
                )
            }
            val top = JSONArray()
            for (en in Usage.range(c, T.addDays(t0, -6), 7).entries.sortedByDescending { it.value }.take(6)) {
                top.put(JSONArray().put(appMap[en.key]?.label ?: en.key).put(en.value))
            }
            return JSONObject().put("days", days).put("top", top).toString()
        }

        @JavascriptInterface
        fun deviceJson(): String {
            val c = applicationContext
            val o = JSONObject()
            val bi = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val lv = bi?.getIntExtra("level", -1) ?: -1
            val sc = bi?.getIntExtra("scale", 100) ?: 100
            o.put("bp", if (lv >= 0 && sc > 0) lv * 100 / sc else 0)
            o.put("ch", (bi?.getIntExtra("plugged", 0) ?: 0) != 0)
            o.put("bt", (bi?.getIntExtra("temperature", 0) ?: 0) / 10.0)
            o.put(
                "bh",
                when (bi?.getIntExtra("health", 0) ?: 0) {
                    2 -> "tốt"
                    3 -> "quá nóng"
                    4 -> "hỏng"
                    5 -> "quá áp"
                    7 -> "quá lạnh"
                    else -> "không rõ"
                }
            )
            val sf = StatFs(Environment.getDataDirectory().path)
            o.put("st", sf.totalBytes).put("sf", sf.availableBytes)
            val mi = ActivityManager.MemoryInfo()
            (c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
            o.put("rt", mi.totalMem).put("ra", mi.availMem)
            o.put("ac", apps.size)
            val un = JSONArray()
            val t0 = T.dayStart(System.currentTimeMillis())
            if (Usage.hasAccess(c) && Usage.daysWithData(c, T.addDays(t0, -20), 21) >= 7) {
                val used = Usage.range(c, T.addDays(t0, -20), 21).keys
                for (a in apps) if (!used.contains(a.pkg) && un.length() < 6) un.put(a.label)
            }
            o.put("un", un)
            return o.toString()
        }

        @JavascriptInterface
        fun openSetting(n: String) {
            runOnUiThread {
                openFirst(
                    listOf(
                        Intent(
                            when (n) {
                                "storage" -> Settings.ACTION_INTERNAL_STORAGE_SETTINGS
                                "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
                                else -> Settings.ACTION_APPLICATION_SETTINGS
                            }
                        )
                    )
                )
            }
        }

        @JavascriptInterface
        fun getFlag(k: String): Boolean = k == "charge_alert" && Store.p(applicationContext).getBoolean(k, true)

        @JavascriptInterface
        fun setFlag(k: String, v: Boolean) {
            if (k == "charge_alert") Store.p(applicationContext).edit().putBoolean(k, v).apply()
        }
    }

    /* ---------- Hàm dựng giao diện ---------- */
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun tv(t: String, size: Float = 14f, bold: Boolean = false, color: Int = ink): TextView {
        val v = TextView(this)
        v.text = t
        v.textSize = size
        v.setTextColor(color)
        if (bold) v.typeface = Typeface.DEFAULT_BOLD
        return v
    }

    private fun head(t: String): TextView {
        val v = tv(t, 1f)
        v.visibility = View.GONE
        return v
    }

    private fun card(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        val g = GradientDrawable()
        g.setColor(Color.parseColor("#FFFDF9"))
        g.setStroke(dp(1), Color.parseColor("#EAD9C7"))
        g.cornerRadius = dp(20).toFloat()
        l.background = g
        l.clipToOutline = true
        l.elevation = dp(1).toFloat()
        l.setPadding(dp(18), dp(16), dp(18), dp(16))
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.bottomMargin = dp(12)
        l.layoutParams = lp
        return l
    }

    private fun btn(t: String, f: () -> Unit): Button {
        val b = Button(this)
        b.text = t
        b.isAllCaps = false
        b.setTextColor(Color.WHITE)
        b.stateListAnimator = null
        val g = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(orange, deep))
        g.cornerRadius = dp(14).toFloat()
        b.background = g
        b.elevation = dp(2).toFloat()
        b.textSize = 14f
        b.minHeight = 0
        b.minimumHeight = 0
        b.setPadding(dp(16), dp(10), dp(16), dp(10))
        b.setOnClickListener { f() }
        val lp = LinearLayout.LayoutParams(-2, -2)
        lp.topMargin = dp(8)
        lp.rightMargin = dp(6)
        b.layoutParams = lp
        return b
    }

    private fun seg(t: String, sel: Boolean, f: () -> Unit): Button {
        val b = Button(this)
        b.text = t
        b.isAllCaps = false
        b.stateListAnimator = null
        val g = GradientDrawable()
        g.cornerRadius = dp(18).toFloat()
        g.setColor(if (sel) orange else Color.parseColor("#F4EAE2"))
        if (sel) g.setStroke(dp(1), Color.parseColor("#E65F15"))
        b.background = g
        b.elevation = if (sel) dp(2).toFloat() else 0f
        b.textSize = 13f
        b.minHeight = 0
        b.minimumHeight = 0
        b.setPadding(dp(8), dp(8), dp(8), dp(8))
        b.setTextColor(if (sel) Color.WHITE else Color.parseColor("#6B4A3A"))
        b.setOnClickListener { f() }
        return b
    }

    /** Thẻ có thể thu gọn, nhớ trạng thái mở/đóng. Trả về phần thân để thêm nội dung. */
    private fun foldCard(ll: LinearLayout, title: String, sub: String = ""): LinearLayout {
        val c = card()
        val open = folds[title] ?: false
        val hd = LinearLayout(this)
        hd.orientation = LinearLayout.HORIZONTAL
        hd.gravity = Gravity.CENTER_VERTICAL
        hd.setPadding(0, dp(2), 0, dp(2))
        val tcol = LinearLayout(this)
        tcol.orientation = LinearLayout.VERTICAL
        tcol.addView(tv(title, if (sub.isEmpty()) 15f else 16f, true))
        if (sub.isNotEmpty()) tcol.addView(tv(sub, 12f, false, mut))
        hd.addView(tcol, LinearLayout.LayoutParams(0, -2, 1f))
        val ch = tv(if (open) "–" else "+", 20f, false, mut)
        hd.addView(ch)
        c.addView(hd)
        val body = LinearLayout(this)
        body.orientation = LinearLayout.VERTICAL
        body.visibility = if (open) View.VISIBLE else View.GONE
        c.addView(body)
        hd.setOnClickListener {
            val o = body.visibility != View.VISIBLE
            body.visibility = if (o) View.VISIBLE else View.GONE
            ch.text = if (o) "–" else "+"
            folds[title] = o
        }
        ll.addView(c)
        return body
    }

    private fun scrollPage(): Pair<ScrollView, LinearLayout> {
        val s = ScrollView(this)
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.setPadding(dp(18), dp(12), dp(18), dp(32))
        l.setBackgroundColor(cream)
        s.setBackgroundColor(cream)
        s.overScrollMode = View.OVER_SCROLL_NEVER
        s.addView(l)
        return Pair(s, l)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun makeWeb(): WebView {
        val w = WebView(this)
        w.settings.javaScriptEnabled = true
        w.settings.domStorageEnabled = true
        w.addJavascriptInterface(Bridge(), "TauApp")
        w.webViewClient = object : WebViewClient() {
            override fun onPageFinished(v: WebView?, url: String?) { applyWebMode() }
        }
        w.setBackgroundColor(cream)
        loadWeb(w)
        return w
    }

    @SuppressLint("SetJavaScriptEnabled")
    inner class GameBridge {
        @JavascriptInterface
        fun vibrate(ms: Int) {
            runOnUiThread {
                try {
                    val v = getSystemService(android.content.Context.VIBRATOR_SERVICE) as android.os.Vibrator
                    if (Build.VERSION.SDK_INT >= 26) v.vibrate(android.os.VibrationEffect.createOneShot(ms.toLong().coerceIn(1, 200), android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                    else @Suppress("DEPRECATION") v.vibrate(ms.toLong().coerceIn(1, 200))
                } catch (e: Exception) {}
            }
        }

        @JavascriptInterface
        fun fullscreen(on: Boolean) {
            runOnUiThread {
                for (v in chrome) v.visibility = if (on) View.GONE else View.VISIBLE
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility = if (on) (View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE) else View.SYSTEM_UI_FLAG_VISIBLE
            }
        }
    }

    private fun makeGames(): WebView {
        val w = WebView(this)
        w.settings.javaScriptEnabled = true
        w.settings.domStorageEnabled = true
        w.settings.textZoom = 100
        w.overScrollMode = View.OVER_SCROLL_NEVER
        w.webViewClient = WebViewClient()
        w.setBackgroundColor(Color.TRANSPARENT)
        w.addJavascriptInterface(GameBridge(), "TauGame")
        loadGames(w)
        return w
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun makeSci(): WebView {
        val w = WebView(this)
        w.settings.javaScriptEnabled = true
        w.settings.domStorageEnabled = true
        w.webViewClient = WebViewClient()
        w.setBackgroundColor(Color.TRANSPARENT)
        loadSci(w)
        return w
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun makeWell(): WebView {
        val w = WebView(this)
        w.settings.javaScriptEnabled = true
        w.settings.domStorageEnabled = true
        w.addJavascriptInterface(Bridge2(), "TauApp")
        w.webViewClient = WebViewClient()
        w.setBackgroundColor(Color.TRANSPARENT)
        loadWell(w)
        return w
    }

    private fun loadWeb(w: WebView) {
        val html = assets.open("cuatoi.html").bufferedReader().use { it.readText() }
        w.loadDataWithBaseURL("https://tau.app/", html, "text/html", "utf-8", null)
    }

    private fun loadGames(w: WebView) {
        val pet = assets.open("pet.js").bufferedReader().use { it.readText() }
        val g2 = assets.open("games2.js").bufferedReader().use { it.readText() }
        val html = assets.open("games.html").bufferedReader().use { it.readText() }
            .replace("<script src=\"pet.js\"></script>", "<script>" + pet + "</script>")
            .replace("<script src=\"games2.js\"></script>", "<script>" + g2 + "</script>")
            .replace("<head>", "<head><script>try{localStorage.setItem('tau_gtab','" + gameInitTab + "')}catch(e){}</script>")
        w.loadDataWithBaseURL("https://tau.app/games/", html, "text/html", "utf-8", null)
    }

    private fun loadSci(w: WebView) {
        val html = assets.open("science.html").bufferedReader().use { it.readText() }
        w.loadDataWithBaseURL("https://tau.app/sci/", html, "text/html", "utf-8", null)
    }

    private fun loadWell(w: WebView) {
        val html = assets.open("wellbeing.html").bufferedReader().use { it.readText() }
        w.loadDataWithBaseURL("https://tau.app/well/", html, "text/html", "utf-8", null)
    }

    private var contentF: FrameLayout? = null
    private var webReleased = false

    /** Khi Tau ra nền, giải phóng nội dung 4 trang web để tiến trình nhẹ đi, ít bị hệ thống tắt vì thiếu RAM. */
    override fun onStop() {
        super.onStop()
        if (webReleased) return
        webReleased = true
        for (w in listOf(_web, _gameWeb, _wellWeb, _sciWeb)) dropWeb(w)
        _web = null; _gameWeb = null; _wellWeb = null; _sciWeb = null
        // Bỏ luôn danh sách app cùng biểu tượng (rất nặng) và các màn hình đã dựng; mở lại sẽ dựng lại.
        apps = emptyList()
        appMap = emptyMap()
        for (l in listOf(lTime, lFocus, lHealth, lDown, lSet)) {
            try {
                l.removeAllViews()
            } catch (e: Exception) {
            }
        }
        Store.dbg(this, "Tau ra nền: đã huỷ 4 trang web và danh sách app")
    }

    override fun onStart() {
        super.onStart()
        if (!webReleased) return
        webReleased = false
        loadApps()
        refresh()
        showTab(tab)
    }

    private var tCreate = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tCreate = android.os.SystemClock.elapsedRealtime()
        val sinceProc = if (Build.VERSION.SDK_INT >= 24) tCreate - Process.getStartElapsedRealtime() else -1L
        Store.logSvc(this, "mở Tau (pid ${Process.myPid()})")
        window.statusBarColor = cream
        window.navigationBarColor = Color.WHITE
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        loadApps()

        val rootF = FrameLayout(this)
        rootF.setBackgroundColor(cream)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        rootF.addView(col, FrameLayout.LayoutParams(-1, -1))

        // Đầu trang: logo, tên và trạng thái bộ theo dõi
        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(dp(18), dp(12), dp(18), dp(8))
        val logo = ImageView(this)
        logo.setImageResource(R.drawable.tau_logo)
        logo.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) {
                o.setRoundRect(0, 0, v.width, v.height, dp(9).toFloat())
            }
        }
        logo.clipToOutline = true
        top.addView(logo, LinearLayout.LayoutParams(dp(32), dp(32)))
        val ttl = tv("Tau", 20f, true)
        ttl.setPadding(dp(10), 0, 0, 0)
        top.addView(ttl, LinearLayout.LayoutParams(0, -2, 1f))
        hdrStatus = tv("", 11f, true, mut)
        hdrStatus.maxLines = 1
        hdrStatus.setOnClickListener { showTab(1) }
        top.addView(hdrStatus)
        fun pillBtn(txt: String, f: () -> Unit): TextView {
            val v = tv(txt, 12f, true, ink)
            v.gravity = Gravity.CENTER
            v.setPadding(0, 0, 0, 0)
            v.textSize = 17f
            val bg = GradientDrawable()
            bg.setColor(Color.parseColor("#FFFDF9"))
            bg.setStroke(dp(1), line)
            bg.cornerRadius = dp(18).toFloat()
            v.background = bg
            v.setOnClickListener { f() }
            return v
        }
        top.addView(pillBtn("⚙") { if (tab == 9) showTab(prevTab) else showTab(9) }, LinearLayout.LayoutParams(dp(36), dp(36)).also { it.leftMargin = dp(8) })
        top.addView(pillBtn("☺") { if (tab == 15) showTab(prevTab) else showTab(15) }, LinearLayout.LayoutParams(dp(36), dp(36)).also { it.leftMargin = dp(6) })
        col.addView(top, LinearLayout.LayoutParams(-1, -2))
        chrome.add(top)

        subRow = LinearLayout(this)
        subRow.orientation = LinearLayout.HORIZONTAL
        subRow.setPadding(dp(16), dp(6), dp(16), dp(6))
        col.addView(subRow, LinearLayout.LayoutParams(-1, -2))
        chrome.add(subRow)

        val content = FrameLayout(this)
        contentF = content
        col.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))

        val p1 = scrollPage()
        sTime = p1.first
        lTime = p1.second
        val p2 = scrollPage()
        sFocus = p2.first
        lFocus = p2.second
        val p3 = scrollPage()
        sHealth = p3.first
        lHealth = p3.second
        val p4 = scrollPage()
        sDown = p4.first
        lDown = p4.second
        val p5 = scrollPage()
        sSet = p5.first
        lSet = p5.second
        val p6 = scrollPage()
        sHome = p6.first
        lHome = p6.second
        val p7 = scrollPage()
        sMenu = p7.first
        lMenu = p7.second
        val p8 = scrollPage()
        sStick = p8.first
        lStick = p8.second
        val p9 = scrollPage()
        sProf = p9.first
        lProf = p9.second
        content.addView(sHome, FrameLayout.LayoutParams(-1, -1))
        fx = WeatherFx(this)
        fx.visibility = View.GONE
        content.addView(fx, FrameLayout.LayoutParams(-1, -1))
        content.addView(sMenu, FrameLayout.LayoutParams(-1, -1))
        content.addView(sStick, FrameLayout.LayoutParams(-1, -1))
        content.addView(sProf, FrameLayout.LayoutParams(-1, -1))
        content.addView(sTime, FrameLayout.LayoutParams(-1, -1))
        content.addView(sFocus, FrameLayout.LayoutParams(-1, -1))
        content.addView(sHealth, FrameLayout.LayoutParams(-1, -1))
        content.addView(sDown, FrameLayout.LayoutParams(-1, -1))
        content.addView(sSet, FrameLayout.LayoutParams(-1, -1))

        val nav = LinearLayout(this)
        nav.setBackgroundColor(Color.WHITE)
        nav.setPadding(dp(8), dp(6), dp(8), dp(6))
        val names = arrayOf("⌂  Trang chủ", "◷  Tập trung", "♧  Cuộc sống")
        navItems = Array(3) { g ->
            val t = TextView(this)
            t.text = names[g]
            t.gravity = Gravity.CENTER
            t.textSize = 13f
            t.setPadding(0, dp(8), 0, dp(8))
            t.minHeight = dp(48)
            t.background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.TRANSPARENT) }
            t.setOnClickListener { showTab(navRoot[g]) }
            nav.addView(t, LinearLayout.LayoutParams(0, -2, 1f).also { it.leftMargin = dp(3); it.rightMargin = dp(3) })
            t
        }
        val navWrap = LinearLayout(this)
        navWrap.orientation = LinearLayout.VERTICAL
        val navLine = View(this)
        navLine.setBackgroundColor(line)
        navWrap.addView(navLine, LinearLayout.LayoutParams(-1, 1))
        navWrap.addView(nav)
        col.addView(navWrap, LinearLayout.LayoutParams(-1, -2))
        chrome.add(navWrap)
        initStickerLayer(rootF)
        setContentView(rootF)
        rootView = rootF
        val tBuilt0 = android.os.SystemClock.elapsedRealtime()
        showTab(10)
        checkLicense()
        val tBuilt = android.os.SystemClock.elapsedRealtime()
        rootF.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                rootF.viewTreeObserver.removeOnPreDrawListener(this)
                val t = android.os.SystemClock.elapsedRealtime()
                Store.dbg(this@MainActivity, "Khởi động: tiến trình→onCreate ${sinceProc}ms, dựng khung ${tBuilt0 - tCreate}ms, showTab ${tBuilt - tBuilt0}ms, đến khung hình đầu ${t - tCreate}ms (tổng từ lúc tiến trình bắt đầu ${if (sinceProc >= 0) sinceProc + (t - tCreate) else -1}ms)")
                return true
            }
        })
    }

    /* ---------- Tau 2.0: Trang chủ, Cuộc sống, Nhãn dán, Hồ sơ ---------- */
    private lateinit var sHome: ScrollView
    private lateinit var fx: WeatherFx
    private var wxChip: TextView? = null

    /** Hiệu ứng thời tiết trên trang chủ: theo cài đặt, hoặc tự động theo thành phố (Open-Meteo). */
    private fun applyFx() {
        val sp = Store.p(this)
        val m = sp.getString("wx_mode", "auto") ?: "auto"
        if (tab != 10 || m == "off") { fx.visibility = View.GONE; fx.mode = "off"; wxChip?.visibility = View.GONE; return }
        fx.visibility = View.VISIBLE
        if (m != "auto") { fx.mode = m; wxChip?.visibility = View.GONE; return }
        val hr = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val city = sp.getString("wx_city", "Hà Nội") ?: "Hà Nội"
        val c0 = try { JSONObject(sp.getString("wx_cache", "{}") ?: "{}") } catch (e: Exception) { JSONObject() }
        fx.mode = if (c0.optString("q") == city && c0.has("mode")) c0.optString("mode") else if (hr in 6..17) "sun" else "stars"
        showChip(c0, city)
        Thread {
            val o = WeatherFx.fetch(this, city)
            runOnUiThread {
                if (o != null && tab == 10 && (Store.p(this).getString("wx_mode", "auto") == "auto")) { fx.mode = o.optString("mode"); showChip(o, city) }
            }
        }.start()
    }

    private fun showChip(o: JSONObject, city: String) {
        val c = wxChip ?: return
        if (!o.has("temp") || o.optString("q") != city) { c.visibility = View.GONE; return }
        val ic = when (o.optString("mode")) { "sun" -> "☀"; "stars" -> "🌙"; "rain" -> "🌧"; "snow" -> "❄"; else -> "☁" }
        c.text = "$ic ${o.optInt("temp")}°C ${o.optString("city")}"
        c.visibility = View.VISIBLE
    }
    private lateinit var lHome: LinearLayout
    private lateinit var sMenu: ScrollView
    private lateinit var lMenu: LinearLayout
    private lateinit var sStick: ScrollView
    private lateinit var lStick: LinearLayout
    private lateinit var sProf: ScrollView
    private lateinit var lProf: LinearLayout
    private var life3Parent = 11
    private var stText = "😀"
    private var stBg = Color.parseColor("#F26B1D")
    private var stShape = 0
    private var stPhoto: android.graphics.Bitmap? = null

    /** Toàn bộ việc đã lưu. Việc xong từ hơn 14 ngày trước sẽ được dọn; việc chưa xong luôn được giữ. */
    private fun allTasks(): JSONArray {
        val all = try { JSONArray(Store.p(this).getString("tasks", "[]")) } catch (e: Exception) { JSONArray() }
        val lim = T.key(T.addDays(T.dayStart(System.currentTimeMillis()), -14))
        val out = JSONArray()
        for (i in 0 until all.length()) {
            val o = all.optJSONObject(i) ?: continue
            if (o.optBoolean("done") && o.optString("day") < lim) continue
            out.put(o)
        }
        return out
    }

    private fun saveTasks(a: JSONArray) {
        Store.p(this).edit().putString("tasks", a.toString()).apply()
    }

    /** Cảm xúc từng ngày, dùng chung với tab Bản thân (cùng một nơi lưu: pref mood_all). */
    private fun moodAll(): JSONObject = try { JSONObject(Store.p(this).getString("mood_all", "{}") ?: "{}") } catch (e: Exception) { JSONObject() }
    private fun moodScore(m: JSONObject?): Int =
        if (m == null || !m.has("v")) -1 else Math.round((m.optDouble("v") + m.optDouble("e") + (100 - m.optDouble("z")) + m.optDouble("s")) / 4).toInt()
    private fun moodLevel(sc: Int) = if (sc >= 75) "tốt" else if (sc >= 55) "ổn" else if (sc >= 40) "hơi thấp" else "thấp"

    private fun focusStats(): Pair<Long, Int> {
        val t0 = T.dayStart(System.currentTimeMillis())
        val d = Store.days(this)
        val todayMin = d.optInt(T.key(t0), 0).toLong()
        var streak = 0
        var dd = if (d.has(T.key(t0))) t0 else T.addDays(t0, -1)
        while (d.has(T.key(dd))) { streak++; dd = T.addDays(dd, -1) }
        return Pair(todayMin, streak)
    }

    private fun bestStreak(d: JSONObject): Int {
        val ks = ArrayList<String>()
        val it = d.keys()
        while (it.hasNext()) ks.add(it.next())
        ks.sort()
        var best = 0
        var run = 0
        var prev: Long = -1
        for (k in ks) {
            val t = try { T.dayStart(java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).parse(k)!!.time) } catch (e: Exception) { continue }
            run = if (prev > 0 && T.addDays(prev, 1) == t) run + 1 else 1
            if (run > best) best = run
            prev = t
        }
        return best
    }

    private fun fmtMin(m: Int): String = if (m < 60) "$m phút" else "${m / 60} giờ ${m % 60} phút"

    /** Chi tiết chuỗi ngày: biểu ngữ, tổng thời gian, số lần chặn và lịch từng tháng. */
    private fun showStreak() {
        val d = Store.days(this)
        val (_, streak) = focusStats()
        val sv = ScrollView(this)
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(16), dp(16), dp(16), dp(8))
        sv.addView(box)

        // biểu ngữ chuỗi
        val ban = LinearLayout(this)
        ban.gravity = Gravity.CENTER
        ban.setPadding(dp(16), dp(18), dp(16), dp(18))
        val bg = GradientDrawable()
        bg.setColor(Color.parseColor("#FFF1DC"))
        bg.setStroke(dp(2), Color.parseColor("#F5C98A"))
        bg.cornerRadius = dp(20).toFloat()
        ban.background = bg
        ban.addView(tv("🔥", 30f, false))
        val bt = LinearLayout(this)
        bt.orientation = LinearLayout.VERTICAL
        bt.setPadding(dp(12), 0, 0, 0)
        bt.addView(tv("$streak ngày liên tiếp", 22f, true, deep))
        bt.addView(tv("Kỷ lục: ${bestStreak(d)} ngày", 12f, false, mut))
        ban.addView(bt)
        box.addView(ban, LinearLayout.LayoutParams(-1, -2).also { it.bottomMargin = dp(12) })

        // hai ô tổng
        var total = 0
        val ki = d.keys()
        while (ki.hasNext()) total += d.optInt(ki.next(), 0)
        val row = LinearLayout(this)
        for (k in 0..1) {
            val c = LinearLayout(this)
            c.orientation = LinearLayout.VERTICAL
            c.gravity = Gravity.CENTER
            c.setPadding(dp(8), dp(16), dp(8), dp(16))
            val g = GradientDrawable()
            g.setColor(Color.parseColor(if (k == 0) "#E8F4EE" else "#FDEBEA"))
            g.cornerRadius = dp(18).toFloat()
            c.background = g
            c.addView(tv(if (k == 0) fmtMin(total) else "${Store.blkTotal(this)} lần", 20f, true, if (k == 0) Color.parseColor("#2F6B52") else Color.parseColor("#C2413D")))
            c.addView(tv(if (k == 0) "đã tập trung" else "đã chặn", 12f, false, mut))
            val lp = LinearLayout.LayoutParams(0, -2, 1f)
            lp.leftMargin = if (k == 1) dp(6) else 0
            lp.rightMargin = if (k == 0) dp(6) else 0
            row.addView(c, lp)
        }
        box.addView(row, LinearLayout.LayoutParams(-1, -2).also { it.bottomMargin = dp(14) })

        // lịch tháng
        val cal = java.util.Calendar.getInstance()
        cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
        val calBox = LinearLayout(this)
        calBox.orientation = LinearLayout.VERTICAL
        box.addView(calBox)
        fun render() {
            calBox.removeAllViews()
            val head = LinearLayout(this)
            head.gravity = Gravity.CENTER_VERTICAL
            val prev = tv("‹", 26f, true, mut)
            prev.setPadding(dp(14), 0, dp(14), 0)
            prev.setOnClickListener { cal.add(java.util.Calendar.MONTH, -1); render() }
            val nxt = tv("›", 26f, true, mut)
            nxt.setPadding(dp(14), 0, dp(14), 0)
            nxt.setOnClickListener { cal.add(java.util.Calendar.MONTH, 1); render() }
            val ttl = tv("Tháng ${cal.get(java.util.Calendar.MONTH) + 1} năm ${cal.get(java.util.Calendar.YEAR)}", 15f, true)
            ttl.gravity = Gravity.CENTER
            head.addView(prev)
            head.addView(ttl, LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(nxt)
            calBox.addView(head)
            val wk = LinearLayout(this)
            for (n in arrayOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")) {
                val x = tv(n, 11f, true, mut)
                x.gravity = Gravity.CENTER
                x.setPadding(0, dp(10), 0, dp(6))
                wk.addView(x, LinearLayout.LayoutParams(0, -2, 1f))
            }
            calBox.addView(wk)
            val first = cal.clone() as java.util.Calendar
            val lead = (first.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7
            val dim = first.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
            val todayKey = T.key(T.dayStart(System.currentTimeMillis()))
            var cell = 0
            var mDays = 0
            var mMin = 0
            var r: LinearLayout? = null
            val total2 = ((lead + dim + 6) / 7) * 7
            while (cell < total2) {
                if (cell % 7 == 0) {
                    r = LinearLayout(this)
                    calBox.addView(r, LinearLayout.LayoutParams(-1, -2))
                }
                val day = cell - lead + 1
                val tvc = TextView(this)
                tvc.gravity = Gravity.CENTER
                tvc.textSize = 13f
                if (day in 1..dim) {
                    val c2 = first.clone() as java.util.Calendar
                    c2.set(java.util.Calendar.DAY_OF_MONTH, day)
                    val key = T.key(T.dayStart(c2.timeInMillis))
                    val m = d.optInt(key, 0)
                    tvc.text = "$day"
                    val g = GradientDrawable()
                    g.cornerRadius = dp(10).toFloat()
                    if (m > 0) {
                        mDays++; mMin += m
                        g.setColor(Color.parseColor("#CFEBD9"))
                        g.setStroke(dp(1), Color.parseColor("#8CCBA6"))
                        tvc.setTextColor(Color.parseColor("#1F5A3E"))
                        tvc.typeface = Typeface.DEFAULT_BOLD
                    } else {
                        tvc.setTextColor(if (key > todayKey) Color.parseColor("#C9BBAE") else ink)
                    }
                    if (key == todayKey) g.setStroke(dp(2), orange)
                    tvc.background = g
                    tvc.setOnClickListener { Toast.makeText(this, if (m > 0) "Ngày $day: ${fmtMin(m)}" else "Ngày $day: chưa tập trung", Toast.LENGTH_SHORT).show() }
                }
                val lp = LinearLayout.LayoutParams(0, dp(38), 1f)
                lp.setMargins(dp(2), dp(2), dp(2), dp(2))
                r!!.addView(tvc, lp)
                cell++
            }
            val sm = tv("Tháng này: $mDays ngày · ${fmtMin(mMin)}", 12f, false, mut)
            sm.gravity = Gravity.CENTER
            sm.setPadding(0, dp(10), 0, 0)
            calBox.addView(sm)
        }
        render()
        android.app.AlertDialog.Builder(this).setView(sv).setPositiveButton("Đóng", null).show()
    }

    /** Dòng chấm trạng thái, thẻ chuỗi ngày, hỏi thăm sức khoẻ và danh sách việc còn lại buổi tối. */
    private fun homeTop(ll: LinearLayout) {
        val now = System.currentTimeMillis()
        val todayKey = T.key(T.dayStart(now))
        val (todayMin, streak) = focusStats()

        val c = card()
        val r1 = LinearLayout(this)
        r1.gravity = Gravity.CENTER_VERTICAL
        r1.addView(tv("🔥 $streak ngày", 15f, true, if (streak > 0) deep else ink), LinearLayout.LayoutParams(0, -2, 1f))
        r1.addView(tv("⏱ $todayMin phút", 15f, true), LinearLayout.LayoutParams(0, -2, 1f))
        r1.addView(tv("Chi tiết ›", 12f, true, deep))
        r1.setOnClickListener { showStreak() }
        c.addView(r1)

        // Cảm xúc hôm nay: một hàng khuôn mặt, cùng dữ liệu với tab Sức khoẻ
        val all = moodAll()
        val cur = moodScore(all.optJSONObject(todayKey))
        val faces = arrayOf("😣" to 15, "😕" to 35, "😐" to 55, "🙂" to 75, "😄" to 95)
        val row = LinearLayout(this)
        row.setPadding(0, dp(8), 0, 0)
        for ((n, f) in faces.withIndex()) {
            val sel = cur >= 0 && Math.abs(cur - f.second) <= 10
            val b = Button(this)
            b.text = f.first
            b.textSize = 20f
            b.stateListAnimator = null
            b.minHeight = 0; b.minimumHeight = 0; b.minWidth = 0; b.minimumWidth = 0
            b.setPadding(0, dp(5), 0, dp(5))
            val bg = GradientDrawable()
            bg.cornerRadius = dp(12).toFloat()
            bg.setColor(if (sel) Color.parseColor("#FFD9BD") else Color.parseColor("#F4EAE2"))
            if (sel) bg.setStroke(dp(2), orange)
            b.background = bg
            b.setOnClickListener {
                val o = all.optJSONObject(todayKey) ?: JSONObject().put("c", JSONArray()).put("n", "")
                o.put("v", f.second).put("e", f.second).put("s", f.second).put("z", 100 - f.second)
                all.put(todayKey, o)
                Store.p(this).edit().putString("mood_all", all.toString()).apply()
                _wellWeb?.evaluateJavascript("try{draw()}catch(e){}", null)
                buildHome()
            }
            val lp = LinearLayout.LayoutParams(0, -2, 1f)
            lp.rightMargin = if (n < 4) dp(5) else 0
            row.addView(b, lp)
        }
        c.addView(row)
        c.addView(tv(if (cur < 0) "Hôm nay bạn thấy thế nào? Chạm một khuôn mặt." else "Tâm trạng hôm nay: $cur/100 (${moodLevel(cur)})", 12f, false, mut).also { it.setPadding(0, dp(6), 0, 0) })
        ll.addView(c)

        // Sau 20:30: một dòng nhắc việc còn dở
        val cal = java.util.Calendar.getInstance()
        val late = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE) >= 20 * 60 + 30
        val pend = Nag.pending(this)
        if (late && pend.isNotEmpty()) {
            val lc2 = card()
            val g = GradientDrawable()
            g.setColor(Color.parseColor("#FDE8E8"))
            g.setStroke(dp(1), Color.parseColor("#E5484D"))
            g.cornerRadius = dp(20).toFloat()
            lc2.background = g
            lc2.setPadding(dp(16), dp(10), dp(16), dp(10))
            lc2.addView(tv("🌙 Còn ${pend.size} việc chưa làm hôm nay ›", 14f, true, Color.parseColor("#B91C1C")))
            lc2.setOnClickListener { folds["📚 Việc cần làm"] = true; buildHome() }
            ll.addView(lc2)
        }
    }

    /** Việc chưa làm, mục tiêu và ghi chú gần đây (dữ liệu do trang Ghi chú gửi sang). */
    /** Mục tiêu hôm nay (làm ngay trên trang chủ) và thông báo sắp tới. */
    private fun goalsToday(): JSONArray {
        val k = T.key(T.dayStart(System.currentTimeMillis()))
        return try {
            val o = JSONObject(Store.p(this).getString("goals_today", "{}") ?: "{}")
            if (o.optString("day") == k) o.optJSONArray("items") ?: JSONArray() else JSONArray()
        } catch (e: Exception) { JSONArray() }
    }

    private fun saveGoals(a: JSONArray) {
        Store.p(this).edit().putString("goals_today", JSONObject().put("day", T.key(T.dayStart(System.currentTimeMillis()))).put("items", a).toString()).apply()
    }

    /** Hẹn giờ giải trí: chọn nhanh 15/30/45/60 hoặc gõ số phút bất kỳ. Đang chạy thì thêm giờ hoặc dừng. */
    private fun entDialog() {
        val now = System.currentTimeMillis()
        val end = EntTimer.endAt(this)
        if (end > now) {
            val left = (end - now + 59999L) / 60000L
            val at = java.text.SimpleDateFormat("HH:mm").format(java.util.Date(end))
            AlertDialog.Builder(this)
                .setTitle("🎮 Còn khoảng $left phút")
                .setMessage("Hết giờ lúc $at. Trong lúc này Tau không nhắc dùng quá lâu.")
                .setPositiveButton("+10 phút") { _, _ -> EntTimer.start(this, 10, true); buildHome() }
                .setNeutralButton("Thêm…") { _, _ -> askNum("Thêm bao nhiêu phút?", "Số phút", 0, 1, 720) { EntTimer.start(this, it, true); buildHome() } }
                .setNegativeButton("Dừng hẹn giờ") { _, _ -> EntTimer.cancel(this); buildHome() }
                .show()
            return
        }
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(20), dp(8), dp(20), 0)
        box.addView(tv("Chơi hoặc xem xong Tau sẽ báo. Trong lúc hẹn giờ, Tau không nhắc dùng quá lâu.", 13f, false, mut))
        val et = EditText(this)
        et.inputType = InputType.TYPE_CLASS_NUMBER
        et.hint = "Hoặc gõ số phút khác"
        val dlgRef = arrayOfNulls<AlertDialog>(1)
        val row = LinearLayout(this)
        for (m in intArrayOf(15, 30, 45, 60)) {
            row.addView(seg("$m", false) { dlgRef[0]?.dismiss(); startEnt(m) }, LinearLayout.LayoutParams(0, -2, 1f).also { it.leftMargin = dp(3); it.rightMargin = dp(3) })
        }
        box.addView(row, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(10) })
        box.addView(et)
        val dlg = AlertDialog.Builder(this)
            .setTitle("🎮 Giải trí bao nhiêu phút?")
            .setView(box)
            .setPositiveButton("Bắt đầu") { _, _ ->
                val m = et.text.toString().toIntOrNull() ?: 0
                if (m in 1..720) startEnt(m) else Toast.makeText(this, "Nhập số phút từ 1 đến 720, hoặc chạm 15/30/45/60.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Huỷ", null)
            .create()
        dlgRef[0] = dlg
        dlg.show()
    }

    private fun startEnt(m: Int) {
        EntTimer.start(this, m)
        Toast.makeText(this, "Giải trí $m phút, Tau sẽ báo khi hết giờ", Toast.LENGTH_SHORT).show()
        buildHome()
    }

    private fun homeWeb(ll: LinearLayout) {
        val now = System.currentTimeMillis()
        // Thông báo sắp tới
        val all = Notifs.load(this)
        val up = (0 until all.length()).map { all.getJSONObject(it) }.filter { it.optBoolean("on", true) && Notifs.next(it, now) > 0L }.sortedBy { Notifs.next(it, now) }
        val nc = card()
        val nh = LinearLayout(this); nh.gravity = Gravity.CENTER_VERTICAL
        val f = java.text.SimpleDateFormat("EEE d/M HH:mm", java.util.Locale("vi"))
        val ntxt = if (up.isEmpty()) "Thông báo & ghi chú" else up[0].optString("t") + " · " + f.format(java.util.Date(Notifs.next(up[0], now))) + if (up.size > 1) "  (+${up.size - 1})" else ""
        nh.addView(tv("🔔", 16f, false), LinearLayout.LayoutParams(-2, -2).also { it.rightMargin = dp(8) })
        nh.addView(tv(ntxt, 14f, up.isNotEmpty()).also { it.maxLines = 1; it.ellipsize = android.text.TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, -2, 1f))
        nh.addView(tv("›", 18f, true, mut))
        nc.addView(nh)
        nc.setPadding(dp(16), dp(12), dp(16), dp(12))
        nc.setOnClickListener { startActivity(Intent(this, NotifsActivity::class.java)) }
        ll.addView(nc)

        // Mục tiêu hôm nay
        val gc = card()
        val goals = goalsToday()
        var gd = 0
        for (i in 0 until goals.length()) if (goals.getJSONObject(i).optBoolean("d")) gd++
        val gh = LinearLayout(this); gh.gravity = Gravity.CENTER_VERTICAL
        gh.addView(tv("🎯 Mục tiêu hôm nay", 15f, true), LinearLayout.LayoutParams(0, -2, 1f))
        if (goals.length() > 0) gh.addView(tv("$gd/${goals.length()}", 13f, true, deep))
        gc.addView(gh)
        for (i in 0 until goals.length()) {
            val o = goals.getJSONObject(i)
            val cb = CheckBox(this); cb.text = o.optString("t"); cb.isChecked = o.optBoolean("d"); cb.textSize = 14f
            cb.setOnCheckedChangeListener { _, v -> o.put("d", v); saveGoals(goals); buildHome() }
            cb.setOnLongClickListener {
                val out = JSONArray(); for (j in 0 until goals.length()) if (j != i) out.put(goals.getJSONObject(j))
                saveGoals(out); buildHome(); true
            }
            gc.addView(cb)
        }
        val add = EditText(this); add.hint = "+ Thêm mục tiêu"; add.textSize = 13f; add.setSingleLine()
        add.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
        add.setOnEditorActionListener { _, _, _ ->
            val t = add.text.toString().trim()
            if (t.isNotEmpty()) { goals.put(JSONObject().put("t", t).put("d", false)); saveGoals(goals); buildHome() }
            true
        }
        gc.addView(add)
        ll.addView(gc)
    }

    private fun buildHome() {
        val ll = lHome
        ll.removeAllViews()
        val dt = tv(java.text.SimpleDateFormat("EEEE, d 'tháng' M", java.util.Locale("vi")).format(java.util.Date()).replaceFirstChar { it.uppercase() }, 20f, true)
        val dtRow = LinearLayout(this)
        dtRow.gravity = Gravity.CENTER_VERTICAL
        dtRow.setPadding(0, dp(6), 0, dp(10))
        dtRow.addView(dt, LinearLayout.LayoutParams(0, -2, 1f))
        val chip = tv("", 12f, true, deep)
        chip.setPadding(dp(10), dp(4), dp(10), dp(4))
        val cg = GradientDrawable(); cg.setColor(Color.parseColor("#F8E7D7")); cg.cornerRadius = dp(12).toFloat()
        chip.background = cg
        chip.visibility = View.GONE
        wxChip = chip
        dtRow.addView(chip)
        ll.addView(dtRow)

        val u = card()
        val ug = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#E98242"), Color.parseColor("#D96D30")))
        ug.cornerRadius = dp(22).toFloat()
        u.background = ug
        u.setPadding(dp(16), dp(10), dp(16), dp(10))
        val ur = LinearLayout(this)
        ur.gravity = Gravity.CENTER_VERTICAL
        val ul = tv("Dùng máy hôm nay ›", 12f, true, Color.parseColor("#FFE9D8"))
        ur.addView(ul, LinearLayout.LayoutParams(0, -2, 1f))
        val big = tv("…", 22f, true, Color.WHITE)
        ur.addView(big)
        u.addView(ur)
        u.setOnClickListener { showTab(0) }
        ll.addView(u)
        if (!Usage.hasAccess(this)) {
            big.text = "Chưa cấp quyền"
        } else {
            val ok = appMap.keys.toSet()
            Thread {
                val now = System.currentTimeMillis()
                val t0 = T.dayStart(now)
                val sum = try { Usage.totals(Usage.sessions(this, t0, now), t0, now, ok).values.sum() } catch (e: Exception) { -1L }
                runOnUiThread { if (tab == 10) big.text = if (sum < 0) "—" else T.fmt(sum) }
            }.start()
        }

        val ar = LinearLayout(this)
        val go = btn("▶  Tập trung") { showTab(1) }
        val entLeft = EntTimer.endAt(this) - System.currentTimeMillis()
        val eb = btn(if (entLeft > 0) "🎮 Còn ${(entLeft + 59999L) / 60000L}p" else "🎮 Giải trí") { entDialog() }
        ar.addView(go, LinearLayout.LayoutParams(0, -2, 1f).also { it.rightMargin = dp(4) })
        ar.addView(eb, LinearLayout.LayoutParams(0, -2, 1f).also { it.leftMargin = dp(4) })
        ll.addView(ar, LinearLayout.LayoutParams(-1, -2).also { it.bottomMargin = dp(8) })
        if (Updater.available(this)) updateBanner(ll)
        homeTop(ll)
        homeWeb(ll)

        val pendN = Nag.pending(this).size
        val sc = foldCard(ll, "📚 Việc cần làm", if (pendN > 0) "$pendN việc chưa xong" else "Hôm nay chưa có việc")
        val note = RemoteConfig.notice(this)
        if (note.isNotEmpty()) {
            val n = tv("📢 $note", 13f)
            n.setPadding(0, dp(8), 0, 0)
            ll.addView(n)
        }
        val tasks = allTasks()
        val todayKey2 = T.key(T.dayStart(System.currentTimeMillis()))
        val yKey = T.key(T.addDays(T.dayStart(System.currentTimeMillis()), -1))
        var done = 0
        var shown = 0
        for (i in 0 until tasks.length()) {
            val o = tasks.getJSONObject(i)
            val dk = o.optString("day")
            val old = dk < todayKey2
            if (old && o.optBoolean("done")) continue
            if (!old && dk != todayKey2) continue
            shown++
            val isDone = o.optBoolean("done")
            if (isDone) done++
            val row = LinearLayout(this)
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(dp(10), dp(10), dp(10), dp(10))
            val rg = GradientDrawable()
            rg.cornerRadius = dp(14).toFloat()
            rg.setColor(Color.parseColor(if (isDone) "#EAF2E3" else if (old) "#FDE8E8" else "#FFF6EC"))
            if (old && !isDone) rg.setStroke(dp(1), Color.parseColor("#E5484D"))
            row.background = rg
            val cb = CheckBox(this)
            cb.isChecked = isDone
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            if (old) {
                val lbl = if (dk == yKey) "CHƯA LÀM HÔM QUA" else "CHƯA LÀM TỪ " + (try { java.text.SimpleDateFormat("d/M", java.util.Locale.US).format(java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).parse(dk)!!) } catch (e: Exception) { dk })
                col.addView(tv(lbl, 11f, true, Color.parseColor("#B91C1C")))
            }
            col.addView(tv(o.optString("subject").uppercase(), 11f, true, Color.parseColor("#B56B34")))
            col.addView(tv(o.optString("title"), 15f, true))
            val d = o.optInt("dur", 0)
            if (d > 0) col.addView(tv("Thời lượng: " + (if (d % 60 == 0) "${d / 60} tiếng" else "$d phút"), 12f, false, mut))
            cb.text = if (isDone) "Đã xong" else "Chưa xong"
            cb.textSize = 12f
            cb.typeface = Typeface.DEFAULT_BOLD
            row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(cb)
            cb.setOnCheckedChangeListener { _, c ->
                o.put("done", c)
                saveTasks(tasks)
                buildHome()
            }
            row.setOnLongClickListener {
                AlertDialog.Builder(this).setMessage("Xoá việc này?")
                    .setPositiveButton("Xoá") { _, _ ->
                        val n = JSONArray()
                        for (k in 0 until tasks.length()) if (k != i) n.put(tasks.get(k))
                        saveTasks(n)
                        buildHome()
                    }
                    .setNegativeButton("Huỷ", null).show()
                true
            }
            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.topMargin = dp(8)
            sc.addView(row, lp)
        }
        val prog = tv("Đã hoàn thành $done/$shown công việc", 12f, false, mut)
        prog.setPadding(0, dp(10), 0, dp(4))
        sc.addView(prog)

        val subs = arrayOf("Toán", "Vật lý", "Tiếng Anh", "Khác")
        var si = 0
        val sb = seg("Môn: ${subs[0]}", false) { }
        sb.setOnClickListener {
            si = (si + 1) % subs.size
            sb.text = "Môn: ${subs[si]}"
        }
        sc.addView(sb, LinearLayout.LayoutParams(-2, -2).also { it.topMargin = dp(6) })
        val et = EditText(this)
        et.hint = "Việc cần làm (vd: Dao động điều hòa)"
        sc.addView(et)
        val ed = EditText(this)
        ed.hint = "Thời lượng (phút)"
        ed.inputType = InputType.TYPE_CLASS_NUMBER
        sc.addView(ed)
        sc.addView(btn("Thêm việc") {
            val t = et.text.toString().trim()
            if (t.isEmpty()) {
                Toast.makeText(this, "Hãy nhập tên việc.", Toast.LENGTH_SHORT).show()
            } else {
                val o = JSONObject()
                o.put("day", T.key(T.dayStart(System.currentTimeMillis())))
                o.put("subject", subs[si])
                o.put("title", t)
                o.put("dur", ed.text.toString().toIntOrNull() ?: 0)
                o.put("done", false)
                tasks.put(o)
                saveTasks(tasks)
                buildHome()
            }
        })
        if (!Updater.available(this)) updateRow(ll)
    }

    private fun lifeCard(ll: LinearLayout, icon: String, title: String, desc: String, bottom: String, f: () -> Unit) {
        val c = lifeCardV(icon, title, desc, bottom, f)
        ll.addView(c)
    }

    private fun lifeGrid(ll: LinearLayout, items: List<Array<Any>>) {
        var i = 0
        while (i < items.size) {
            val r = LinearLayout(this)
            for (k in 0..1) {
                val lp = LinearLayout.LayoutParams(0, -2, 1f)
                lp.leftMargin = if (k == 1) dp(6) else 0
                lp.rightMargin = if (k == 0) dp(6) else 0
                lp.bottomMargin = dp(12)
                if (i + k < items.size) {
                    val it2 = items[i + k]
                    @Suppress("UNCHECKED_CAST")
                    val c = lifeCardV(it2[0] as String, it2[1] as String, it2[2] as String, it2[3] as String, it2[4] as () -> Unit)
                    c.layoutParams = lp
                    r.addView(c)
                } else r.addView(View(this), lp)
            }
            ll.addView(r, LinearLayout.LayoutParams(-1, -2))
            i += 2
        }
    }

    private fun lifeCardV(icon: String, title: String, desc: String, bottom: String, f: () -> Unit): LinearLayout {
        val c = card()
        c.minimumHeight = dp(150)
        val ic = tv(icon, 22f, false, deep)
        ic.gravity = Gravity.CENTER
        val ig = GradientDrawable()
        ig.cornerRadius = dp(14).toFloat()
        ig.setColor(Color.parseColor("#FFF0E2"))
        ic.background = ig
        c.addView(ic, LinearLayout.LayoutParams(dp(44), dp(44)))
        val t = tv(title, 17f, true)
        t.setPadding(0, dp(8), 0, 0)
        c.addView(t)
        c.addView(tv(desc, 13f, false, mut))
        val b = tv(bottom, 12f, true, deep)
        b.setPadding(0, dp(8), 0, 0)
        c.addView(b)
        c.setOnClickListener { f() }
        return c
    }

    private fun buildMenu() {
        val ll = lMenu
        ll.removeAllViews()
        val title = when (tab) { 12 -> "Học tập"; 13 -> "Giải trí"; else -> "Cuộc sống" }
        val sub = when (tab) { 12 -> "Từ vựng, công thức và tiến độ"; 13 -> "Thư giãn sau khi học"; else -> "Các tiện ích hằng ngày" }
        val ttl = tv(title, 22f, true)
        ttl.setPadding(0, dp(8), 0, 0)
        ll.addView(ttl)
        val st = tv(sub, 13f, false, mut)
        st.setPadding(0, 0, 0, dp(10))
        ll.addView(st)
        when (tab) {
            12 -> lifeGrid(ll, listOf(
                arrayOf<Any>("🔤", "Tiếng Anh", "Từ vựng, thẻ nhớ, ngữ pháp, dịch ngược.", "Mở tiếng Anh ↗", { showTab(7) }),
                arrayOf<Any>("∑", "Toán & Lý", "Công thức, trường hợp áp dụng, lưu ý.", "Mở công thức ↗", { showTab(6) })
            ))
            13 -> lifeGrid(ll, listOf(
                arrayOf<Any>("🎮", "Trò chơi", "Các trò chơi nhỏ, kể cả lái xe nhiều làn.", "Mở trò chơi ↗", { showTab(4) })
            ))
            else -> lifeGrid(ll, listOf(
                arrayOf<Any>("🔔", "Thông báo & ghi chú", "Tự tạo thông báo hẹn giờ, lặp lại, báo thức, ghim ghi chú.", "Mở thông báo ↗", { startActivity(Intent(this, NotifsActivity::class.java)) }),
                arrayOf<Any>("💻", "Máy tính", "Liên kết với Tau trên Windows: xem, tập trung chung, chặn từ xa.", "Mở liên kết ↗", { startActivity(Intent(this, PcActivity::class.java)) }),
                arrayOf<Any>("💰", "Quỹ tiền", "Quản lý số dư, thu nhập, chi tiêu và các khoản nợ.", "Mở quản lý tiền ↗", { life3Parent = 11; showTab(3) }),
                arrayOf<Any>("♡", "Sức khỏe", "Nước uống, vận động và dinh dưỡng.", "Mở sức khỏe ↗", { showTab(5) }),
                arrayOf<Any>("▤", "Học tập", "Tiếng Anh, toán & lý, tiến độ học tập.", "Mở học tập ↗", { showTab(12) }),
                arrayOf<Any>("🎮", "Trò chơi", "Xếp hình, lái xe, rắn, sút penalty và nhiều hơn.", "Mở trò chơi ↗", { openGames("g") }),
                arrayOf<Any>("🌿", "Thư giãn", "Thở, âm thanh ngủ, đàn, hoa nở, xả stress.", "Mở thư giãn ↗", { openGames("c") }),
                arrayOf<Any>("✿", "Nhãn dán", "Tạo nhãn dán và duyệt bộ sưu tập.", "Mở nhãn dán ↗", { showTab(14) })
            ))
        }
    }

    private fun profBar(ll: LinearLayout, label: String, value: String, pct: Int) {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.VERTICAL
        r.setPadding(0, dp(6), 0, dp(4))
        val t = LinearLayout(this)
        t.addView(tv(label, 13f, false, ink), LinearLayout.LayoutParams(0, -2, 1f))
        t.addView(tv(value, 13f, true, deep))
        r.addView(t)
        val pb = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        pb.max = 100
        pb.progress = Math.max(0, Math.min(100, pct))
        pb.progressTintList = ColorStateList.valueOf(orange)
        r.addView(pb, LinearLayout.LayoutParams(-1, dp(8)).also { it.topMargin = dp(4) })
        ll.addView(r, LinearLayout.LayoutParams(-1, -2))
    }

    private fun buildProfile() {
        val ll = lProf
        ll.removeAllViews()
        val sp = Store.p(this)
        val pr = try { JSONObject(sp.getString("prof", "{}") ?: "{}") } catch (e: Exception) { JSONObject() }
        val name = sp.getString("prof_name", "") ?: ""
        val avatars = arrayOf("🙂", "😎", "🦊", "🐱", "🐶", "🐼", "🚀", "📚")
        val av = sp.getString("prof_av", "🙂") ?: "🙂"
        val subjects = arrayOf("Toán", "Vật lý", "Hóa học", "Sinh học", "Tiếng Anh", "Văn", "Lịch sử", "Tin học")
        val chosen = try { JSONArray(sp.getString("prof_sub", "[]")) } catch (e: Exception) { JSONArray() }
        val gStudy = sp.getInt("goal_study", 0)
        val gSleep = sp.getInt("goal_sleep", 0)
        val gWater = sp.getInt("goal_water", 0)

        val ttl = tv("Hồ sơ cá nhân", 22f, true)
        ttl.setPadding(0, dp(8), 0, dp(10))
        ll.addView(ttl)

        // Thẻ đầu: ảnh đại diện, tên, mức hoàn thiện
        val hc = card()
        val hr = LinearLayout(this)
        hr.gravity = Gravity.CENTER_VERTICAL
        val avT = tv(av, 30f)
        avT.gravity = Gravity.CENTER
        val ag = GradientDrawable()
        ag.shape = GradientDrawable.OVAL
        ag.setColor(Color.parseColor("#FFF0E2"))
        avT.background = ag
        avT.setOnClickListener {
            val i = (avatars.indexOf(av) + 1) % avatars.size
            sp.edit().putString("prof_av", avatars[i]).apply()
            buildProfile()
        }
        hr.addView(avT, LinearLayout.LayoutParams(dp(64), dp(64)))
        val nc = LinearLayout(this)
        nc.orientation = LinearLayout.VERTICAL
        nc.setPadding(dp(14), 0, 0, 0)
        nc.addView(tv(if (name.isEmpty()) "Chưa đặt tên" else name, 18f, true))
        val bits = listOf(
            pr.optDouble("age", 0.0).takeIf { it > 0 }?.let { "${it.toInt()} tuổi" },
            pr.optDouble("h", 0.0).takeIf { it > 0 }?.let { "${it.toInt()} cm" },
            pr.optDouble("w", 0.0).takeIf { it > 0 }?.let { "${it.toInt()} kg" }
        ).filterNotNull().joinToString(" · ")
        nc.addView(tv(if (bits.isEmpty()) "Chạm biểu tượng để đổi ảnh đại diện" else bits, 12f, false, mut))
        val hh = pr.optDouble("h", 0.0)
        val ww = pr.optDouble("w", 0.0)
        if (hh > 0 && ww > 0) nc.addView(tv(String.format("Chỉ số BMI: %.1f", ww / ((hh / 100) * (hh / 100))), 12f, true, deep))
        hr.addView(nc, LinearLayout.LayoutParams(0, -2, 1f))
        hr.addView(seg("Sửa tên", false) {
            val et = EditText(this)
            et.setText(name)
            et.hint = "Tên hiển thị"
            AlertDialog.Builder(this).setTitle("Tên của bạn").setView(et)
                .setPositiveButton("Lưu") { _, _ -> sp.edit().putString("prof_name", et.text.toString().trim()).apply(); buildProfile() }
                .setNegativeButton("Huỷ", null).show()
        })
        hc.addView(hr)
        var filled = 0
        if (name.isNotEmpty()) filled++
        if (pr.optDouble("age", 0.0) > 0) filled++
        if (hh > 0) filled++
        if (ww > 0) filled++
        if (gStudy > 0 || gSleep > 0 || gWater > 0) filled++
        if (chosen.length() > 0) filled++
        profBar(hc, "Mức hoàn thiện hồ sơ", "${filled * 100 / 6}%", filled * 100 / 6)
        ll.addView(hc)

        // Thành tích hôm nay và tuần này
        if (folds["Thành tích"] == null) folds["Thành tích"] = true
        val now0 = System.currentTimeMillis()
        val t0 = T.dayStart(now0)
        val hist = Store.focusHist(this)
        var todayMin = 0L
        var min7 = 0L
        val days = HashSet<Long>()
        for (i in 0 until hist.length()) {
            val o = hist.getJSONObject(i)
            val st = o.getLong("s")
            days.add(T.dayStart(st))
            if (st >= t0) todayMin += o.getLong("d")
            if (st >= T.addDays(t0, -6)) min7 += o.getLong("d")
        }
        val streak = focusStats().second
        val tasks = JSONArray()
        run {
            val tk = T.key(T.dayStart(System.currentTimeMillis()))
            val al = allTasks()
            for (i in 0 until al.length()) if (al.getJSONObject(i).optString("day") == tk) tasks.put(al.getJSONObject(i))
        }
        var tdone = 0
        for (i in 0 until tasks.length()) if (tasks.getJSONObject(i).optBoolean("done")) tdone++
        val ac = foldCard(ll, "Thành tích", "Tập trung, công việc và nhãn dán")
        profBar(ac, "Tập trung hôm nay", "$todayMin phút" + (if (gStudy > 0) " / $gStudy" else ""), if (gStudy > 0) (todayMin * 100 / gStudy).toInt() else Math.min(100, (todayMin * 100 / 60).toInt()))
        profBar(ac, "Tập trung 7 ngày gần nhất", "$min7 phút", Math.min(100, (min7 * 100 / 300).toInt()))
        profBar(ac, "Chuỗi ngày tập trung", "$streak ngày", Math.min(100, streak * 100 / 7))
        profBar(ac, "Công việc hôm nay", "$tdone/${tasks.length()}", if (tasks.length() > 0) tdone * 100 / tasks.length() else 0)
        val nst = stickerFiles().size
        profBar(ac, "Nhãn dán đã tạo", "$nst", Math.min(100, nst * 100 / 10))

        profCard(ll)

        val gc = foldCard(ll, "Mục tiêu cá nhân", if (gStudy + gSleep + gWater > 0) "Đã đặt" else "Chưa đặt")
        gc.addView(tv("Đặt mục tiêu để Tau so sánh trong phần Thành tích. Chỉ lưu trên máy bạn.", 12f, false, mut))
        fun numField(hint: String, v: Int): EditText {
            val e = EditText(this)
            e.inputType = InputType.TYPE_CLASS_NUMBER
            e.hint = hint
            if (v > 0) e.setText(v.toString())
            gc.addView(e)
            return e
        }
        val e1 = numField("Học / tập trung mỗi ngày (phút)", gStudy)
        val e2 = numField("Ngủ mỗi đêm (giờ)", gSleep)
        val e3 = numField("Nước uống mỗi ngày (ml)", gWater)
        gc.addView(btn("Lưu mục tiêu") {
            sp.edit().putInt("goal_study", e1.text.toString().toIntOrNull() ?: 0)
                .putInt("goal_sleep", e2.text.toString().toIntOrNull() ?: 0)
                .putInt("goal_water", e3.text.toString().toIntOrNull() ?: 0).apply()
            Toast.makeText(this, "Đã lưu mục tiêu.", Toast.LENGTH_SHORT).show()
            folds["Mục tiêu cá nhân"] = false
            buildProfile()
        })

        val sel = HashSet<String>()
        for (i in 0 until chosen.length()) sel.add(chosen.optString(i))
        val sc = foldCard(ll, "Môn học yêu thích", if (sel.isEmpty()) "Chưa chọn" else sel.joinToString(", "))
        sc.addView(tv("Chạm để chọn hoặc bỏ chọn các môn bạn quan tâm.", 12f, false, mut))
        var rowL: LinearLayout? = null
        for ((i, sj) in subjects.withIndex()) {
            if (i % 2 == 0) {
                rowL = LinearLayout(this)
                sc.addView(rowL, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(6) })
            }
            rowL!!.addView(seg((if (sel.contains(sj)) "✔ " else "") + sj, sel.contains(sj)) {
                if (!sel.remove(sj)) sel.add(sj)
                sp.edit().putString("prof_sub", JSONArray(sel.toList()).toString()).apply()
                folds["Môn học yêu thích"] = true
                buildProfile()
            }, LinearLayout.LayoutParams(0, -2, 1f).also { it.rightMargin = dp(6) })
        }
    }

    /* ----- Thanh 5 nhãn dán: giữ nút ✿, lướt lên chọn, nhãn hiện vài giây như emoji trong game ----- */
    private var stLayer: FrameLayout? = null
    private var stBar: LinearLayout? = null
    private var stFab: TextView? = null
    private var stHover = -1
    private var stHolding = false
    private val stHandler = Handler(Looper.getMainLooper())
    private var stEmote: View? = null

    private fun stSlots(): Array<String> {
        val a = try { JSONArray(Store.p(this).getString("st_slots", "[]")) } catch (e: Exception) { JSONArray() }
        return Array(5) { a.optString(it, "") }
    }

    private fun stSetSlot(i: Int, f: String) {
        val sl = stSlots()
        sl[i] = f
        Store.p(this).edit().putString("st_slots", JSONArray(sl.toList()).toString()).apply()
    }

    private fun stSecs(): Int = Store.p(this).getInt("st_secs", 4)

    private fun stThumb(f: String, sample: Int): android.graphics.Bitmap? {
        if (f.isEmpty()) return null
        val file = java.io.File(java.io.File(filesDir, "stickers"), f)
        if (!file.isFile) return null
        val o = android.graphics.BitmapFactory.Options()
        o.inSampleSize = sample
        return android.graphics.BitmapFactory.decodeFile(file.path, o)
    }

    private fun initStickerLayer(root: FrameLayout) {
        val layer = FrameLayout(this)
        stLayer = layer
        root.addView(layer, FrameLayout.LayoutParams(-1, -1))
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.VERTICAL
        bar.gravity = Gravity.CENTER
        bar.setPadding(dp(6), dp(6), dp(6), dp(6))
        val bg = GradientDrawable()
        bg.setColor(Color.parseColor("#F2FFFDF9"))
        bg.setStroke(dp(1), line)
        bg.cornerRadius = dp(26).toFloat()
        bar.background = bg
        bar.elevation = dp(6).toFloat()
        bar.visibility = View.GONE
        stBar = bar
        layer.addView(bar, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).also { it.rightMargin = dp(12); it.bottomMargin = dp(138) })
        val fab = TextView(this)
        fab.text = "✿"
        fab.textSize = 22f
        fab.setTextColor(Color.WHITE)
        fab.gravity = Gravity.CENTER
        val fg = GradientDrawable()
        fg.shape = GradientDrawable.OVAL
        fg.setColor(orange)
        fab.background = fg
        fab.elevation = dp(6).toFloat()
        fab.contentDescription = "Nhãn dán"
        val openRun = Runnable {
            stHolding = true
            fillStickerBar()
            bar.visibility = View.VISIBLE
            stHover = -1
        }
        fab.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    stHolding = false
                    stHandler.postDelayed(openRun, 250)
                }
                android.view.MotionEvent.ACTION_MOVE -> if (stHolding) {
                    val idx = stSlotAt(e.rawY)
                    if (idx != stHover) {
                        stHover = idx
                        paintStickerBar()
                    }
                }
                android.view.MotionEvent.ACTION_UP -> {
                    stHandler.removeCallbacks(openRun)
                    if (stHolding) {
                        val sl = stSlots()
                        val pick = stHover
                        bar.visibility = View.GONE
                        stHolding = false
                        stHover = -1
                        if (pick in 0..4 && sl[pick].isNotEmpty()) showEmote(sl[pick])
                        else if (pick in 0..4) Toast.makeText(this, "Ô ${pick + 1} đang trống. Vào Cuộc sống, Nhãn dán để gắn nhãn vào ô.", Toast.LENGTH_LONG).show()
                    } else {
                        v.performClick()
                    }
                }
                android.view.MotionEvent.ACTION_CANCEL -> {
                    stHandler.removeCallbacks(openRun)
                    bar.visibility = View.GONE
                    stHolding = false
                }
            }
            true
        }
        fab.setOnClickListener {
            Toast.makeText(this, "Giữ nút ✿ rồi lướt lên để chọn nhãn dán, nhả tay để gửi.", Toast.LENGTH_SHORT).show()
        }
        stFab = fab
        fab.visibility = View.GONE
        layer.addView(fab, FrameLayout.LayoutParams(dp(46), dp(46), Gravity.BOTTOM or Gravity.END).also { it.rightMargin = dp(14); it.bottomMargin = dp(84) })
    }

    private fun stSlotAt(rawY: Float): Int {
        val bar = stBar ?: return -1
        val loc = IntArray(2)
        for (i in 0 until bar.childCount) {
            val c = bar.getChildAt(i)
            c.getLocationOnScreen(loc)
            if (rawY >= loc[1] - dp(3) && rawY <= loc[1] + c.height + dp(3)) return i
        }
        return -1
    }

    private fun fillStickerBar() {
        val bar = stBar ?: return
        bar.removeAllViews()
        val sl = stSlots()
        for (i in 0 until 5) {
            val iv = ImageView(this)
            val bm = stThumb(sl[i], 3)
            if (bm != null) iv.setImageBitmap(bm)
            iv.setPadding(dp(3), dp(3), dp(3), dp(3))
            bar.addView(iv, LinearLayout.LayoutParams(dp(54), dp(54)).also { it.topMargin = dp(2); it.bottomMargin = dp(2) })
        }
        paintStickerBar()
    }

    private fun paintStickerBar() {
        val bar = stBar ?: return
        val sl = stSlots()
        for (i in 0 until bar.childCount) {
            val iv = bar.getChildAt(i)
            val g = GradientDrawable()
            g.cornerRadius = dp(16).toFloat()
            g.setColor(Color.parseColor(if (i == stHover) "#F5DFC9" else if (sl[i].isNotEmpty()) "#FFF6EC" else "#F4EAE2"))
            if (i == stHover) g.setStroke(dp(2), orange)
            iv.background = g
            iv.scaleX = if (i == stHover) 1.18f else 1f
            iv.scaleY = if (i == stHover) 1.18f else 1f
        }
    }

    /** Nhãn dán hiện giữa màn hình trong N giây rồi mờ dần, giống gửi emoji trong game. */
    private fun showEmote(f: String) {
        val layer = stLayer ?: return
        val bm = stThumb(f, 1) ?: return
        stEmote?.let { layer.removeView(it) }
        val iv = ImageView(this)
        iv.setImageBitmap(bm)
        iv.scaleX = 0.2f
        iv.scaleY = 0.2f
        iv.alpha = 0f
        layer.addView(iv, FrameLayout.LayoutParams(dp(170), dp(170), Gravity.CENTER))
        stEmote = iv
        iv.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(220).setInterpolator(android.view.animation.OvershootInterpolator(2f)).start()
        stFab?.bringToFront()
        stBar?.bringToFront()
        stHandler.postDelayed({
            iv.animate().alpha(0f).scaleX(0.7f).scaleY(0.7f).setDuration(350).withEndAction {
                layer.removeView(iv)
                if (stEmote === iv) stEmote = null
            }.start()
        }, stSecs() * 1000L)
    }

    /* ----- Nhãn dán ----- */
    private fun renderSticker(): android.graphics.Bitmap {
        val sz = 512
        val bmp = android.graphics.Bitmap.createBitmap(sz, sz, android.graphics.Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val pad = 22f
        val outer = android.graphics.RectF(pad, pad, sz - pad, sz - pad)
        val inner = android.graphics.RectF(pad + 14, pad + 14, sz - pad - 14, sz - pad - 14)
        fun shapePath(r: android.graphics.RectF, rad: Float): android.graphics.Path {
            val pa = android.graphics.Path()
            if (stShape == 0) pa.addOval(r, android.graphics.Path.Direction.CW) else pa.addRoundRect(r, rad, rad, android.graphics.Path.Direction.CW)
            return pa
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE
        p.setShadowLayer(10f, 0f, 4f, 0x55000000)
        cv.drawPath(shapePath(outer, 90f), p)
        p.clearShadowLayer()
        cv.save()
        cv.clipPath(shapePath(inner, 76f))
        val ph = stPhoto
        if (ph != null) {
            val k = Math.max(inner.width() / ph.width, inner.height() / ph.height)
            val w = ph.width * k
            val h = ph.height * k
            cv.drawBitmap(ph, null, android.graphics.RectF(inner.centerX() - w / 2, inner.centerY() - h / 2, inner.centerX() + w / 2, inner.centerY() + h / 2), Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            cv.drawColor(stBg)
        }
        val text = stText.trim()
        if (text.isNotEmpty()) {
            val lines = text.split("\n").take(3)
            val tp = Paint(Paint.ANTI_ALIAS_FLAG)
            tp.typeface = Typeface.DEFAULT_BOLD
            tp.textAlign = Paint.Align.CENTER
            val isEmoji = ph == null && lines.size == 1 && text.codePointCount(0, text.length) <= 3
            var size = if (isEmoji) 260f else 120f
            val maxW = inner.width() - 40f
            for (l in lines) {
                tp.textSize = size
                while (tp.measureText(l) > maxW && size > 20f) {
                    size -= 4f
                    tp.textSize = size
                }
            }
            tp.textSize = size
            val lh = size * 1.15f
            val startY = if (ph != null) inner.bottom - 28f - lh * (lines.size - 1) else inner.centerY() - lh * lines.size / 2 + lh * 0.82f
            for ((i, l) in lines.withIndex()) {
                val y = startY + i * lh
                if (ph != null || !isEmoji) {
                    val sp = Paint(tp)
                    sp.style = Paint.Style.STROKE
                    sp.strokeWidth = size * 0.14f
                    sp.color = if (ph != null) Color.BLACK else Color.parseColor("#44000000")
                    cv.drawText(l, inner.centerX(), y, sp)
                }
                tp.color = Color.WHITE
                cv.drawText(l, inner.centerX(), y, tp)
            }
        }
        cv.restore()
        return bmp
    }

    private fun stickerFiles(): List<java.io.File> {
        val dir = java.io.File(filesDir, "stickers")
        return (dir.listFiles()?.filter { it.name.endsWith(".png") } ?: emptyList()).sortedByDescending { it.name }
    }

    private fun buildStickers() {
        val ll = lStick
        ll.removeAllViews()
        val ttl = tv("Nhãn dán", 22f, true)
        ttl.setPadding(0, dp(8), 0, 0)
        ll.addView(ttl)
        val sub = tv("Tạo nhãn dán từ chữ, emoji hoặc ảnh của bạn", 13f, false, mut)
        sub.setPadding(0, 0, 0, dp(10))
        ll.addView(sub)

        val hb = card()
        hb.addView(tv("Thanh 5 nhãn dán", 16f, true))
        hb.addView(tv("Gắn nhãn dán vào 5 ô. Trong app, GIỮ nút ✿ ở góc phải dưới, lướt ngón tay lên chọn một ô rồi nhả tay: nhãn dán hiện giữa màn hình vài giây như gửi emoji trong game.", 12f, false, mut))
        val hr = LinearLayout(this)
        hr.setPadding(0, dp(10), 0, dp(4))
        val sl = stSlots()
        for (i in 0 until 5) {
            val iv = ImageView(this)
            val bm = stThumb(sl[i], 3)
            if (bm != null) iv.setImageBitmap(bm)
            iv.setPadding(dp(3), dp(3), dp(3), dp(3))
            val g = GradientDrawable()
            g.cornerRadius = dp(14).toFloat()
            g.setColor(Color.parseColor(if (bm != null) "#FFF6EC" else "#F4EAE2"))
            g.setStroke(dp(1), line)
            iv.background = g
            iv.setOnClickListener {
                if (bm != null) AlertDialog.Builder(this).setMessage("Bỏ nhãn dán khỏi ô ${i + 1}?")
                    .setPositiveButton("Bỏ") { _, _ -> stSetSlot(i, ""); buildStickers() }
                    .setNegativeButton("Giữ", null).show()
                else Toast.makeText(this, "Chạm một nhãn dán ở bộ sưu tập bên dưới rồi chọn Gắn vào ô ${i + 1}.", Toast.LENGTH_LONG).show()
            }
            hr.addView(iv, LinearLayout.LayoutParams(0, dp(58), 1f).also { it.rightMargin = dp(6) })
        }
        hb.addView(hr)
        val secs = stSecs()
        hb.addView(btn("Thời gian hiện nhãn dán: $secs giây") {
            askSec("Nhãn dán hiện bao nhiêu giây", secs, 1, 30) { Store.p(this).edit().putInt("st_secs", it).apply(); buildStickers() }
        })
        val glob = Store.p(this).getBoolean("st_global", true)
        hb.addView(btn(if (glob) "Nút nổi ở mọi app: BẬT (chạm để tắt)" else "Nút nổi ở mọi app: TẮT (chạm để bật)") {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Cần cấp quyền hiển thị trên app khác trước.", Toast.LENGTH_LONG).show()
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                Store.p(this).edit().putBoolean("st_global", !glob).apply()
                MonitorService.start(this)
                buildStickers()
            }
        })
        val wg = Store.p(this).getBoolean("wx_global", false)
        hb.addView(btn(if (wg) "Hiệu ứng thời tiết ở mọi app: BẬT (chạm để tắt)" else "Hiệu ứng thời tiết ở mọi app: TẮT (chạm để bật)") {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Cần cấp quyền hiển thị trên app khác trước.", Toast.LENGTH_LONG).show()
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                Store.p(this).edit().putBoolean("wx_global", !wg).apply()
                MonitorService.start(this)
                buildStickers()
            }
        })
        val wsec = Store.p(this).getInt("wx_secs", 3)
        hb.addView(btn("Hiệu ứng hiện bao nhiêu giây: $wsec giây") {
            askSec("Hiệu ứng thời tiết hiện bao nhiêu giây", wsec, 1, 30) { Store.p(this).edit().putInt("wx_secs", it).apply(); buildStickers() }
        })
        hb.addView(tv("Hiệu ứng chỉ hiện vài giây mỗi khi một nhãn dán hiện ra, rồi tự tắt. Kiểu (mưa, tuyết, nắng…) chọn trong Cài đặt → Hiệu ứng thời tiết. Chạm vẫn xuyên qua được.", 12f, false, mut))
        val stOv = Settings.canDrawOverlays(this)
        val stSvc = MonitorService.inst != null
        val stOn = MonitorService.inst?.stickerShown() == true
        val stMsg = when {
            !glob -> "Trạng thái: đang tắt."
            !stOv -> "Trạng thái: thiếu quyền \"Hiển thị trên các ứng dụng khác\". Chạm nút ở trên để cấp."
            !stSvc -> "Trạng thái: dịch vụ theo dõi chưa chạy (có thể bị hệ thống tắt vì thiếu RAM). Chạm \"Hiện lại nút ✿\"."
            stOn -> "Trạng thái: nút đang hiện trên màn hình."
            else -> "Trạng thái: chưa thấy nút. Chạm \"Hiện lại nút ✿\"."
        }
        hb.addView(tv(stMsg, 12f, true, if (stOn) deep else Color.parseColor("#B91C1C")))
        hb.addView(btn("Hiện lại nút ✿ (đặt lại vị trí)") {
            Store.p(this).edit().putBoolean("st_global", true).remove("st_x").remove("st_y").apply()
            MonitorService.inst?.stickerReset()
            MonitorService.start(this)
            h.postDelayed({ buildStickers() }, 1500)
        })
        hb.addView(tv("Nút ✿ nổi trên mọi app. Kéo nhanh để đổi chỗ; giữ yên rồi lướt lên để chọn. Nút nổi cần dịch vụ theo dõi đang chạy.", 12f, false, mut))
        hb.addView(btn("Cỡ nút ✿: ${Store.p(this).getInt("st_fab", 46)}") {
            askSec("Cỡ nút nhãn dán (30 đến 90)", Store.p(this).getInt("st_fab", 46), 30, 90) { Store.p(this).edit().putInt("st_fab", it).apply(); buildStickers() }
        })
        hb.addView(btn("Cỡ nhãn dán khi hiện: ${Store.p(this).getInt("st_big", 170)}") {
            askSec("Cỡ nhãn dán khi hiện (80 đến 320)", Store.p(this).getInt("st_big", 170), 80, 320) { Store.p(this).edit().putInt("st_big", it).apply(); buildStickers() }
        })
        hb.addView(tv("Muốn đổi chỗ nhãn dán: khi nó đang hiện ra, kéo thẳng nhãn dán tới chỗ mới, vị trí sẽ được nhớ. Chạm nhanh nút ✿ để hiện nhãn dán ngẫu nhiên, giữ rồi lướt lên để chọn 1 trong 5, giữ yên khoảng 1 giây rưỡi để mở thẳng Tau.", 12f, false, mut))
        hb.addView(btn("Thử ngay ô 1") {
            val f1 = stSlots()[0]
            if (f1.isEmpty()) Toast.makeText(this, "Ô 1 đang trống.", Toast.LENGTH_SHORT).show() else showEmote(f1)
        })
        ll.addView(hb)

        val c = card()
        c.addView(tv("Tạo nhãn dán", 16f, true))
        val preview = ImageView(this)
        preview.setImageBitmap(renderSticker())
        c.addView(preview, LinearLayout.LayoutParams(dp(180), dp(180)).also { it.gravity = Gravity.CENTER_HORIZONTAL; it.topMargin = dp(8) })
        val et = EditText(this)
        et.hint = "Chữ hoặc emoji (xuống dòng được)"
        et.setText(stText)
        et.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                stText = s?.toString() ?: ""
                preview.setImageBitmap(renderSticker())
            }
        })
        c.addView(et)
        val colors = arrayOf("#F26B1D", "#EF4444", "#EAB308", "#22C55E", "#0EA5E9", "#8B5CF6", "#EC4899", "#334155")
        val sw = LinearLayout(this)
        sw.setPadding(0, dp(8), 0, dp(4))
        for (hex in colors) {
            val v = View(this)
            val g = GradientDrawable()
            g.shape = GradientDrawable.OVAL
            g.setColor(Color.parseColor(hex))
            v.background = g
            v.setOnClickListener {
                stBg = Color.parseColor(hex)
                preview.setImageBitmap(renderSticker())
            }
            sw.addView(v, LinearLayout.LayoutParams(dp(30), dp(30)).also { it.rightMargin = dp(8) })
        }
        c.addView(sw)
        val row = LinearLayout(this)
        val shapeBtn = seg(if (stShape == 0) "Hình tròn" else "Bo góc", false) { }
        shapeBtn.setOnClickListener {
            stShape = 1 - stShape
            shapeBtn.text = if (stShape == 0) "Hình tròn" else "Bo góc"
            preview.setImageBitmap(renderSticker())
        }
        row.addView(shapeBtn, LinearLayout.LayoutParams(0, -2, 1f).also { it.rightMargin = dp(6) })
        row.addView(seg(if (stPhoto == null) "Chọn ảnh" else "Bỏ ảnh", false) {
            if (stPhoto != null) {
                stPhoto = null
                buildStickers()
            } else {
                try {
                    startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 21)
                } catch (e: Exception) {
                    Toast.makeText(this, "Không mở được thư viện ảnh.", Toast.LENGTH_SHORT).show()
                }
            }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        c.addView(row)
        c.addView(btn("Lưu vào bộ sưu tập") {
            try {
                val dir = java.io.File(filesDir, "stickers")
                dir.mkdirs()
                val f = java.io.File(dir, "s_" + System.currentTimeMillis() + ".png")
                java.io.FileOutputStream(f).use { renderSticker().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                Toast.makeText(this, "Đã lưu nhãn dán.", Toast.LENGTH_SHORT).show()
                buildStickers()
            } catch (e: Exception) {
                Toast.makeText(this, "Không lưu được: ${e.message}", Toast.LENGTH_LONG).show()
            }
        })
        ll.addView(c)

        val files = stickerFiles()
        val gc = card()
        gc.addView(tv("Bộ sưu tập (${files.size})", 16f, true))
        if (files.isEmpty()) {
            gc.addView(tv("Chưa có nhãn dán nào. Tạo cái đầu tiên ở trên.", 13f, false, mut))
        } else {
            var rowL: LinearLayout? = null
            for ((i, f) in files.withIndex()) {
                if (i % 3 == 0) {
                    rowL = LinearLayout(this)
                    gc.addView(rowL, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(8) })
                }
                val iv = ImageView(this)
                val o = android.graphics.BitmapFactory.Options()
                o.inSampleSize = 4
                iv.setImageBitmap(android.graphics.BitmapFactory.decodeFile(f.path, o))
                iv.setPadding(dp(4), dp(4), dp(4), dp(4))
                val bg = GradientDrawable()
                bg.cornerRadius = dp(12).toFloat()
                bg.setColor(Color.parseColor("#F4EAE2"))
                iv.background = bg
                iv.setOnClickListener {
                    AlertDialog.Builder(this).setItems(arrayOf("Gắn vào ô 1", "Gắn vào ô 2", "Gắn vào ô 3", "Gắn vào ô 4", "Gắn vào ô 5", "Chia sẻ", "Xoá")) { _, w ->
                        if (w in 0..4) {
                            stSetSlot(w, f.name)
                            buildStickers()
                        } else if (w == 5) {
                            val uri = Uri.parse("content://" + FileShare.AUTH + "/st/" + Uri.encode(f.name))
                            val it2 = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            startActivity(Intent.createChooser(it2, "Chia sẻ nhãn dán"))
                        } else {
                            f.delete()
                            buildStickers()
                        }
                    }.show()
                }
                rowL!!.addView(iv, LinearLayout.LayoutParams(0, dp(104), 1f).also { it.rightMargin = dp(6) })
            }
            val rem = files.size % 3
            if (rem != 0) for (k in 0 until 3 - rem) rowL!!.addView(View(this), LinearLayout.LayoutParams(0, dp(104), 1f))
        }
        ll.addView(gc)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 21 && resultCode == RESULT_OK && data?.data != null) {
            try {
                val u = data.data!!
                val o = android.graphics.BitmapFactory.Options()
                o.inJustDecodeBounds = true
                contentResolver.openInputStream(u)?.use { android.graphics.BitmapFactory.decodeStream(it, null, o) }
                var k = 1
                while (o.outWidth / k > 1200 || o.outHeight / k > 1200) k *= 2
                val o2 = android.graphics.BitmapFactory.Options()
                o2.inSampleSize = k
                stPhoto = contentResolver.openInputStream(u)?.use { android.graphics.BitmapFactory.decodeStream(it, null, o2) }
                if (tab == 14) buildStickers()
            } catch (e: Exception) {
                Toast.makeText(this, "Không đọc được ảnh.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun mailOwner() {
        try {
            startActivity(Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:$OWNER_EMAIL")))
        } catch (e: Exception) {
            Toast.makeText(this, OWNER_EMAIL, Toast.LENGTH_LONG).show()
        }
    }

    private var rootView: FrameLayout? = null
    private var gateView: View? = null

    private fun checkLicense() {
        val r = rootView ?: return
        val st = LicenseGate.status(this)
        if (st is LicenseGate.S.Ok) {
            gateView?.let { r.removeView(it) }
            gateView = null
            return
        }
        if (gateView != null) return
        val g = LinearLayout(this)
        g.orientation = LinearLayout.VERTICAL
        g.setBackgroundColor(cream)
        g.isClickable = true
        g.setPadding(dp(24), dp(60), dp(24), dp(24))
        g.addView(tv("Tau", 28f, true, deep))
        val why = when (st) {
            is LicenseGate.S.Revoked -> "Key này đã bị chủ sở hữu ($OWNER_NAME) thu hồi. Hãy liên hệ để nhận key mới."
            is LicenseGate.S.Expired -> "Key của bạn đã hết hạn. Hãy nhập key mới do chủ sở hữu ($OWNER_NAME) cấp."
            is LicenseGate.S.ClockBack -> "Đồng hồ máy bị chỉnh lùi. Hãy đặt lại ngày giờ đúng rồi mở lại app."
            is LicenseGate.S.Bad -> "Key đã lưu không hợp lệ. Hãy nhập lại."
            else -> "Nhập key do chủ sở hữu ($OWNER_NAME) cấp để dùng app. Thời hạn ghi trong key."
        }
        val m = tv(why, 14f, false)
        m.setPadding(0, dp(12), 0, dp(12))
        g.addView(m)
        val et = EditText(this)
        et.hint = "XXXXX-XXXXX-XXXXX-…"
        et.setSingleLine(false)
        et.minLines = 3
        et.gravity = Gravity.TOP
        et.setTextColor(ink)
        et.setBackgroundColor(Color.WHITE)
        et.setPadding(dp(10), dp(10), dp(10), dp(10))
        g.addView(et, LinearLayout.LayoutParams(-1, -2))
        val err = tv("", 13f, false, Color.RED)
        err.setPadding(0, dp(8), 0, dp(8))
        g.addView(err)
        g.addView(btn("Kích hoạt") {
            when (val x = LicenseGate.activate(this, et.text.toString())) {
                is LicenseGate.S.Ok -> {
                    Toast.makeText(this, (if (x.daysLeft > 36500) "Đã kích hoạt vĩnh viễn" else "Đã kích hoạt, còn ${x.daysLeft} ngày"), Toast.LENGTH_LONG).show()
                    checkLicense()
                    buildSettings()
                }
                is LicenseGate.S.Revoked -> err.text = "Key này đã bị thu hồi."
                is LicenseGate.S.Expired -> err.text = "Key này đã hết hạn."
                is LicenseGate.S.ClockBack -> err.text = "Đồng hồ máy bị chỉnh lùi."
                else -> err.text = "Key không đúng. Kiểm tra lại từng ký tự."
            }
        })
        val gm = tv("✉ Liên hệ xin key: $OWNER_EMAIL", 14f, true, deep)
        gm.setPadding(0, dp(12), 0, dp(8))
        gm.setOnClickListener { mailOwner() }
        g.addView(gm)
        g.addView(tv("Key do chủ sở hữu cấp. Tau kiểm tra key ngay trên máy, không gửi dữ liệu nào đi.", 12f, false, mut))
        r.addView(g, FrameLayout.LayoutParams(-1, -1))
        gateView = g
    }

    override fun onResume() {
        super.onResume()
        checkLicense()
        // Việc đặt lại báo thức không cần cho khung hình đầu tiên, làm ở luồng phụ
        Thread {
            try {
                Nag.schedule(applicationContext)
                Notifs.restore(applicationContext)
                EntTimer.restore(applicationContext)
                if (!Store.p(applicationContext).getBoolean("notes_removed", false)) { Reminders.sync(applicationContext, "[]"); Store.p(applicationContext).edit().putBoolean("notes_removed", true).apply() }
            } catch (_: Throwable) {}
        }.start()
        if (apps.isEmpty() || System.currentTimeMillis() - appsAt > 60000L) loadApps()
        refresh()
        if (tab == 9) buildSettings()
        h.post(tick)
        if (MonitorService.inst == null) MonitorService.start(this)
        if (needNotifPerm()) askNotif()
        Thread {
            RemoteConfig.refresh(applicationContext)
            runOnUiThread { checkLicense() }
            val had = Updater.available(applicationContext)
            Updater.check(applicationContext, false)
            if (!had && Updater.available(applicationContext)) runOnUiThread { if (tab == 0 || tab == 1 || tab == 9 || tab == 10) refresh() }
        }.start()
    }

    private fun monitorOn(): Boolean =
        MonitorService.inst != null && System.currentTimeMillis() - Store.p(this).getLong("mon_beat", 0L) < 6000L

    private fun openFirst(list: List<Intent>) {
        for (i in list) {
            try {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(i)
                return
            } catch (e: Exception) {
            }
        }
        try {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        } catch (e: Exception) {
        }
    }

    override fun onPause() {
        super.onPause()
        h.removeCallbacks(tick)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if ((tab == 3 || tab == 7) && web.canGoBack()) web.goBack() else if (ovl(tab)) showTab(prevTab) else if (parentOf(tab) >= 0) showTab(parentOf(tab)) else if (tab != 10) showTab(10) else super.onBackPressed()
    }

    private fun ovl(i: Int) = i == 8 || i == 9 || i == 15
    private fun grpOf(i: Int) = when (i) { 10, 0, 2 -> 0; 1 -> 1; else -> 2 }
    private val idleRelease = Runnable { releaseIdleWebs() }
    private fun openGames(t: String) {
        gameInitTab = t
        try { _gameWeb?.evaluateJavascript("window.tauSetTab&&tauSetTab('" + t + "')", null) } catch (_: Throwable) {}
        showTab(4)
    }

    private fun parentOf(i: Int): Int = when (i) { 0, 2 -> 10; 3 -> life3Parent; 4 -> 11; 5 -> 11; 6, 7 -> 12; 12, 13, 14 -> 11; else -> -1 }

    private fun showTab(i: Int) {
        val feat = when (i) { 3 -> "notes"; 4 -> "games"; 5 -> "health"; 6 -> "science"; 7 -> "english"; 8 -> "files"; else -> "" }
        if (feat.isNotEmpty() && RemoteConfig.isOff(this, feat)) {
            Toast.makeText(this, RemoteConfig.offMessage(this), Toast.LENGTH_LONG).show()
            if (tab == i) showTab(10)
            return
        }
        if (i != 4 && chrome.isNotEmpty() && chrome[0].visibility == View.GONE) { GameBridge().fullscreen(false); _gameWeb?.evaluateJavascript("window.exitFs&&exitFs()", null) }
        if (ovl(i) && !ovl(tab)) prevTab = tab
        tab = i
        val g = if (ovl(i)) grpOf(prevTab) else grpOf(i)
        sSet.visibility = if (i == 9) View.VISIBLE else View.GONE
        sProf.visibility = if (i == 15) View.VISIBLE else View.GONE
        sHome.visibility = if (i == 10) View.VISIBLE else View.GONE
        applyFx()
        sMenu.visibility = if (i == 11 || i == 12 || i == 13) View.VISIBLE else View.GONE
        sStick.visibility = if (i == 14) View.VISIBLE else View.GONE
        sTime.visibility = if (i == 0) View.VISIBLE else View.GONE
        sFocus.visibility = if (i == 1) View.VISIBLE else View.GONE
        sHealth.visibility = if (i == 2) View.VISIBLE else View.GONE
        sDown.visibility = if (i == 8) View.VISIBLE else View.GONE
        if (i == 3 || i == 7) { webMode = if (i == 7) "eng" else "life"; web.visibility = View.VISIBLE } else _web?.visibility = View.GONE
        applyWebMode()
        // Trang ẩn thì dừng WebView (animation, timer, render); lâu không dùng thì huỷ hẳn
        if (i == 4) { gameWeb.visibility = View.VISIBLE; gameWeb.onResume() } else { _gameWeb?.visibility = View.GONE; _gameWeb?.onPause() }
        if (i == 6) { sciWeb.visibility = View.VISIBLE; sciWeb.onResume() } else { _sciWeb?.visibility = View.GONE; _sciWeb?.onPause() }
        if (i == 5) wellWeb.visibility = View.VISIBLE else _wellWeb?.visibility = View.GONE
        h.removeCallbacks(idleRelease)
        h.postDelayed(idleRelease, 60000L)
        if (i == 5) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        subRow.removeAllViews()
        val back = if (ovl(i)) prevTab else parentOf(i)
        if (back >= 0) {
            subRow.visibility = View.VISIBLE
            subRow.addView(seg("‹ Quay lại", false) { showTab(back) }, LinearLayout.LayoutParams(-2, -2))
        } else subRow.visibility = View.GONE
        for (k in 0 until 3) {
            val on = k == g && !ovl(i)
            navItems[k].setTextColor(if (on) deep else mut)
            navItems[k].typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            navItems[k].background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(if (on) Color.parseColor("#F5DFC9") else Color.TRANSPARENT)
            }
        }
        stFab?.visibility = View.GONE
        if (i == 4 || i == 14 || i == 9 || i == 15) stBar?.visibility = View.GONE
        refresh()
    }


    /* ---------- Tải xuống ---------- */
    private fun hasFiles(): Boolean =
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    private fun sz(b: Long): String = when {
        b >= 1L shl 30 -> String.format("%.1f GB", b / 1073741824.0)
        b >= 1L shl 20 -> String.format("%.1f MB", b / 1048576.0)
        b >= 1L shl 10 -> String.format("%.0f KB", b / 1024.0)
        else -> "$b B"
    }

    private fun typeOf(f: java.io.File): Int = when (f.extension.lowercase()) {
        "jpg", "jpeg", "png", "gif", "webp", "heic", "bmp" -> 1
        "mp4", "mkv", "mov", "avi", "webm", "3gp" -> 2
        "mp3", "m4a", "wav", "ogg", "flac", "aac" -> 3
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "epub" -> 4
        "apk" -> 5
        else -> 6
    }

    private fun meter(c: LinearLayout, label: String, value: String, pct: Int) {
        c.addView(tv("$label: $value", 14f, false, ink).also { it.setPadding(0, dp(8), 0, dp(4)) })
        val pb = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        pb.max = 100
        pb.progress = pct.coerceIn(0, 100)
        pb.progressTintList = ColorStateList.valueOf(if (pct >= 85) Color.parseColor("#DC2626") else orange)
        c.addView(pb, LinearLayout.LayoutParams(-1, dp(10)))
    }

    private fun deviceCard(ll: LinearLayout) {
        val d = try { JSONObject(Bridge2().deviceJson()) } catch (e: Exception) { return }
        val gb = 1073741824.0
        val st = d.getLong("st")
        val used = st - d.getLong("sf")
        val sp = (used * 100 / st).toInt()
        val rt = d.getLong("rt")
        val rp = ((rt - d.getLong("ra")) * 100 / rt).toInt()
        val bp = d.getInt("bp")
        val ch = d.getBoolean("ch")
        val bt = d.getDouble("bt")
        val c = card()
        c.addView(tv("Tình trạng máy", 16f, true))
        meter(c, "Pin", "$bp% · " + (if (ch) "đang sạc" else "không sạc") + " · ${String.format("%.1f", bt)}°C · ${d.getString("bh")}", bp)
        meter(c, "Bộ nhớ", String.format("%.1f / %.0f GB (%d%%)", used / gb, st / gb, sp), sp)
        meter(c, "RAM đang dùng", "$rp%", rp)
        c.addView(tv("${d.getInt("ac")} app đã cài", 12f, false, mut).also { it.setPadding(0, dp(8), 0, dp(4)) })
        val tips = ArrayList<String>()
        if (ch && bp >= 90) tips.add("Pin đã $bp%, hãy rút sạc. Giữ pin trong khoảng 20 đến 80% giúp pin bền hơn.")
        if (!ch && bp <= 20) tips.add("Pin còn $bp%, nên sạc sớm.")
        if (bt >= 40) tips.add("Máy đang nóng ${bt.toInt()}°C. Ngừng sạc hoặc chơi game, bỏ ốp ra, tránh nắng.")
        if (sp >= 85) tips.add("Bộ nhớ đã đầy $sp%. Xoá video, ảnh trùng, tệp tải về và app ít dùng bên dưới.")
        else if (sp >= 70) tips.add("Bộ nhớ dùng $sp%. Nên dọn bớt trước khi đầy.")
        if (rp >= 85) tips.add("RAM đang bị dùng nhiều. Khởi động lại máy sẽ giúp mượt hơn.")
        val un = d.optJSONArray("un")
        if (un != null && un.length() > 0) {
            val l = ArrayList<String>()
            for (i in 0 until un.length()) l.add(un.getString(i))
            tips.add("App chưa thấy bạn mở gần đây: ${l.joinToString(", ")}. Nếu không cần, hãy gỡ cho nhẹ máy.")
        }
        if (tips.isEmpty()) tips.add("Máy đang ở trạng thái tốt, chưa cần làm gì thêm.")
        for (t in tips) c.addView(tv("• $t", 13f, false, ink).also { it.setPadding(0, dp(6), 0, 0) })
        val row = LinearLayout(this)
        row.setPadding(0, dp(10), 0, 0)
        row.addView(btn("Bộ nhớ") { Bridge2().openSetting("storage") }, LinearLayout.LayoutParams(0, -2, 1f).also { it.rightMargin = dp(6) })
        row.addView(btn("Pin") { Bridge2().openSetting("battery") }, LinearLayout.LayoutParams(0, -2, 1f).also { it.rightMargin = dp(6) })
        row.addView(btn("App") { Bridge2().openSetting("apps") }, LinearLayout.LayoutParams(0, -2, 1f))
        c.addView(row)
        val sw = Switch(this)
        sw.text = "Nhắc bảo vệ pin (sạc 80%, máy nóng)"
        sw.textSize = 13f
        sw.isChecked = Store.p(this).getBoolean("charge_alert", true)
        sw.setOnCheckedChangeListener { _, v -> Store.p(this).edit().putBoolean("charge_alert", v).apply() }
        c.addView(sw)
        ll.addView(c)
    }

    private fun buildDown() {
        val ll = lDown
        ll.removeAllViews()
        ll.addView(tv("Tệp & máy", 22f, true).also { it.setPadding(0, dp(8), 0, dp(10)) })
        deviceCard(ll)
        ll.addView(tv("Tải xuống", 18f, true).also { it.setPadding(0, dp(14), 0, dp(8)) })
        if (!hasFiles()) {
            val c = card()
            c.addView(tv("Cần quyền truy cập tệp", 16f, true))
            c.addView(tv("Để xem, tìm và dọn các tệp trong thư mục Tải xuống, Tau cần quyền \"Truy cập tất cả tệp\". Tau chỉ đọc thư mục Tải xuống và chỉ xoá khi bạn bấm xác nhận.", 13f, false, mut).also { it.setPadding(0, dp(6), 0, dp(10)) })
            c.addView(btn("Cấp quyền") {
                try {
                    if (Build.VERSION.SDK_INT >= 30) {
                        startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
                    } else {
                        requestPermissions(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE), 77)
                    }
                } catch (e: Exception) {
                    startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
            })
            ll.addView(c)
            return
        }
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val all = (dir.listFiles() ?: emptyArray()).filter { it.isFile && !it.name.startsWith(".") }
        val top = card()
        val total = all.sumOf { it.length() }
        top.addView(tv("${all.size} tệp · ${sz(total)}", 15f, true))
        val free = StatFs(dir.absolutePath).availableBytes
        top.addView(tv("Bộ nhớ còn trống ${sz(free)}", 12f, false, mut))
        val q = EditText(this)
        q.hint = "Tìm theo tên tệp"
        q.setText(dlQuery)
        q.setSingleLine()
        top.addView(q)
        val typeRow = LinearLayout(this)
        val sortRow = LinearLayout(this)
        val listBox = LinearLayout(this)
        listBox.orientation = LinearLayout.VERTICAL
        fun refill() {
            typeRow.removeAllViews()
            sortRow.removeAllViews()
            listBox.removeAllViews()
            val tn = arrayOf("Tất cả", "Ảnh", "Video", "Nhạc", "Tài liệu", "APK", "Khác")
            for (k in tn.indices) {
                val b = seg(tn[k], k == dlType) { dlType = k; refill() }
                typeRow.addView(b, LinearLayout.LayoutParams(-2, -2).also { it.rightMargin = dp(6) })
            }
            val sn = arrayOf("Mới nhất", "Nặng nhất", "Tên A-Z")
            for (k in sn.indices) {
                val b = seg(sn[k], k == dlSort) { dlSort = k; refill() }
                sortRow.addView(b, LinearLayout.LayoutParams(0, -2, 1f).also { it.rightMargin = dp(6) })
            }
            var l = all.filter { (dlType == 0 || typeOf(it) == dlType) && (dlQuery.isBlank() || it.name.contains(dlQuery, true)) }
            l = when (dlSort) {
                1 -> l.sortedByDescending { it.length() }
                2 -> l.sortedBy { it.name.lowercase() }
                else -> l.sortedByDescending { it.lastModified() }
            }
            if (l.isEmpty()) listBox.addView(tv("Không có tệp phù hợp.", 13f, false, mut).also { it.setPadding(0, dp(12), 0, 0) })
            for (f in l.take(150)) {
                val c = card()
                c.addView(tv(f.name, 14f, true))
                val old = (System.currentTimeMillis() - f.lastModified()) / 86400000L
                c.addView(tv("${sz(f.length())} · ${java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date(f.lastModified()))}" + (if (old >= 30) " · $old ngày trước" else ""), 12f, false, mut))
                val row = LinearLayout(this)
                row.setPadding(0, dp(8), 0, 0)
                row.addView(btn("Mở") { openDl(f, false) }, LinearLayout.LayoutParams(0, -2, 1f).also { it.rightMargin = dp(6) })
                row.addView(btn("Chia sẻ") { openDl(f, true) }, LinearLayout.LayoutParams(0, -2, 1f).also { it.rightMargin = dp(6) })
                row.addView(btn("Xoá") {
                    AlertDialog.Builder(this).setTitle("Xoá tệp?").setMessage("${f.name} (${sz(f.length())}) sẽ bị xoá khỏi máy và không khôi phục được.")
                        .setPositiveButton("Xoá") { _, _ ->
                            val ok = f.delete()
                            Toast.makeText(this, if (ok) "Đã xoá" else "Không xoá được", Toast.LENGTH_SHORT).show()
                            buildDown()
                        }.setNegativeButton("Giữ lại", null).show()
                }, LinearLayout.LayoutParams(0, -2, 1f))
                c.addView(row)
                listBox.addView(c)
            }
            if (l.size > 150) listBox.addView(tv("Chỉ hiện 150 tệp đầu, hãy dùng ô tìm kiếm để thu hẹp.", 12f, false, mut))
        }
        q.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) { dlQuery = s?.toString() ?: ""; refill() }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        val hs = HorizontalScrollView(this)
        hs.addView(typeRow)
        hs.isHorizontalScrollBarEnabled = false
        top.addView(hs, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(8) })
        top.addView(sortRow, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(8) })
        ll.addView(top)
        ll.addView(listBox)
        refill()
    }

    private fun openDl(f: java.io.File, share: Boolean) {
        try {
            val uri = FileShare.uriFor(f)
            val i = if (share) Intent(Intent.ACTION_SEND).setType(FileShare.mime(f)).putExtra(Intent.EXTRA_STREAM, uri)
            else Intent(Intent.ACTION_VIEW).setDataAndType(uri, FileShare.mime(f))
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(if (share) Intent.createChooser(i, "Chia sẻ").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) else i)
        } catch (e: Exception) {
            Toast.makeText(this, "Không có app nào mở được tệp này", Toast.LENGTH_LONG).show()
        }
    }

    private fun refresh() {
        when (tab) {
            0 -> buildTime()
            10 -> buildHome()
            11, 12, 13 -> buildMenu()
            14 -> buildStickers()
            15 -> buildProfile()
            1 -> buildFocus()
            2 -> buildHealth()
            8 -> buildDown()
            9 -> buildSettings()
        }
    }

    private var appsAt = 0L
    private var loadingApps = false

    /** Quét danh sách app ở luồng phụ để màn hình đầu hiện ra ngay, xong thì vẽ lại trang đang mở. */
    private fun loadApps() {
        if (loadingApps) return
        loadingApps = true
        appsAt = System.currentTimeMillis()
        Thread {
            val pm = packageManager
            val list = ArrayList<AppInfo>()
            try {
                val home = pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName
                val seen = HashSet<String>()
                for (ri in pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
                    val p = ri.activityInfo.packageName
                    if (p == packageName || p == home || !seen.add(p)) continue
                    list.add(AppInfo(p, ri.loadLabel(pm).toString()) { ri.loadIcon(pm) })
                }
            } catch (_: Throwable) {}
            val sorted = list.sortedBy { it.label.lowercase() }
            runOnUiThread {
                loadingApps = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                apps = sorted
                appMap = sorted.associateBy { it.pkg }
                Store.dbg(this, "Khởi động: quét ${sorted.size} app xong sau ${System.currentTimeMillis() - appsAt}ms")
                try { refresh() } catch (_: Throwable) {}
            }
        }.start()
    }

    private fun needNotifPerm(): Boolean =
        Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    private fun askNotif() {
        if (needNotifPerm()) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
    }

    private fun appRow(a: AppInfo, extra: String, check: Boolean): View {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        r.gravity = Gravity.CENTER_VERTICAL
        r.setPadding(0, dp(6), 0, dp(6))
        val ic = ImageView(this)
        ic.setImageDrawable(a.icon)
        r.addView(ic, LinearLayout.LayoutParams(dp(36), dp(36)))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(10), 0, dp(6), 0)
        col.addView(tv(a.label, 15f, true))
        val parts = ArrayList<String>()
        if (extra.isNotEmpty()) parts.add(extra)
        val lim = Store.limitMin(this, a.pkg)
        if (lim > 0) parts.add("giới hạn ${lim}p")
        if (Ent.isEnt(this, a.pkg)) parts.add("giải trí")
        col.addView(tv(parts.joinToString(" · "), 12f, false, mut))
        r.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        // Giới hạn thời gian đi kèm ngay trên từng app, bấm là đặt
        val chip = tv(if (lim > 0) "⏱ ${lim}p" else "⏱ +", 13f, true, if (lim > 0) deep else mut)
        chip.setPadding(dp(10), dp(6), dp(10), dp(6))
        val cg = GradientDrawable()
        cg.setColor(if (lim > 0) Color.parseColor("#FFEDD5") else Color.parseColor("#F3EEE9"))
        cg.cornerRadius = dp(14).toFloat()
        chip.background = cg
        chip.setOnClickListener { edit(a) }
        r.addView(chip)
        if (check) {
            val cb = CheckBox(this)
            cb.isChecked = Store.focusApps(this).contains(a.pkg)
            cb.setOnCheckedChangeListener { _, v -> Store.setFocusApp(this, a.pkg, v) }
            r.addView(cb)
        }
        col.setOnClickListener { edit(a) }
        ic.setOnClickListener { edit(a) }
        return r
    }

    private fun edit(a: AppInfo) {
        val sv = ScrollView(this)
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(20), dp(8), dp(20), dp(8))
        sv.addView(box)
        val et = EditText(this)
        et.inputType = InputType.TYPE_CLASS_NUMBER
        et.hint = "Giới hạn mỗi ngày (phút), để trống = không giới hạn"
        val cur = Store.limitMin(this, a.pkg)
        if (cur > 0) et.setText(cur.toString())
        val cb = CheckBox(this)
        cb.text = "Chặn khi tập trung"
        cb.isChecked = Store.focusApps(this).contains(a.pkg)
        box.addView(et)
        box.addView(cb)

        box.addView(tv("Nhóm app", 13f, true))
        val cats = arrayOf("Mặc định (tự nhận diện)", "Giải trí", "Học tập", "Công việc", "Nhóm riêng")
        val keys = arrayOf("", "ent", "study", "work", "custom")
        val cc = Store.cat(this, a.pkg)
        val sp = Spinner(this)
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, cats)
        sp.setSelection(if (cc == "") 0 else if (cc == "ent") 1 else if (cc == "study") 2 else if (cc == "work") 3 else 4)
        box.addView(sp)
        val cn = EditText(this)
        cn.hint = "Tên nhóm riêng (nếu chọn Nhóm riêng)"
        if (cc.startsWith("custom:")) cn.setText(cc.substring(7))
        box.addView(cn)

        val w0 = Store.win(this, a.pkg)
        var ws = w0?.get(0) ?: -1
        var we = w0?.get(1) ?: -1
        fun wtxt(): String = if (ws < 0) "Khung giờ bị chặn: chưa đặt" else "Khung giờ bị chặn: ${T.mm(ws)}–${T.mm(we)}"
        val wb = Button(this)
        wb.isAllCaps = false
        wb.text = wtxt()
        wb.setOnClickListener {
            TimePickerDialog(this, { _, hh, mm ->
                ws = hh * 60 + mm
                TimePickerDialog(this, { _, h2, m2 ->
                    we = h2 * 60 + m2
                    wb.text = wtxt()
                }, (hh + 1) % 24, mm, true).show()
            }, if (ws >= 0) ws / 60 else 22, if (ws >= 0) ws % 60 else 0, true).show()
        }
        box.addView(wb)
        val wc = Button(this)
        wc.isAllCaps = false
        wc.text = "Bỏ khung giờ"
        wc.setOnClickListener {
            ws = -1
            we = -1
            wb.text = wtxt()
        }
        box.addView(wc)
        box.addView(tv("Trong khung giờ này app bị chặn theo chu kỳ đếm ngược như bình thường.", 11f, false, mut))

        AlertDialog.Builder(this)
            .setTitle(a.label)
            .setView(sv)
            .setPositiveButton("Lưu") { _, _ ->
                Store.setLimit(this, a.pkg, et.text.toString().toIntOrNull() ?: 0)
                Store.setFocusApp(this, a.pkg, cb.isChecked)
                val k = keys[sp.selectedItemPosition]
                val nm = cn.text.toString().trim()
                Store.setCat(this, a.pkg, if (k == "custom") (if (nm.isEmpty()) "" else "custom:$nm") else k)
                Ent.invalidate()
                Store.setWin(this, a.pkg, ws, we)
                refresh()
            }
            .setNegativeButton("Huỷ", null)
            .show()
    }

    /* ---------- Tab 1: Thời gian ---------- */
    private fun buildTime() {
        val ll = lTime
        ll.removeAllViews()
        ll.addView(head("Thời gian sử dụng"))
        updateBanner(ll)
        if (!Usage.hasAccess(this)) {
            val c = card()
            c.addView(tv("Cần cấp quyền xem thời gian dùng app để thống kê."))
            c.addView(btn("Cấp quyền") { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) })
            ll.addView(c)
            return
        }
        val row = LinearLayout(this)
        val names = arrayOf("Hôm nay", "7 ngày", "30 ngày", if (timeMode == 3) T.dow(selDay) + " " + T.dom(selDay) else "Ngày khác")
        for (i in 0..3) {
            val b = seg(names[i], timeMode == i) {
                if (i == 3) pickDay() else {
                    timeMode = i
                    buildTime()
                }
            }
            val lp = LinearLayout.LayoutParams(0, -2, 1f)
            lp.rightMargin = dp(6)
            row.addView(b, lp)
        }
        ll.addView(row)

        val loading = card()
        loading.addView(tv("Đang tính toán...", 14f, false, mut))
        ll.addView(loading)

        gen++
        val g = gen
        val ok = appMap.keys.toSet()
        val mode = timeMode
        Thread {
            val now = System.currentTimeMillis()
            val t0 = T.dayStart(now)
            var sess: List<Session> = emptyList()
            var ent: Set<String> = emptySet()
            var dTot: Map<String, Long> = emptyMap()
            var dSl: Array<HashMap<String, Long>> = Array(48) { HashMap<String, Long>() }
            val ds = selDay
            try {
                Usage.syncDays(this, ok, 8)
                ent = Ent.set(this)
                if (mode == 0) sess = Usage.sessions(this, t0, now)
                if (mode == 3) {
                    dTot = Store.loadDay(this, T.key(ds))
                    dSl = Store.loadSlots(this, T.key(ds))
                    if (dTot.isEmpty()) {
                        val ss = Usage.sessions(this, ds, T.addDays(ds, 1))
                        dTot = Usage.totals(ss, ds, T.addDays(ds, 1), ok)
                        dSl = Usage.slots(ss, ds, ok)
                    }
                }
            } catch (e: Exception) {
                Store.setErr(this, e.toString())
            }
            val entF = ent
            val dTotF = dTot
            val dSlF = dSl
            runOnUiThread {
                if (g == gen && tab == 0) {
                    ll.removeView(loading)
                    when (mode) {
                        0 -> renderToday(ll, sess, ok, entF, t0, now)
                        3 -> renderDayView(ll, dTotF, dSlF, entF, ds, now, false)
                        else -> renderRange(ll, if (mode == 1) 7 else 30, t0, entF)
                    }
                }
            }
        }.start()
    }

    private fun renderToday(ll: LinearLayout, sess: List<Session>, ok: Set<String>, ent: Set<String>, t0: Long, now: Long) {
        renderDayView(ll, Usage.totals(sess, t0, now, ok), Usage.slots(sess, t0, ok), ent, t0, now, true)
    }

    /** Màn hình một ngày: hôm nay hoặc một ngày đã lưu trong 3 tuần. */
    private fun renderDayView(ll: LinearLayout, tot: Map<String, Long>, slots: Array<HashMap<String, Long>>, ent: Set<String>, t0: Long, now: Long, today: Boolean) {
        val sum = tot.values.sum()
        val c1 = card()
        c1.addView(tv(if (today) "Hôm nay" else "${T.dow(t0)} ${T.dom(t0)}/${T.month(t0)}", 13f, false, mut))
        c1.addView(tv(T.fmt(sum), 32f, true))
        val yt = Usage.dayTotal(this, T.addDays(t0, -1))
        if (yt > 0) c1.addView(tv("Hôm qua cả ngày: ${T.fmt(yt)}", 13f, false, mut))
        if (today) try {
            c1.addView(tv("Số lần bật màn hình: ${Usage.screenOns(this, t0, now)}", 13f, false, mut))
        } catch (e: Exception) {
        }
        if (today) {
            val bk = Store.blkDay(this, T.key(t0)).values.sum()
            if (bk > 0) c1.addView(tv("Số lần bị chặn hôm nay: $bk", 13f, false, mut))
        }
        val goal = Store.goalMin(this)
        if (goal > 0 && today) {
            var streak = 0
            for (i in 1..60) {
                val tt = Usage.dayTotal(this, T.addDays(t0, -i))
                if (tt <= 0L || tt > goal * 60000L) break
                streak++
            }
            val under = sum <= goal * 60000L
            c1.addView(
                tv(
                    "Mục tiêu $goal phút: " + (if (under) "còn ${T.fmt(goal * 60000L - sum)}" else "đã vượt ${T.fmt(sum - goal * 60000L)}") +
                        (if (streak > 0) " · chuỗi $streak ngày đạt" else ""),
                    13f, false, if (under) Color.parseColor("#15803D") else Color.RED
                )
            )
        }
        ll.addView(c1)

        catCard(ll, tot)
        entCard(ll, tot, ent, 1, if (today) Store.loadDay(this, T.key(T.addDays(t0, -1))) else null, if (today) 1 else 0)

        val cur = if (today) ((now - t0) / 1800000L).toInt() else -1
        adviceCard(ll, sum, tot, ent, slots, 1, if (today) Usage.dayTotal(this, T.addDays(t0, -1)) else 0L)

        val hc = card()
        hc.addView(tv("Theo khung 30 phút (phút)", 14f, true))
        val ch = BarChart(this)
        ch.vals = DoubleArray(48) { slots[it].values.sum() / 60000.0 }
        ch.labels = Array(48) { if (it % 12 == 0) "${it / 2}h" else "" }
        ch.hi = cur
        hc.addView(ch)
        ll.addView(hc)

        val sc = card()
        sc.addView(tv("Từng khung giờ (chạm để xem app nào, bao lâu)", 14f, true))
        var shown = 0
        for (i in 47 downTo 0) {
            val m = slots[i]
            if (m.values.sum() < 30000L) continue
            sc.addView(slotRow(i, m))
            shown++
        }
        if (shown == 0) sc.addView(tv("Chưa có khung giờ nào đủ dữ liệu.", 13f, false, mut))
        ll.addView(sc)

        val ac = card()
        ac.addView(tv("Theo app (chạm để đặt giới hạn)", 14f, true))
        val top = tot.entries.sortedByDescending { it.value }.take(25)
        if (top.isEmpty()) ac.addView(tv(if (today) "Chưa có số liệu hôm nay." else "Chưa có số liệu ngày này. Tau chỉ lưu 3 tuần gần nhất và chỉ từ lúc bạn cài.", 13f, false, mut))
        for (e in top) {
            val a = appMap[e.key] ?: continue
            ac.addView(appRow(a, T.fmt(e.value), false))
        }
        ll.addView(ac)
    }

    /** Tổng thời gian theo nhóm app (giải trí, học tập, công việc, nhóm riêng). */
    private fun catCard(ll: LinearLayout, tot: Map<String, Long>) {
        val m = HashMap<String, Long>()
        for ((k, v) in tot) {
            val ct = Store.cat(this, k)
            val key = if (ct.isEmpty() && Ent.isEnt(this, k)) "ent" else ct
            m[key] = (m[key] ?: 0L) + v
        }
        val sum = m.values.sum()
        if (sum <= 0L) return
        val c = card()
        c.addView(tv("Theo nhóm app", 16f, true))
        for (e in m.entries.sortedByDescending { it.value }) {
            val r = LinearLayout(this)
            r.orientation = LinearLayout.HORIZONTAL
            r.setPadding(0, dp(8), 0, 0)
            r.addView(tv(Store.catLabel(e.key), 14f), LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(tv(T.fmt(e.value) + " · " + (e.value * 100 / sum) + "%", 14f, true))
            c.addView(r)
            val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
            bar.max = 100
            bar.progress = (e.value * 100 / sum).toInt()
            bar.progressTintList = ColorStateList.valueOf(orange)
            c.addView(bar, LinearLayout.LayoutParams(-1, dp(8)))
        }
        c.addView(tv("Chạm tên app ở danh sách bên dưới để đổi nhóm.", 11f, false, mut))
        ll.addView(c)
    }

    private fun checkUpdateNow() {
        Toast.makeText(this, "Đang kiểm tra...", Toast.LENGTH_SHORT).show()
        Thread {
            val has = Updater.check(applicationContext, true)
            runOnUiThread {
                Toast.makeText(this, if (has) "Có bản mới v${Updater.newVer(this)}" else if ((Store.p(this).getString("upd_err", "") ?: "").isEmpty()) "Bạn đang dùng bản mới nhất" else "Không kiểm tra được, kiểm tra mạng", Toast.LENGTH_LONG).show()
                if (tab == 10) buildHome() else refresh()
                if (tab == 9) buildSettings()
            }
        }.start()
    }

    /** Dòng cập nhật gọn: có bản mới thì hiện thẻ tải ngay, không thì chỉ một dòng phiên bản + kiểm tra. */
    private fun updateRow(ll: LinearLayout) {
        if (Updater.available(this)) { updateBanner(ll); return }
        val ue = Store.p(this).getString("upd_err", "") ?: ""
        val t = tv("v${Updater.cur(this)} · " + (if (ue.isNotEmpty()) "không kiểm tra được (mạng?) · " else "") + "Kiểm tra cập nhật ›", 12f, true, deep)
        t.gravity = Gravity.CENTER
        t.setPadding(0, dp(10), 0, dp(4))
        t.setOnClickListener { checkUpdateNow() }
        ll.addView(t, LinearLayout.LayoutParams(-1, -2))
    }

    private fun updateBanner(ll: LinearLayout) {
        if (!Updater.available(this)) return
        val c = card()
        c.addView(tv("Có bản mới: v${Updater.newVer(this)} (bạn đang dùng v${Updater.cur(this)})", 15f, true))
        c.addView(tv("Cài đè lên bản hiện tại, dữ liệu và cài đặt được giữ nguyên.", 12f, false, mut))
        val row = LinearLayout(this)
        row.addView(btn("Tải và cài") { installUpdate() })
        row.addView(btn("Mở trang tải") { openFirst(listOf(Intent(Intent.ACTION_VIEW, Uri.parse(Updater.url(this))))) })
        c.addView(row)
        ll.addView(c)
    }

    private var dlId = -1L

    private fun installUpdate() {
        val u = Updater.url(this)
        if (u.isEmpty()) return
        try {
            val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val r = DownloadManager.Request(Uri.parse(u))
                .setTitle("Cập nhật Tau")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, "tau-update.apk")
            dlId = dm.enqueue(r)
            Toast.makeText(this, "Đang tải bản mới, xong sẽ tự mở màn hình cài đặt", Toast.LENGTH_LONG).show()
            val rx = object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) {
                    if (i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) != dlId) return
                    try {
                        unregisterReceiver(this)
                    } catch (e: Exception) {
                    }
                    doInstall(dm, dlId)
                }
            }
            registerReceiver(rx, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE))
        } catch (e: Exception) {
            openFirst(listOf(Intent(Intent.ACTION_VIEW, Uri.parse(u))))
        }
    }

    private fun doInstall(dm: DownloadManager, id: Long) {
        val uri = dm.getUriForDownloadedFile(id)
        if (uri == null) {
            Toast.makeText(this, "Tải chưa xong hoặc lỗi, mở trang tải để tải bằng trình duyệt", Toast.LENGTH_LONG).show()
            openFirst(listOf(Intent(Intent.ACTION_VIEW, Uri.parse(Updater.url(this)))))
            return
        }
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            Toast.makeText(this, "Hãy bật Cho phép từ nguồn này cho Tau, rồi bấm Tải và cài lại", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            openFirst(listOf(Intent(Intent.ACTION_VIEW, Uri.parse(Updater.url(this)))))
        }
    }

    private fun pickDay() {
        val t0 = T.dayStart(System.currentTimeMillis())
        val labels = Array(21) { i ->
            val ds = T.addDays(t0, -i)
            (if (i == 0) "Hôm nay" else if (i == 1) "Hôm qua" else "${T.dow(ds)} ${T.dom(ds)}/${T.month(ds)}") +
                " · " + (Usage.dayTotal(this, ds).let { if (it > 0) T.fmt(it) else "chưa có số liệu" })
        }
        AlertDialog.Builder(this)
            .setTitle("Xem lại 3 tuần gần nhất")
            .setItems(labels) { _, i ->
                if (i == 0) {
                    timeMode = 0
                } else {
                    selDay = T.addDays(t0, -i)
                    timeMode = 3
                }
                buildTime()
            }
            .show()
    }

    /** Thẻ lời khuyên về thời gian dùng, dựa trên số liệu của khoảng đang xem. */
    private fun adviceCard(ll: LinearLayout, sum: Long, tot: Map<String, Long>, ent: Set<String>, slots: Array<HashMap<String, Long>>?, days: Int, prevPerDay: Long) {
        if (sum <= 0L) return
        val tips = ArrayList<Pair<Int, String>>() // 0 trung tính, 1 tốt, 2 cảnh báo
        val pd = sum / Math.max(days, 1)
        val h = pd / 3600000.0
        if (h >= 5) tips.add(Pair(2, "Bình quân ${T.fmt(pd)} mỗi ngày là khá nhiều. Thử mục tiêu giảm 30 phút mỗi tuần (tab Tập trung, thẻ Mục tiêu mỗi ngày)."))
        else if (h >= 3) tips.add(Pair(0, "Bình quân ${T.fmt(pd)} mỗi ngày. Đặt giới hạn cho app dùng nhiều nhất sẽ giúp bạn giảm dần."))
        else if (h < 2) tips.add(Pair(1, "Bình quân ${T.fmt(pd)} mỗi ngày, bạn dùng điện thoại khá ít. Rất tốt."))
        if (h >= 3) tips.add(Pair(0, "Dùng nhiều thì nhớ quy tắc 20-20-20: mỗi 20 phút nhìn xa 20 giây. Bật nhắc Nghỉ mắt ở tab Sức khoẻ."))
        val top = tot.entries.maxByOrNull { it.value }
        if (top != null && top.value * 100 / sum >= 40) {
            val nm = appMap[top.key]?.label ?: top.key
            tips.add(Pair(2, "$nm chiếm ${top.value * 100 / sum}% thời gian. Đặt giới hạn riêng cho app này, giảm khoảng 10% so với hiện tại."))
        }
        val es = tot.filter { ent.contains(it.key) }.values.sum()
        if (es * 100 / sum >= 40) {
            tips.add(Pair(2, "Giải trí và trò chơi chiếm ${es * 100 / sum}%." + if (Store.entLimit(this) == 0) " Bạn chưa đặt quỹ giải trí mỗi ngày, hãy đặt ở thẻ Trò chơi & giải trí." else " Quỹ giải trí hiện tại là ${Store.entLimit(this)} phút mỗi ngày."))
        }
        if (slots != null) {
            var night = 0L
            for (i in 0..9) night += slots[i].values.sum()
            night += slots[46].values.sum() + slots[47].values.sum()
            if (night >= 15 * 60000L) tips.add(Pair(2, "Bạn dùng ${T.fmt(night)} trong khoảng 23h đến 5h sáng. Dùng điện thoại đêm khuya làm khó ngủ, hãy bật Giờ đi ngủ ở tab Tập trung."))
            var bi = -1
            var bv = 0L
            for (i in 0 until 48) {
                val v = slots[i].values.sum()
                if (v > bv) {
                    bv = v
                    bi = i
                }
            }
            if (bi >= 0 && bv >= 10 * 60000L) tips.add(Pair(0, "Khung dùng nhiều nhất là ${T.mm(bi * 30)}–${T.mm(bi * 30 + 30)} (${T.fmt(bv)}). Thử xếp một việc khác vào khung giờ này."))
        }
        if (prevPerDay > 0L) {
            if (pd > prevPerDay * 12 / 10) tips.add(Pair(2, "Cao hơn kỳ so sánh ${(pd - prevPerDay) * 100 / prevPerDay}%. Nhìn lại xem có app nào mới chiếm nhiều thời gian không."))
            else if (pd < prevPerDay * 8 / 10) tips.add(Pair(1, "Thấp hơn kỳ so sánh ${(prevPerDay - pd) * 100 / prevPerDay}%. Bạn đang đi đúng hướng."))
        }
        val c = card()
        c.addView(tv("Lời khuyên về thời gian dùng", 16f, true))
        for (t in tips) {
            val v = tv(t.second, 13f, false, if (t.first == 2) Color.parseColor("#B91C1C") else if (t.first == 1) Color.parseColor("#15803D") else ink)
            v.setPadding(0, dp(6), 0, dp(2))
            c.addView(v)
        }
        ll.addView(c)
    }

    /** Một khung 30 phút. Chạm vào để mở danh sách app đã dùng trong khung đó. */
    private fun slotRow(i: Int, m: Map<String, Long>): View {
        val wrap = LinearLayout(this)
        wrap.orientation = LinearLayout.VERTICAL
        val total = m.values.sum()
        val sorted = m.entries.sortedByDescending { it.value }

        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.setPadding(0, dp(9), 0, dp(9))
        head.addView(tv(T.mm(i * 30) + "–" + T.mm(i * 30 + 30), 14f, true), LinearLayout.LayoutParams(dp(104), -2))
        val icons = LinearLayout(this)
        icons.orientation = LinearLayout.HORIZONTAL
        for (e in sorted.take(3)) {
            val a = appMap[e.key] ?: continue
            val ic = ImageView(this)
            ic.setImageDrawable(a.icon)
            val lp = LinearLayout.LayoutParams(dp(24), dp(24))
            lp.rightMargin = dp(4)
            icons.addView(ic, lp)
        }
        head.addView(icons, LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(tv(T.fmt(total), 14f, true))
        val arrow = tv("  ▾", 14f, false, mut)
        head.addView(arrow)
        wrap.addView(head)

        val body = LinearLayout(this)
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(dp(8), 0, 0, dp(6))
        body.visibility = View.GONE
        for (e in sorted) {
            val a = appMap[e.key] ?: continue
            val r = LinearLayout(this)
            r.orientation = LinearLayout.HORIZONTAL
            r.gravity = Gravity.CENTER_VERTICAL
            r.setPadding(0, dp(4), 0, dp(4))
            val ic = ImageView(this)
            ic.setImageDrawable(a.icon)
            r.addView(ic, LinearLayout.LayoutParams(dp(26), dp(26)))
            val nm = tv(a.label, 14f)
            nm.setPadding(dp(10), 0, dp(6), 0)
            r.addView(nm, LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(tv(T.fmt(e.value), 14f, true))
            body.addView(r)
        }
        wrap.addView(body)
        head.setOnClickListener {
            val open = body.visibility != View.VISIBLE
            body.visibility = if (open) View.VISIBLE else View.GONE
            arrow.text = if (open) "  ▴" else "  ▾"
        }
        val line = View(this)
        line.setBackgroundColor(Color.parseColor("#EEEEEE"))
        wrap.addView(line, LinearLayout.LayoutParams(-1, 1))
        return wrap
    }

    /** Thẻ tổng hợp các app trò chơi và giải trí. [days] = 1 là hôm nay, [prev] là kỳ trước (hôm qua nếu là hôm nay). */
    private fun entCard(ll: LinearLayout, cur: Map<String, Long>, ent: Set<String>, days: Int, prev: Map<String, Long>?, havePrev: Int) {
        val c = card()
        c.addView(tv("Trò chơi & giải trí", 16f, true))
        val mine = cur.filter { ent.contains(it.key) }
        val sum = mine.values.sum()
        c.addView(tv(T.fmt(sum), 28f, true))
        val prevSum = prev?.filter { ent.contains(it.key) }?.values?.sum() ?: 0L
        val lim = Store.entLimit(this)
        if (days == 1) {
            if (lim > 0) {
                val left = lim * 60000L - sum
                c.addView(
                    tv(
                        if (left > 0) "Còn ${T.fmt(left)} trong quỹ $lim phút hôm nay" else "Đã hết quỹ $lim phút hôm nay",
                        13f, false, if (left > 0) ink else Color.RED
                    )
                )
                val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
                bar.max = 100
                bar.progress = Math.min(100L, sum / 60000L * 100L / lim).toInt()
                bar.progressTintList = ColorStateList.valueOf(orange)
                c.addView(bar, LinearLayout.LayoutParams(-1, dp(10)))
            } else {
                c.addView(tv("Chưa đặt quỹ thời gian giải trí mỗi ngày.", 13f, false, mut))
            }
            if (havePrev > 0) c.addView(tv("Hôm qua: ${T.fmt(prevSum)}", 13f, false, mut))
        } else {
            val have = Math.max(Usage.daysWithData(this, T.addDays(T.dayStart(System.currentTimeMillis()), -(days - 1)), days), 1)
            val avg = sum / have
            c.addView(tv("Trung bình mỗi ngày: ${T.fmt(avg)}", 13f, false, ink))
            if (havePrev > 0) {
                val pAvg = prevSum / havePrev
                c.addView(tv("$days ngày trước đó: ${T.fmt(pAvg)} mỗi ngày (${T.delta(avg, pAvg)})", 13f, false, ink))
            }
        }
        val top = mine.entries.sortedByDescending { it.value }.take(8)
        if (ent.isEmpty()) {
            c.addView(tv("Chưa có app nào được tính là giải trí. Bấm Chọn app giải trí.", 13f, false, mut))
        } else if (top.isEmpty()) {
            c.addView(tv("Chưa dùng app giải trí nào trong kỳ này.", 13f, false, mut))
        }
        for (e in top) {
            val a = appMap[e.key] ?: continue
            c.addView(appRow(a, T.fmt(e.value), false))
        }
        val row = LinearLayout(this)
        row.addView(btn("Chọn app giải trí") { pickEnt() })
        row.addView(btn(if (lim > 0) "Quỹ: $lim phút/ngày" else "Đặt quỹ mỗi ngày") { editEnt() })
        c.addView(row)
        ll.addView(c)
    }

    private fun renderRange(ll: LinearLayout, days: Int, t0: Long, ent: Set<String>) {
        val curFrom = T.addDays(t0, -(days - 1))
        val prevFrom = T.addDays(t0, -(2 * days - 1))
        val cur = Usage.range(this, curFrom, days)
        val prev = Usage.range(this, prevFrom, days)
        val curSum = cur.values.sum()
        val prevSum = prev.values.sum()
        val haveCur = Math.max(Usage.daysWithData(this, curFrom, days), 1)
        val havePrev = Usage.daysWithData(this, prevFrom, days)
        val curAvg = curSum / haveCur

        val c1 = card()
        c1.addView(tv("$days ngày qua", 13f, false, mut))
        c1.addView(tv(T.fmt(curSum), 32f, true))
        c1.addView(tv("Trung bình mỗi ngày: ${T.fmt(curAvg)}", 13f, false, ink))
        if (havePrev > 0) {
            val prevAvg = prevSum / havePrev
            c1.addView(tv("$days ngày trước đó: ${T.fmt(prevAvg)} mỗi ngày (${T.delta(curAvg, prevAvg)})", 13f, false, ink))
        } else {
            c1.addView(tv("Chưa có dữ liệu của $days ngày trước đó.", 13f, false, mut))
        }
        if (havePrev < days) {
            c1.addView(tv("Kỳ trước mới có $havePrev/$days ngày dữ liệu vì app chỉ ghi lại từ lúc bạn cài, nên so sánh dùng mức trung bình mỗi ngày.", 12f, false, mut))
        }
        ll.addView(c1)

        catCard(ll, cur)
        entCard(ll, cur, ent, days, prev, havePrev)
        adviceCard(ll, curSum, cur, ent, null, haveCur, if (havePrev > 0) prevSum / havePrev else 0L)

        val cc = card()
        cc.addView(tv("Từng ngày (phút)", 14f, true))
        val ch = BarChart(this)
        val vals = DoubleArray(days)
        val labs = Array(days) { "" }
        for (i in 0 until days) {
            val ds = T.addDays(curFrom, i)
            vals[i] = Usage.dayTotal(this, ds) / 60000.0
            if (days <= 7) labs[i] = T.dow(ds) else if (i % 5 == 0) labs[i] = T.dom(ds)
        }
        ch.vals = vals
        ch.labels = labs
        ch.hi = days - 1
        cc.addView(ch)
        ll.addView(cc)

        val ac = card()
        ac.addView(tv("App dùng nhiều nhất", 14f, true))
        val top = cur.entries.sortedByDescending { it.value }.take(10)
        if (top.isEmpty()) ac.addView(tv("Chưa có số liệu.", 13f, false, mut))
        for (e in top) {
            val a = appMap[e.key] ?: continue
            val pv = prev[e.key] ?: 0L
            val cmp = if (havePrev > 0 && pv > 0) " (${T.delta(e.value / haveCur, pv / havePrev)} so với kỳ trước)" else ""
            ac.addView(appRow(a, "${T.fmt(e.value)}$cmp", false))
        }
        ll.addView(ac)
    }

    /* ---------- Tab 2: Tập trung ---------- */
    private var fcMode = 0
    private var fcMin = 25
    private var focusTimer: TextView? = null

    private fun updateFocusLabel() {
        val l = focusLabel
        val tm = focusTimer
        val now = System.currentTimeMillis()
        val left = Store.focusEnd(this) - now
        val pr = Store.p(this)
        if (left > 0) {
            if (pr.getInt("fc_plan", 0) >= 720) {
                tm?.text = "∞"
                l?.text = "Đang tập trung · đã ${(now - pr.getLong("fc_start", now)) / 60000} phút"
            } else {
                val sec = (left / 1000) % 60
                tm?.text = String.format("%02d:%02d", left / 60000, sec)
                l?.text = "Đang tập trung"
            }
            val wait = pr.getInt("stop_wait", 30)
            val req = pr.getLong("stop_req", 0L)
            val el = if (req > 0) (now - req) / 1000 else -1L
            stopBtn?.text = if (el < 0 || el > wait + 120) "Dừng phiên" else if (el < wait) "Dừng (${wait - el}s)" else "Dừng ✔ bấm lại"
        } else {
            tm?.text = if (fcMode == 1) "∞" else String.format("%02d:00", fcMin)
            l?.text = if (fcMode == 1) "Chế độ tập trung tức thì" else "Một phiên tập trung theo thời gian"
            stopBtn?.text = "Bắt đầu phiên"
        }
    }

    private fun tryStopFocus() {
        val pr = Store.p(this)
        if (Store.focusEnd(this) <= System.currentTimeMillis()) {
            updateFocusLabel()
        } else if (pr.getBoolean("strict", false)) {
            stopFocusDialog(pr.getInt("strict_wait", 180), true)
            updateFocusLabel()
        } else {
            val wait = pr.getInt("stop_wait", 30)
            val req = pr.getLong("stop_req", 0L)
            val el = if (req > 0) (System.currentTimeMillis() - req) / 1000 else -1L
            stopFocusDialog(wait)
            updateFocusLabel()
        }
    }

    /** Hộp thoại đếm ngược: chờ đủ N giây mới bấm được nút tắt tập trung. */
    private fun stopFocusDialog(wait: Int, strict: Boolean = false) {
        val t0 = System.currentTimeMillis()
        val dlg = AlertDialog.Builder(this)
            .setTitle("Tắt chế độ tập trung?")
            .setMessage(if (strict) "Đang ở chế độ nghiêm ngặt nên phải chờ lâu hơn: $wait giây. Hít thở và nghĩ xem có thật sự cần dừng không." else "Hãy chờ $wait giây. Hít thở và nghĩ xem có thật sự cần dừng không.")
            .setPositiveButton("Tắt tập trung", null)
            .setNegativeButton("Tiếp tục tập trung", null)
            .create()
        dlg.setCanceledOnTouchOutside(false)
        dlg.show()
        val pos = dlg.getButton(AlertDialog.BUTTON_POSITIVE)
        pos.isEnabled = wait <= 0
        pos.setOnClickListener {
            Store.focusFinish(this, System.currentTimeMillis())
            Store.setFocusEnd(this, 0L)
            dlg.dismiss()
            updateFocusLabel()
            buildFocus()
        }
        val r = object : Runnable {
            override fun run() {
                if (!dlg.isShowing) return
                val left = wait - (System.currentTimeMillis() - t0) / 1000
                if (left > 0) {
                    pos.text = "Chờ ${left}s"
                    h.postDelayed(this, 250)
                } else {
                    pos.text = "Tắt tập trung"
                    pos.isEnabled = true
                    dlg.setMessage("Đã đủ thời gian chờ.")
                }
            }
        }
        if (wait > 0) h.post(r)
    }

    private fun startFocus(minutes: Int) {
        if (Store.focusApps(this).isEmpty()) {
            Toast.makeText(this, "Hãy tick ít nhất một app cần chặn ở danh sách bên dưới", Toast.LENGTH_LONG).show()
            return
        }
        Store.p(this).edit().putLong("stop_req", 0L).apply()
        Store.focusBegin(this, System.currentTimeMillis(), minutes)
        Store.setFocusEnd(this, System.currentTimeMillis() + minutes * 60000L)
        updateFocusLabel()
    }

    private fun buildFocus() {
        val ll = lFocus
        ll.removeAllViews()
        val pt = tv("Tập trung", 22f, true)
        pt.setPadding(0, dp(6), 0, dp(8))
        ll.addView(pt)
        updateBanner(ll)

        if (!monitorOn() || !Settings.canDrawOverlays(this) || !Usage.hasAccess(this)) {
            val wc = card()
            wc.addView(tv("● Tau chưa sẵn sàng chặn app", 15f, true, Color.RED))
            wc.addView(tv("Bộ theo dõi chưa chạy hoặc thiếu quyền. Mở Cài đặt để khởi động và cấp quyền.", 12f, false, mut))
            wc.addView(btn("Mở Cài đặt") { showTab(9) })
            }

        val active = Store.focusEnd(this) > System.currentTimeMillis()
        val tc = card()
        tc.gravity = Gravity.CENTER_HORIZONTAL
        tc.setPadding(dp(16), dp(12), dp(16), dp(14))
        val segW = LinearLayout(this)
        val sgb = GradientDrawable()
        sgb.setColor(Color.parseColor("#F7EADD"))
        sgb.cornerRadius = dp(13).toFloat()
        segW.background = sgb
        segW.setPadding(dp(4), dp(4), dp(4), dp(4))
        for ((i, nm2) in arrayOf("Hẹn giờ", "Tập trung ngay").withIndex()) {
            val b = Button(this)
            b.text = nm2
            b.isAllCaps = false
            b.stateListAnimator = null
            b.minHeight = 0
            b.minimumHeight = 0
            b.textSize = 13f
            b.typeface = Typeface.DEFAULT_BOLD
            b.setPadding(dp(14), dp(9), dp(14), dp(9))
            val bg = GradientDrawable()
            bg.cornerRadius = dp(10).toFloat()
            bg.setColor(if (fcMode == i) Color.WHITE else Color.TRANSPARENT)
            b.background = bg
            b.setTextColor(if (fcMode == i) deep else mut)
            b.setOnClickListener {
                if (active) Toast.makeText(this, "Đang tập trung, dừng phiên rồi mới đổi chế độ được.", Toast.LENGTH_SHORT).show()
                else {
                    fcMode = i
                    buildFocus()
                }
            }
            segW.addView(b, LinearLayout.LayoutParams(-2, -2))
        }
        tc.addView(segW, LinearLayout.LayoutParams(-2, -2).also { it.topMargin = dp(2); it.gravity = Gravity.CENTER_HORIZONTAL })
        val tm = tv("25:00", 46f, true, ink)
        tm.gravity = Gravity.CENTER
        tm.setPadding(0, dp(8), 0, dp(2))
        focusTimer = tm
        tc.addView(tm)
        val fl = tv("", 14f, false, mut)
        fl.gravity = Gravity.CENTER
        focusLabel = fl
        tc.addView(fl)
        if (fcMode == 0 && !active) {
            val row = LinearLayout(this)
            row.gravity = Gravity.CENTER
            val presets = intArrayOf(15, 25, 45, 60)
            for (m in presets) {
                row.addView(seg("${m}p", fcMin == m) { fcMin = m; buildFocus() }, LinearLayout.LayoutParams(0, -2, 1f).also { it.leftMargin = dp(3); it.rightMargin = dp(3) })
            }
            val custom = fcMin !in presets
            row.addView(seg(if (custom) "${fcMin}p ✎" else "Khác", custom) {
                askNum("Tập trung bao nhiêu phút?", "Số phút (1 đến 720)", fcMin, 1, 720) { fcMin = it; buildFocus() }
            }, LinearLayout.LayoutParams(0, -2, 1f).also { it.leftMargin = dp(3); it.rightMargin = dp(3) })
            tc.addView(row, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(8) })
        }
        val sb = btn("Bắt đầu phiên") {
            if (Store.focusEnd(this) <= System.currentTimeMillis()) {
                startFocus(if (fcMode == 1) 720 else fcMin)
                buildFocus()
            } else tryStopFocus()
        }
        stopBtn = sb
        (sb.layoutParams as LinearLayout.LayoutParams).topMargin = dp(10)
        tc.addView(sb)
        ll.addView(tc)
        updateFocusLabel()

        val (fmin, fstreak) = focusStats()
        ll.addView(tv("🔥 $fstreak ngày liên tiếp  ·  ⏱ $fmin phút hôm nay", 12f, true, mut).also { it.gravity = Gravity.CENTER; it.setPadding(0, dp(8), 0, dp(8)) })

        val lc = foldCard(ll, "Chặn app khi tập trung", "Chọn app bị chặn, chạm tên app để đặt giới hạn phút")
        lc.addView(btn("Tick hết app giải trí để chặn") {
            for (pk in Ent.set(this)) Store.setFocusApp(this, pk, true)
            folds["Chặn app khi tập trung"] = true
            buildFocus()
        })
        lc.addView(tv("Chỉ chặn các app được tick bên dưới. Chạm vào tên app để đặt giới hạn phút mỗi ngày.", 12f, false, mut))
        for (a in apps) lc.addView(appRow(a, "", true))

        val ec = foldCard(ll, "App giải trí & hẹn giờ", "Quỹ thời gian chung cho trò chơi và giải trí")
        ec.addView(tv("Quỹ thời gian chung mỗi ngày cho các app trò chơi và giải trí. Dùng hết quỹ là các app này bị chặn.", 12f, false, mut))
        val elim = Store.entLimit(this)
        val el = tv("", 14f)
        el.setPadding(0, dp(8), 0, dp(4))
        ec.addView(el)
        val ebar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        ebar.max = 100
        ebar.progressTintList = ColorStateList.valueOf(orange)
        ec.addView(ebar, LinearLayout.LayoutParams(-1, dp(10)))
        if (elim <= 0) {
            el.text = "Chưa đặt giới hạn · ${Ent.set(this).size} app đang tính là giải trí"
        } else if (!Usage.hasAccess(this)) {
            el.text = "Cần cấp quyền xem thời gian dùng ở tab Thời gian."
        } else {
            el.text = "Đang tính..."
            Thread {
                val now = System.currentTimeMillis()
                val set = Ent.set(this)
                var tot = 0L
                for (s in Usage.sessions(this, T.dayStart(now), now)) if (set.contains(s.pkg)) tot += s.end - s.start
                runOnUiThread {
                    el.text = "Hôm nay: ${T.fmt(tot)} / ${elim}p · ${set.size} app"
                    ebar.progress = Math.min(100L, tot / 60000L * 100L / elim).toInt()
                }
            }.start()
        }
        ec.addView(btn(if (elim > 0) "Giới hạn: $elim phút mỗi ngày" else "Đặt giới hạn mỗi ngày") { editEnt() })
        ec.addView(btn("Chọn app giải trí") { pickEnt() })



        val gm = Store.goalMin(this)
        ec.addView(btn(if (gm > 0) "Mục tiêu dùng máy: $gm phút mỗi ngày" else "Đặt mục tiêu dùng máy mỗi ngày") {
            askNum("Mục tiêu (phút mỗi ngày), 0 = tắt", "Số phút", gm, 0, 1440) { Store.p(this).edit().putInt("goal_min", it).apply(); buildFocus() }
        })

        val hf = foldCard(ll, "Lịch sử và thống kê")
        run {
            val t0 = T.dayStart(System.currentTimeMillis())
            var total = 0
            val perApp = HashMap<String, Int>()
            for (i in 0..6) {
                val ds = T.addDays(t0, -i)
                val m = Store.blkDay(this, T.key(ds))
                val n = m.values.sum()
                total += n
                for ((k, v) in m) perApp[k] = (perApp[k] ?: 0) + v
                hf.addView(tv((if (i == 0) "Hôm nay" else "${T.dow(ds)} ${T.dom(ds)}/${T.month(ds)}") + ": " + (if (n > 0) "$n lần bị chặn" else "không bị chặn"), 12f, false, ink))
            }
            hf.addView(tv("Tổng 7 ngày: $total lần bị chặn (số lần màn hình chặn xuất hiện).", 12f, true, ink))
            for (e in perApp.entries.sortedByDescending { it.value }.take(3)) {
                hf.addView(tv("• ${appMap[e.key]?.label ?: e.key}: ${e.value} lần", 12f, false, mut))
            }
            val hist = Store.focusHist(this)
            var sess7 = 0
            var min7 = 0L
            val lines = ArrayList<String>()
            for (i in hist.length() - 1 downTo 0) {
                val o = hist.getJSONObject(i)
                val st = o.getLong("s")
                if (st >= T.addDays(t0, -6)) {
                    sess7++
                    min7 += o.getLong("d")
                }
                if (lines.size < 10) lines.add("${T.dom(st)}/${T.month(st)} ${T.hm(st)} · ${o.getLong("d")}/${o.getInt("p")} phút")
            }
            hf.addView(tv("Tập trung 7 ngày: $sess7 phiên, $min7 phút", 12f, true, ink))
            if (lines.isEmpty()) hf.addView(tv("Chưa có phiên tập trung nào.", 12f, false, mut))
            for (l in lines) hf.addView(tv(l, 12f, false, mut))
        }

    }

    private fun profCard(ll: LinearLayout) {
        val pr = try { JSONObject(Store.p(this).getString("prof", "{}") ?: "{}") } catch (e: Exception) { JSONObject() }
        val hasProf = pr.optDouble("age", 0.0) > 0 || pr.optDouble("h", 0.0) > 0 || pr.optDouble("w", 0.0) > 0
        // Chưa nhập thì mở sẵn, đã nhập rồi thì thu gọn cho đỡ dài
        if (folds["Thông tin cá nhân"] == null) folds["Thông tin cá nhân"] = !hasProf
        val sum = if (hasProf) listOf(
            if (pr.optString("sex", "m") == "f") "Nữ" else "Nam",
            pr.optDouble("age", 0.0).takeIf { it > 0 }?.let { "${it.toInt()} tuổi" },
            pr.optDouble("h", 0.0).takeIf { it > 0 }?.let { "${it.toInt()} cm" },
            pr.optDouble("w", 0.0).takeIf { it > 0 }?.let { (if (it == Math.floor(it)) it.toInt().toString() else it.toString()) + " kg" }
        ).filterNotNull().joinToString(" · ") else "Chưa nhập"
        val c = foldCard(ll, "Thông tin cá nhân", sum)
        c.addView(tv("Tau dùng để tính lời khuyên: calo, nước uống, mức vận động, giấc ngủ. Chỉ lưu trên máy bạn, không gửi đi đâu.", 12f, false, mut))
        var sex = pr.optString("sex", "m")
        val sexRow = LinearLayout(this)
        sexRow.setPadding(0, dp(8), 0, 0)
        val bm = Button(this)
        val bf = Button(this)
        fun paintSex() {
            bm.text = (if (sex != "f") "✔ " else "") + "Nam"
            bf.text = (if (sex == "f") "✔ " else "") + "Nữ"
        }
        paintSex()
        bm.setOnClickListener { sex = "m"; paintSex() }
        bf.setOnClickListener { sex = "f"; paintSex() }
        sexRow.addView(bm, LinearLayout.LayoutParams(0, -2, 1f))
        sexRow.addView(bf, LinearLayout.LayoutParams(0, -2, 1f))
        c.addView(sexRow)
        fun field(hint: String, v: Double): EditText {
            val e = EditText(this)
            e.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            e.hint = hint
            if (v > 0) e.setText(if (v == Math.floor(v)) v.toInt().toString() else v.toString())
            c.addView(e)
            return e
        }
        val ea = field("Tuổi", pr.optDouble("age", 0.0))
        val eh = field("Chiều cao (cm)", pr.optDouble("h", 0.0))
        val ew = field("Cân nặng (kg)", pr.optDouble("w", 0.0))
        val acts = doubleArrayOf(1.2, 1.375, 1.55, 1.725)
        val actN = arrayOf("Ít vận động (ngồi nhiều)", "Nhẹ (1 đến 3 buổi mỗi tuần)", "Vừa (3 đến 5 buổi mỗi tuần)", "Nhiều (6 đến 7 buổi mỗi tuần)")
        var ai = acts.indexOfFirst { Math.abs(it - pr.optDouble("act", 1.375)) < 0.01 }.let { if (it < 0) 1 else it }
        val ab = btn("Vận động: ${actN[ai]}") { }
        ab.setOnClickListener { ai = (ai + 1) % 4; ab.text = "Vận động: ${actN[ai]}" }
        c.addView(ab)
        val goals = arrayOf("lose", "keep", "gain")
        val goalN = arrayOf("Giảm cân", "Giữ cân", "Tăng cân")
        var gi = goals.indexOf(pr.optString("goal", "keep")).let { if (it < 0) 1 else it }
        val gb = btn("Mục tiêu: ${goalN[gi]}") { }
        gb.setOnClickListener { gi = (gi + 1) % 3; gb.text = "Mục tiêu: ${goalN[gi]}" }
        c.addView(gb)
        c.addView(btn("Lưu thông tin") {
            val o = JSONObject()
            o.put("sex", sex)
            o.put("age", ea.text.toString().toDoubleOrNull() ?: 0.0)
            o.put("h", eh.text.toString().toDoubleOrNull() ?: 0.0)
            o.put("w", ew.text.toString().toDoubleOrNull() ?: 0.0)
            o.put("act", acts[ai])
            o.put("goal", goals[gi])
            Store.p(this).edit().putString("prof", o.toString()).apply()
            val hh = o.getDouble("h")
            val ww = o.getDouble("w")
            val bmiTxt = if (hh > 0 && ww > 0) String.format(" BMI %.1f.", ww / ((hh / 100) * (hh / 100))) else ""
            Toast.makeText(this, "Đã lưu.$bmiTxt Lời khuyên ở tab Bản thân đã cập nhật.", Toast.LENGTH_LONG).show()
            _wellWeb?.evaluateJavascript("try{draw()}catch(e){}", null)
            folds["Thông tin cá nhân"] = false
            buildProfile()
        })
    }

    /** Các công tắc và chế độ liên quan đến tập trung, giờ ngủ, YouTube: gom vào Cài đặt. */
    private fun focusSettings(ll: LinearLayout, refresh: () -> Unit) {
        // Bảo vệ phiên tập trung
        val pc = foldCard(ll, "Bảo vệ phiên tập trung", "Chờ khi dừng, chế độ nghiêm ngặt")
        val sw0 = Store.p(this).getInt("stop_wait", 30)
        val wv = tv("Thời gian chờ thoát: ${if (sw0 > 0) "$sw0 giây" else "tắt"} · chạm để đổi", 14f, false, mut)
        wv.setPadding(0, dp(8), 0, dp(4))
        wv.setOnClickListener {
            askSec("Phải chờ bao nhiêu giây sau khi bấm Dừng (0 = dừng ngay)", sw0, 0, 600) { Store.p(this).edit().putInt("stop_wait", it).apply(); refresh() }
        }
        pc.addView(wv)
        val ssw = Switch(this)
        ssw.text = "Nghiêm ngặt: không cho dừng giữa chừng"
        ssw.textSize = 14f
        ssw.isChecked = Store.p(this).getBoolean("strict", false)
        ssw.setOnCheckedChangeListener { _, v ->
            if (!v && Store.focusEnd(this) > System.currentTimeMillis() && Store.p(this).getBoolean("strict", false)) {
                ssw.isChecked = true
                Toast.makeText(this, "Đang tập trung: hãy bấm Dừng phiên và chờ đếm ngược để thoát", Toast.LENGTH_LONG).show()
            } else Store.p(this).edit().putBoolean("strict", v).apply()
        }
        pc.addView(ssw)
        pc.addView(btn("Chờ khi tắt lúc nghiêm ngặt: ${Store.p(this).getInt("strict_wait", 180)} giây") {
            askSec("Số giây chờ để tắt khi nghiêm ngặt (tối thiểu 60)", Store.p(this).getInt("strict_wait", 180), 60, 1800) { Store.p(this).edit().putInt("strict_wait", it).apply(); refresh() }
        })
        pc.addView(tv("Khi bị chặn: đếm ngược ${MonitorService.fmtSec(Store.waitSec(this))}, mở ${MonitorService.fmtSec(Store.openSec(this))}, rồi khoá lại.", 12f, false, mut))

        val bc = foldCard(ll, "Giờ đi ngủ")
        val bsw = Switch(this)
        bsw.text = "Giờ đi ngủ"
        bsw.textSize = 16f
        bsw.isChecked = Store.bedOn(this)
        bsw.setOnCheckedChangeListener { _, v -> Store.p(this).edit().putBoolean("bed_on", v).apply() }
        bc.addView(bsw)
        bc.addView(tv("Trong khoảng này các app giải trí bị khoá theo chu kỳ đếm ngược như bình thường, để bạn buông điện thoại đi ngủ.", 12f, false, mut))
        bc.addView(btn("Bắt đầu: ${T.mm(Store.bedStart(this))}") {
            val s0 = Store.bedStart(this)
            TimePickerDialog(this, { _, hh, mm -> Store.p(this).edit().putInt("bed_s", hh * 60 + mm).apply(); refresh() }, s0 / 60, s0 % 60, true).show()
        })
        bc.addView(btn("Kết thúc: ${T.mm(Store.bedEnd(this))}") {
            val e0 = Store.bedEnd(this)
            TimePickerDialog(this, { _, hh, mm -> Store.p(this).edit().putInt("bed_e", hh * 60 + mm).apply(); refresh() }, e0 / 60, e0 % 60, true).show()
        })

        val lsw = Switch(this)
        lsw.text = "Cho nghe YouTube khi đến giờ ngủ"
        lsw.textSize = 15f
        lsw.isChecked = Store.p(this).getBoolean("listen_on", false)
        lsw.setOnCheckedChangeListener { _, v -> Store.p(this).edit().putBoolean("listen_on", v).apply() }
        bc.addView(lsw)
        bc.addView(tv("YouTube không bị khoá lúc giờ ngủ, kể cả khi tắt màn hình để nghe. Thời gian nghe vẫn được tính, hết mức tối đa thì Tau dừng nhạc và khoá lại.", 12f, false, mut))
        bc.addView(btn("Nghe tối đa: ${Store.p(this).getInt("listen_max", 45)} phút mỗi đêm") {
            askSec("Số phút nghe tối đa mỗi đêm", Store.p(this).getInt("listen_max", 45), 5, 240) { Store.p(this).edit().putInt("listen_max", it).apply(); refresh() }
        })
        bc.addView(tv("YouTube Shorts", 15f, true).also { it.setPadding(0, dp(12), 0, dp(4)) })
        val smode = if (Store.p(this).getBoolean("yt_shorts_lock", false)) 2 else if (Store.p(this).getBoolean("yt_noshorts", false)) 1 else 0
        val srow = LinearLayout(this)
        for ((i, t) in listOf("Tắt", "Quay lại", "Khoá lướt").withIndex()) {
            val sb = seg(t, i == smode) {
                Store.p(this).edit().putBoolean("yt_noshorts", i == 1).putBoolean("yt_shorts_lock", i == 2).apply()
                if (i > 0 && AccessService.inst == null) Toast.makeText(this, "Cần bật Tau trong Cài đặt → Hỗ trợ tiếp cận", Toast.LENGTH_LONG).show()
                refresh()
            }
            val l = LinearLayout.LayoutParams(0, -2, 1f); l.rightMargin = dp(4)
            srow.addView(sb, l)
        }
        bc.addView(srow)
        bc.addView(tv(when (smode) {
            1 -> "Khi mở Shorts, Tau tự quay lại."
            2 -> "Vẫn xem được video Shorts đang mở nhưng không vuốt sang video khác được (Tau phủ một lớp chặn vuốt lên giữa màn hình, chạm vẫn dùng được). Hợp khi bạn chỉ muốn xem hoặc nghe một video."
            else -> "Không can thiệp vào Shorts."
        } + " Cần bật dịch vụ trợ năng của Tau; nếu đã bật từ trước, hãy tắt rồi bật lại một lần để cấp quyền mới. Tau chỉ tìm khung giao diện Shorts, không đọc nội dung bạn xem.", 12f, false, mut))

        val ask = foldCard(ll, "Hỏi khi mở máy & dùng quá lâu", "Mở máy hỏi tập trung, 10 phút giải trí hỏi nghỉ hay tập trung")
        val amode = Store.p(this).getInt("lock_ask", 0)
        ask.addView(tv("Khi mở máy, hỏi \"tập trung bao nhiêu phút?\"", 13f, true).also { it.setPadding(0, dp(4), 0, dp(4)) })
        val arow = LinearLayout(this)
        for ((i, t) in listOf("Tắt", "Sau khi mở khoá", "Trên màn hình khoá").withIndex()) {
            val sb = seg(t, i == amode) {
                Store.p(this).edit().putInt("lock_ask", i).apply()
                if (i > 0 && !Settings.canDrawOverlays(this)) Toast.makeText(this, "Cần cấp quyền hiển thị trên app khác cho Tau", Toast.LENGTH_LONG).show()
                refresh()
            }
            val l = LinearLayout.LayoutParams(0, -2, 1f); l.rightMargin = dp(4)
            arow.addView(sb, l)
        }
        ask.addView(arow)
        ask.addView(tv("\"Trên màn hình khoá\" hiện hộp thoại ngay khi bạn bật màn hình, chưa cần mở khoá. Trên Xiaomi/HyperOS, bạn cần cho phép thêm \"Hiển thị trên màn hình khoá\" trong Cài đặt → Ứng dụng → Tau → Quyền khác.", 12f, false, mut))
        ask.addView(btn("Hỏi tối đa mỗi ${Store.p(this).getInt("lock_ask_gap", 20)} phút") {
            askSec("Cách nhau tối thiểu (phút)", Store.p(this).getInt("lock_ask_gap", 20), 1, 240) { Store.p(this).edit().putInt("lock_ask_gap", it).apply(); refresh() }
        })
        val dsw = Switch(this)
        dsw.text = "Dùng giải trí quá lâu thì hiện hộp thoại"
        dsw.textSize = 15f
        dsw.isChecked = Store.p(this).getBoolean("warn_dialog", true)
        dsw.setOnCheckedChangeListener { _, v -> Store.p(this).edit().putBoolean("warn_dialog", v).apply() }
        ask.addView(dsw)
        val bsw = Switch(this)
        bsw.text = "Nút tập trung luôn hiện trên màn hình khoá"
        bsw.textSize = 15f
        bsw.isChecked = Store.p(this).getBoolean("lock_btn", true)
        bsw.setOnCheckedChangeListener { _, v -> Store.p(this).edit().putBoolean("lock_btn", v).apply(); FocusQuick.bar(this) }
        ask.addView(bsw)
        ask.addView(tv("Một thông báo nhỏ nằm sẵn trên màn hình khoá với nút 15, 25, 45 phút (bấm là tập trung ngay). Khi đang tập trung nó cho biết còn bao lâu. Cần cho phép thông báo của Tau hiện trên màn hình khoá.", 12f, false, mut))
        ask.addView(tv("Sau ${Store.warnMin(this)} phút dùng liên tục một app giải trí, Tau hỏi: tập trung, nghỉ tiếp, hoặc \"đang xem/nghe có chủ đích\" để không bị nhắc thêm 30/60/120 phút. Số phút đổi trong Cài đặt.", 12f, false, mut))

    }

    /** Quyền Tau cần: hiện trạng thái từng quyền và nút mở đúng màn hình cấp quyền. */
    /** Thẻ "Bộ nhớ RAM": xem RAM trống, dọn app chạy nền, tự dọn khi thiếu. */
    private fun ramCard(ll: LinearLayout) {
        val i = Ram.info(this)
        val gb = { b: Long -> String.format(java.util.Locale.US, "%.1f", b / 1073741824.0) }
        val c = foldCard(ll, "Bộ nhớ RAM", "Trống ${gb(i.avail)} / ${gb(i.total)} GB (${i.pct}%)" + if (i.low) " · đang thiếu" else "")
        val bar = LinearLayout(this)
        val used = (100 - i.pct).coerceIn(0, 100)
        val bg = GradientDrawable(); bg.setColor(Color.parseColor("#F4EAE2")); bg.cornerRadius = dp(6).toFloat()
        bar.background = bg
        val fill = View(this)
        val fg = GradientDrawable(); fg.cornerRadius = dp(6).toFloat()
        fg.setColor(if (i.pct < 12 || i.low) Color.parseColor("#E5484D") else if (i.pct < 25) Color.parseColor("#F59E0B") else Color.parseColor("#22A06B"))
        fill.background = fg
        bar.addView(fill, LinearLayout.LayoutParams(0, dp(10), used.toFloat().coerceAtLeast(1f)))
        bar.addView(View(this), LinearLayout.LayoutParams(0, dp(10), (100 - used).toFloat().coerceAtLeast(1f)))
        c.addView(bar, LinearLayout.LayoutParams(-1, dp(10)).also { it.topMargin = dp(6) })
        c.addView(tv("Đang dùng ${gb(i.total - i.avail)} GB. Riêng Tau đang dùng khoảng ${i.tauMb} MB.", 13f, false, mut).also { it.setPadding(0, dp(6), 0, dp(4)) })
        val sp = Store.p(this)
        val lastAt = sp.getLong("ram_last_at", 0L)
        if (lastAt > 0L) c.addView(tv("Lần dọn gần nhất lúc ${java.text.SimpleDateFormat("HH:mm").format(java.util.Date(lastAt))}: ${sp.getInt("ram_last_n", 0)} app, trống thêm khoảng ${sp.getInt("ram_last_freed", 0)} MB.", 12f, false, mut))
        val row = LinearLayout(this)
        fun add(b: Button) { val l = LinearLayout.LayoutParams(0, -2, 1f); l.leftMargin = dp(3); l.rightMargin = dp(3); row.addView(b, l) }
        add(seg("🧹 Dọn RAM ngay", true) {
            Toast.makeText(this, "Đang dọn…", Toast.LENGTH_SHORT).show()
            Thread {
                val r = try { Ram.clean(this) } catch (_: Throwable) { Pair(0, 0) }
                runOnUiThread {
                    Toast.makeText(this, "Đã dọn ${r.first} app, trống thêm khoảng ${r.second} MB", Toast.LENGTH_LONG).show()
                    if (tab == 9) buildSettings()
                }
            }.start()
        })
        add(seg("Làm mới", false) { buildSettings() })
        c.addView(row, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(8) })
        c.addView(btn("📋 Xem app đang chạy nền") { showRunning() })
        val sw = Switch(this)
        sw.text = "Tự dọn khi RAM trống ít"
        sw.textSize = 15f
        sw.isChecked = sp.getBoolean("ram_auto", false)
        sw.setOnCheckedChangeListener { _, v -> sp.edit().putBoolean("ram_auto", v).apply(); buildSettings() }
        c.addView(sw, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(8) })
        if (sw.isChecked) {
            val cur = sp.getInt("ram_pct", 15)
            val r2 = LinearLayout(this)
            for (m in intArrayOf(10, 15, 20, 25)) {
                val b = seg("< $m%", m == cur) { sp.edit().putInt("ram_pct", m).apply(); buildSettings() }
                val l = LinearLayout.LayoutParams(0, -2, 1f); l.rightMargin = dp(4); r2.addView(b, l)
            }
            r2.addView(seg(if (cur !in intArrayOf(10, 15, 20, 25)) "< $cur% ✎" else "Khác…", cur !in intArrayOf(10, 15, 20, 25)) {
                askNum("Tự dọn khi RAM trống dưới bao nhiêu %?", "Từ 5 đến 50", cur, 5, 50) { sp.edit().putInt("ram_pct", it).apply(); buildSettings() }
            }, LinearLayout.LayoutParams(0, -2, 1f))
            c.addView(r2, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(6) })
            c.addView(tv("Tau kiểm tra mỗi 10 giây khi màn hình bật, dọn tối đa 10 phút một lần.", 12f, false, mut))
        }
        c.addView(tv("Tau chỉ dọn các app tải thêm đang chạy nền. Không đụng tới app nghe nhạc, xem video, bản đồ, bàn phím, màn hình chính và app hệ thống. App bị dọn sẽ mở lại từ đầu, và hệ thống có thể tự khởi động lại một số app sau đó, nên RAM trống đôi khi tăng ít hơn mong đợi. Android không cho xem RAM từng app khác.", 12f, false, mut).also { it.setPadding(0, dp(8), 0, 0) })
    }

    /** Danh sách app có thể đang chạy nền; chạm một app để dọn hoặc luôn giữ lại. */
    private fun showRunning() {
        Toast.makeText(this, "Đang lấy danh sách…", Toast.LENGTH_SHORT).show()
        Thread {
            val rows = try { Ram.running(this) } catch (_: Throwable) { emptyList() }
            val exact = Ram.hasDump(this)
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                val fmtT = java.text.SimpleDateFormat("HH:mm")
                val labels = rows.take(25).map { r ->
                    (if (r.kept) "🔒 " else "") + r.label + "  ·  " + (if (exact && r.mb > 0) "${r.mb} MB" else if (r.lastUsed > 0) "dùng lúc ${fmtT.format(java.util.Date(r.lastUsed))}" else "")
                }
                val note = if (exact) "Xếp theo RAM thật. Chạm một app để dọn hoặc giữ lại." else
                    "Android không cho app đọc RAM của app khác, nên đây là các app bạn mở trong 6 giờ qua (có thể còn chạy nền), xếp theo lần dùng gần nhất.\n\nMuốn xem RAM thật: cắm máy vào máy tính, bật gỡ lỗi USB rồi chạy một lần lệnh:\nadb shell pm grant com.cuatoi.app android.permission.DUMP"
                val b = AlertDialog.Builder(this).setTitle("App đang chạy nền")
                if (rows.isEmpty()) b.setMessage("Không có app nào để liệt kê. Hãy cấp quyền xem thời gian dùng app cho Tau.\n\n$note")
                else b.setItems(labels.toTypedArray()) { _, i ->
                    val r = rows[i]
                    AlertDialog.Builder(this).setTitle(r.label)
                        .setMessage(if (r.kept) "App này đang được giữ lại, Tau sẽ không dọn nó." else "Dọn sẽ tắt tiến trình nền của app này.")
                        .setPositiveButton("Dọn app này") { _, _ -> Ram.kill(this, r.pkg); Toast.makeText(this, "Đã yêu cầu dọn ${r.label}", Toast.LENGTH_SHORT).show() }
                        .setNeutralButton(if (r.kept) "Bỏ giữ lại" else "Luôn giữ lại") { _, _ -> Ram.setKeep(this, r.pkg, !r.kept) }
                        .setNegativeButton("Đóng", null).show()
                }
                if (rows.isNotEmpty()) b.setMessage(note)
                b.setNegativeButton("Đóng", null).show()
            }
        }.start()
    }

    private fun permCard(ll: LinearLayout) {
        val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        val pm = getSystemService(POWER_SERVICE) as android.os.PowerManager
        val items = listOf(
            Triple("Thông báo", nm.areNotificationsEnabled(), { startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)) }),
            Triple("Hiển thị trên app khác", Settings.canDrawOverlays(this), { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) }),
            Triple("Xem thời gian dùng app", Usage.hasAccess(this), { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }),
            Triple("Hỗ trợ tiếp cận (khoá lướt Shorts, chạy bền)", AccessService.inst != null, { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }),
            Triple("Không hạn chế pin", pm.isIgnoringBatteryOptimizations(packageName), { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) })
        )
        val bad = items.count { !it.second }
        val c = foldCard(ll, "Quyền của Tau", if (bad == 0) "Đã đủ quyền ✓" else "Còn thiếu $bad quyền")
        for ((name, ok, go) in items) {
            val r = LinearLayout(this)
            r.gravity = Gravity.CENTER_VERTICAL
            r.setPadding(0, dp(6), 0, dp(6))
            r.addView(tv((if (ok) "✅  " else "⚠️  ") + name, 14f, !ok), LinearLayout.LayoutParams(0, -2, 1f))
            val b = seg(if (ok) "Xem" else "Cấp quyền", !ok) { go() }
            r.addView(b, LinearLayout.LayoutParams(-2, -2))
            c.addView(r)
        }
        c.addView(tv("Trên Xiaomi/Redmi (HyperOS), vào Cài đặt → Ứng dụng → Tau → Quyền khác, bật thêm \"Hiển thị trên màn hình khoá\", \"Hiển thị cửa sổ bật lên khi chạy nền\" và \"Tự khởi động\" để báo thức và hộp thoại hiện đúng lúc. Hệ thống không cho app biết các quyền này đã bật chưa.", 12f, false, mut))
        c.addView(btn("Mở trang quyền của Tau") { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) })
    }


    private fun buildSettings() {
        val ll = lSet
        ll.removeAllViews()
        ll.addView(head("Cài đặt"))
        val ttl = tv("Cài đặt", 22f, true)
        ttl.setPadding(0, dp(8), 0, dp(10))
        ll.addView(ttl)
        updateRow(ll)
        permCard(ll)
        ramCard(ll)
        focusSettings(ll) { buildSettings() }
        val alm = foldCard(ll, "Nhắc việc kiểu báo thức", "Mở toàn màn hình như báo thức thật")
        alm.addView(tv("Khi đến giờ nhắc, Tau mở toàn màn hình, bật chuông và rung như báo thức thật để bạn không bỏ lỡ.", 12f, false, mut))
        val asw = Switch(this)
        asw.text = "Bật nhắc việc toàn màn hình"
        asw.textSize = 15f
        asw.isChecked = Store.p(this).getBoolean("big_alert", true)
        asw.setOnCheckedChangeListener { _, v -> Store.p(this).edit().putBoolean("big_alert", v).apply() }
        alm.addView(asw)
        alm.addView(btn("Thử ngay") { Notif.alarm(this, 4999, "Thử nhắc việc", "Đây là thông báo toàn màn hình của Tau.") })
        alm.addView(tv("Muốn hiện được khi đang dùng app khác hoặc khoá màn hình, hãy cấp quyền \"Hiển thị trên các ứng dụng khác\" và cho phép \"Thông báo toàn màn hình\" trong cài đặt app Tau.", 12f, false, mut))
        val wc = foldCard(ll, "Hiệu ứng thời tiết", "Mưa, tuyết, nắng, mây, sao")
        wc.addView(tv("Mưa, tuyết, nắng, mây, sao nhẹ nhàng phía sau trang chủ. \"Tự động\" lấy thời tiết thật theo thành phố (cần mạng, không cần quyền vị trí).", 12f, false, mut))
        val wcur = Store.p(this).getString("wx_mode", "auto") ?: "auto"
        val wopts = listOf("off" to "Tắt", "auto" to "Tự động", "rain" to "🌧 Mưa", "snow" to "❄ Tuyết", "sun" to "☀ Nắng", "cloud" to "☁ Mây", "stars" to "✨ Sao")
        for (rowOpts in listOf(wopts.take(4), wopts.drop(4))) {
            val wr = LinearLayout(this)
            for ((k, lbl) in rowOpts) {
                val b = seg(lbl, k == wcur) {
                    Store.p(this).edit().putString("wx_mode", k).apply()
                    buildSettings()
                }
                val lp3 = LinearLayout.LayoutParams(0, -2, 1f)
                lp3.rightMargin = dp(4)
                wr.addView(b, lp3)
            }
            wc.addView(wr, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(8) })
        }
        val cityBox = EditText(this)
        cityBox.setText(Store.p(this).getString("wx_city", "Hà Nội"))
        cityBox.hint = "Thành phố (cho chế độ Tự động)"
        cityBox.textSize = 14f
        cityBox.setSingleLine()
        wc.addView(cityBox, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(8) })
        wc.addView(btn("Lưu thành phố") {
            val v = cityBox.text.toString().trim().ifEmpty { "Hà Nội" }
            Store.p(this).edit().putString("wx_city", v).remove("wx_cache").apply()
            Toast.makeText(this, "Đã lưu: $v", Toast.LENGTH_SHORT).show()
        })
        val nc2 = foldCard(ll, "Nhắc việc chưa làm", "Nhắc lại đều đặn khi còn việc dở")
        nc2.addView(tv("Tau nhắc lại đều đặn khi còn việc chưa xong (từ 7:00 đến 23:00). Chọn khoảng cách giữa các lần nhắc.", 12f, false, mut))
        val nrow = LinearLayout(this)
        val cur2 = Store.p(this).getInt("nag_min", 0)
        val opts = (intArrayOf(0, 15, 30, 60, 120).toList() + (if (cur2 !in listOf(0, 15, 30, 60, 120)) listOf(cur2) else emptyList())).toIntArray()
        for (m in opts) {
            val b = seg(if (m == 0) "Tắt" else if (m < 60 || m % 60 != 0) "$m p" else "${m / 60} giờ", m == cur2) {
                Store.p(this).edit().putInt("nag_min", m).apply()
                Nag.schedule(this)
                buildSettings()
            }
            val lp2 = LinearLayout.LayoutParams(0, -2, 1f)
            lp2.rightMargin = dp(4)
            nrow.addView(b, lp2)
        }
        nrow.addView(seg("Khác…", false) {
            askNum("Nhắc lại sau bao nhiêu phút? (0 = tắt)", "Số phút", cur2, 0, 1440) { Store.p(this).edit().putInt("nag_min", it).apply(); Nag.schedule(this); buildSettings() }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        nc2.addView(nrow, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(10) })
        val dc = foldCard(ll, "Tệp tải xuống", "Xem, mở và dọn thư mục Tải xuống")
        dc.addView(tv("Xem, mở và dọn tệp trong thư mục Tải xuống.", 12f, false, mut))
        dc.addView(btn("Mở trình quản lý tệp") { showTab(8) })
        val st = card()
        val running = monitorOn()
        st.addView(
            tv(
                if (running) "● Bộ theo dõi đang chạy" else "● Bộ theo dõi chưa chạy",
                15f, true, if (running) Color.parseColor("#15803D") else Color.RED
            )
        )
        if (!running) {
            st.addView(tv("Redmi hay tắt ngầm khi bạn vuốt tắt app hoặc bị hạn chế pin. Bấm khởi động, rồi làm các bước ở mục Giữ chạy luôn bên dưới.", 12f, false, mut))
            st.addView(btn("Khởi động bộ theo dõi") {
                MonitorService.start(this)
                h.postDelayed({ buildSettings() }, 1500)
            })
        }
        if (!Settings.canDrawOverlays(this)) {
            st.addView(tv("Chưa cấp quyền hiển thị trên app khác. Quyền này bắt buộc để hiện ô thời gian và màn hình chặn.", 12f, false, Color.RED))
            st.addView(btn("Cấp quyền hiển thị trên app khác") {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            })
        }
        if (!Usage.hasAccess(this)) st.addView(btn("Cấp quyền xem thời gian dùng") { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) })
        if (running && Settings.canDrawOverlays(this) && Usage.hasAccess(this)) {
            st.addView(tv("Quyền đã đủ. " + (Store.p(this).getString("pill_state", null) ?: ""), 12f, false, mut))
        }
        ll.addView(st)

        val wf = foldCard(ll, "Cảnh báo dùng liên tục")
        wf.addView(tv("Khi bạn dùng liên tục một app giải trí quá số phút này, Tau gửi thông báo và nhắc lại sau mỗi chừng đó phút.", 12f, false, mut))
        val wmv = Store.warnMin(this)
        wf.addView(btn(if (wmv > 0) "Cảnh báo sau: $wmv phút" else "Đang tắt, bấm để đặt") {
            askNum("Cảnh báo sau bao nhiêu phút (0 = tắt)", "Số phút", wmv, 0, 240) { Store.p(this).edit().putInt("warn_min", it).apply(); buildSettings() }
        })

        val lk = foldCard(ll, "Thời gian khoá app")
        lk.addView(tv("Khi app bị chặn: màn hình chặn đếm ngược, hết đếm thì cho dùng, hết giờ dùng thì khoá lại. Âm thanh bị tắt trong lúc khoá.", 12f, false, mut))
        lk.addView(btn("Chờ trước khi mở: ${MonitorService.fmtSec(Store.waitSec(this))}") {
            askSec("Số giây chờ trước khi mở", Store.waitSec(this), 3, 600) { Store.setWaitSec(this, it); buildSettings() }
        })
        lk.addView(btn("Được dùng: ${MonitorService.fmtSec(Store.openSec(this))}") {
            askSec("Số giây được dùng trước khi khoá lại", Store.openSec(this), 10, 3600) { Store.setOpenSec(this, it); buildSettings() }
        })

        val oc = foldCard(ll, "Đồng hồ nhỏ trên màn hình")
        val osw = Switch(this)
        osw.text = "Hiện đồng hồ nhỏ khi dùng app"
        osw.textSize = 15f
        osw.isChecked = Store.p(this).getBoolean("overlay_on", true)
        osw.setOnCheckedChangeListener { _, v -> Store.p(this).edit().putBoolean("overlay_on", v).apply() }
        oc.addView(osw)
        oc.addView(tv("Hiện số phút bạn đã dùng app đó hôm nay ở góc màn hình, kèm giới hạn nếu có.", 12f, false, mut))
        val posNames = arrayOf("Trên phải", "Trên trái", "Dưới phải", "Dưới trái")
        val pos = Store.p(this).getInt("overlay_pos", 0)
        oc.addView(btn("Vị trí: ${posNames[pos]}") {
            Store.p(this).edit().putInt("overlay_pos", (pos + 1) % 4).apply()
            buildSettings()
        })

        val dg = foldCard(ll, "Nhật ký app")
        val slog = Store.p(this).getString("svc_log", null)
        if (slog != null) dg.addView(tv("Nhật ký:\n$slog", 11f, false, mut))
        val lastPkg = Store.p(this).getString("last_pkg", null)
        val lastT = Store.p(this).getLong("last_t", 0L)
        dg.addView(tv(if (lastPkg == null) "Chưa ghi nhận app nào." else "App gần nhất: ${T.hms(lastT)} · $lastPkg", 12f, false, mut))
        val err = Store.p(this).getString("last_err", null)
        if (err != null) dg.addView(tv("Lỗi gần nhất: $err", 12f, false, Color.RED))
        dg.addView(tv("Ô thời gian: " + (Store.p(this).getString("pill_state", null) ?: "chưa có thông tin"), 12f, false, mut))
        val dl = Store.dbgText(this)
        dg.addView(tv("Nhật ký chặn (mới nhất ở dưới):\n" + (if (dl.isEmpty()) "(trống)" else dl.split("\n").takeLast(40).joinToString("\n")), 10f, false, mut))
        dg.addView(btn("Sao chép nhật ký chặn") {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("tau", Store.dbgText(this)))
            Toast.makeText(this, "Đã sao chép, dán vào tin nhắn gửi mình", Toast.LENGTH_LONG).show()
        })
        dg.addView(btn("Xoá nhật ký chặn") {
            Store.dbgClear(this)
            buildSettings()
        })
        dg.addView(btn("Hiện thử ô thời gian") {
            val svc = MonitorService.inst
            if (svc == null) {
                Toast.makeText(this, "Bộ theo dõi chưa chạy. Bấm Khởi động bộ theo dõi.", Toast.LENGTH_LONG).show()
            } else {
                svc.demo()
                Toast.makeText(this, "Nhìn ô cam ở góc màn hình trong vài giây", Toast.LENGTH_LONG).show()
            }
        })

        val ac = foldCard(ll, "Trợ năng (khuyên bật)")
        val accOn = AccessService.inst != null
        ac.addView(tv(if (accOn) "✅ Đang bật. Tau được hệ thống bảo vệ tốt hơn khi bạn mở app nặng như TikTok." else "Đang tắt. Bật để Tau ít bị hệ thống tắt khi mở TikTok, YouTube. Tau chỉ đọc tên app đang mở, không đọc nội dung màn hình.", 12f, false, if (accOn) deep else mut))
        ac.addView(tv("Cách bật: bấm nút dưới → Ứng dụng đã tải xuống → Tau → bật. Nếu máy báo \"Cài đặt bị hạn chế\": vào Cài đặt → Ứng dụng → Tau → dấu ⋮ góc trên → Cho phép cài đặt bị hạn chế, rồi bật lại.", 12f, false, mut))
        ac.addView(btn("Mở cài đặt Trợ năng") {
            openFirst(listOf(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
        })
        ac.addView(btn("Mở thông tin app Tau (để cho phép cài đặt bị hạn chế)") {
            try {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            } catch (e: Exception) {
            }
        })

        val kc = foldCard(ll, "Giữ chạy luôn (Redmi)")
        kc.addView(tv("1. Mở màn hình đa nhiệm, nhấn giữ thẻ Tau và bấm biểu tượng khoá.\n2. Bật Tự khởi động cho Tau.\n3. Đặt Tiết kiệm pin của Tau là Không hạn chế.\nSau đó đừng vuốt tắt Tau khỏi màn hình đa nhiệm.", 12f, false, mut))
        kc.addView(btn("Mở cài đặt Tự khởi động") {
            openFirst(listOf(Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))))
        })
        kc.addView(btn("Mở cài đặt pin của Tau") {
            openFirst(
                listOf(
                    Intent().setComponent(ComponentName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"))
                        .putExtra("package_name", packageName).putExtra("package_label", "Tau")
                )
            )
        })

        aboutCard(ll)
    }

    /** Giới thiệu, bản quyền và quyền riêng tư. Tên chủ sở hữu viết cứng trong mã, người dùng không sửa hay xoá được trong app. */
    private fun aboutCard(ll: LinearLayout) {
        val c = card()
        c.addView(tv("Giới thiệu & bản quyền", 16f, true))
        val ver = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "" } catch (e: Exception) { "" }
        c.addView(tv("Tau" + (if (ver.isNotEmpty()) " · phiên bản $ver" else ""), 13f, false, mut))
        val own = tv("Chủ sở hữu: $OWNER_NAME", 15f, true)
        own.setPadding(0, dp(8), 0, 0)
        c.addView(own)
        val mail = tv("✉ Liên hệ chủ sở hữu: $OWNER_EMAIL", 13f, true, deep)
        mail.setPadding(0, dp(4), 0, dp(4))
        mail.setOnClickListener { mailOwner() }
        c.addView(mail)
        val ls = LicenseGate.status(this)
        c.addView(tv(if (ls is LicenseGate.S.Ok) (if (ls.daysLeft > 36500) "🔑 Key vĩnh viễn (chủ sở hữu)." else "🔑 Key còn ${ls.daysLeft} ngày.") else "🔑 Chưa có key hợp lệ.", 12f, false, mut))
        val off = OwnerGuard.official(this)
        c.addView(
            tv(
                if (off) "✅ Bản chính thức do $OWNER_NAME phát hành." else "⚠ Đây KHÔNG phải bản chính thức của $OWNER_NAME (đã bị chỉnh sửa hoặc ký lại). Hãy tải bản gốc từ chủ sở hữu.",
                12f, true, if (off) Color.parseColor("#15803D") else Color.RED
            )
        )
        val note = RemoteConfig.notice(this)
        if (note.isNotEmpty()) {
            val nt = tv("📢 Thông báo từ chủ sở hữu: $note", 13f, false)
            nt.setPadding(0, dp(8), 0, 0)
            c.addView(nt)
        }
        c.addView(tv("© $COPYRIGHT_YEAR $OWNER_NAME. Bảo lưu mọi quyền. Không được sao chép, sửa đổi, phát hành lại hoặc dùng cho mục đích thương mại khi chưa có sự đồng ý bằng văn bản của chủ sở hữu.", 12f, false, mut))
        val pv = tv("Quyền riêng tư", 14f, true)
        pv.setPadding(0, dp(10), 0, 0)
        c.addView(pv)
        c.addView(
            tv(
                "• Dữ liệu (thời gian dùng, ghi chú, từ vựng, chi tiêu, thông tin cá nhân...) chỉ lưu trên máy bạn, Tau không gửi đi đâu.\n" +
                    "• Quyền xem thời gian dùng app: để thống kê và giới hạn.\n" +
                    "• Quyền hiển thị trên app khác: để hiện ô thời gian và màn hình chặn.\n" +
                    "• Quyền Trợ năng (nếu bạn bật): chỉ đọc tên app đang mở, không đọc nội dung màn hình.\n" +
                    "• Nhật ký app chỉ được gửi khi chính bạn bấm sao chép và gửi.\n" +
                    "• Thỉnh thoảng Tau tải một tệp cấu hình công khai của chủ sở hữu (thông báo, nhắc cập nhật, tạm tắt tính năng). Tau không gửi dữ liệu nào của bạn lên.\n" +
                    "• Tính calo và lời khuyên sức khoẻ chỉ là ước tính, không thay thế bác sĩ.",
                12f, false, mut
            )
        )
        ll.addView(c)
    }

    companion object {
        const val OWNER_NAME = "Nguyễn Tuấn Minh"
        const val COPYRIGHT_YEAR = "2026"
        const val OWNER_EMAIL = "ripminh1209@gmail.com"
    }

    private fun editEnt() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(20), dp(8), dp(20), 0)
        val et = EditText(this)
        et.inputType = InputType.TYPE_CLASS_NUMBER
        et.hint = "Số phút mỗi ngày, để trống = tắt"
        val cur = Store.entLimit(this)
        if (cur > 0) et.setText(cur.toString())
        box.addView(et)
        AlertDialog.Builder(this)
            .setTitle("Hẹn giờ giải trí")
            .setView(box)
            .setPositiveButton("Lưu") { _, _ ->
                Store.setEntLimit(this, et.text.toString().toIntOrNull() ?: 0)
                refresh()
            }
            .setNegativeButton("Huỷ", null)
            .show()
    }

    private fun pickEnt() {
        val names = Array(apps.size) { apps[it].label }
        val checked = BooleanArray(apps.size) { Ent.isEnt(this, apps[it].pkg) }
        AlertDialog.Builder(this)
            .setTitle("App tính là giải trí")
            .setMultiChoiceItems(names, checked) { _, i, v -> checked[i] = v }
            .setPositiveButton("Lưu") { _, _ ->
                Ent.saveChoice(this, apps.map { it.pkg }, checked)
                refresh()
            }
            .setNegativeButton("Huỷ", null)
            .show()
    }

    private fun askNum(title: String, hint: String, cur: Int, min: Int, max: Int, ok: (Int) -> Unit) {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(20), dp(8), dp(20), 0)
        val et = EditText(this)
        et.inputType = InputType.TYPE_CLASS_NUMBER
        et.hint = hint
        if (cur > 0) et.setText(cur.toString())
        box.addView(et)
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(box)
            .setPositiveButton("Lưu") { _, _ ->
                ok(Math.max(min, Math.min(max, et.text.toString().toIntOrNull() ?: 0)))
            }
            .setNegativeButton("Huỷ", null)
            .show()
    }

    private fun askSec(title: String, cur: Int, min: Int, max: Int, ok: (Int) -> Unit) {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(20), dp(8), dp(20), 0)
        val et = EditText(this)
        et.inputType = InputType.TYPE_CLASS_NUMBER
        et.hint = "Từ $min đến $max"
        et.setText(cur.toString())
        box.addView(et)
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(box)
            .setPositiveButton("Lưu") { _, _ ->
                val v = et.text.toString().toIntOrNull() ?: cur
                ok(Math.max(min, Math.min(max, v)))
            }
            .setNegativeButton("Huỷ", null)
            .show()
    }

    /* ---------- Tab 3: Sức khoẻ ---------- */
    private fun buildHealth() {
        val ll = lHealth
        ll.removeAllViews()
        ll.addView(head("Nhắc sức khoẻ"))
        val top = card()
        top.addView(tv("Thông báo hiện trong khung giờ bạn chọn. Trên Redmi, hãy bật Tự khởi động và đặt Tiết kiệm pin là Không hạn chế để nhắc đúng giờ.", 12f, false, mut))
        if (needNotifPerm()) top.addView(btn("Cho phép thông báo") { askNotif() })
        top.addView(btn("Gửi thử một thông báo") {
            askNotif()
            Notif.show(this, 1, "Tau", "Thông báo hoạt động bình thường.")
        })
        ll.addView(top)

        val list = Health.load(this)
        for (r in list) {
            val c = card()
            val sw = Switch(this)
            sw.text = r.name
            sw.textSize = 16f
            sw.isChecked = r.on
            sw.setOnCheckedChangeListener { _, v ->
                r.on = v
                Health.save(this, list)
                Health.schedule(this, r)
                if (v) askNotif()
            }
            c.addView(sw)
            val sum = if (r.interval >= 1440) "Mỗi ngày lúc ${T.mm(r.start)}" else "Mỗi ${r.interval} phút, từ ${T.mm(r.start)} đến ${T.mm(r.end)}"
            c.addView(tv(sum, 13f, false, mut))
            c.addView(tv(r.msg, 13f))
            c.addView(btn("Chỉnh") { editHealth(r, list) })
            ll.addView(c)
        }
    }

    private fun editHealth(r: Hr, list: List<Hr>) {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(20), dp(8), dp(20), 0)
        val daily = r.interval >= 1440
        var st = r.start
        var en = r.end

        val iv = EditText(this)
        iv.inputType = InputType.TYPE_CLASS_NUMBER
        iv.hint = "Lặp lại mỗi (phút)"
        iv.setText(r.interval.toString())
        if (!daily) box.addView(iv)

        val b1 = Button(this)
        b1.isAllCaps = false
        b1.text = (if (daily) "Giờ nhắc: " else "Từ: ") + T.mm(st)
        b1.setOnClickListener {
            TimePickerDialog(this, { _, hh, mm ->
                st = hh * 60 + mm
                b1.text = (if (daily) "Giờ nhắc: " else "Từ: ") + T.mm(st)
            }, st / 60, st % 60, true).show()
        }
        box.addView(b1)

        val b2 = Button(this)
        b2.isAllCaps = false
        b2.text = "Đến: " + T.mm(en)
        b2.setOnClickListener {
            TimePickerDialog(this, { _, hh, mm ->
                en = hh * 60 + mm
                b2.text = "Đến: " + T.mm(en)
            }, en / 60, en % 60, true).show()
        }
        if (!daily) box.addView(b2)

        val msg = EditText(this)
        msg.hint = "Nội dung nhắc"
        msg.setText(r.msg)
        box.addView(msg)

        AlertDialog.Builder(this)
            .setTitle(r.name)
            .setView(box)
            .setPositiveButton("Lưu") { _, _ ->
                if (!daily) r.interval = Math.max(5, iv.text.toString().toIntOrNull() ?: r.interval)
                r.start = st
                r.end = if (daily) st else en
                if (msg.text.toString().isNotBlank()) r.msg = msg.text.toString()
                Health.save(this, list)
                Health.schedule(this, r)
                buildHealth()
            }
            .setNegativeButton("Huỷ", null)
            .show()
    }
}
