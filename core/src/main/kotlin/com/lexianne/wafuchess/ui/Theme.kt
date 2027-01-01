package com.lexianne.wafuchess.ui

import com.lexianne.wafuchess.chess.PieceClass
import com.lexianne.wafuchess.chess.PieceClass.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object Theme {
    private fun c(rgb: Int) = rgb or (0xFF shl 24)
    val night = c(0x17142E)
    val dusk = c(0x46306B)
    val panel = c(0x2A2448)
    val panelHi = c(0x3A3162)
    val line = c(0x5D5090)
    val text = c(0xFFF7EA)
    val soft = c(0xC9BEE3)
    val pink = c(0xF27FAE)
    val rose = c(0xC94B84)
    val gold = c(0xF8D477)
    val amber = c(0xD9913A)
    val green = c(0x7FE0A8)
    val red = c(0xFF6B6B)
    val lightSq = c(0xF6E4EC)
    val darkSq = c(0xB98BB0)
    val white = c(0xFFFFFF)
    val ink = c(0x2B1F3A)

    fun rarity(stars: Int) = when (stars) {
        5 -> c(0xF5B942)
        4 -> c(0xB07CF0)
        else -> c(0x6DA6E8)
    }
}

fun star(cx: Float, cy: Float, r: Float, points: Int = 5, inner: Float = 0.45f): Path {
    val p = Path()
    for (i in 0 until points * 2) {
        val a = -PI / 2 + i * PI / points
        val rr = if (i % 2 == 0) r else r * inner
        val x = cx + (cos(a) * rr).toFloat()
        val y = cy + (sin(a) * rr).toFloat()
        if (i == 0) p.move(x, y) else p.line(x, y)
    }
    return p.close()
}

fun Gfx.stars(count: Int, cx: Float, cy: Float, r: Float, color: Int = Theme.gold) {
    for (i in 0 until count) fill(star(cx + (i - (count - 1) / 2f) * r * 2.1f, cy, r), color)
}

fun Gfx.gem(cx: Float, cy: Float, r: Float) {
    fill(star(cx, cy, r, 4, 0.5f), Theme.white, Theme.pink)
    stroke(star(cx, cy, r, 4, 0.5f), Theme.rose, r * 0.12f)
}

/** The chess silhouette for a class, in a box of side [s] with its top left corner at [x], [y]. */
fun Gfx.emblem(piece: PieceClass, x: Float, y: Float, s: Float, color: Int) {
    save()
    translate(x, y)
    scale(s / 20f, s / 20f)
    fill(Box(4f, 16.5f, 12f, 2.5f, 1f), color)
    when (piece) {
        PAWN -> {
            fill(Oval(6.5f, 2.5f, 7f, 7f), color)
            fill(Path().move(8f, 8f).line(12f, 8f).quad(12f, 13f, 15f, 16f).line(5f, 16f).quad(8f, 13f, 8f, 8f).close(), color)
        }
        KNIGHT -> fill(
            Path().move(6f, 16f).quad(6f, 12f, 9f, 9.5f).line(5.5f, 11f).line(3.5f, 9f).line(7f, 4.5f).line(7.5f, 1.5f)
                .line(10f, 3.5f).cubic(16f, 4f, 16.5f, 10f, 14.5f, 16f).close(), color,
        )
        BISHOP -> {
            fill(Oval(8.7f, 0.6f, 2.6f, 2.6f), color)
            fill(Path().move(10f, 2.5f).cubic(16f, 7f, 14f, 11f, 12f, 12f).line(14f, 16f).line(6f, 16f).line(8f, 12f)
                .cubic(6f, 11f, 4f, 7f, 10f, 2.5f).close(), color)
        }
        ROOK -> fill(
            Path().move(4f, 2f).line(7f, 2f).line(7f, 4f).line(8.7f, 4f).line(8.7f, 2f).line(11.3f, 2f).line(11.3f, 4f)
                .line(13f, 4f).line(13f, 2f).line(16f, 2f).line(16f, 7f).line(13.5f, 8f).line(14f, 16f).line(6f, 16f)
                .line(6.5f, 8f).line(4f, 7f).close(), color,
        )
        QUEEN -> {
            fill(Path().move(2f, 5f).line(6.5f, 10f).line(7f, 3f).line(10f, 9f).line(13f, 3f).line(13.5f, 10f).line(18f, 5f)
                .line(15f, 16f).line(5f, 16f).close(), color)
            for (px in listOf(2f, 7f, 13f, 18f)) fill(Oval(px - 1.3f, (if (px in 3f..17f) 2.6f else 4.6f) - 1.3f, 2.6f, 2.6f), color)
        }
        KING -> {
            fill(Box(9f, 0.5f, 2f, 7f), color)
            fill(Box(7f, 2f, 6f, 2f), color)
            fill(Path().move(10f, 8f).cubic(13f, 3f, 20f, 7f, 16f, 12f).line(14.5f, 16f).line(5.5f, 16f).line(4f, 12f)
                .cubic(0f, 7f, 7f, 3f, 10f, 8f).close(), color)
        }
    }
    restore()
}
