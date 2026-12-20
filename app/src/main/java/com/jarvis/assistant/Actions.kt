package com.jarvis.assistant

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.ActivityManager
import android.app.DownloadManager
import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import org.json.JSONObject
import java.net.URLEncoder
import java.text.Normalizer

class Actions(private val ctx: Context) {
    private val pm: PackageManager = ctx.packageManager

    class App(val label: String, val pkg: String)

    private val alias: Map<String, List<String>> = mapOf(
        "zap" to listOf("whatsapp"), "zapzap" to listOf("whatsapp"),
        "insta" to listOf("instagram"), "face" to listOf("facebook"),
        "navegador" to listOf("chrome", "browser", "internet"), "browser" to listOf("chrome", "navegador"),
        "ajustes" to listOf("configuracoes", "settings"), "configuracoes" to listOf("settings", "ajustes"),
        "settings" to listOf("configuracoes", "ajustes"),
        "musica" to listOf("spotify", "youtubemusic", "music"), "video" to listOf("youtube")
    )

    private fun apps(): List<App> {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(i, 0)
            .map { App(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .distinctBy { it.pkg }
    }

    fun appNames(): String = apps().map { it.label }.sorted().joinToString(", ")

    private fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]"), "")

    private fun has(p: String): Boolean =
        Build.VERSION.SDK_INT < 23 || ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun findApp(name: String): App? {
        val q0 = norm(name)
        if (q0.isEmpty()) return null
        val list = apps()
        val cands = listOf(q0) + (alias[q0] ?: emptyList())
        for (q in cands) {
            val r = list.firstOrNull { norm(it.label) == q }
                ?: list.firstOrNull { norm(it.label).startsWith(q) }
                ?: list.firstOrNull { norm(it.label).contains(q) }
                ?: list.firstOrNull { norm(it.label).length >= 4 && q.contains(norm(it.label)) }
                ?: list.firstOrNull { it.pkg.lowercase().contains(q) }
            if (r != null) return r
        }
        return null
    }

    private fun go(i: Intent) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
    }

    private fun view(u: String): Intent = Intent(Intent.ACTION_VIEW, Uri.parse(u))
    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    fun run(a: JSONObject): String {
        return try {
            exec(a)
        } catch (e: ActivityNotFoundException) {
            "✗ Nenhum app no celular consegue fazer isso."
        } catch (e: SecurityException) {
            "✗ Falta uma permissão: " + (e.message ?: "")
        } catch (e: Exception) {
            "✗ " + (e.message ?: e.javaClass.simpleName)
        }
    }

