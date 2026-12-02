package com.cuatoi.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

/**
 * Tiến trình canh gác rất nhẹ (chạy trong tiến trình riêng ":guard"). Khi hệ thống tắt bộ theo dõi vì thiếu RAM,
 * hệ thống tự bật lại sau 5 đến 15 giây. Canh gác biết ngay lúc nó bị tắt và bật lại gần như tức thì.
 * Tiến trình này tuyệt đối không đọc hay ghi cài đặt chung của Tau (SharedPreferences không an toàn giữa 2 tiến trình).
 */
class GuardService : Service() {
    private val h = Handler(Looper.getMainLooper())
    private var bound = false
    private val conn = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {}
        override fun onServiceDisconnected(name: ComponentName?) {
            bound = false
            reviveMonitor()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = Binder()

    override fun onCreate() {
        super.onCreate()
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel("tau_guard", "Canh gác Tau", NotificationManager.IMPORTANCE_MIN))
            val n = Notification.Builder(this, "tau_guard")
                .setSmallIcon(R.drawable.ic_tau_fg)
                .setContentTitle("Tau canh gác")
                .setContentText("Giữ bộ theo dõi luôn chạy")
                .setOngoing(true)
                .build()
            startForeground(78, n)
        } catch (t: Throwable) {
        }
        reviveMonitor()
        h.post(object : Runnable {
            override fun run() {
                if (!bound) reviveMonitor()
                h.postDelayed(this, 3000L)
            }
        })
    }

    private val reviveTimes = ArrayList<Long>()

    private fun reviveMonitor() {
        // Chống vòng lặp tắt-bật liên tục: nếu 20 giây qua đã bật lại quá 3 lần thì chờ 5 giây rồi mới bật tiếp,
        // tránh làm máy đang thiếu RAM càng nặng thêm.
        val now = System.currentTimeMillis()
        reviveTimes.removeAll { now - it > 20000L }
        if (reviveTimes.size >= 3 && now - reviveTimes.last() < 5000L) return
        reviveTimes.add(now)
        try {
            val i = Intent(this, MonitorService::class.java)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        } catch (t: Throwable) {
        }
        try {
            if (!bound) bound = bindService(Intent(this, MonitorService::class.java), conn, Context.BIND_AUTO_CREATE)
        } catch (t: Throwable) {
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        try {
            if (bound) unbindService(conn)
        } catch (t: Throwable) {
        }
        super.onDestroy()
    }
}
