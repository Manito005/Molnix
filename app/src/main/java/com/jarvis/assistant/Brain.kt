package com.jarvis.assistant

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Brain(private val prefs: Prefs) {
    class Reply(val say: String, val actions: List<JSONObject>)

    private val hist = ArrayList<Pair<String, String>>()

    fun ask(user: String, apps: String): Reply {
        hist.add("user" to user)
        try {
            val sys = system(apps)
            val raw = if (prefs.provider == "gemini") gemini(sys) else groq(sys)
            hist.add("assistant" to raw)
            while (hist.size > 14) { hist.removeAt(0); hist.removeAt(0) }
            return parse(raw)
        } catch (e: Exception) {
            if (hist.isNotEmpty() && hist[hist.size - 1].first == "user") hist.removeAt(hist.size - 1)
            throw e
        }
    }

    private fun system(apps: String): String {
        val now = SimpleDateFormat("EEEE, dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date())
        val who = if (prefs.userName.isNotBlank()) "Trate o usuário por \"${prefs.userName}\"." else ""
        return """
Você é o JARVIS, assistente pessoal por voz que roda dentro de um celular Android. $who
Agora: $now.
Responda SEMPRE e SOMENTE com um objeto JSON válido, neste formato:
{"say":"frase curta falada ao usuário","actions":[ ... ]}

Regras:
- "say": no máximo 2 frases, natural, no idioma do usuário, sem markdown e sem emojis.
- Para pedidos que exigem ação no celular, preencha "actions" (várias ações são executadas em ordem). Para conversa ou perguntas, responda só em "say" com "actions" vazio.
- Nunca diga que fez algo que não esteja em "actions". Se não for possível, explique em "say".
- Use o nome do app exatamente como o usuário falou ou como aparece na lista de apps instalados.

Ações possíveis (campo "type"):
{"type":"open_app","name":"WhatsApp"}
{"type":"close_app","name":"YouTube"}
{"type":"open_url","url":"https://site.com"}
{"type":"search_web","query":"texto"}
{"type":"play_music","query":"artista ou música"}
{"type":"play_video","query":"o que procurar no YouTube"}
{"type":"open_folder","name":"downloads|documentos|musicas|fotos|camera|videos|screenshots|raiz"}
{"type":"call","target":"nome do contato ou número"}
{"type":"whatsapp","to":"nome do contato ou número com DDI","text":"mensagem"}
{"type":"navigate","place":"endereço ou lugar"}
{"type":"flashlight","on":true}
{"type":"volume","mode":"up|down|max|mute|set","percent":50}
{"type":"alarm","hour":7,"minute":30,"label":"texto"}
{"type":"timer","seconds":300,"label":"texto"}
{"type":"settings","page":"wifi|bluetooth|display|sound|battery|apps|location|airplane|data|accessibility|storage|main"}
{"type":"camera"}
{"type":"system","do":"home|back|recents|notifications|quick_settings|lock|screenshot"}

Apps instalados: $apps
""".trimIndent()
    }

    private fun groq(sys: String): String {
        val msgs = JSONArray().put(JSONObject().put("role", "system").put("content", sys))
        for (h in hist) msgs.put(JSONObject().put("role", h.first).put("content", h.second))
        val body = JSONObject()
            .put("model", prefs.modelOrDefault())
            .put("messages", msgs)
            .put("temperature", 0.3)
            .put("response_format", JSONObject().put("type", "json_object"))
        val r = JSONObject(post("https://api.groq.com/openai/v1/chat/completions", body.toString(),
            mapOf("Authorization" to "Bearer " + prefs.apiKey)))
        return r.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
    }

    private fun gemini(sys: String): String {
        val contents = JSONArray()
        for (h in hist) {
            contents.put(JSONObject()
                .put("role", if (h.first == "user") "user" else "model")
                .put("parts", JSONArray().put(JSONObject().put("text", h.second))))
        }
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sys))))
            .put("contents", contents)
            .put("generationConfig", JSONObject().put("temperature", 0.3).put("responseMimeType", "application/json"))
        val url = "https://generativelanguage.googleapis.com/v1beta/models/" + prefs.modelOrDefault() + ":generateContent"
        val r = JSONObject(post(url, body.toString(), mapOf("x-goog-api-key" to prefs.apiKey)))
        return r.getJSONArray("candidates").getJSONObject(0).getJSONObject("content")
            .getJSONArray("parts").getJSONObject(0).getString("text")
    }

    private fun post(url: String, body: String, headers: Map<String, String>): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 15000
            c.readTimeout = 45000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            for ((k, v) in headers) c.setRequestProperty(k, v)
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val txt = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            if (code !in 200..299) throw RuntimeException("Erro $code: " + errMsg(txt))
            return txt
        } finally {
            c.disconnect()
        }
    }

    private fun errMsg(t: String): String {
        var m = t
        try {
            val o = JSONObject(t).opt("error")
            if (o is JSONObject) m = o.optString("message", t)
        } catch (e: Exception) {
        }
        return m.take(200)
    }

    private fun parse(raw: String): Reply {
        val s = raw.indexOf('{')
        val e = raw.lastIndexOf('}')
        if (s >= 0 && e > s) {
            try {
                val o = JSONObject(raw.substring(s, e + 1))
                val arr = o.optJSONArray("actions")
                val list = ArrayList<JSONObject>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val a = arr.optJSONObject(i)
                        if (a != null) list.add(a)
                    }
                }
                return Reply(o.optString("say"), list)
            } catch (ex: Exception) {
            }
        }
        return Reply(raw.trim(), emptyList())
    }
}
