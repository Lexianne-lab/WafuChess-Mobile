package com.lexianne.wafuchess.ui

import com.lexianne.wafuchess.chess.PieceClass.*
import com.lexianne.wafuchess.gacha.Hair
import com.lexianne.wafuchess.gacha.Waifu

/** Draws the characters from code, in a 100 by 120 box, so they stay sharp at any size. */
object Chibi {
    private const val WHITE = -1
    private val SKIN = 0xFFFFE6D6.toInt()
    private val SKIN_SHADE = 0xFFF6C7B4.toInt()
    private val GOLD = 0xFFF8D477.toInt()
    private val GOLD_DARK = 0xFFD9913A.toInt()
    private val SHADE = 0xFF151128.toInt()
    private val INK = 0xFF3A2638.toInt()

    /** Fits the character into a box of height [h] centred on [cx]. */
    fun draw(g: Gfx, w: Waifu, cx: Float, top: Float, h: Float, silhouette: Boolean = false, flip: Boolean = false) {
        val width = h / 1.2f
        g.sprite("${w.id}$silhouette$flip", cx - width / 2, top, width, h) {
            it.save()
            if (flip) {
                it.translate(width, 0f)
                it.scale(-1f, 1f)
            }
            it.scale(h / 123f, h / 123f)
            it.translate(1.2f, 2f)
            if (silhouette) it.fill(Box(28f, 55f, 44f, 40f, 10f), SHADE)
            paint(if (silhouette) Shade(it) else it, w)
            it.restore()
        }
    }

    /** Paints everything in one dark colour, for characters not yet owned. */
    private class Shade(private val g: Gfx) : Gfx by g {
        override fun fill(s: Shape, top: Int, bottom: Int) = g.fill(s, SHADE)
        override fun stroke(s: Shape, color: Int, width: Float) = g.stroke(s, SHADE, width)
    }

    private fun paint(g: Gfx, w: Waifu) {
        val k = w.look
        val hair = k.hairColor
        val hairDark = hair.mix(INK, 0.28f)
        val line = hair.mix(INK, 0.62f)
        if (w.stars == 5) wings(g, k.trim)
        backHair(g, k.hair, hair, hairDark, line)
        body(g, w)
        head(g, k.eyes)
        bangs(g, hair, hairDark, line)
        hat(g, w)
    }

    private fun Gfx.inked(s: Shape, top: Int, bottom: Int, line: Int, width: Float = 1.3f) {
        fill(s, top, bottom)
        stroke(s, line, width)
    }

    private fun wings(g: Gfx, tint: Int) {
        for (side in listOf(-1f, 1f)) {
            fun x(v: Float) = 50f + side * v
            val p = Path().move(x(8f), 84f).cubic(x(26f), 56f, x(44f), 56f, x(49f), 62f).quad(x(46f), 72f, x(40f), 75f)
                .quad(x(43f), 80f, x(34f), 85f).quad(x(34f), 91f, x(8f), 92f).close()
            g.inked(p, WHITE, tint, tint.mix(INK, 0.4f), 1f)
        }
    }

    private fun backHair(g: Gfx, style: Hair, hair: Int, dark: Int, line: Int) {
        for (side in listOf(-1f, 1f)) {
            fun x(v: Float) = 50f + side * v
            when (style) {
                Hair.TWIN_TAILS -> {
                    g.inked(Path().move(x(26f), 34f).cubic(x(46f), 30f, x(50f), 62f, x(40f), 92f).quad(x(38f), 84f, x(33f), 88f)
                        .cubic(x(36f), 70f, x(30f), 56f, x(26f), 44f).close(), hair, dark, line)
                }
                Hair.DRILLS -> for (i in 4 downTo 0) {
                    val r = 9.5f - i * 1.2f
                    g.inked(Oval(x(33f) - r, 46f + i * 9f, r * 2, 12f), hair, dark, line)
                }
                Hair.BUNS -> g.inked(Oval(x(26f) - 11f, 8f, 22f, 21f), hair, dark, line)
                else -> {}
            }
        }
        when (style) {
            Hair.LONG -> g.inked(Path().move(17f, 42f).cubic(10f, 70f, 14f, 92f, 11f, 104f).quad(22f, 100f, 27f, 106f)
                .quad(50f, 96f, 73f, 106f).quad(78f, 100f, 89f, 104f).cubic(86f, 92f, 90f, 70f, 83f, 42f).close(), hair, dark, line)
            Hair.PONYTAIL -> g.inked(Path().move(64f, 18f).cubic(92f, 8f, 104f, 46f, 88f, 92f).quad(86f, 82f, 79f, 84f)
                .cubic(86f, 62f, 80f, 44f, 66f, 34f).close(), hair, dark, line)
            else -> {}
        }
        val bottom = if (style == Hair.BOB) 78f else 68f
        g.inked(Path().move(17f, 44f).cubic(13f, 4f, 87f, 4f, 83f, 44f).quad(86f, bottom - 6f, 74f, bottom)
            .line(26f, bottom).quad(14f, bottom - 6f, 17f, 44f).close(), dark, dark, line)
    }

