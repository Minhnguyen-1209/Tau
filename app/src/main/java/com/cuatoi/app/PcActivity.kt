package com.cuatoi.app

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

/** 💻 Máy tính: liên kết với Tau trên Windows để xem thời gian dùng, đồng bộ tập trung, hẹn giờ giải trí và đặt luật chặn từ xa. */
class PcActivity : Activity() {
    private val ink = Color.parseColor("#1F2937"); private val mut = Color.parseColor("#7A6F66")
    private val orange = Color.parseColor("#F26B1D"); private val deep = Color.parseColor("#C2410C")
    private lateinit var body: LinearLayout
    private val h = android.os.Handler(android.os.Looper.getMainLooper())
    private var loading = false

    private val ENT = listOf("steam", "epicgameslauncher", "riotclientservices", "leagueclient", "valorant", "minecraft", "robloxplayerbeta", "genshinimpact",
        "discord", "telegram", "zalo", "messenger", "tiktok", "spotify", "netflix", "vlc", "potplayermini64", "kmplayer", "twitch")

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun tv(t: String, sz: Float, bold: Boolean = false, col: Int = ink): TextView {
        val x = TextView(this); x.text = t; x.textSize = sz; x.setTextColor(col); if (bold) x.typeface = Typeface.DEFAULT_BOLD; return x
    }
    private fun bg(col: Int, r: Int, stroke: Int = 0): GradientDrawable {
        val g = GradientDrawable(); g.setColor(col); g.cornerRadius = dp(r).toFloat(); if (stroke != 0) g.setStroke(dp(1), stroke); return g
    }
    private fun btn(t: String, primary: Boolean = false, f: () -> Unit): Button {
        val b = Button(this); b.text = t; b.isAllCaps = false; b.stateListAnimator = null; b.textSize = 13f
        b.setTextColor(if (primary) Color.WHITE else ink)
        b.background = bg(if (primary) orange else Color.parseColor("#F4EAE2"), 16)
        b.minHeight = 0; b.minimumHeight = 0; b.minWidth = 0; b.minimumWidth = 0
        b.setPadding(dp(12), dp(9), dp(12), dp(9)); b.setOnClickListener { f() }; return b
    }
    private fun card(): LinearLayout {
        val l = LinearLayout(this); l.orientation = LinearLayout.VERTICAL
        l.background = bg(Color.WHITE, 22, Color.parseColor("#EADFD5")); l.setPadding(dp(16), dp(14), dp(16), dp(14))
        body.addView(l, LinearLayout.LayoutParams(-1, -2).also { it.bottomMargin = dp(12) }); return l
    }
    private fun row(vararg v: View): LinearLayout {
        val r = LinearLayout(this); r.gravity = Gravity.CENTER_VERTICAL
        for (x in v) r.addView(x, LinearLayout.LayoutParams(0, -2, 1f).also { it.leftMargin = dp(3); it.rightMargin = dp(3) })
        return r
    }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
    private fun bg(f: () -> Unit) { Thread { try { f() } catch (_: Throwable) {} }.start() }
    private fun ui(f: () -> Unit) = runOnUiThread { if (!isFinishing) f() }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val root = LinearLayout(this); root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Color.parseColor("#FAF5F0"))
        val top = LinearLayout(this); top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(dp(12), dp(36), dp(12), dp(8))
        val back = tv("←", 22f, true, deep); back.setPadding(dp(8), dp(4), dp(14), dp(4)); back.setOnClickListener { finish() }
        top.addView(back)
        top.addView(tv("💻 Máy tính", 20f, true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(btn("Làm mới") { refresh(true) })
        root.addView(top)
        val sv = ScrollView(this)
        body = LinearLayout(this); body.orientation = LinearLayout.VERTICAL; body.setPadding(dp(16), dp(4), dp(16), dp(40))
        sv.addView(body); root.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        render()
        if (Link.paired(this)) refresh(false)
    }

    /** Hỏi máy tính trạng thái mới nhất ở luồng phụ rồi vẽ lại. */
    private fun refresh(manual: Boolean) {
        if (!Link.paired(this) || loading) return
        loading = true
        if (manual) toast("Đang hỏi máy tính…")
        val app = applicationContext
        bg {
            val r = Link.get(app)
            loading = false
            ui {
                if (manual) toast(if (r != null) "Đã cập nhật" else "Chưa thấy máy tính. Hãy mở Tau trên máy tính, kiểm tra mạng rồi thử lại.")
                render()
            }
        }
    }

    private fun send(cmd: JSONObject, ok: String) {
        val app = applicationContext
        toast("Đang gửi…")
        bg {
            val r = Link.request(app, cmd)
            ui { toast(if (r != null) ok else "Không liên lạc được với máy tính. Hãy mở Tau trên máy tính rồi thử lại."); render() }
        }
    }

    private fun askText(title: String, hint: String, cur: String, ok: (String) -> Unit) {
        val et = EditText(this); et.hint = hint; et.setText(cur); et.setSingleLine()
        val box = LinearLayout(this); box.setPadding(dp(20), dp(8), dp(20), 0); box.addView(et, LinearLayout.LayoutParams(-1, -2))
        AlertDialog.Builder(this).setTitle(title).setView(box).setPositiveButton("Lưu") { _, _ -> ok(et.text.toString().trim()) }.setNegativeButton("Huỷ", null).show()
    }

    private fun askMin(title: String, cur: Int, min: Int, max: Int, ok: (Int) -> Unit) {
        val et = EditText(this); et.inputType = InputType.TYPE_CLASS_NUMBER; et.hint = "Số phút"; if (cur > 0) et.setText(cur.toString())
        val box = LinearLayout(this); box.setPadding(dp(20), dp(8), dp(20), 0); box.addView(et, LinearLayout.LayoutParams(-1, -2))
        AlertDialog.Builder(this).setTitle(title).setView(box).setPositiveButton("OK") { _, _ ->
            ok((et.text.toString().toIntOrNull() ?: 0).coerceIn(min, max))
        }.setNegativeButton("Huỷ", null).show()
    }

    private fun fmtSec(s: Long): String { val m = s / 60; return if (m >= 60) "${m / 60}g${(m % 60).toString().padStart(2, '0')}p" else "${m}p" }

    private fun list(a: JSONArray?): List<String> = (0 until (a?.length() ?: 0)).map { a!!.getString(it) }

    private fun render() {
        body.removeAllViews()
        if (!Link.paired(this)) { renderUnpaired(); return }
        val st = Link.lastState(this)
        val at = Link.stateAt(this)
        val now = System.currentTimeMillis()

        // Trạng thái kết nối
        val c0 = card()
        val fresh = st != null && now - at < 15 * 60_000L
        val via = when (Link.via(this)) { "lan" -> "mạng nhà"; "net" -> "Internet"; else -> "" }
        c0.addView(tv(if (fresh) "🟢 Đã kết nối" + (if (via.isNotEmpty()) " qua $via" else "") else if (st != null) "⚪ Lần cuối thấy máy tính lúc ${SimpleDateFormat("HH:mm d/M", Locale("vi")).format(Date(at))}" else "⚪ Chưa thấy máy tính", 16f, true))
        if (st != null && !st.optBoolean("win", true)) c0.addView(tv("Tau trên máy tính chưa đo được chương trình đang dùng (chỉ chạy trên Windows).", 12f, false, mut))
        if (st == null) c0.addView(tv("Hãy mở Tau trên máy tính (đang chạy ở khay hệ thống cũng được) và bật mạng. Lần đầu có thể mất vài chục giây.", 13f, false, mut))
        c0.addView(tv("Bộ tập trung và luật chặn nằm trên máy tính; điện thoại chỉ điều khiển và xem.", 12f, false, mut).also { it.setPadding(0, dp(4), 0, 0) })
        if (st == null) return renderFoot()

        // Thời gian dùng hôm nay
        val c1 = card()
        c1.addView(tv("🕒 Hôm nay trên máy tính: ${fmtSec(st.optLong("total"))}", 16f, true))
        val top = st.optJSONArray("top")
        if (top == null || top.length() == 0) c1.addView(tv("Chưa có số liệu.", 13f, false, mut))
        else {
            val mx = (0 until top.length()).maxOf { top.getJSONObject(it).optLong("s") }.coerceAtLeast(1L)
            for (i in 0 until top.length()) {
                val o = top.getJSONObject(i)
                val r = LinearLayout(this); r.gravity = Gravity.CENTER_VERTICAL; r.setPadding(0, dp(5), 0, 0)
                r.addView(tv(o.optString("p"), 13f), LinearLayout.LayoutParams(0, -2, 1f))
                r.addView(tv(fmtSec(o.optLong("s")), 13f, true, deep))
                c1.addView(r)
                val bar = View(this); bar.background = bg(Color.parseColor("#F5DFC9"), 3)
                c1.addView(bar, LinearLayout.LayoutParams((resources.displayMetrics.widthPixels * 0.7f * o.optLong("s") / mx).toInt().coerceAtLeast(dp(4)), dp(4)))
            }
        }

        // Tập trung
        val c2 = card()
        val f = st.optJSONObject("focus")
        val fEnd = f?.optLong("end") ?: 0L
        c2.addView(tv("🎯 Tập trung", 16f, true))
        c2.addView(tv(if (fEnd > now) "Máy tính đang tập trung, còn khoảng ${(fEnd - now + 59999L) / 60000L} phút." else "Máy tính chưa tập trung.", 13f, false, mut).also { it.setPadding(0, dp(2), 0, dp(6)) })
        val fr = LinearLayout(this)
        for (m in intArrayOf(15, 25, 45, 60)) fr.addView(btn("$m") { startFocus(m) }, LinearLayout.LayoutParams(0, -2, 1f).also { it.leftMargin = dp(3); it.rightMargin = dp(3) })
        fr.addView(btn("Khác") { askMin("Tập trung bao nhiêu phút?", 0, 1, 720) { startFocus(it) } }, LinearLayout.LayoutParams(0, -2, 1f).also { it.leftMargin = dp(3); it.rightMargin = dp(3) })
        c2.addView(fr)
        c2.addView(tv("Bấm số phút để tập trung trên cả điện thoại và máy tính (nếu điện thoại đã chọn app cần chặn).", 12f, false, mut).also { it.setPadding(0, dp(6), 0, dp(4)) })
        if (fEnd > now || Store.focusEnd(this) > now) c2.addView(btn("Dừng tập trung trên máy tính") { stopPcFocus() })

        // Giải trí
        val c3 = card()
        val e = st.optJSONObject("ent")
        val eEnd = maxOf(e?.optLong("end") ?: 0L, 0L)
        c3.addView(tv("🎮 Hẹn giờ giải trí chung", 16f, true))
        c3.addView(tv(if (eEnd > now) "Còn khoảng ${(eEnd - now + 59999L) / 60000L} phút (tính cho cả hai máy)." else "Chưa hẹn giờ. Hết giờ cả điện thoại và máy tính đều báo.", 13f, false, mut).also { it.setPadding(0, dp(2), 0, dp(6)) })
        val er = LinearLayout(this)
        for (m in intArrayOf(15, 30, 45, 60)) er.addView(btn("$m") { EntTimer.start(this, m); afterLocal(); }, LinearLayout.LayoutParams(0, -2, 1f).also { it.leftMargin = dp(3); it.rightMargin = dp(3) })
        er.addView(btn("Khác") { askMin("Giải trí bao nhiêu phút?", 0, 1, 720) { EntTimer.start(this, it); afterLocal() } }, LinearLayout.LayoutParams(0, -2, 1f).also { it.leftMargin = dp(3); it.rightMargin = dp(3) })
        c3.addView(er)
        if (eEnd > now || EntTimer.running(this)) c3.addView(btn("Dừng hẹn giờ") { EntTimer.cancel(this); afterLocal() })

        // Chặn app
        renderBlock(st)
        renderFoot()
    }

    /** Sau khi đổi trạng thái ở điện thoại: nếu tắt đồng bộ thì gửi thẳng, rồi vẽ lại. */
    private fun afterLocal() {
        val sp = Store.p(this)
        val app = applicationContext
        if (!sp.getBoolean("link_sync_ent", true)) {
            val e = EntTimer.endAt(app)
            send(JSONObject().put("t", "ent").put("end", if (e > System.currentTimeMillis()) e else 0L).put("ev", sp.getLong("ent_fv", System.currentTimeMillis())), "Đã gửi cho máy tính")
        } else {
            toast("Đã đặt. Máy tính sẽ nhận trong giây lát.")
            h.postDelayed({ if (!isFinishing) refresh(false) }, 4000)
            render()
        }
    }

    private fun startFocus(m: Int) {
        val app = applicationContext
        val sp = Store.p(app)
        val localOk = Store.focusApps(app).isNotEmpty() && Store.startFocusNow(app, m)
        if (localOk && sp.getBoolean("link_sync_focus", true)) {
            toast("Đã bắt đầu $m phút trên điện thoại, máy tính sẽ theo trong giây lát.")
            h.postDelayed({ if (!isFinishing) refresh(false) }, 4000)
            render()
        } else {
            val end = System.currentTimeMillis() + m * 60000L
            send(JSONObject().put("t", "focus").put("end", end).put("fv", System.currentTimeMillis()),
                if (localOk) "Đã bắt đầu tập trung $m phút trên cả hai" else "Đã bắt đầu $m phút trên máy tính (điện thoại chưa chọn app cần chặn nên chỉ chạy trên máy tính)")
        }
    }

    private fun stopPcFocus() {
        val app = applicationContext
        if (Store.focusEnd(app) > System.currentTimeMillis()) toast("Phiên trên điện thoại vẫn chạy. Muốn dừng cả hai, hãy dừng trong tab Tập trung.")
        send(JSONObject().put("t", "focus").put("end", 0L).put("fv", System.currentTimeMillis()), "Đã dừng tập trung trên máy tính")
    }

    private fun renderBlock(st: JSONObject) {
        val c = card()
        c.addView(tv("🚫 Chặn chương trình trên máy tính", 16f, true))
        val fa = ArrayList(list(st.optJSONArray("focusApps")))
        val rules = st.optJSONArray("rules") ?: JSONArray()
        val known = list(st.optJSONArray("known"))

        c.addView(tv("Bị chặn khi đang tập trung", 13f, true, deep).also { it.setPadding(0, dp(8), 0, dp(2)) })
        if (fa.isEmpty()) c.addView(tv("Chưa có chương trình nào.", 13f, false, mut))
        for (p in fa) {
            val r = LinearLayout(this); r.gravity = Gravity.CENTER_VERTICAL
            r.addView(tv(p, 14f), LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(tv("✕", 16f, true, Color.parseColor("#B91C1C")).also { it.setPadding(dp(12), dp(6), dp(4), dp(6)); it.setOnClickListener { _ -> saveRules(rules, fa.filter { x -> x != p }) } })
            c.addView(r)
        }
        c.addView(row(
            btn("＋ Thêm") { pick("Chặn khi tập trung", known, fa) { sel -> saveRules(rules, fa + sel.filter { x -> fa.none { y -> y.equals(x, true) } }) } },
            btn("⚡ Chặn nhanh giải trí") {
                val add = ENT.filter { x -> fa.none { y -> y.equals(x, true) } }
                saveRules(rules, fa + add)
            }
        ), LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(6) })

        c.addView(tv("Giới hạn thời gian mỗi ngày", 13f, true, deep).also { it.setPadding(0, dp(14), 0, dp(2)) })
        if (rules.length() == 0) c.addView(tv("Chưa đặt giới hạn.", 13f, false, mut))
        for (i in 0 until rules.length()) {
            val o = rules.getJSONObject(i)
            val r = LinearLayout(this); r.gravity = Gravity.CENTER_VERTICAL
            r.addView(tv(o.optString("p"), 14f), LinearLayout.LayoutParams(0, -2, 1f))
            val mins = o.optInt("min")
            val t = tv(if (mins == 0) "chặn hẳn" else "$mins phút", 13f, true, deep)
            t.setPadding(dp(10), dp(6), dp(10), dp(6)); t.background = bg(Color.parseColor("#F5DFC9"), 12)
            t.setOnClickListener { askMin("${o.optString("p")}: tối đa bao nhiêu phút mỗi ngày? (0 = chặn hẳn)", mins, 0, 1440) { v ->
                saveRules(replaceRule(rules, i, v), fa) } }
            r.addView(t)
            r.addView(tv("✕", 16f, true, Color.parseColor("#B91C1C")).also { it.setPadding(dp(12), dp(6), dp(4), dp(6)); it.setOnClickListener { _ -> saveRules(replaceRule(rules, i, -1), fa) } })
            c.addView(r)
        }
        c.addView(btn("＋ Thêm giới hạn") {
            val have = (0 until rules.length()).map { rules.getJSONObject(it).optString("p").lowercase() }
            pick("Đặt giới hạn cho", known.filter { it.lowercase() !in have }, emptyList()) { sel ->
                if (sel.isNotEmpty()) askMin("Tối đa bao nhiêu phút mỗi ngày? (0 = chặn hẳn)", 60, 0, 1440) { v ->
                    val out = JSONArray(); for (k in 0 until rules.length()) out.put(rules.getJSONObject(k))
                    for (p in sel) out.put(JSONObject().put("p", p).put("min", v))
                    saveRules(out, fa)
                }
            }
        }, LinearLayout.LayoutParams(-2, -2).also { it.topMargin = dp(6) })
        c.addView(tv("Tên chương trình là tên tiến trình trên Windows (ví dụ steam, discord). Tau bỏ qua các chương trình hệ thống để máy không bị khoá nhầm.", 12f, false, mut).also { it.setPadding(0, dp(8), 0, 0) })
    }

    private fun replaceRule(rules: JSONArray, idx: Int, v: Int): JSONArray {
        val out = JSONArray()
        for (k in 0 until rules.length()) {
            val o = rules.getJSONObject(k)
            if (k == idx) { if (v >= 0) out.put(JSONObject().put("p", o.optString("p")).put("min", v)) } else out.put(o)
        }
        return out
    }

    private fun saveRules(rules: JSONArray, focusApps: List<String>) {
        send(JSONObject().put("t", "rules").put("rules", rules).put("focusApps", JSONArray(focusApps)), "Đã cập nhật danh sách chặn trên máy tính")
    }

    /** Chọn nhiều chương trình từ danh sách máy tính đã thấy, hoặc gõ tên khác. */
    private fun pick(title: String, known: List<String>, chosen: List<String>, ok: (List<String>) -> Unit) {
        val items = (known + ENT).distinctBy { it.lowercase() }.filter { x -> chosen.none { it.equals(x, true) } }
        val sel = BooleanArray(items.size)
        AlertDialog.Builder(this).setTitle(title)
            .setMultiChoiceItems(items.toTypedArray(), sel) { _, i, v -> sel[i] = v }
            .setPositiveButton("Xong") { _, _ -> ok(items.filterIndexed { i, _ -> sel[i] }) }
            .setNeutralButton("Gõ tên khác") { _, _ -> askText(title, "Tên chương trình, ví dụ steam", "") { t -> if (t.isNotEmpty()) ok(listOf(t)) } }
            .setNegativeButton("Huỷ", null).show()
    }

    private fun renderFoot() {
        val sp = Store.p(this)
        val c = card()
        c.addView(tv("🔄 Đồng bộ và kết nối", 16f, true))
        fun sw(t: String, key: String) {
            val s = Switch(this); s.text = t; s.textSize = 14f; s.isChecked = sp.getBoolean(key, true)
            s.setOnCheckedChangeListener { _, v -> sp.edit().putBoolean(key, v).apply() }
            c.addView(s, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(4) })
        }
        sw("Đồng bộ tập trung (bên nào bắt đầu hoặc dừng, bên kia theo)", "link_sync_focus")
        sw("Đồng bộ hẹn giờ giải trí", "link_sync_ent")
        c.addView(tv("Trong mạng nhà, điện thoại gọi thẳng máy tính (nhanh, không qua ai). Khác mạng thì đi qua máy chủ trung chuyển ${Link.relay(this)}, dữ liệu được mã hoá nên máy chủ đó không đọc được. Máy chủ miễn phí này giới hạn số tin mỗi ngày, vì vậy đồng bộ qua Internet có thể chậm hoặc bị trễ khi dùng nhiều.", 12f, false, mut).also { it.setPadding(0, dp(8), 0, dp(4)) })
        c.addView(row(
            btn("Máy chủ trung chuyển") { askText("Địa chỉ máy chủ (phải giống bên máy tính)", "https://ntfy.sh", Link.relay(this)) { v ->
                val u = v.ifEmpty { Link.DEFAULT_RELAY }
                if (Regex("^https://[\\w.\\-]+(:\\d+)?(/[\\w.\\-]*)?$").matches(u)) { sp.edit().putString("link_relay", u.trimEnd('/')).remove("link_since").apply(); toast("Đã lưu. Nhớ đặt giống bên máy tính."); render() } else toast("Địa chỉ phải bắt đầu bằng https://")
            } },
            btn("Huỷ liên kết") {
                AlertDialog.Builder(this).setMessage("Huỷ liên kết với máy tính? Bên máy tính cũng nên bấm \"Ngắt liên kết\" để tạo mã mới.")
                    .setPositiveButton("Huỷ liên kết") { _, _ -> Link.unpair(this); render() }.setNegativeButton("Giữ", null).show()
            }
        ), LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(6) })
    }

    private fun renderUnpaired() {
        val c = card()
        c.addView(tv("Liên kết với máy tính", 18f, true))
        c.addView(tv("Điều khiển Tau trên máy tính Windows từ điện thoại: xem máy tính dùng chương trình nào bao lâu, cùng tập trung, hẹn giờ giải trí chung và đặt luật chặn từ xa.", 13f, false, mut).also { it.setPadding(0, dp(4), 0, dp(10)) })
        for (t in listOf("1. Trên máy tính, mở Tau → Cài đặt → \"Liên kết điện thoại\" → Tạo mã liên kết.", "2. Gõ mã 12 ký tự (dạng ABCD-EFGH-JKLM) vào ô dưới đây.", "3. Điện thoại và máy tính nối được khi cùng Wi-Fi, hoặc qua Internet."))
            c.addView(tv(t, 13f).also { it.setPadding(0, dp(2), 0, dp(2)) })
        val et = EditText(this); et.hint = "Mã liên kết"; et.setSingleLine(); et.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        c.addView(et, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(10) })
        c.addView(btn("Liên kết", true) {
            if (!Link.pair(this, et.text.toString())) { toast("Mã gồm 12 ký tự chữ và số (chữ A-Z, số 2-7)."); return@btn }
            toast("Đang kết nối…")
            val app = applicationContext
            bg {
                val r = Link.get(app)
                ui { toast(if (r != null) "Đã liên kết với máy tính" else "Đã lưu mã nhưng chưa thấy máy tính. Hãy mở Tau trên máy tính rồi bấm Làm mới."); render() }
            }
        }, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(10) })
        c.addView(tv("Ai có mã đều điều khiển được Tau trên máy tính, nên đừng gửi mã cho người khác. Chỉ liên kết máy của chính bạn.", 12f, false, mut).also { it.setPadding(0, dp(10), 0, 0) })
    }
}
