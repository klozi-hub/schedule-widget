package com.klozi.rozklad

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.ColorUtils
import java.util.Calendar
import kotlin.math.max
import kotlin.math.min

/** Кольори теми, похідні від одного акцентного кольору. */
class Palette(val t: WidgetTheme) {
    val gloss = t.style == Style.GLOSS
    private val a = t.accent
    private val lightAccent = ColorUtils.calculateLuminance(a) > 0.55

    fun lt(f: Float): Int = ColorUtils.blendARGB(a, Color.WHITE, f)
    fun dk(f: Float): Int = ColorUtils.blendARGB(a, Color.BLACK, f)
    fun al(c: Int, f: Float): Int = ColorUtils.setAlphaComponent(c, (255 * f).toInt())

    private val onAccent = if (lightAccent) dk(0.78f) else Color.WHITE

    val rim: IntArray = intArrayOf(Color.WHITE, lt(0.88f), lt(0.72f))
    val panelBg: IntArray =
        if (gloss) intArrayOf(lt(0.25f), a, dk(0.28f)) else intArrayOf(0xFF1D1D1D.toInt(), 0xFF0B0B0B.toInt())
    val panelText: Int = if (gloss) onAccent else Color.WHITE
    val panelSub: Int = if (gloss) al(onAccent, 0.88f) else 0xFFB9A3A3.toInt()
    val nextTitle: Int = if (gloss) al(onAccent, 0.8f) else a
    val rowTime: Int = if (gloss) al(onAccent, 0.92f) else lt(0.4f)

    val tileBg: IntArray =
        if (gloss) intArrayOf(Color.WHITE, lt(0.94f), lt(0.82f)) else intArrayOf(al(a, 0.30f), al(Color.WHITE, 0.04f))
    val tileBorder: Int = if (gloss) lt(0.62f) else al(a, 0.45f)
    val tileTitle: Int = if (gloss) dk(0.08f) else Color.WHITE
    val tileRange: Int = if (gloss) lt(0.3f) else lt(0.45f)
    val tileBig: Int = if (gloss) a else Color.WHITE
    val tileLbl: Int = if (gloss) ColorUtils.blendARGB(lt(0.4f), 0xFF777777.toInt(), 0.35f) else 0xFFB9A3A3.toInt()

    val badgeBg: IntArray = if (gloss) intArrayOf(lt(0.2f), dk(0.1f)) else intArrayOf(a, dk(0.35f))
    val badgeText: Int = onAccent
    val barTrack: Int = if (gloss) lt(0.8f) else al(Color.WHITE, 0.14f)
    val barFill: IntArray = if (gloss) intArrayOf(lt(0.2f), dk(0.08f)) else intArrayOf(lt(0.4f), a)

    val nBg: IntArray =
        if (gloss) intArrayOf(Color.WHITE, lt(0.86f)) else intArrayOf(al(a, 0.28f), al(a, 0.28f))
    val nBorder: Int = if (gloss) 0 else al(a, 0.75f)
    val nText: Int = if (gloss) dk(0.05f) else Color.WHITE

    val pillBg: IntArray =
        if (gloss) intArrayOf(Color.WHITE, lt(0.86f)) else intArrayOf(al(a, 0.30f), al(a, 0.08f))
    val pillBorder: Int = if (gloss) 0 else al(a, 0.55f)
    val pillText: Int = if (gloss) dk(0.35f) else Color.WHITE
    val pillBold: Int = if (gloss) a else Color.WHITE
    val tree: Int = a

    val bulbs: IntArray =
        if (gloss) intArrayOf(Color.WHITE, 0xFFFFE9A8.toInt(), 0xFFFFB3B3.toInt(), Color.WHITE, 0xFFFFF3C4.toInt())
        else intArrayOf(a, Color.WHITE, lt(0.5f), a, lt(0.8f))
    val wire: Int = if (gloss) al(Color.WHITE, 0.55f) else al(Color.WHITE, 0.2f)
    val snow: Int = al(Color.WHITE, if (gloss) 0.85f else 0.7f)
}