    private fun body(g: Gfx, w: Waifu) {
        val dress = w.look.dress
        val trim = w.look.trim
        val line = dress.mix(INK, 0.6f)
        for (x in listOf(40.5f, 52.5f)) {
            g.fill(Box(x, 96f, 7f, 16f, 3f), SKIN, SKIN_SHADE)
            g.inked(Box(x - 1f, 108f, 9f, 8f, 3.5f), trim, trim.mix(INK, 0.4f), line, 1f)
        }
        if (w.stars >= 4) {
            g.inked(Path().move(40f, 74f).line(60f, 74f).quad(76f, 90f, 74f, 108f).quad(50f, 100f, 26f, 108f).quad(24f, 90f, 40f, 74f).close(),
                trim, trim.mix(INK, 0.35f), line, 1f)
        }
        for (side in listOf(-1f, 1f)) {
            fun x(v: Float) = 50f + side * v
            val arm = Path().move(x(9f), 78f).quad(x(18f), 82f, x(19f), 90f)
            g.stroke(arm, line, 8.5f)
            g.stroke(arm, dress.mix(WHITE, 0.15f), 6.3f)
            g.inked(Oval(x(19.5f) - 3.6f, 88f, 7.2f, 7.2f), SKIN, SKIN_SHADE, SKIN_SHADE.mix(INK, 0.4f), 0.8f)
        }
        g.inked(Path().move(41f, 72f).line(59f, 72f).cubic(60f, 84f, 68f, 92f, 70f, 101f).quad(50f, 108f, 30f, 101f)
            .cubic(32f, 92f, 40f, 84f, 41f, 72f).close(), dress.mix(WHITE, 0.18f), dress, line)
        g.stroke(Path().move(32.5f, 98.5f).quad(50f, 105f, 67.5f, 98.5f), trim, 2.4f)
        g.stroke(Path().move(39.5f, 86f).quad(50f, 89.5f, 60.5f, 86f), trim, 2.2f)
        // Ribbon at the collar
        g.inked(Path().move(50f, 77f).line(42f, 73f).line(42f, 81f).close(), trim, trim, line, 0.8f)
        g.inked(Path().move(50f, 77f).line(58f, 73f).line(58f, 81f).close(), trim, trim, line, 0.8f)
        g.inked(Oval(47.7f, 74.7f, 4.6f, 4.6f), GOLD, GOLD_DARK, line, 0.8f)
    }

    private fun head(g: Gfx, eyes: Int) {
        val line = SKIN_SHADE.mix(INK, 0.5f)
        g.inked(Path().move(21f, 44f).cubic(20f, 16f, 80f, 16f, 79f, 44f).cubic(79f, 62f, 64f, 72f, 50f, 72f)
            .cubic(36f, 72f, 21f, 62f, 21f, 44f).close(), SKIN, SKIN, line)
        for (x in listOf(37f, 63f)) {
            g.fill(Oval(x - 7f, 42f, 14f, 18f), WHITE)
            g.fill(Oval(x - 5.8f, 42.5f, 11.6f, 17f), eyes.mix(INK, 0.55f), eyes.mix(WHITE, 0.35f))
            g.fill(Oval(x - 2.6f, 47f, 5.2f, 8f), eyes.mix(INK, 0.75f))
            g.fill(Oval(x - 4.6f, 44f, 5f, 5.6f), WHITE)
            g.fill(Oval(x + 1.2f, 53f, 2.8f, 3f), WHITE.fade(0.85f))
            g.stroke(Path().move(x - 7.5f, 46f).quad(x, 38.5f, x + 7.5f, 46f), INK, 2.2f)
            g.fill(Oval((if (x < 50) x - 11f else x + 2f), 59f, 9f, 4.6f), 0x88FF8FA3.toInt())
        }
        g.stroke(Path().move(46.5f, 63f).quad(50f, 67f, 53.5f, 63f), INK.mix(0xFFC94B5A.toInt(), 0.5f), 1.5f)
    }

    private fun bangs(g: Gfx, hair: Int, dark: Int, line: Int) {
        g.inked(Path().move(17f, 54f).cubic(8f, 2f, 92f, 2f, 83f, 54f).quad(80f, 46f, 75f, 38f).quad(74f, 43f, 71f, 45f)
            .quad(68f, 39f, 64f, 34f).quad(61f, 41f, 55f, 44f).quad(55f, 38f, 52f, 33f).quad(46f, 42f, 38f, 44f)
            .quad(39f, 39f, 38f, 35f).quad(32f, 42f, 27f, 45f).quad(21f, 48f, 17f, 54f).close(), hair.mix(WHITE, 0.12f), hair, line)
        // Side locks
        for (side in listOf(-1f, 1f)) {
            fun x(v: Float) = 50f + side * v
            g.inked(Path().move(x(33.5f), 38f).quad(x(37f), 58f, x(31f), 72f).quad(x(27f), 62f, x(28.5f), 44f).close(), hair, dark, line, 1f)
        }
        g.stroke(Path().move(29f, 26f).quad(50f, 16f, 71f, 26f), WHITE.fade(0.45f), 3f)
    }

