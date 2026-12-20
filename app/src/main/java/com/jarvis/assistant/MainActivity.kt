package com.jarvis.assistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity(), Core.Ui {
    private lateinit var core: Core
    private lateinit var listener: Listener
    private lateinit var root: LinearLayout
    private lateinit var titleV: TextView
    private lateinit var gear: TextView
    private lateinit var orb: OrbView
    private lateinit var statusV: TextView
    private lateinit var logv: TextView
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var send: Button
    private lateinit var mic: Button
    private var listening = false

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun has(p: String): Boolean =
        Build.VERSION.SDK_INT < 23 || checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        core = Core(this, this)
        listener = Listener(this) { core.prefs.lang }
        build()
        askPerms()
        if (core.prefs.apiKey.isBlank()) {
            log("jarvis", "Bem-vindo! Toque em ⚙ e cole sua chave de API (Groq ou Gemini).")
        } else {
            log("jarvis", "Pronto. Toque no orbe e fale um comando.")
        }
    }

    override fun onResume() {
        super.onResume()
        applyTheme()
        if (core.prefs.wake && has(Manifest.permission.RECORD_AUDIO) && ListenService.instance == null) {
            ListenService.start(this)
        }
    }

    override fun onDestroy() {
        listener.stop()
        core.release()
        super.onDestroy()
    }

    private fun build() {
        root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(16), dp(36), dp(16), dp(16))

        val bar = LinearLayout(this)
        bar.gravity = Gravity.CENTER_VERTICAL
        titleV = TextView(this)
        titleV.text = "J.A.R.V.I.S"
        titleV.textSize = 20f
        titleV.typeface = Typeface.MONOSPACE
        titleV.letterSpacing = 0.2f
        bar.addView(titleV, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        gear = TextView(this)
        gear.text = "⚙"
        gear.textSize = 28f
        gear.setPadding(dp(12), 0, dp(4), 0)
        gear.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        bar.addView(gear)
        root.addView(bar)

        orb = OrbView(this)
        orb.setOnClickListener { toggleMic() }
        root.addView(orb, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        statusV = TextView(this)
        statusV.gravity = Gravity.CENTER
        statusV.textSize = 15f
        statusV.setPadding(0, 0, 0, dp(8))
        root.addView(statusV)

        logv = TextView(this)
        logv.setTextColor(Color.WHITE)
        logv.textSize = 14f
        scroll = ScrollView(this)
        scroll.addView(logv)
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(150)))

        val row = LinearLayout(this)
        row.gravity = Gravity.CENTER_VERTICAL
        input = EditText(this)
        input.hint = "Digite um comando…"
        input.setTextColor(Color.WHITE)
        input.setHintTextColor(Color.GRAY)
        input.setSingleLine(true)
        input.imeOptions = EditorInfo.IME_ACTION_SEND
        input.setOnEditorActionListener { _, _, _ -> sendText(); true }
        row.addView(input, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        send = Button(this)
        send.text = "➤"
        send.isAllCaps = false
        send.setOnClickListener { sendText() }
        row.addView(send, LinearLayout.LayoutParams(dp(56), dp(56)))
        mic = Button(this)
        mic.text = "🎤"
        mic.isAllCaps = false
        mic.setOnClickListener { toggleMic() }
        val mp = LinearLayout.LayoutParams(dp(64), dp(64))
        mp.leftMargin = dp(8)
        row.addView(mic, mp)
        root.addView(row)

        setContentView(root)
        state(0)
    }

    private fun applyTheme() {
        val th = Themes.list[core.prefs.theme.coerceIn(0, Themes.list.size - 1)]
        root.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(th.bg1, th.bg2))
        titleV.setTextColor(th.c1)
        gear.setTextColor(th.c1)
        statusV.setTextColor(th.c1)
        orb.theme = th
        orb.style = core.prefs.style
        for (btn in listOf(send, mic)) {
            val g = GradientDrawable()
            g.shape = GradientDrawable.OVAL
            g.setColor(th.c2)
            btn.background = g
            btn.setTextColor(Color.WHITE)
        }
        window.statusBarColor = th.bg1
        window.navigationBarColor = th.bg2
        core.speaker.apply()
    }

    private fun askPerms() {
        if (Build.VERSION.SDK_INT < 23) return
        val want = arrayListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.CALL_PHONE
        )
        if (Build.VERSION.SDK_INT >= 33) want.add(Manifest.permission.POST_NOTIFICATIONS)
        val need = want.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (need.isNotEmpty()) requestPermissions(need.toTypedArray(), 1)
    }

    private fun sendText() {
        val t = input.text.toString().trim()
        if (t.isEmpty()) return
        input.setText("")
        core.speaker.stop()
        core.handle(t)
    }

    private fun toggleMic() {
        if (listening) {
            listener.stop()
            listening = false
            state(0)
            return
        }
        if (!has(Manifest.permission.RECORD_AUDIO)) {
            askPerms()
            return
        }
        if (!listener.available()) {
            log("jarvis", "Reconhecimento de voz indisponível neste aparelho. Instale/ative o app Google.")
            return
        }
        core.speaker.stop()
        listening = true
        state(1)
        listener.start(
            { statusV.text = it },
            { t ->
                listening = false
                if (t.isNotBlank()) core.handle(t) else state(0)
            },
            { e ->
                listening = false
                state(0)
                if (e != 7 && e != 6) log("jarvis", "Não consegui ouvir (erro $e). Tente de novo.")
            }
        )
    }

    override fun log(role: String, text: String) {
        val prefix = when (role) {
            "user" -> "Você: "
            "jarvis" -> "Jarvis: "
            else -> "   "
        }
        logv.append(prefix + text + "\n")
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    override fun state(s: Int) {
        orb.state = s
        statusV.text = when (s) {
            1 -> "Ouvindo…"
            2 -> "Pensando…"
            3 -> "Falando…"
            else -> "Toque no orbe para falar"
        }
        if (s == 0) ListenService.instance?.resume() else ListenService.instance?.pause()
    }
}
