package com.cuatoi.app

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

/** Thông báo & ghi chú: tự tạo thông báo (hẹn giờ, lặp lại, báo thức toàn màn hình, ghim), có ghi chú và việc con. */
class NotifsActivity : Activity() {
    private val ink = Color.parseColor("#1F2937"); private val mut = Color.parseColor("#7A6F66")
    private val orange = Color.parseColor("#F26B1D"); private val deep = Color.parseColor("#C2410C")
    private lateinit var list: LinearLayout
    private val fmt = SimpleDateFormat("EEE d/M HH:mm", Locale("vi"))

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun tv(t: String, sz: Float, bold: Boolean = false, col: Int = ink): TextView {
        val x = TextView(this); x.text = t; x.textSize = sz; x.setTextColor(col); if (bold) x.typeface = Typeface.DEFAULT_BOLD; return x
    }
    private fun bg(col: Int, r: Int, stroke: Int = 0): GradientDrawable {
        val g = GradientDrawable(); g.setColor(col); g.cornerRadius = dp(r).toFloat(); if (stroke != 0) g.setStroke(dp(1), stroke); return g
    }
    private fun btn(t: String, primary: Boolean, f: () -> Unit): Button {
        val b = Button(this); b.text = t; b.isAllCaps = false; b.stateListAnimator = null; b.textSize = 14f
        b.setTextColor(if (primary) Color.WHITE else ink)
        b.background = bg(if (primary) orange else Color.parseColor("#F4EAE2"), 16)
        b.setPadding(dp(14), dp(10), dp(14), dp(10)); b.setOnClickListener { f() }; return b
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val root = LinearLayout(this); root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Color.parseColor("#FAF5F0"))
        val top = LinearLayout(this); top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(dp(12), dp(36), dp(12), dp(8))
        val back = tv("←", 22f, true, deep); back.setPadding(dp(8), dp(4), dp(14), dp(4)); back.setOnClickListener { finish() }
        top.addView(back)
        top.addView(tv("Thông báo & ghi chú", 20f, true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(btn("+ Tạo", true) { edit(null) })
        root.addView(top)
        val sv = ScrollView(this)
        list = LinearLayout(this); list.orientation = LinearLayout.VERTICAL; list.setPadding(dp(16), dp(4), dp(16), dp(40))
        sv.addView(list); root.addView(sv, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 5)
    }

    override fun onResume() { super.onResume(); render() }

    private fun when_(n: JSONObject): String {
        val w = n.optLong("w", 0L)
        if (w <= 0L) return if (n.optBoolean("pin")) "Ghi chú ghim, không hẹn giờ" else "Không hẹn giờ"
        val hm = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(w))
        return when (n.optInt("rep", 0)) {
            1 -> "Hằng ngày $hm"
            2 -> { val m = n.optInt("days", 0); val nm = arrayOf("CN", "T2", "T3", "T4", "T5", "T6", "T7"); "Hằng tuần " + (0..6).filter { (m shr it) and 1 == 1 }.joinToString(" ") { nm[it] } + " $hm" }
            else -> if (!n.optBoolean("on", true) && n.optLong("fired", 0L) > 0L) "Đã báo lúc ${fmt.format(Date(n.optLong("fired")))}" else fmt.format(Date(w))
        }
    }

