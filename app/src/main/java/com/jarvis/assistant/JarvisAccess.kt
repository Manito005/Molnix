package com.jarvis.assistant

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class JarvisAccess : AccessibilityService() {
    companion object {
        @Volatile
        var instance: JarvisAccess? = null

        private val FORCE = listOf(
            "forçar parada", "forçar encerramento", "forçar paragem", "force stop", "force close",
            "forzar detención", "forzar detencion", "detener", "forcer l'arrêt", "forcer l’arrêt",
            "beenden erzwingen", "anhalten erzwingen"
        )
        private val OK = listOf(
            "ok", "forçar parada", "forçar encerramento", "force stop", "sim", "yes", "aceptar",
            "forzar detención", "forzar detencion", "detener"
        )
    }

    private val h = Handler(Looper.getMainLooper())
    private var pending: String? = null
    private var stage = 0
    private var deadline = 0L

    override fun onServiceConnected() {
        instance = this
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    override fun onInterrupt() {}

    fun global(action: Int): Boolean = performGlobalAction(action)

    fun beginForceStop(pkg: String) {
        pending = pkg
        stage = 0
        deadline = SystemClock.uptimeMillis() + 8000
        h.postDelayed({
            if (pending == pkg) {
                pending = null
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
        }, 8500)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (pending == null) return
        if (SystemClock.uptimeMillis() > deadline) return
        val root = rootInActiveWindow ?: return
        val n = findText(root, if (stage == 0) FORCE else OK) ?: return
        if (clickUp(n)) {
            if (stage == 0) {
                stage = 1
            } else {
                pending = null
                h.postDelayed({ performGlobalAction(GLOBAL_ACTION_HOME) }, 700)
            }
        }
    }

    private fun findText(n: AccessibilityNodeInfo?, words: List<String>): AccessibilityNodeInfo? {
        if (n == null) return null
        val t = n.text?.toString()?.trim()?.lowercase()
        if (t != null && n.isVisibleToUser && words.contains(t)) return n
        for (i in 0 until n.childCount) {
            val r = findText(n.getChild(i), words)
            if (r != null) return r
        }
        return null
    }

    private fun clickUp(n: AccessibilityNodeInfo): Boolean {
        var x: AccessibilityNodeInfo? = n
        while (x != null) {
            if (x.isClickable) {
                return x.isEnabled && x.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            x = x.parent
        }
        return false
    }
}
