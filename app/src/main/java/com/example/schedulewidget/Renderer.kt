package com.example.schedulewidget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils

object Renderer {
    private val FAMILIES = listOf(
        "sans-serif", "sans-serif-black", "sans-serif-light", "sans-serif-condensed",
        "serif", "monospace", "cursive", "casual"
    )

    private fun face(i: Int, bold: Boolean): Typeface =
        Typeface.create(FAMILIES.getOrElse(i) { "sans-serif" }, if (bold) Typeface.BOLD else Typeface.NORMAL)

    private fun alpha(c: Int, a: Int): Int = (c and 0x00FFFFFF) or (a shl 24)

    private fun fit(
        c: Canvas, text: String, x: Float, base: Float, maxW: Float,
        size: Float, minSize: Float, color: Int, tf: Typeface, spacing: Float = 0f
    ) {
        if (text.isEmpty()) return
        var s = size
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG)
        tp.typeface = tf
        tp.color = color
        tp.letterSpacing = spacing
        tp.textSize = s
        while (s > minSize && tp.measureText(text) > maxW) {
            s -= 1f
            tp.textSize = s
        }
        val t = TextUtils.ellipsize(text, tp, maxW, TextUtils.TruncateAt.END).toString()
        c.drawText(t, x, base, tp)
    }

    fun render(cfg: Config, snap: Snap, wDp: Float, hDp: Float, density: Float): Bitmap {
        var dp = density
        if (wDp * dp > 1100f) dp = 1100f / wDp
        val w = (wDp * dp).toInt().coerceAtLeast(20)
        val h = (hDp * dp).toInt().coerceAtLeast(20)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val col1 = Config.color(cfg.c1, 0xFF2A5BA8.toInt())
        val col2 = Config.color(cfg.c2, 0xFF0A1A38.toInt())
        val tx = Config.color(cfg.tx, 0xFFFFFFFF.toInt())
        val acc = Config.color(cfg.ac, 0xFF8FB8FF.toInt())
        val muted = alpha(tx, 190)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        bg.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), col1, col2, Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 28 * dp, 28 * dp, bg)

        val pad = 14 * dp
        val availH = h - 2 * pad
        val f = (availH / (100 * dp)).coerceIn(0.6f, 1.25f)
        val u = dp * f
        val showPanel = wDp >= 230f && snap.items.isNotEmpty()
        val gap = 10 * dp
        val leftW = if (showPanel) (w - 2 * pad - gap) * 0.52f else w - 2 * pad

        var y = pad + maxOf(0f, (availH - 98 * u) / 2)
        fit(c, snap.label, pad, y + 11 * u, leftW, 11 * u, 8 * u, acc, face(cfg.font, true), 0.08f)
        y += 19 * u
        fit(c, snap.title, pad, y + 23 * u, leftW, 24 * u, 12 * u, tx, face(cfg.font, true))
        y += 32 * u
        fit(c, snap.big, pad, y + 25 * u, leftW, 26 * u, 11 * u, tx, face(cfg.font, true))
        y += 34 * u
        fit(c, snap.sub, pad, y + 12 * u, leftW, 13 * u, 8 * u, muted, face(cfg.font, false))

        if (showPanel) {
            val px = pad + leftW + gap
            val pw = w - pad - px
            val rect = RectF(px, pad, px + pw, h - pad)
            val pp = Paint(Paint.ANTI_ALIAS_FLAG)
            pp.color = alpha(tx, 36)
            c.drawRoundRect(rect, 22 * dp, 22 * dp, pp)
            val ip = 12 * dp
            fit(c, "ДАЛЬШЕ", px + ip, pad + ip + 9 * u, pw - 2 * ip, 10 * u, 7 * u, acc, face(cfg.font, true), 0.08f)
            val top = pad + ip + 17 * u
            val rowH = 33 * u
            val rows = ((rect.bottom - ip - top) / rowH).toInt().coerceIn(1, 3)
            for (i in 0 until minOf(rows, snap.items.size)) {
                val by = top + i * rowH
                fit(c, snap.items[i].first, px + ip, by + 14 * u, pw - 2 * ip, 14 * u, 9 * u, tx, face(cfg.font, true))
                fit(c, snap.items[i].second, px + ip, by + 27 * u, pw - 2 * ip, 11 * u, 8 * u, muted, face(cfg.font, false))
            }
        }
        return bmp
    }
}