object Renderer {
    private val BOLD: Typeface = Typeface.create("sans-serif", Typeface.BOLD)
    private val BLACK: Typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
    private val MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    private class Item(val h: Float, val draw: (Float) -> Unit)

    fun render(
        kind: WidgetKind, w: Int, h: Int, theme: WidgetTheme, sd: ScheduleData,
        now: Calendar = Calendar.getInstance()
    ): Bitmap {
        val bmp = Bitmap.createBitmap(max(w, 40), max(h, 40), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val st = Logic.compute(sd, now)
        val p = Palette(theme)
        val fw = bmp.width.toFloat()
        val fh = bmp.height.toFloat()
        if (kind == WidgetKind.STRIP) {
            strip(c, fw, fh, p, st, theme)
        } else {
            val wide = kind == WidgetKind.LARGE && fw / fh >= 1.5f
            main(c, fw, fh, p, st, theme, wide, kind == WidgetKind.LARGE)
        }
        return bmp
    }

    // ---------- допоміжне ----------

    private fun tp(size: Float, color: Int, tf: Typeface, spacing: Float = 0f): TextPaint {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG)
        p.textSize = size
        p.color = color
        p.typeface = tf
        p.letterSpacing = spacing
        return p
    }

    private fun lineH(p: Paint): Float = p.fontMetrics.descent - p.fontMetrics.ascent

    private fun drawTop(c: Canvas, text: String, x: Float, top: Float, p: Paint) {
        c.drawText(text, x, top - p.fontMetrics.ascent, p)
    }

    private fun drawMid(c: Canvas, text: String, x: Float, cy: Float, p: Paint) {
        val fm = p.fontMetrics
        c.drawText(text, x, cy - (fm.ascent + fm.descent) / 2f, p)
    }

    private fun shaderV(top: Float, bottom: Float, cols: IntArray): Shader =
        LinearGradient(0f, top, 0f, bottom, cols, null, Shader.TileMode.CLAMP)