    private fun hat(g: Gfx, w: Waifu) {
        val trim = w.look.trim
        val line = trim.mix(INK, 0.65f)
        val goldLine = GOLD.mix(INK, 0.6f)
        when (w.piece) {
            PAWN -> {
                g.inked(Path().move(25f, 23f).cubic(28f, 2f, 72f, 2f, 75f, 23f).quad(50f, 15f, 25f, 23f).close(), trim.mix(WHITE, 0.3f), trim, line)
                g.stroke(Path().move(24f, 23f).quad(50f, 14.5f, 76f, 23f), line, 3.4f)
                g.stroke(Path().move(24f, 23f).quad(50f, 14.5f, 76f, 23f), GOLD, 2f)
                g.inked(Oval(44f, 1f, 12f, 12f), WHITE, GOLD, goldLine)
            }
            KNIGHT -> {
                for (side in listOf(-1f, 1f)) {
                    fun x(v: Float) = 50f + side * v
                    g.inked(Path().move(x(13f), 16f).quad(x(18f), -2f, x(29f), 1f).quad(x(35f), 14f, x(28f), 25f).close(),
                        w.look.hairColor.mix(WHITE, 0.1f), w.look.hairColor, w.look.hairColor.mix(INK, 0.62f))
                    g.fill(Path().move(x(18f), 15f).quad(x(21f), 4f, x(27f), 5f).quad(x(30f), 13f, x(26f), 20f).close(), 0xFFFFC2CC.toInt())
                }
                g.inked(star(50f, 19f, 6.5f), trim.mix(WHITE, 0.4f), trim, line, 1f)
            }
            BISHOP -> {
                g.inked(Path().move(33f, 21f).cubic(30f, 10f, 42f, 2f, 50f, 0f).cubic(58f, 2f, 70f, 10f, 67f, 21f).quad(50f, 15f, 33f, 21f).close(),
                    WHITE, trim, line)
                g.fill(Box(48.8f, 4f, 2.4f, 11f), GOLD_DARK)
                g.fill(Box(45.5f, 7f, 9f, 2.4f), GOLD_DARK)
            }
            ROOK -> {
                g.inked(Path().move(30f, 21f).line(28f, 3f).line(37f, 2f).line(38f, 8f).line(45f, 7f).line(45f, 1f).line(55f, 1f).line(55f, 7f)
                    .line(62f, 8f).line(63f, 2f).line(72f, 3f).line(70f, 21f).quad(50f, 15f, 30f, 21f).close(), trim.mix(WHITE, 0.35f), trim, line)
                g.fill(Oval(46.5f, 10f, 7f, 6f), line)
            }
            QUEEN -> {
                g.inked(Path().move(30f, 21f).line(25f, 7f).line(37f, 13f).line(41f, 2f).line(50f, 11f).line(59f, 2f).line(63f, 13f).line(75f, 7f)
                    .line(70f, 21f).quad(50f, 15f, 30f, 21f).close(), GOLD.mix(WHITE, 0.4f), GOLD, goldLine)
                for ((x, y) in listOf(25f to 7f, 41f to 2.5f, 59f to 2.5f, 75f to 7f)) g.inked(Oval(x - 2.5f, y - 2.5f, 5f, 5f), WHITE, trim, goldLine, 0.9f)
            }
            KING -> {
                g.inked(Path().move(29f, 22f).cubic(20f, 4f, 42f, 2f, 50f, 9f).cubic(58f, 2f, 80f, 4f, 71f, 22f).quad(50f, 15f, 29f, 22f).close(),
                    w.look.dress.mix(WHITE, 0.2f), w.look.dress, goldLine)
                g.stroke(Path().move(29f, 21.5f).quad(50f, 14.5f, 71f, 21.5f), goldLine, 5f)
                g.stroke(Path().move(29f, 21.5f).quad(50f, 14.5f, 71f, 21.5f), GOLD, 3.4f)
                g.inked(Path().move(48f, 9f).line(48f, 5.5f).line(44.5f, 5.5f).line(44.5f, 2f).line(48f, 2f).line(48f, -1f).line(52f, -1f).line(52f, 2f)
                    .line(55.5f, 2f).line(55.5f, 5.5f).line(52f, 5.5f).line(52f, 9f).close(), GOLD, GOLD_DARK, goldLine, 0.9f)
            }
        }
    }
}
