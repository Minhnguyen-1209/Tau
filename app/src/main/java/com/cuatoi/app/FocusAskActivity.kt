package com.cuatoi.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Hộp thoại nhỏ hiện lên (kể cả trên màn hình khoá):
 *  - mode "unlock": "Bạn muốn tập trung bao nhiêu phút?"
 *  - mode "long": đã dùng app giải trí quá lâu → tập trung / nghỉ tiếp / đang xem hoặc nghe có chủ đích.
 */
class FocusAskActivity : Activity() {
    companion object {
        fun launch(c: Context, mode: String, label: String = "", mins: Int = 0) {
            val i = Intent(c, FocusAskActivity::class.java)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
            i.putExtra("mode", mode).putExtra("label", label).putExtra("mins", mins)
            try { c.startActivity(i) } catch (_: Throwable) {}
        }
    }

    private var sel = 25

    override fun onDestroy() {
        super.onDestroy()
        FocusQuick.cancelAsk(this)
    }

    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(true)
        val mode = intent.getStringExtra("mode") ?: "unlock"
        val label = intent.getStringExtra("label") ?: ""
        val mins = intent.getIntExtra("mins", 0)
        val pr = Store.p(this)
        sel = pr.getInt("lock_ask_last", 25)

        val root = FrameLayout(this)
        root.setBackgroundColor(Color.parseColor("#99000000"))
        root.setOnClickListener { finish() }
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(px(20), px(20), px(20), px(16))
        val bg = GradientDrawable(); bg.setColor(Color.parseColor("#FFFDF9")); bg.cornerRadius = px(26).toFloat()
        card.background = bg
        card.isClickable = true
        val lp = FrameLayout.LayoutParams(-1, -2, Gravity.CENTER)
        lp.leftMargin = px(20); lp.rightMargin = px(20)
        root.addView(card, lp)

        fun tv(t: String, sz: Float, bold: Boolean, col: Int): TextView {
            val x = TextView(this); x.text = t; x.textSize = sz; x.setTextColor(col)
            if (bold) x.typeface = Typeface.DEFAULT_BOLD
            return x
        }
        val ink = Color.parseColor("#1F2937"); val mut = Color.parseColor("#7A6F66"); val deep = Color.parseColor("#C2410C")
        fun mkBtn(txt: String, primary: Boolean, f: () -> Unit): Button {
            val x = Button(this); x.text = txt; x.isAllCaps = false; x.textSize = 15f; x.stateListAnimator = null
            x.setTextColor(if (primary) Color.WHITE else ink)
            val g = GradientDrawable(); g.cornerRadius = px(18).toFloat()
            g.setColor(if (primary) Color.parseColor("#F26B1D") else Color.parseColor("#F4EAE2"))
            x.background = g; x.setPadding(px(12), px(12), px(12), px(12))
            x.setOnClickListener { f() }
            return x
        }
        fun customRow(hint: String, label: String, f: (Int) -> Unit): LinearLayout {
            val r = LinearLayout(this)
            r.gravity = Gravity.CENTER_VERTICAL
            val e = android.widget.EditText(this)
            e.inputType = android.text.InputType.TYPE_CLASS_NUMBER
            e.hint = hint; e.textSize = 14f; e.setSingleLine()
            r.addView(e, LinearLayout.LayoutParams(0, -2, 1f))
            val b = mkBtn(label, false) {
                val v = e.text.toString().toIntOrNull() ?: 0
                if (v in 1..720) f(v) else Toast.makeText(this, "Nhập số phút từ 1 đến 720", Toast.LENGTH_SHORT).show()
            }
            r.addView(b, LinearLayout.LayoutParams(-2, -2).also { it.leftMargin = px(8) })
            return r
        }
        fun add(v: android.view.View, top: Int = 10) { val l = LinearLayout.LayoutParams(-1, -2); l.topMargin = px(top); card.addView(v, l) }