    private fun fillR(c: Canvas, r: RectF, rad: Float, cols: IntArray) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = shaderV(r.top, r.bottom, cols)
        c.drawRoundRect(r, rad, rad, p)
    }

    private fun strokeR(c: Canvas, r: RectF, rad: Float, color: Int, width: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = width
        p.color = color
        val h = width / 2f
        c.drawRoundRect(RectF(r.left + h, r.top + h, r.right - h, r.bottom - h), rad - h, rad - h, p)
    }

    /** Зменшує текст, поки не влізе; якщо все одно довгий — обрізає з «…». */
    private fun fitText(text: String, p: TextPaint, maxW: Float): String {
        val start = p.textSize
        while (p.measureText(text) > maxW && p.textSize > start * 0.72f) p.textSize = p.textSize * 0.96f
        if (p.measureText(text) <= maxW) return text
        return TextUtils.ellipsize(text, p, maxW, TextUtils.TruncateAt.END).toString()
    }

    private fun shadow(p: Paint, th: Palette, u: Float) {
        if (th.gloss) p.setShadowLayer(1.2f * u, 0f, 0.4f * u, 0x8C6E0000.toInt())
        else p.setShadowLayer(1.6f * u, 0f, 0f, th.al(th.tree, 0.7f))
    }

    // ---------- рамка, гірлянда, сніг ----------

    private fun frame(c: Canvas, w: Float, h: Float, u: Float, p: Palette, garland: Boolean, snow: Boolean): RectF {
        val r = 5.5f * u
        val b = 1.3f * u
        val outer = RectF(0f, 0f, w, h)
        val panel = RectF(b, b, w - b, h - b)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val clip = Path()
        if (p.gloss) {
            fillR(c, outer, r, p.rim)
            fillR(c, panel, r - b, p.panelBg)
            clip.addRoundRect(panel, r - b, r - b, Path.Direction.CW)
            c.save()
            c.clipPath(clip)
            paint.shader = LinearGradient(
                0f, panel.top, 0f, panel.top + panel.height() * 0.38f,
                0x59FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP
            )
            c.drawRect(panel.left, panel.top, panel.right, panel.top + panel.height() * 0.38f, paint)
            paint.shader = LinearGradient(
                0f, panel.bottom - panel.height() * 0.3f, 0f, panel.bottom,
                0x00000000, 0x5A500000, Shader.TileMode.CLAMP
            )
            c.drawRect(panel.left, panel.bottom - panel.height() * 0.3f, panel.right, panel.bottom, paint)
            c.restore()
            strokeR(c, panel, r - b, 0x59FFFFFF, 0.3f * u)
        } else {
            fillR(c, outer, r, p.panelBg)
            clip.addRoundRect(outer, r, r, Path.Direction.CW)
            c.save()
            c.clipPath(clip)
            paint.shader = RadialGradient(
                0f, h, w * 0.6f, intArrayOf(p.al(p.tree, 0.28f), 0x00000000),
                null, Shader.TileMode.CLAMP
            )
            c.drawRect(outer, paint)
            paint.shader = RadialGradient(
                w, 0f, w * 0.5f, intArrayOf(p.al(p.tree, 0.18f), 0x00000000),
                null, Shader.TileMode.CLAMP
            )
            c.drawRect(outer, paint)
            c.restore()
            strokeR(c, outer, r, p.al(p.tree, 0.5f), 0.3f * u)
        }

        if (snow) {
            val sp = Paint(Paint.ANTI_ALIAS_FLAG)
            sp.color = p.snow
            val xs = floatArrayOf(0.12f, 0.36f, 0.55f, 0.73f, 0.90f, 0.22f, 0.64f)
            val ys = floatArrayOf(0.30f, 0.68f, 0.22f, 0.84f, 0.38f, 0.90f, 0.52f)
            for (i in xs.indices) {
                c.drawCircle(panel.left + panel.width() * xs[i], panel.top + panel.height() * ys[i], 0.33f * u, sp)
            }
        }

        if (garland) {
            val x0 = panel.left + 4f * u
            val x1 = panel.right - 4f * u
            val y0 = panel.top + 1.0f * u
            val wp = Paint(Paint.ANTI_ALIAS_FLAG)
            wp.color = p.wire
            c.drawRoundRect(RectF(x0, y0 + 0.2f * u, x1, y0 + 0.45f * u), 0.12f * u, 0.12f * u, wp)
            val n = 18
            val bw = 1.1f * u
            val bh = 1.6f * u
            for (i in 0 until n) {
                val x = x0 + i * (x1 - x0 - bw) / (n - 1)
                val bp = Paint(Paint.ANTI_ALIAS_FLAG)
                val col = p.bulbs[i % p.bulbs.size]
                bp.color = col
                bp.setShadowLayer(1.2f * u, 0f, 0f, col)
                c.drawOval(RectF(x, y0 + 0.3f * u, x + bw, y0 + 0.3f * u + bh), bp)
            }
        }
        return panel
    }

    // ---------- основна плитка (поточний урок) ----------

    private fun tileContent(
        u: Float, s: Float, iw: Float, p: Palette, st: UiState,
        maxLines: Int, showRange: Boolean, showBar: Boolean
    ): Pair<Float, (Canvas, Float, Float) -> Unit> {
        // бейдж
        val bp = tp(2.2f * u * s, p.badgeText, BOLD, 0.06f)
        val badge = fitText(st.badge, bp, iw - 3.6f * u * s)
        val badgeW = bp.measureText(badge) + 3.6f * u * s
        val badgeH = lineH(bp) + 1.4f * u * s

        // назва
        val sp = tp(4.6f * u * s, p.tileTitle, BOLD)
        val subj = StaticLayout.Builder
            .obtain(st.subject, 0, st.subject.length, sp, max(iw.toInt(), 1))
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setLineSpacing(0f, 0.92f)
            .build()
        val mtS = 1.6f * u * s

        // час уроку
        val rp = tp(3f * u * s, p.tileRange, MEDIUM)
        val hasRange = showRange && st.range.isNotEmpty()
        val rangeH = if (hasRange) lineH(rp) else 0f
        val mtR = if (hasRange) 1f * u * s else 0f

        // скільки лишилось
        val bigP = tp(7.6f * u * s, p.tileBig, BLACK)
        val lblP = tp(2.4f * u * s, p.tileLbl, MEDIUM)
        val hasLeft = st.big.isNotEmpty()
        if (hasLeft) {
            while (bigP.measureText(st.big) > iw && bigP.textSize > 4f) bigP.textSize = bigP.textSize * 0.95f
        }
        val gapL = 1.2f * u * s
        val sameLine = hasLeft && bigP.measureText(st.big) + gapL + lblP.measureText(st.lbl) <= iw
        val leftH = if (!hasLeft) 0f else if (sameLine) lineH(bigP) else lineH(bigP) + lineH(lblP)
        val mtL = if (hasLeft) 1.8f * u * s else 0f

        // смужка
        val hasBar = showBar && st.pct >= 0f
        val barH = if (hasBar) 1.4f * u * s else 0f
        val mtB = if (hasBar) 1.8f * u * s else 0f

        val total = badgeH + mtS + subj.height + mtR + rangeH + mtL + leftH + mtB + barH

        val draw: (Canvas, Float, Float) -> Unit = { c, x, top ->
            var y = top
            val br = RectF(x, y, x + badgeW, y + badgeH)
            fillR(c, br, badgeH / 2f, p.badgeBg)
            drawMid(c, badge, x + 1.8f * u * s, y + badgeH / 2f, bp)
            y += badgeH + mtS

            c.save()
            c.translate(x, y)
            subj.draw(c)
            c.restore()
            y += subj.height + mtR

            if (hasRange) {
                drawTop(c, st.range, x, y, rp)
                y += rangeH
            }
            y += mtL
            if (hasLeft) {
                bigP.setShadowLayer(0.6f * u * s, 0f, 0.3f * u * s, p.al(p.tileBig, 0.3f))
                drawTop(c, st.big, x, y, bigP)
                if (sameLine) {
                    val bx = x + bigP.measureText(st.big) + gapL
                    val by = y - bigP.fontMetrics.ascent
                    c.drawText(st.lbl, bx, by, lblP)
                } else {
                    drawTop(c, st.lbl, x, y + lineH(bigP), lblP)
                }
                y += leftH
            }
            y += mtB
            if (hasBar) {
                val track = RectF(x, y, x + iw, y + barH)
                val tpnt = Paint(Paint.ANTI_ALIAS_FLAG)
                tpnt.color = p.barTrack
                c.drawRoundRect(track, barH / 2f, barH / 2f, tpnt)
                val fw = iw * min(max(st.pct, 0f), 100f) / 100f
                if (fw > 0.5f) {
                    val fr = RectF(x, y, x + max(fw, barH), y + barH)
                    val fp = Paint(Paint.ANTI_ALIAS_FLAG)
                    fp.shader = LinearGradient(fr.left, 0f, fr.right, 0f, p.barFill, null, Shader.TileMode.CLAMP)
                    c.drawRoundRect(fr, barH / 2f, barH / 2f, fp)
                }
            }
        }
        return Pair(total, draw)
    }

    private fun drawTile(
        c: Canvas, r: RectF, u: Float, rad: Float, p: Palette, st: UiState,
        maxLines: Int, showRange: Boolean, showBar: Boolean
    ) {
        // тінь + фон
        val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        bg.shader = shaderV(r.top, r.bottom, p.tileBg)
        if (p.gloss) bg.setShadowLayer(1.4f * u, 0f, 0.6f * u, 0x66500000)
        c.drawRoundRect(r, rad, rad, bg)
        strokeR(c, r, rad, p.tileBorder, 0.35f * u)

        val padX = 2.6f * u
        val padY = 2.2f * u
        val iw = r.width() - 2 * padX
        val ih = r.height() - 2 * padY
        var s = 1f
        var res = tileContent(u, s, iw, p, st, maxLines, showRange, showBar)
        while (res.first > ih && s > 0.4f) {
            s -= 0.05f
            res = tileContent(u, s, iw, p, st, maxLines, showRange, showBar)
        }
        res.second(c, r.left + padX, r.top + padY + max(0f, (ih - res.first) / 2f))
    }

    // ---------- права частина: годинник, далі, відлік ----------

    private fun clockSize(u: Float, s: Float, p: Palette, st: UiState, timeMul: Float): Triple<TextPaint, TextPaint, Float> {
        val tPaint = tp(timeMul * u * s, p.panelText, BLACK, 0.02f)
        shadow(tPaint, p, u * s)
        val dPaint = tp(2.4f * u * s, p.panelSub, MEDIUM)
        val width = max(tPaint.measureText(st.time), dPaint.measureText(st.date))
        return Triple(tPaint, dPaint, width)
    }

    private fun clockHeight(tPaint: TextPaint, dPaint: TextPaint, u: Float, s: Float): Float =
        lineH(tPaint) * 0.92f + 0.8f * u * s + lineH(dPaint)

    private fun drawClock(c: Canvas, x: Float, top: Float, tPaint: TextPaint, dPaint: TextPaint, st: UiState, u: Float, s: Float) {
        drawTop(c, st.time, x, top - lineH(tPaint) * 0.04f, tPaint)
        drawTop(c, st.date, x, top + lineH(tPaint) * 0.92f + 0.8f * u * s, dPaint)
    }

    private fun nextHeight(u: Float, s: Float, p: Palette, st: UiState): Float {
        if (st.nextLabel.isEmpty()) return 0f
        val tt = tp(2f * u * s, p.nextTitle, BOLD, 0.14f)
        return lineH(tt) + st.rows.size * (0.7f * u * s + 3.4f * u * s)
    }

    private fun drawNext(c: Canvas, x: Float, top: Float, w: Float, u: Float, s: Float, p: Palette, st: UiState) {
        if (st.nextLabel.isEmpty()) return
        val tt = tp(2f * u * s, p.nextTitle, BOLD, 0.14f)
        val title = fitText(st.nextLabel, tt, w)
        drawTop(c, title, x, top, tt)
        var y = top + lineH(tt)
        val ns = 3.4f * u * s
        for (row in st.rows) {
            y += 0.7f * u * s
            val nr = RectF(x, y, x + ns, y + ns)
            fillR(c, nr, 1.1f * u * s, p.nBg)
            if (p.nBorder != 0) strokeR(c, nr, 1.1f * u * s, p.nBorder, 0.2f * u * s)
            val np = tp(2.1f * u * s, p.nText, BLACK)
            val nw = np.measureText(row.n.toString())
            drawMid(c, row.n.toString(), x + (ns - nw) / 2f, y + ns / 2f, np)
            val timeP = tp(2.5f * u * s, p.rowTime, BOLD)
            val tx = x + ns + 1.2f * u * s
            drawMid(c, row.time, tx, y + ns / 2f, timeP)
            val nx = tx + timeP.measureText(row.time) + 1.2f * u * s
            val nameP = tp(2.5f * u * s, p.panelText, MEDIUM)
            val name = TextUtils.ellipsize(row.name, nameP, max(x + w - nx, 1f), TextUtils.TruncateAt.END).toString()
            drawMid(c, name, nx, y + ns / 2f, nameP)
            y += ns
        }
    }

    private fun pillHeight(u: Float, s: Float): Float {
        val p = tp(2f * u * s, Color.BLACK, MEDIUM)
        return lineH(p) + 1.8f * u * s
    }

    private fun drawPill(c: Canvas, x: Float, top: Float, w: Float, u: Float, s: Float, p: Palette, st: UiState) {
        val ph = pillHeight(u, s)
        val r = RectF(x, top, x + w, top + ph)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        bg.shader = shaderV(r.top, r.bottom, p.pillBg)
        if (p.gloss) bg.setShadowLayer(1f * u * s, 0f, 0.35f * u * s, 0x73500000)
        c.drawRoundRect(r, ph / 2f, ph / 2f, bg)
        if (p.pillBorder != 0) strokeR(c, r, ph / 2f, p.pillBorder, 0.2f * u * s)

        val iconS = 2.8f * u * s
        val gap = 0.9f * u * s
        val avail = w - 2.8f * u * s - iconS - gap
        val t1 = tp(2f * u * s, p.pillText, MEDIUM)
        val t2 = tp(2f * u * s, p.pillBold, BLACK)
        var a = "До Нового року "
        if (t1.measureText(a) + t2.measureText(st.ny) > avail * 1.18f) a = ""
        var tw = t1.measureText(a) + t2.measureText(st.ny)
        while (tw > avail && t1.textSize > 4f) {
            t1.textSize = t1.textSize * 0.95f
            t2.textSize = t2.textSize * 0.95f
            tw = t1.measureText(a) + t2.measureText(st.ny)
        }
        val total = iconS + gap + tw
        val sx = x + (w - total) / 2f
        drawTree(c, sx, top + (ph - iconS) / 2f, iconS, p.tree)
        val tx = sx + iconS + gap
        drawMid(c, a, tx, top + ph / 2f, t1)
        drawMid(c, st.ny, tx + t1.measureText(a), top + ph / 2f, t2)
    }

    private fun drawTree(c: Canvas, x: Float, y: Float, size: Float, color: Int) {
        val k = size / 24f
        fun px(v: Float) = x + v * k
        fun py(v: Float) = y + v * k
        val path = Path()
        path.moveTo(px(12f), py(2.5f))
        path.lineTo(px(8f), py(8f))
        path.lineTo(px(10.5f), py(8f))
        path.lineTo(px(6.5f), py(13f))
        path.lineTo(px(9.5f), py(13f))
        path.lineTo(px(5f), py(19f))
        path.lineTo(px(19f), py(19f))
        path.lineTo(px(14.5f), py(13f))
        path.lineTo(px(17.5f), py(13f))
        path.lineTo(px(13.5f), py(8f))
        path.lineTo(px(16f), py(8f))
        path.close()
        path.moveTo(px(12f), py(19f))
        path.lineTo(px(12f), py(22f))
        val sp = Paint(Paint.ANTI_ALIAS_FLAG)
        sp.style = Paint.Style.STROKE
        sp.strokeWidth = 1.7f * k
        sp.strokeJoin = Paint.Join.ROUND
        sp.strokeCap = Paint.Cap.ROUND
        sp.color = color
        c.drawPath(path, sp)
    }

    // ---------- макети ----------

    private fun main(
        c: Canvas, w: Float, h: Float, p: Palette, st: UiState, th: WidgetTheme,
        wide: Boolean, withNext: Boolean
    ) {
        val u = if (wide) min(w / 100f, h / 50f) else min(w / 66.7f, h / 58.8f)
        val panel = frame(c, w, h, u, p, th.newYear, th.newYear)
        val top = if (th.newYear) 5f * u else 2.6f * u
        val content = RectF(panel.left + 2.6f * u, panel.top + top, panel.right - 2.6f * u, panel.bottom - 2.6f * u)
        val stNext = if (withNext) st else st.copy(nextLabel = "", rows = emptyList())

        if (wide) {
            val gap = 2.2f * u
            val leftW = (content.width() - gap) * 1.25f / 2.25f
            val tile = RectF(content.left, content.top, content.left + leftW, content.bottom)
            val side = RectF(tile.right + gap, content.top, content.right, content.bottom)
            drawTile(c, tile, u, 3.8f * u, p, st, 2, true, true)

            val items = { s: Float ->
                val list = ArrayList<Item>()
                val cs = clockSize(u, s, p, st, 9.5f)
                while (max(cs.first.measureText(st.time), cs.second.measureText(st.date)) > side.width() &&
                    cs.first.textSize > 6f
                ) {
                    cs.first.textSize = cs.first.textSize * 0.95f
                    cs.second.textSize = cs.second.textSize * 0.95f
                }
                val ch = clockHeight(cs.first, cs.second, u, s)
                list.add(Item(ch) { y -> drawClock(c, side.left, y, cs.first, cs.second, st, u, s) })
                val nh = nextHeight(u, s, p, stNext)
                if (nh > 0f) list.add(Item(nh) { y -> drawNext(c, side.left, y, side.width(), u, s, p, stNext) })
                if (th.countdown) {
                    list.add(Item(pillHeight(u, s)) { y -> drawPill(c, side.left, y, side.width(), u, s, p, st) })
                }
                list
            }
            stackBetween(side, items)
        } else {
            val gap = 1.6f * u
            var s = 1f
            var sideH = 0f
            var clk = clockSize(u, s, p, st, 8f)
            while (true) {
                clk = clockSize(u, s, p, st, 8f)
                val ch = clockHeight(clk.first, clk.second, u, s)
                val nh = nextHeight(u, s, p, stNext)
                val ph = if (th.countdown) pillHeight(u, s) else 0f
                sideH = max(ch, nh) + (if (ph > 0f) 1.4f * u * s + ph else 0f)
                if (sideH <= content.height() * 0.5f || s <= 0.6f) break
                s -= 0.05f
            }
            val tile = RectF(content.left, content.top, content.right, content.bottom - sideH - gap)
            drawTile(c, tile, u, 3.8f * u, p, st, 2, true, true)
            val sideTop = content.bottom - sideH
            val rowH = sideH - (if (th.countdown) 1.4f * u * s + pillHeight(u, s) else 0f)
            drawClock(c, content.left, sideTop, clk.first, clk.second, st, u, s)
            val nx = content.left + clk.third + 2.5f * u * s
            if (nx < content.right - 8f * u) {
                drawNext(c, nx, sideTop, content.right - nx, u, s, p, stNext)
            }
            if (th.countdown) {
                drawPill(c, content.left, sideTop + rowH + 1.4f * u * s, content.width(), u, s, p, st)
            }
        }
    }

    private fun stackBetween(rect: RectF, build: (Float) -> List<Item>) {
        var s = 1f
        var items = build(s)
        while (items.sumOf { it.h.toDouble() } > rect.height() && s > 0.45f) {
            s -= 0.05f
            items = build(s)
        }
        val total = items.sumOf { it.h.toDouble() }.toFloat()
        val gap = if (items.size > 1) max(0f, (rect.height() - total) / (items.size - 1)) else 0f
        var y = rect.top
        for (it in items) {
            it.draw(y)
            y += it.h + gap
        }
    }

    private fun strip(c: Canvas, w: Float, h: Float, p: Palette, st: UiState, th: WidgetTheme) {
        val u = min(w / 100f, h / 25f)
        val panel = frame(c, w, h, u, p, false, th.newYear)
        val content = RectF(panel.left + 2f * u, panel.top + 1.6f * u, panel.right - 2f * u, panel.bottom - 1.6f * u)
        val tile = RectF(content.left, content.top, content.left + content.width() * 0.64f, content.bottom)
        drawTile(c, tile, u * 0.8f, 3f * u, p, st, 1, false, false)
        val side = RectF(tile.right + 2.2f * u, content.top, content.right, content.bottom)
        var s = 1f
        var cs = clockSize(u, s, p, st, 9f)
        while ((cs.third > side.width() || clockHeight(cs.first, cs.second, u, s) > side.height()) && s > 0.4f) {
            s -= 0.05f
            cs = clockSize(u, s, p, st, 9f)
        }
        val ch = clockHeight(cs.first, cs.second, u, s)
        drawClock(c, side.left, side.top + (side.height() - ch) / 2f, cs.first, cs.second, st, u, s)
    }
}