    private fun exec(a: JSONObject): String {
        return when (a.optString("type")) {
            "open_app" -> openApp(a.optString("name"))
            "close_app" -> closeApp(a.optString("name"))
            "open_url" -> openUrl(a.optString("url"))
            "search_web" -> { go(view("https://www.google.com/search?q=" + enc(a.optString("query")))); "✓ Pesquisando" }
            "play_music" -> playMusic(a.optString("query"))
            "play_video" -> { go(view("https://www.youtube.com/results?search_query=" + enc(a.optString("query")))); "✓ Abrindo vídeos" }
            "open_folder" -> folder(a.optString("name"))
            "call" -> call(a.optString("target"))
            "whatsapp" -> whatsapp(a)
            "navigate" -> navigate(a.optString("place"))
            "flashlight" -> flashlight(a.optBoolean("on", true))
            "volume" -> volume(a)
            "alarm" -> alarm(a)
            "timer" -> timer(a)
            "settings" -> settings(a.optString("page"))
            "camera" -> { go(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)); "✓ Câmera" }
            "system" -> system(a.optString("do"))
            else -> "✗ Ação desconhecida: " + a.optString("type")
        }
    }

    private fun openApp(name: String): String {
        val app = findApp(name) ?: return "✗ App não encontrado: $name"
        val i = pm.getLaunchIntentForPackage(app.pkg) ?: return "✗ Não consegui abrir ${app.label}"
        go(i)
        return "✓ Abrindo ${app.label}"
    }

    private fun closeApp(name: String): String {
        val app = findApp(name) ?: return "✗ App não encontrado: $name"
        if (app.pkg == ctx.packageName) return "✗ Não posso fechar a mim mesmo"
        (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).killBackgroundProcesses(app.pkg)
        val acc = JarvisAccess.instance
            ?: return "✓ Encerrei ${app.label} em segundo plano. Para fechar à força, ative a acessibilidade do Jarvis."
        acc.beginForceStop(app.pkg)
        go(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + app.pkg)))
        return "✓ Fechando ${app.label}"
    }

    private fun openUrl(u0: String): String {
        var u = u0.trim()
        if (u.isEmpty()) return "✗ Site vazio"
        if (u.contains(" ")) { go(view("https://www.google.com/search?q=" + enc(u))); return "✓ Pesquisando" }
        if (!u.contains("://")) u = "https://$u"
        go(view(u))
        return "✓ Abrindo $u"
    }

    private fun playMusic(q: String): String {
        val i = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
            .putExtra(SearchManager.QUERY, q)
            .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
        return try {
            go(i)
            "✓ Tocando $q"
        } catch (e: ActivityNotFoundException) {
            go(view("https://music.youtube.com/search?q=" + enc(q)))
            "✓ Procurando $q no YouTube Music"
        }
    }

    private fun folder(n: String): String {
        val q = norm(n)
        val id = when {
            q.contains("download") || q.contains("baix") -> "primary:Download"
            q.contains("document") -> "primary:Documents"
            q.contains("music") -> "primary:Music"
            q.contains("screenshot") || q.contains("captura") -> "primary:Pictures/Screenshots"
            q.contains("foto") || q.contains("imagem") || q.contains("picture") || q.contains("galeria") -> "primary:Pictures"
            q.contains("camera") || q.contains("dcim") -> "primary:DCIM"
            q.contains("video") || q.contains("filme") -> "primary:Movies"
            else -> "primary:"
        }
        return try {
            val uri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", id)
            go(Intent(Intent.ACTION_VIEW).setDataAndType(uri, DocumentsContract.Document.MIME_TYPE_DIR)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            "✓ Abrindo pasta $n"
        } catch (e: Exception) {
            go(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
            "✓ Abrindo Downloads (não achei app para a pasta $n)"
        }
    }

    private fun phoneFor(t: String): String? {
        val digits = t.filter { it.isDigit() || it == '+' }
        if (digits.count { it.isDigit() } >= 5) return digits
        if (!has(Manifest.permission.READ_CONTACTS)) return null
        val q = norm(t)
        if (q.isEmpty()) return null
        val cur = ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, null) ?: return null
        return cur.use { c ->
            var best: String? = null
            var exact: String? = null
            while (c.moveToNext() && exact == null) {
                val n = norm(c.getString(0) ?: "")
                if (n == q) exact = c.getString(1)
                else if (best == null && n.contains(q)) best = c.getString(1)
            }
            exact ?: best
        }
    }

    private fun call(t: String): String {
        val n = phoneFor(t) ?: return "✗ Não achei o contato \"$t\" (permita Contatos ou diga o número)"
        val act = if (has(Manifest.permission.CALL_PHONE)) Intent.ACTION_CALL else Intent.ACTION_DIAL
        go(Intent(act, Uri.fromParts("tel", n, null)))
        return "✓ Ligando para $t"
    }

    private fun whatsapp(a: JSONObject): String {
        val to = a.optString("to")
        val text = a.optString("text")
        val num = if (to.isBlank()) null else phoneFor(to)?.filter { it.isDigit() }
        val url = if (num != null) "https://wa.me/$num?text=" + enc(text) else "https://wa.me/?text=" + enc(text)
        go(view(url))
        return "✓ WhatsApp aberto, toque em enviar"
    }

    private fun navigate(p: String): String {
        return try {
            go(view("google.navigation:q=" + enc(p)))
            "✓ Navegando para $p"
        } catch (e: ActivityNotFoundException) {
            go(view("geo:0,0?q=" + enc(p)))
            "✓ Mostrando $p no mapa"
        }
    }

    private fun flashlight(on: Boolean): String {
        if (Build.VERSION.SDK_INT < 23) return "✗ Lanterna por voz requer Android 6 ou mais novo"
        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull {
            cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return "✗ Este aparelho não tem lanterna"
        cm.setTorchMode(id, on)
        return if (on) "✓ Lanterna ligada" else "✓ Lanterna desligada"
    }

    private fun volume(a: JSONObject): String {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val s = AudioManager.STREAM_MUSIC
        val max = am.getStreamMaxVolume(s)
        val cur = am.getStreamVolume(s)
        val step = maxOf(1, Math.round(max * 0.2f))
        val target = when (a.optString("mode")) {
            "up" -> cur + step
            "down" -> cur - step
            "max" -> max
            "mute" -> 0
            "set" -> Math.round(max * a.optInt("percent", 50) / 100f)
            else -> return "✗ Modo de volume inválido"
        }.coerceIn(0, max)
        am.setStreamVolume(s, target, AudioManager.FLAG_SHOW_UI)
        return "✓ Volume em " + (target * 100 / max) + "%"
    }

    private fun alarm(a: JSONObject): String {
        val h = a.optInt("hour", -1)
        val m = a.optInt("minute", 0)
        if (h !in 0..23 || m !in 0..59) return "✗ Hora inválida"
        go(Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, h)
            .putExtra(AlarmClock.EXTRA_MINUTES, m)
            .putExtra(AlarmClock.EXTRA_MESSAGE, a.optString("label", "Jarvis"))
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true))
        return "✓ Alarme para " + "%02d:%02d".format(h, m)
    }

    private fun timer(a: JSONObject): String {
        val s = a.optInt("seconds", 0)
        if (s < 1) return "✗ Tempo inválido"
        go(Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, s)
            .putExtra(AlarmClock.EXTRA_MESSAGE, a.optString("label", "Jarvis"))
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true))
        return "✓ Timer de $s segundos"
    }

    private fun settings(page: String): String {
        val act = when (page.lowercase()) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "apps" -> Settings.ACTION_APPLICATION_SETTINGS
            "location" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            "airplane" -> Settings.ACTION_AIRPLANE_MODE_SETTINGS
            "data" -> Settings.ACTION_WIRELESS_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "storage" -> Settings.ACTION_INTERNAL_STORAGE_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return try {
            go(Intent(act))
            "✓ Abrindo configurações"
        } catch (e: ActivityNotFoundException) {
            go(Intent(Settings.ACTION_SETTINGS))
            "✓ Abrindo configurações"
        }
    }

    private fun system(k: String): String {
        if (k == "home") {
            go(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
            return "✓ Tela inicial"
        }
        val acc = JarvisAccess.instance ?: return "✗ Ative a acessibilidade do Jarvis nas configurações"
        val code = when (k) {
            "back" -> AccessibilityService.GLOBAL_ACTION_BACK
            "recents" -> AccessibilityService.GLOBAL_ACTION_RECENTS
            "notifications" -> AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
            "quick_settings" -> AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS
            "lock" -> if (Build.VERSION.SDK_INT >= 28) AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN else return "✗ Bloquear a tela requer Android 9 ou mais novo"
            "screenshot" -> if (Build.VERSION.SDK_INT >= 28) AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT else return "✗ Captura de tela requer Android 9 ou mais novo"
            else -> return "✗ Comando de sistema desconhecido: $k"
        }
        acc.global(code)
        return "✓ Feito"
    }
}
