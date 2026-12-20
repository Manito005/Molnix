package com.jarvis.assistant

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class OrbView(c: Context) : View(c) {
    var theme: JTheme = Themes.list[0]
    var style: Int = 0
    var state: Int = 0 // 0 parado, 1 ouvindo, 2 pensando, 3 falando

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var t = 0f

    private fun alpha(c: Int, a: Int): Int = (c and 0x00FFFFFF) or (a shl 24)

    override fun onDraw(cv: Canvas) {
        super.onDraw(cv)
        t += when (state) { 1 -> 0.06f; 2 -> 0.16f; 3 -> 0.09f; else -> 0.025f }
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(width, height) * 0.30f
        val amp = when (state) { 1 -> 0.10f; 2 -> 0.05f; 3 -> 0.14f; else -> 0.03f }
        val k = 1f + amp * sin(t * 2f)
        when (style) {
            0 -> orb(cv, cx, cy, r * k)
            1 -> arc(cv, cx, cy, r)
            else -> wave(cv, cx, cy, r)
        }
        postInvalidateOnAnimation()
    }

    private fun orb(cv: Canvas, cx: Float, cy: Float, r: Float) {
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(cx, cy, r * 1.9f,
            intArrayOf(alpha(theme.c1, 90), alpha(theme.c2, 30), 0),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, r * 1.9f, p)
        p.shader = RadialGradient(cx - r * 0.3f, cy - r * 0.3f, r * 1.2f,
            intArrayOf(Color.WHITE, theme.c1, theme.c2),
            floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, r, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        for (i in 1..3) {
            p.color = alpha(theme.c1, 150 - i * 35)
            cv.drawCircle(cx, cy, r * (1f + 0.22f * i + 0.05f * sin(t * 2f + i)), p)
        }
    }

    private fun arc(cv: Canvas, cx: Float, cy: Float, r: Float) {
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        for (i in 0..3) {
            val rr = r * (0.55f + 0.28f * i)
            p.strokeWidth = 6f + i * 2f
            p.color = if (i % 2 == 0) theme.c1 else theme.c2
            rect.set(cx - rr, cy - rr, cx + rr, cy + rr)
            val dir = if (i % 2 == 0) 1f else -1f
            val a0 = dir * t * 40f * (i + 1)
            cv.drawArc(rect, a0, 80f + 40f * i, false, p)
            cv.drawArc(rect, a0 + 180f, 60f + 30f * i, false, p)
        }
        p.style = Paint.Style.FILL
        val cr = r * 0.6f * (1f + 0.08f * sin(t * 3f))
        p.shader = RadialGradient(cx, cy, cr,
            intArrayOf(Color.WHITE, theme.c1, alpha(theme.c2, 0)),
            floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, cr, p)
        p.shader = null
    }

    private fun wave(cv: Canvas, cx: Float, cy: Float, r: Float) {
        p.shader = null
        p.style = Paint.Style.FILL
        val n = 21
        val w = r * 2.6f / n
        val maxH = r * 1.6f
        val amp = when (state) { 1 -> 0.7f; 2 -> 0.5f; 3 -> 1f; else -> 0.12f }
        for (i in 0 until n) {
            val x = cx - r * 1.3f + i * w + w / 2f
            val h = maxH * (0.1f + amp * abs(sin(t * 2.2f + i * 0.55f)) * (0.5f + 0.5f * abs(cos(t * 1.3f + i * 0.3f))))
            p.color = if (i % 2 == 0) theme.c1 else theme.c2
            rect.set(x - w * 0.3f, cy - h / 2f, x + w * 0.3f, cy + h / 2f)
            cv.drawRoundRect(rect, w * 0.3f, w * 0.3f, p)
        }
    }
}
