package com.lexianne.wafuchess

import com.lexianne.wafuchess.ui.*
import com.lexianne.wafuchess.ui.Shape
import java.awt.*
import java.awt.geom.*
import java.awt.image.BufferedImage

/** Draws the game on a desktop image, so that screens can be checked without a device. */
class AwtGfx(image: BufferedImage, scale: Float) : Gfx {
    private var g = image.createGraphics().apply {
        setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        scale(scale.toDouble(), scale.toDouble())
    }
    private val stack = ArrayList<Graphics2D>()
    val texts = ArrayList<String>()

    private fun awt(s: Shape): java.awt.Shape = when (s) {
        is Box -> RoundRectangle2D.Float(s.x, s.y, s.w, s.h, s.r * 2, s.r * 2)
        is Oval -> Ellipse2D.Float(s.x, s.y, s.w, s.h)
        is Path -> Path2D.Float().apply {
            val d = s.data
            var i = 0
            while (i < d.size) when (d[i++].toInt()) {
                0 -> { moveTo(d[i], d[i + 1]); i += 2 }
                1 -> { lineTo(d[i], d[i + 1]); i += 2 }
                2 -> { quadTo(d[i], d[i + 1], d[i + 2], d[i + 3]); i += 4 }
                3 -> { curveTo(d[i], d[i + 1], d[i + 2], d[i + 3], d[i + 4], d[i + 5]); i += 6 }
                else -> closePath()
            }
        }
    }

    override fun fill(s: Shape, top: Int, bottom: Int) {
        val a = awt(s)
        val b = a.bounds2D
        g.paint = if (top == bottom || b.height <= 0) Color(top, true)
        else GradientPaint(0f, b.minY.toFloat(), Color(top, true), 0f, b.maxY.toFloat(), Color(bottom, true))
        g.fill(a)
    }

    override fun stroke(s: Shape, color: Int, width: Float) {
        g.paint = Color(color, true)
        g.stroke = BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.draw(awt(s))
    }

    private fun font(size: Float, bold: Boolean) = Font("DejaVu Sans", if (bold) Font.BOLD else Font.PLAIN, 1).deriveFont(size * 0.9f)
    override fun textWidth(s: String, size: Float, bold: Boolean) = g.getFontMetrics(font(size, bold)).getStringBounds(s, g).width.toFloat()

    override fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Align, bold: Boolean) {
        texts += s
        g.font = font(size, bold)
        g.paint = Color(color, true)
        val w = textWidth(s, size, bold)
        g.drawString(s, if (align == Align.LEFT) x else if (align == Align.CENTER) x - w / 2 else x - w, y)
    }

    override fun save() {
        stack += g
        g = g.create() as Graphics2D
    }

    override fun restore() {
        g.dispose()
        g = stack.removeLast()
    }

    override fun translate(x: Float, y: Float) = g.translate(x.toDouble(), y.toDouble())
    override fun scale(x: Float, y: Float) = g.scale(x.toDouble(), y.toDouble())
    override fun rotate(degrees: Float) = g.rotate(Math.toRadians(degrees.toDouble()))
    override fun clip(x: Float, y: Float, w: Float, h: Float) = g.clip(Rectangle2D.Float(x, y, w, h))

    override fun sprite(key: String, x: Float, y: Float, w: Float, h: Float, draw: (Gfx) -> Unit) {
        save()
        translate(x, y)
        draw(this)
        restore()
    }
}
