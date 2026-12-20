package com.jarvis.assistant

import android.graphics.Color

class JTheme(val name: String, val bg1: Int, val bg2: Int, val c1: Int, val c2: Int)

object Themes {
    private fun t(n: String, b1: String, b2: String, c1: String, c2: String) =
        JTheme(n, Color.parseColor(b1), Color.parseColor(b2), Color.parseColor(c1), Color.parseColor(c2))

    val list: List<JTheme> = listOf(
        t("Stark Azul", "#020B1A", "#0A2540", "#00E5FF", "#2979FF"),
        t("Neon Rosa", "#12001F", "#2B0A3D", "#FF2BD6", "#7C4DFF"),
        t("Matrix Verde", "#000A03", "#04210F", "#00FF66", "#00B84A"),
        t("Mark Ouro", "#140B00", "#2E1A00", "#FFC400", "#FF6D00"),
        t("Iron Vermelho", "#14030A", "#2E0A14", "#FF1744", "#FF9100"),
        t("Gelo Branco", "#06121C", "#12303F", "#E0F7FA", "#4DD0E1")
    )
    val styles: List<String> = listOf("Orbe", "Reator Arc", "Ondas")
}
