package com.lexianne.wafuchess.ui

enum class Align { LEFT, CENTER, RIGHT }

sealed interface Shape
data class Box(val x: Float, val y: Float, val w: Float, val h: Float, val r: Float = 0f) : Shape
data class Oval(val x: Float, val y: Float, val w: Float, val h: Float) : Shape

class Path : Shape {
    /** Runs of an op code followed by its coordinates: 0 move, 1 line, 2 quad, 3 cubic, 4 close. */
    val data = ArrayList<Float>()

    private fun add(vararg v: Float) = apply { v.forEach { data.add(it) } }
    fun move(x: Float, y: Float) = add(0f, x, y)
    fun line(x: Float, y: Float) = add(1f, x, y)
    fun quad(cx: Float, cy: Float, x: Float, y: Float) = add(2f, cx, cy, x, y)
    fun cubic(ax: Float, ay: Float, bx: Float, by: Float, x: Float, y: Float) = add(3f, ax, ay, bx, by, x, y)
    fun close() = add(4f)
}

/** The few drawing calls the game needs, so that it can draw on Android and in desktop tests alike. */
interface Gfx {
    /** Fills with [top] fading to [bottom] down the height of the shape. */
    fun fill(s: Shape, top: Int, bottom: Int = top)
    fun stroke(s: Shape, color: Int, width: Float)

    /** [y] is the baseline. */
    fun text(s: String, x: Float, y: Float, size: Float, color: Int, align: Align = Align.LEFT, bold: Boolean = false)
    fun textWidth(s: String, size: Float, bold: Boolean = false): Float
    fun save()
    fun restore()
    fun translate(x: Float, y: Float)
    fun scale(x: Float, y: Float)
    fun rotate(degrees: Float)
    fun clip(x: Float, y: Float, w: Float, h: Float)

    /** Draws artwork that never changes for a given [key] and size, so that it can be cached. */
    fun sprite(key: String, x: Float, y: Float, w: Float, h: Float, draw: (Gfx) -> Unit)
}

/** The same colour at [f] of its opacity. */
fun Int.fade(f: Float): Int = (((this ushr 24) * f.coerceIn(0f, 1f)).toInt() shl 24) or (this and 0xFFFFFF)

/** Mixes towards [other] by [t]. */
fun Int.mix(other: Int, t: Float): Int {
    fun ch(shift: Int): Int {
        val a = (this ushr shift) and 255
        val b = (other ushr shift) and 255
        return ((a + (b - a) * t).toInt() and 255) shl shift
    }
    return ch(24) or ch(16) or ch(8) or ch(0)
}

fun Gfx.wrap(s: String, width: Float, size: Float): List<String> {
    val lines = ArrayList<String>()
    var line = ""
    for (word in s.split(" ")) {
        val next = if (line.isEmpty()) word else "$line $word"
        if (line.isNotEmpty() && textWidth(next, size) > width) {
            lines += line
            line = word
        } else line = next
    }
    if (line.isNotEmpty()) lines += line
    return lines
}

/** Draws wrapped text and returns the baseline below the last line. */
fun Gfx.paragraph(s: String, x: Float, y: Float, width: Float, size: Float, color: Int, align: Align = Align.LEFT): Float {
    var ly = y
    val lx = if (align == Align.CENTER) x + width / 2 else x
    for (l in wrap(s, width, size)) {
        text(l, lx, ly, size, color, align)
        ly += size * 1.3f
    }
    return ly
}

/** Text that shrinks until it fits [width]. */
fun Gfx.fitted(s: String, x: Float, y: Float, width: Float, size: Float, color: Int, align: Align = Align.LEFT, bold: Boolean = false) {
    val w = textWidth(s, size, bold)
    text(s, x, y, if (w > width) size * width / w else size, color, align, bold)
}