    private fun render() {
        list.removeAllViews()
        val nmgr = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        if (!nmgr.areNotificationsEnabled()) {
            val w = LinearLayout(this); w.orientation = LinearLayout.VERTICAL; w.setPadding(dp(14), dp(12), dp(14), dp(12)); w.background = bg(Color.parseColor("#FDE8E8"), 16)
            w.addView(tv("Thông báo của Tau đang bị tắt trong hệ thống nên sẽ không kêu.", 13f, true, Color.parseColor("#B91C1C")))
            w.addView(btn("Bật thông báo", true) { startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)) })
            list.addView(w, LinearLayout.LayoutParams(-1, -2).also { it.bottomMargin = dp(10) })
        }
        val a = Notifs.load(this)
        if (a.length() == 0) {
            list.addView(tv("Chưa có thông báo nào.\nBấm \"+ Tạo\" để tạo thông báo hẹn giờ, lặp lại, báo thức toàn màn hình, hoặc ghim một ghi chú lên thanh thông báo.", 14f, false, mut).also { it.setPadding(0, dp(30), 0, 0); it.gravity = Gravity.CENTER })
            return
        }
        val order = (0 until a.length()).map { a.getJSONObject(it) }.sortedWith(compareByDescending<JSONObject> { it.optBoolean("on", true) }.thenBy { val t = Notifs.next(it, System.currentTimeMillis()); if (t == 0L) Long.MAX_VALUE else t })
        for (n in order) list.addView(card(n, a), LinearLayout.LayoutParams(-1, -2).also { it.bottomMargin = dp(10) })
    }

    private fun card(n: JSONObject, all: JSONArray): View {
        val c = LinearLayout(this); c.orientation = LinearLayout.VERTICAL; c.setPadding(dp(16), dp(14), dp(16), dp(12))
        c.background = bg(Color.parseColor("#FFFDF9"), 20, Color.parseColor("#EAD9C7"))
        val h = LinearLayout(this); h.gravity = Gravity.CENTER_VERTICAL
        val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL
        col.addView(tv((if (n.optBoolean("alarm")) "⏰ " else if (n.optBoolean("pin")) "📌 " else "🔔 ") + n.optString("t", "Không tên"), 16f, true))
        col.addView(tv(when_(n), 12f, false, deep))
        h.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        val sw = Switch(this); sw.isChecked = n.optBoolean("on", true)
        sw.setOnCheckedChangeListener { _, v ->
            n.put("on", v)
            if (v && n.optInt("rep", 0) == 0 && n.optLong("w", 0L) in 1..System.currentTimeMillis()) { sw.isChecked = false; n.put("on", false); Toast.makeText(this, "Giờ hẹn đã qua, hãy sửa giờ mới", Toast.LENGTH_SHORT).show(); return@setOnCheckedChangeListener }
            Notifs.save(this, all); Notifs.schedule(this, n)
        }
        h.addView(sw)
        c.addView(h)
        val b = n.optString("b", "")
        if (b.isNotEmpty()) c.addView(tv(b, 13f, false, ink).also { it.setPadding(0, dp(8), 0, 0); it.maxLines = 4 })
        val subs = n.optJSONArray("subs")
        if (subs != null) for (i in 0 until subs.length()) {
            val o = subs.getJSONObject(i)
            val cb = CheckBox(this); cb.text = o.optString("t"); cb.isChecked = o.optBoolean("d"); cb.textSize = 14f
            cb.setOnCheckedChangeListener { _, v -> o.put("d", v); Notifs.save(this, all); if (n.optBoolean("pin") && n.optBoolean("on", true)) Notifs.pin(this, n) }
            c.addView(cb)
        }
        c.setOnClickListener { edit(n) }
        c.addView(tv("Chạm vào thẻ để sửa", 11f, false, mut).also { it.setPadding(0, dp(6), 0, 0) })
        return c
    }

    private fun edit(old: JSONObject?) {
        val n = old ?: JSONObject().put("id", UUID.randomUUID().toString()).put("on", true).put("rep", 0).put("days", 0)
        val cal = Calendar.getInstance()
        val w0 = n.optLong("w", 0L)
        if (w0 > 0L) cal.timeInMillis = w0 else { cal.add(Calendar.HOUR_OF_DAY, 1); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0) }
        var hasTime = old == null || w0 > 0L
        var rep = n.optInt("rep", 0); var days = n.optInt("days", 0)
        val box = LinearLayout(this); box.orientation = LinearLayout.VERTICAL; box.setPadding(dp(18), dp(10), dp(18), dp(4))
        val et = EditText(this); et.hint = "Tiêu đề"; et.setText(n.optString("t", "")); et.setSingleLine()
        val eb = EditText(this); eb.hint = "Ghi chú (không bắt buộc)"; eb.setText(n.optString("b", "")); eb.minLines = 2; eb.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        val subsTxt = StringBuilder(); n.optJSONArray("subs")?.let { for (i in 0 until it.length()) subsTxt.append(it.getJSONObject(i).optString("t")).append('\n') }
        val es = EditText(this); es.hint = "Việc con, mỗi dòng một việc"; es.setText(subsTxt.toString().trimEnd()); es.minLines = 2; es.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        box.addView(et); box.addView(eb); box.addView(es)
        val timeRow = LinearLayout(this)
        val dBtn = btn("", false) {}; val tBtn = btn("", false) {}
        fun paintTime() {
            dBtn.text = if (hasTime) SimpleDateFormat("EEE d/M/yyyy", Locale("vi")).format(cal.time) else "Không hẹn giờ"
            tBtn.text = if (hasTime) SimpleDateFormat("HH:mm", Locale.getDefault()).format(cal.time) else "--:--"
            dBtn.alpha = if (rep == 0) 1f else 0.6f
        }
        dBtn.setOnClickListener {
            hasTime = true
            DatePickerDialog(this, { _, y, m, d -> cal.set(y, m, d); paintTime() }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }
        tBtn.setOnClickListener {
            hasTime = true
            TimePickerDialog(this, { _, h, m -> cal.set(Calendar.HOUR_OF_DAY, h); cal.set(Calendar.MINUTE, m); cal.set(Calendar.SECOND, 0); paintTime() }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
        }
        timeRow.addView(dBtn, LinearLayout.LayoutParams(0, -2, 1f).also { it.rightMargin = dp(6) }); timeRow.addView(tBtn, LinearLayout.LayoutParams(0, -2, 1f))
        box.addView(timeRow, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(10) })
        val clear = tv("Bỏ hẹn giờ (chỉ là ghi chú)", 12f, true, deep); clear.setPadding(0, dp(6), 0, dp(6)); clear.setOnClickListener { hasTime = false; rep = 0; paintTime() }
        box.addView(clear)
        paintTime()
        // lặp lại
        val repRow = LinearLayout(this); val chips = ArrayList<TextView>()
        val dayRow = LinearLayout(this); val dchips = ArrayList<TextView>()
        fun paintRep() {
            chips.forEachIndexed { i, c -> c.background = bg(if (i == rep) orange else Color.parseColor("#F4EAE2"), 14); c.setTextColor(if (i == rep) Color.WHITE else ink) }
            dayRow.visibility = if (rep == 2) View.VISIBLE else View.GONE
            dchips.forEachIndexed { i, c -> val on = (days shr i) and 1 == 1; c.background = bg(if (on) orange else Color.parseColor("#F4EAE2"), 14); c.setTextColor(if (on) Color.WHITE else ink) }
            paintTime()
        }
        for ((i, t) in listOf("Một lần", "Hằng ngày", "Hằng tuần").withIndex()) {
            val c = tv(t, 13f, true); c.gravity = Gravity.CENTER; c.setPadding(0, dp(9), 0, dp(9))
            c.setOnClickListener { rep = i; if (i > 0) hasTime = true; if (i == 2 && days == 0) days = 1 shl (cal.get(Calendar.DAY_OF_WEEK) - 1); paintRep() }
            chips.add(c); repRow.addView(c, LinearLayout.LayoutParams(0, -2, 1f).also { it.rightMargin = dp(4) })
        }
        val dn = arrayOf("CN", "T2", "T3", "T4", "T5", "T6", "T7")
        for (i in 0..6) {
            val c = tv(dn[i], 12f, true); c.gravity = Gravity.CENTER; c.setPadding(0, dp(8), 0, dp(8))
            c.setOnClickListener { days = days xor (1 shl i); paintRep() }
            dchips.add(c); dayRow.addView(c, LinearLayout.LayoutParams(0, -2, 1f).also { it.rightMargin = dp(3) })
        }
        box.addView(tv("Lặp lại", 13f, true, mut).also { it.setPadding(0, dp(8), 0, dp(4)) })
        box.addView(repRow); box.addView(dayRow, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(6) })
        paintRep()
        val sa = Switch(this); sa.text = "Báo thức toàn màn hình (chuông + rung)"; sa.textSize = 14f; sa.isChecked = n.optBoolean("alarm", false)
        val sp = Switch(this); sp.text = "Ghim lên thanh thông báo"; sp.textSize = 14f; sp.isChecked = n.optBoolean("pin", false)
        box.addView(sa, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = dp(10) }); box.addView(sp)
        val dlg = AlertDialog.Builder(this).setTitle(if (old == null) "Tạo thông báo" else "Sửa thông báo").setView(ScrollView(this).also { it.addView(box) })
            .setPositiveButton("Lưu", null).setNegativeButton("Huỷ", null)
        if (old != null) dlg.setNeutralButton("Xoá") { _, _ ->
            val a = Notifs.load(this); val out = JSONArray()
            for (i in 0 until a.length()) if (a.getJSONObject(i).optString("id") != n.optString("id")) out.put(a.getJSONObject(i))
            Notifs.save(this, out); Notifs.cancel(this, n.optString("id")); render()
        }
        val d = dlg.create(); d.show()
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val title = et.text.toString().trim()
            if (title.isEmpty() && eb.text.isBlank()) { et.error = "Hãy nhập tiêu đề hoặc ghi chú"; return@setOnClickListener }
            if (hasTime && rep == 0 && cal.timeInMillis <= System.currentTimeMillis()) { Toast.makeText(this, "Giờ hẹn đã qua, hãy chọn giờ khác", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
            if (rep == 2 && days == 0) { Toast.makeText(this, "Chọn ít nhất một ngày trong tuần", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
            n.put("t", title.ifEmpty { eb.text.toString().trim().lines().first().take(40) })
            n.put("b", eb.text.toString().trim())
            val subs = JSONArray(); val prev = HashMap<String, Boolean>()
            n.optJSONArray("subs")?.let { for (i in 0 until it.length()) prev[it.getJSONObject(i).optString("t")] = it.getJSONObject(i).optBoolean("d") }
            for (l in es.text.toString().lines()) { val t = l.trim(); if (t.isNotEmpty()) subs.put(JSONObject().put("t", t).put("d", prev[t] ?: false)) }
            n.put("subs", subs)
            n.put("w", if (hasTime) cal.timeInMillis else 0L).put("rep", if (hasTime) rep else 0).put("days", days)
            n.put("alarm", sa.isChecked).put("pin", sp.isChecked).put("on", true).remove("fired")
            val a = Notifs.load(this); var found = false
            for (i in 0 until a.length()) if (a.getJSONObject(i).optString("id") == n.optString("id")) { a.put(i, n); found = true }
            if (!found) a.put(n)
            Notifs.save(this, a); Notifs.schedule(this, n)
            if (hasTime && (sa.isChecked) && !Settings.canDrawOverlays(this)) Toast.makeText(this, "Mẹo: cấp quyền hiển thị trên app khác để báo thức mở ngay toàn màn hình", Toast.LENGTH_LONG).show()
            d.dismiss(); render()
        }
    }
}
