package com.jarvis.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

// Fica ouvindo a palavra "Jarvis" em segundo plano.
class ListenService : Service() {
    companion object {
        @Volatile
        var instance: ListenService? = null

        fun start(c: Context) {
            val i = Intent(c, ListenService::class.java)
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
        }

        fun stop(c: Context) {
            c.stopService(Intent(c, ListenService::class.java))
        }
    }

    private lateinit var core: Core
    private lateinit var listener: Listener
    private val h = Handler(Looper.getMainLooper())
    private var paused = false
    private var busy = false
    private var awaiting = false
    private val wake = Regex("j[aá]r[vb][ie]s|jarbas|j[aá]rvi", RegexOption.IGNORE_CASE)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        foreground()
        core = Core(this, null)
        listener = Listener(this) { core.prefs.lang }
        loop(800)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        instance = null
        h.removeCallbacksAndMessages(null)
        listener.stop()
        core.release()
        super.onDestroy()
    }

    private fun foreground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel("jarvis", "Jarvis ouvindo", NotificationManager.IMPORTANCE_LOW))
        }
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val nb = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "jarvis") else Notification.Builder(this)
        val n = nb.setContentTitle("Jarvis ativo")
            .setContentText("Diga \"Jarvis\" e o comando")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(pi)
            .build()
        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(1, n)
        }
    }

    fun pause() {
        if (paused) return
        paused = true
        h.removeCallbacksAndMessages(null)
        listener.stop()
    }

    fun resume() {
        if (!paused) return
        paused = false
        loop(800)
    }

    private fun loop(d: Long) {
        h.removeCallbacksAndMessages(null)
        h.postDelayed({ listenOnce() }, d)
    }

    private fun listenOnce() {
        if (paused || busy) {
            loop(1000)
            return
        }
        listener.start({ }, { onHeard(it) }, {
            awaiting = false
            loop(500)
        })
    }

    private fun onHeard(txt: String) {
        if (awaiting) {
            awaiting = false
            runCmd(txt)
            return
        }
        val m = wake.find(txt)
        if (m == null) {
            loop(150)
            return
        }
        val cmd = txt.substring(m.range.last + 1).trim().trim(',', '.', '!', '?', ' ')
        if (cmd.length >= 3) {
            runCmd(cmd)
        } else {
            awaiting = true
            busy = true
            core.say("Pois não?") {
                busy = false
                loop(100)
            }
        }
    }

    private fun runCmd(c: String) {
        busy = true
        core.handle(c) {
            busy = false
            loop(400)
        }
    }
}
