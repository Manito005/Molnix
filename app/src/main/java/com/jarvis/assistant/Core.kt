package com.jarvis.assistant

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject

class Core(ctx: Context, private val ui: Ui?) {
    interface Ui {
        fun log(role: String, text: String)
        fun state(s: Int)
    }

    val prefs = Prefs(ctx)
    val speaker = Speaker(ctx)
    private val actions = Actions(ctx)
    private val brain = Brain(prefs)
    private val main = Handler(Looper.getMainLooper())

    fun say(text: String, done: (() -> Unit)? = null) {
        if (text.isBlank()) {
            ui?.state(0)
            done?.invoke()
            return
        }
        ui?.log("jarvis", text)
        ui?.state(3)
        speaker.speak(text) {
            ui?.state(0)
            done?.invoke()
        }
    }

    fun handle(text: String, done: (() -> Unit)? = null) {
        ui?.log("user", text)
        ui?.state(2)
        if (prefs.apiKey.isBlank()) {
            say("Cole sua chave de API nas configurações.", done)
            return
        }
        Thread {
            try {
                val r = brain.ask(text, actions.appNames())
                main.post {
                    val fails = ArrayList<String>()
                    runActions(r.actions, 0, fails) {
                        say(if (fails.isNotEmpty()) "Não consegui. " + fails[0] else r.say, done)
                    }
                }
            } catch (e: Exception) {
                main.post { say(("Erro. " + (e.message ?: "falha de conexão")).take(160), done) }
            }
        }.start()
    }

    private fun runActions(list: List<JSONObject>, i: Int, fails: MutableList<String>, end: () -> Unit) {
        if (i >= list.size) {
            end()
            return
        }
        val res = actions.run(list[i])
        ui?.log("action", res)
        if (res.startsWith("✗")) fails.add(res.removePrefix("✗").trim())
        if (i + 1 < list.size) {
            main.postDelayed({ runActions(list, i + 1, fails, end) }, 900)
        } else {
            end()
        }
    }

    fun release() {
        speaker.shutdown()
    }
}
