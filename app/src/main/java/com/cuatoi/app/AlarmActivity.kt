package com.cuatoi.app

import android.app.Activity
import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Nhắc việc toàn màn hình, như báo thức: sáng màn hình, chuông, rung, to và rõ. */
class AlarmActivity : Activity() {
    private var ring: Ringtone? = null
    private val h = Handler(Looper.getMainLooper())
    private var vib: Vibrator? = null

    companion object {
        const val CH_FULL = "tau_alarm"

        fun launch(c: Context, title: String, body: String, id: Int) {
            val i = Intent(c, AlarmActivity::class.java)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            i.putExtra("t", title)
            i.putExtra("b", body)
            i.putExtra("id", id)
            try { c.startActivity(i) } catch (_: Throwable) {}
        }

        fun pending(c: Context, title: String, body: String, id: Int): PendingIntent {
            val i = Intent(c, AlarmActivity::class.java)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            i.putExtra("t", title)
            i.putExtra("b", body)
            i.putExtra("id", id)
            return PendingIntent.getActivity(c, 7000 + (id and 0xFFFF), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            (getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val title = intent.getStringExtra("t") ?: "Nhắc việc"
        val body = intent.getStringExtra("b") ?: ""
        val nid = intent.getIntExtra("id", 0)
        fun px(v: Int) = (v * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER
        root.setPadding(px(28), px(40), px(28), px(40))
        root.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#EA580C"), Color.parseColor("#9A3412")))

        val ic = TextView(this)
        ic.text = "⏰"
        ic.textSize = 72f
        ic.gravity = Gravity.CENTER
        root.addView(ic)
        val tt = TextView(this)
        tt.text = title
        tt.textSize = 34f
        tt.setTextColor(Color.WHITE)
        tt.typeface = android.graphics.Typeface.DEFAULT_BOLD
        tt.gravity = Gravity.CENTER
        tt.setPadding(0, px(12), 0, px(8))
        root.addView(tt)
        if (body.isNotEmpty()) {
            val bb = TextView(this)
            bb.text = body
            bb.textSize = 20f
            bb.setTextColor(Color.parseColor("#FFEDD5"))
            bb.gravity = Gravity.CENTER
            root.addView(bb)
        }
        val clock = TextView(this)
        clock.text = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
        clock.textSize = 20f
        clock.setTextColor(Color.parseColor("#FED7AA"))
        clock.gravity = Gravity.CENTER
        clock.setPadding(0, px(18), 0, px(28))
        root.addView(clock)

        fun btn(label: String, filled: Boolean, f: () -> Unit): Button {
            val bt = Button(this)
            bt.text = label
            bt.isAllCaps = false
            bt.textSize = 18f
            bt.setTextColor(if (filled) Color.parseColor("#9A3412") else Color.WHITE)
            val g = GradientDrawable()
            g.cornerRadius = px(30).toFloat()
            if (filled) g.setColor(Color.WHITE) else { g.setColor(Color.TRANSPARENT); g.setStroke(px(2), Color.WHITE) }
            bt.background = g
            bt.setPadding(px(20), px(16), px(20), px(16))
            bt.setOnClickListener { f() }
            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.topMargin = px(12)
            root.addView(bt, lp)
            return bt
        }
        btn("Xong", true) { done(nid) }
        btn("Nhắc lại sau 5 phút", false) { snooze(title, body, nid, 5) }
        btn("Mở Tau", false) { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); done(nid) }
        setContentView(root)

        // Chuông báo thức + rung
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ring = RingtoneManager.getRingtone(this, uri)
            ring?.audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            if (Build.VERSION.SDK_INT >= 28) ring?.isLooping = true
            ring?.play()
        } catch (_: Throwable) {}
        try {
            vib = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            val pat = longArrayOf(0, 700, 400, 700, 400, 700, 1200)
            if (Build.VERSION.SDK_INT >= 26) vib?.vibrate(VibrationEffect.createWaveform(pat, 0)) else @Suppress("DEPRECATION") vib?.vibrate(pat, 0)
        } catch (_: Throwable) {}
        // Tự tắt chuông sau 60 giây nếu không ai chạm
        h.postDelayed({ quiet() }, 60000)
    }

    private fun quiet() {
        try { ring?.stop() } catch (_: Throwable) {}
        try { vib?.cancel() } catch (_: Throwable) {}
    }

    private fun done(id: Int) {
        quiet()
        try { (getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager).cancel(id) } catch (_: Throwable) {}
        finish()
    }

    private fun snooze(t: String, b: String, id: Int, minutes: Int) {
        val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val i = Intent(this, ReminderReceiver::class.java)
        i.putExtra("id", "snooze$id")
        i.putExtra("t", t)
        i.putExtra("b", b)
        val pi = PendingIntent.getBroadcast(this, 9000 + (id and 0xFFF), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + minutes * 60000L, pi)
        done(id)
    }

    override fun onDestroy() {
        quiet()
        h.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
