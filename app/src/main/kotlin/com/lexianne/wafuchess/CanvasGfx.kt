package com.lexianne.wafuchess

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.LruCache
import com.lexianne.wafuchess.ui.Align
import com.lexianne.wafuchess.ui.Box
import com.lexianne.wafuchess.ui.Gfx
import com.lexianne.wafuchess.ui.Oval
import com.lexianne.wafuchess.ui.Path
import com.lexianne.wafuchess.ui.Shape
import kotlin.math.ceil

/** Draws the game on an Android canvas. */
class CanvasGfx : Gfx {
    private lateinit var c: Canvas
    private var unit = 1f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val regular = Typeface.create("sans-serif", Typeface.NORMAL)
    private val bold = Typeface.create("sans-serif", Typeface.BOLD)
    private val rect = RectF()
    private val path = android.graphics.Path()

    private val sprites = object : LruCache<String, Bitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** [unit] is how many pixels one layout unit covers. */
    fun begin(canvas: Canvas, unit: Float) {
        c = canvas
        this.unit = unit
    }

    private fun draw(s: Shape) {
        when (s) {
            is Box -> {
                rect.set(s.x, s.y, s.x + s.w, s.y + s.h)
                if (s.r > 0f) c.drawRoundRect(rect, s.r, s.r, paint) else c.drawRect(rect, paint)
            }
            is Oval -> {
                rect.set(s.x, s.y, s.x + s.w, s.y + s.h)
                c.drawOval(rect, paint)
            }
            is Path -> c.drawPath(load(s), paint)
        }
    }

    private fun load(s: Path): android.graphics.Path {
        path.rewind()
        val d = s.data
        var i = 0
        while (i < d.size) when (d[i++].toInt()) {
            0 -> { path.moveTo(d[i], d[i + 1]); i += 2 }
            1 -> { path.lineTo(d[i], d[i + 1]); i += 2 }
            2 -> { path.quadTo(d[i], d[i + 1], d[i + 2], d[i + 3]); i += 4 }
            3 -> { path.cubicTo(d[i], d[i + 1], d[i + 2], d[i + 3], d[i + 4], d[i + 5]); i += 6 }
            else -> path.close()
        }
        return path
    }

    override fun fill(s: Shape, top: Int, bottom: Int) {
        paint.style = Paint.Style.FILL
        paint.color = top
        if (top != bottom) {
            val (y0, y1) = when (s) {
                is Box -> s.y to s.y + s.h
                is Oval -> s.y to s.y + s.h
                is Path -> {
                    @Suppress("DEPRECATION")
                    load(s).computeBounds(rect, true)
                    rect.top to rect.bottom
                }
            }
            paint.color = -1 // the shader's own alpha applies
            paint.shader = LinearGradient(0f, y0, 0f, y1, top, bottom, Shader.TileMode.CLAMP)
        }
        draw(s)
        paint.shader = null
    }

    override fun stroke(s: Shape, color: Int, width: Float) {
        paint.style = Paint.Style.STROKE
        paint.color = color
        paint.strokeWidth = width
        draw(s)
    }

    private fun font(size: Float, isBold: Boolean) = textPaint.apply {
        textSize = size
        typeface = if (isBold) bold else regular
    }

    override fun textWidth(s: String, size: Float, bold: Boolean) = font(size, bold).measureText(s)

    override fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Align, bold: Boolean) {
        val p = font(size, bold)
        p.color = color
        p.textAlign = when (align) {
            Align.LEFT -> Paint.Align.LEFT
            Align.CENTER -> Paint.Align.CENTER
            Align.RIGHT -> Paint.Align.RIGHT
        }
        c.drawText(s, x, y, p)
    }

    override fun save() { c.save() }
    override fun restore() = c.restore()
    override fun translate(x: Float, y: Float) = c.translate(x, y)
    override fun scale(x: Float, y: Float) = c.scale(x, y)
    override fun rotate(degrees: Float) = c.rotate(degrees)
    override fun clip(x: Float, y: Float, w: Float, h: Float) { c.clipRect(x, y, x + w, y + h) }

    override fun sprite(key: String, x: Float, y: Float, w: Float, h: Float, draw: (Gfx) -> Unit) {
        val pw = ceil(w * unit).toInt().coerceAtLeast(1)
        val ph = ceil(h * unit).toInt().coerceAtLeast(1)
        val id = "$key@$ph"
        val bitmap = sprites.get(id) ?: Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888).also { b ->
            val screen = c
            c = Canvas(b).apply { scale(pw / w, ph / h) }
            draw(this)
            c = screen
            sprites.put(id, b)
        }
        rect.set(x, y, x + w, y + h)
        paint.style = Paint.Style.FILL
        paint.color = -1
        c.drawBitmap(bitmap, null, rect, paint)
    }

    private companion object {
        const val CACHE_BYTES = 64 * 1024 * 1024
    }
}
