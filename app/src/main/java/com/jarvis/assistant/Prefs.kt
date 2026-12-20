package com.jarvis.assistant

import android.content.Context

class Prefs(c: Context) {
    private val p = c.applicationContext.getSharedPreferences("jarvis", Context.MODE_PRIVATE)
    private fun s(k: String, d: String): String = p.getString(k, d) ?: d

    var provider: String
        get() = s("provider", "groq")
        set(v) { p.edit().putString("provider", v).apply() }
    var apiKey: String
        get() = s("key", "")
        set(v) { p.edit().putString("key", v.trim()).apply() }
    var model: String
        get() = s("model", "")
        set(v) { p.edit().putString("model", v.trim()).apply() }
    var voice: String
        get() = s("voice", "")
        set(v) { p.edit().putString("voice", v).apply() }
    var rate: Float
        get() = p.getFloat("rate", 1.0f)
        set(v) { p.edit().putFloat("rate", v).apply() }
    var pitch: Float
        get() = p.getFloat("pitch", 1.0f)
        set(v) { p.edit().putFloat("pitch", v).apply() }
    var theme: Int
        get() = p.getInt("theme", 0)
        set(v) { p.edit().putInt("theme", v).apply() }
    var style: Int
        get() = p.getInt("style", 0)
        set(v) { p.edit().putInt("style", v).apply() }
    var lang: String
        get() = s("lang", "pt-BR")
        set(v) { p.edit().putString("lang", v).apply() }
    var userName: String
        get() = s("user", "")
        set(v) { p.edit().putString("user", v.trim()).apply() }
    var wake: Boolean
        get() = p.getBoolean("wake", false)
        set(v) { p.edit().putBoolean("wake", v).apply() }

    fun modelOrDefault(): String {
        val m = model.trim()
        if (m.isNotEmpty()) return m
        return if (provider == "gemini") "gemini-2.5-flash" else "llama-3.3-70b-versatile"
    }
}
