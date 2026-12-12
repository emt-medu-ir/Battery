package com.example.chargemeter

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

class ChargeService : Service() {
    companion object {
        const val ACTION_STOP_ALARM = "stop_alarm"
        const val ACTION_QUIT = "quit"
    }

    private val h = Handler(Looper.getMainLooper())
    private var ringtone: Ringtone? = null
    private var chargeStart = 0L
    private var firedLevel = false
    private var firedTime = false
    private var target = 80
    private var minutes = 0

    private val tick = object : Runnable {
        override fun run() { check(); h.postDelayed(this, 2000) }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        when (i?.action) {
            ACTION_STOP_ALARM -> { stopRing(); return START_STICKY }
            ACTION_QUIT -> { stopRing(); h.removeCallbacks(tick); stopSelf(); return START_NOT_STICKY }
        }
        val p = getSharedPreferences("p", 0)
        target = p.getInt("target", 80)
        minutes = p.getInt("minutes", 0)
        chargeStart = 0L; firedLevel = false; firedTime = false
        createChannels()
        val n = notif("در حال اندازه‌گیری…")
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)
        h.removeCallbacks(tick); h.post(tick)
        return START_STICKY
    }

    private fun check() {
        val r = Battery.read(this)
        val nm = getSystemService(NotificationManager::class.java)
        if (r.charging) {
            if (chargeStart == 0L) chargeStart = System.currentTimeMillis()
            val mins = (System.currentTimeMillis() - chargeStart) / 60000
            nm.notify(1, notif("${r.level}% • ${r.mA} mA • %.1f W • ${mins} دقیقه".format(r.watts)))
            if (target > 0 && r.level >= target && !firedLevel) {
                firedLevel = true; alarm("باتری به ${r.level}% رسید")
            }
            if (minutes > 0 && mins >= minutes && !firedTime) {
                firedTime = true; alarm("$minutes دقیقه از شارژ گذشت (${r.level}%)")
            }
        } else {
            chargeStart = 0L; firedLevel = false; firedTime = false
            nm.notify(1, notif("${r.level}% • شارژر وصل نیست"))
        }
    }

    private fun alarm(text: String) {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1,
            Intent(this, ChargeService::class.java).setAction(ACTION_STOP_ALARM),
            PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "alarm")
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle("هشدار شارژ").setContentText(text)
            .setContentIntent(open).setAutoCancel(true)
            .addAction(Notification.Action.Builder(null, "قطع آلارم", stop).build())
            .build()
        getSystemService(NotificationManager::class.java).notify(2, n)
        stopRing()
        val r = RingtoneManager.getRingtone(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
        r.audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
        if (Build.VERSION.SDK_INT >= 28) r.isLooping = true
        r.play(); ringtone = r
        h.postDelayed({ stopRing() }, 60000)
    }

    private fun stopRing() { ringtone?.stop(); ringtone = null }

    private fun notif(text: String): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        val quit = PendingIntent.getService(this, 2,
            Intent(this, ChargeService::class.java).setAction(ACTION_QUIT),
            PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, "meter")
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle("شارژ متر").setContentText(text)
            .setContentIntent(open).setOnlyAlertOnce(true).setOngoing(true)
            .addAction(Notification.Action.Builder(null, "توقف", quit).build())
            .build()
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("meter", "اندازه‌گیری", NotificationManager.IMPORTANCE_LOW))
        val a = NotificationChannel("alarm", "هشدار", NotificationManager.IMPORTANCE_HIGH)
        a.setSound(null, null)
        nm.createNotificationChannel(a)
    }

    override fun onDestroy() { h.removeCallbacks(tick); stopRing(); super.onDestroy() }
}