        if (mode == "entend") {
            card.addView(tv("⏰ Hết giờ giải trí", 19f, true, ink))
            add(tv("Bạn đã giải trí khoảng $mins phút. Bây giờ thì sao?", 14f, false, mut), 4)
        } else if (mode == "long") {
            card.addView(tv("⏳ Dùng $label khoảng $mins phút liên tục", 18f, true, ink))
            add(tv("Bạn muốn làm gì tiếp?", 14f, false, mut), 4)
        } else {
            card.addView(tv("🎯 Bạn muốn tập trung bao nhiêu phút?", 19f, true, ink))
            add(tv("Chọn rồi bắt đầu, Tau sẽ chặn các app bạn đã chọn trong tab Tập trung.", 13f, false, mut), 4)
        }
        val customEt = android.widget.EditText(this)
        customEt.inputType = android.text.InputType.TYPE_CLASS_NUMBER
        customEt.hint = "Hoặc gõ số phút khác"
        customEt.textSize = 14f
        customEt.setSingleLine()
        fun chosen(): Int { val v = customEt.text.toString().toIntOrNull() ?: 0; return if (v in 1..720) v else sel }
        val row = LinearLayout(this); row.gravity = Gravity.CENTER
        val chips = ArrayList<Button>()
        lateinit var startBtn: Button
        fun paint() {
            chips.forEachIndexed { i, c ->
                val v = intArrayOf(15, 25, 45, 60, 90)[i]
                val g = GradientDrawable(); g.cornerRadius = px(16).toFloat()
                g.setColor(if (v == sel) Color.parseColor("#F26B1D") else Color.parseColor("#F4EAE2"))
                c.background = g; c.setTextColor(if (v == sel) Color.WHITE else ink)
            }
            startBtn.text = "▶  Tập trung ${chosen()} phút"
        }
        customEt.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(e: android.text.Editable?) { paint() }
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
        })
        for (v in intArrayOf(15, 25, 45, 60, 90)) {
            val c = Button(this); c.text = "$v"; c.isAllCaps = false; c.stateListAnimator = null; c.textSize = 14f
            c.minWidth = 0; c.minimumWidth = 0; c.setPadding(px(4), px(8), px(4), px(8))
            c.setOnClickListener { sel = v; paint() }
            chips.add(c)
            val l = LinearLayout.LayoutParams(0, -2, 1f); l.rightMargin = px(4); l.leftMargin = px(4)
            row.addView(c, l)
        }
        add(row, 12)
        add(customEt, 6)
        startBtn = mkBtn("", true) {
            val sel = chosen()
            pr.edit().putInt("lock_ask_last", sel).apply()
            if (Store.startFocusNow(this, sel)) {
                Toast.makeText(this, "Bắt đầu tập trung $sel phút", Toast.LENGTH_SHORT).show()
                finish()
            } else {
                Toast.makeText(this, "Hãy chọn ít nhất một app cần chặn trong tab Tập trung", Toast.LENGTH_LONG).show()
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                finish()
            }
        }
        add(startBtn, 12)
        paint()

        if (mode == "entend") {
            val r2 = LinearLayout(this)
            for (m in intArrayOf(5, 10, 15)) {
                val bt = mkBtn("+$m phút", false) {
                    EntTimer.start(this, m, true)
                    Toast.makeText(this, "Thêm $m phút giải trí", Toast.LENGTH_SHORT).show()
                    finish()
                }
                val l = LinearLayout.LayoutParams(0, -2, 1f); l.rightMargin = px(4); l.leftMargin = px(4)
                r2.addView(bt, l)
            }
            add(r2, 8)
            add(customRow("Số phút khác", "Thêm") { m ->
                EntTimer.start(this, m, true)
                Toast.makeText(this, "Thêm $m phút giải trí", Toast.LENGTH_SHORT).show()
                finish()
            }, 6)
            add(mkBtn("☕ Xong, nghỉ thôi", false) { finish() }, 8)
        } else if (mode == "long") {
            val wm = Store.warnMin(this)
            add(mkBtn("☕ Nghỉ tiếp (nhắc lại sau $wm phút)", false) { finish() }, 8)
            add(tv("Đang xem hoặc nghe có chủ đích? Đừng nhắc trong:", 13f, false, mut), 12)
            val r2 = LinearLayout(this)
            for (m in intArrayOf(30, 60, 120)) {
                val bt = mkBtn("$m phút", false) {
                    pr.edit().putLong("watch_until", System.currentTimeMillis() + m * 60000L).apply()
                    Toast.makeText(this, "Tau sẽ không nhắc trong $m phút", Toast.LENGTH_SHORT).show()
                    finish()
                }
                val l = LinearLayout.LayoutParams(0, -2, 1f); l.rightMargin = px(4); l.leftMargin = px(4)
                r2.addView(bt, l)
            }
            add(r2, 6)
            add(customRow("Số phút khác", "Đặt") { m ->
                pr.edit().putLong("watch_until", System.currentTimeMillis() + m * 60000L).apply()
                Toast.makeText(this, "Tau sẽ không nhắc trong $m phút", Toast.LENGTH_SHORT).show()
                finish()
            }, 6)
        } else {
            val r2 = LinearLayout(this)
            val a = mkBtn("Để sau", false) { finish() }
            val b2 = mkBtn("Hôm nay đừng hỏi", false) {
                pr.edit().putString("lock_ask_off", T.key(T.dayStart(System.currentTimeMillis()))).apply(); finish()
            }
            val l1 = LinearLayout.LayoutParams(0, -2, 1f); l1.rightMargin = px(4)
            val l2 = LinearLayout.LayoutParams(0, -2, 1f); l2.leftMargin = px(4)
            r2.addView(a, l1); r2.addView(b2, l2)
            add(r2, 8)
        }
        setContentView(root)
    }
}
