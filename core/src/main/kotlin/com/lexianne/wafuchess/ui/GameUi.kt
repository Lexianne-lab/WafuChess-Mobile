package com.lexianne.wafuchess.ui

import com.lexianne.wafuchess.gacha.Player
import kotlin.math.abs
import kotlin.random.Random

/** What the game needs from the device it runs on. All calls come from the UI thread. */
interface Host {
    fun now(): Long
    fun epochDay(): Long
    fun save(text: String)
    fun invalidate()

    /** Runs [work] off the UI thread, then hands its result to [done] on the UI thread. */
    fun <T> background(work: () -> T, done: (T) -> Unit)
}

abstract class Screen(val ui: GameUi) {
    abstract fun draw(g: Gfx)

    /** Handles Back. Returns false to let the game decide. */
    open fun back(): Boolean = false
    open val scrolls get() = false
    open val animating get() = false
    var scroll = 0f
    var maxScroll = 0f
}

/**
 * The whole game. It is laid out in landscape units: at least 640 wide and 360 high, and larger
 * in one direction to match the device.
 */
class GameUi(val host: Host, savedText: String?, val random: Random = Random.Default) {
    private class Hit(val x: Float, val y: Float, val w: Float, val h: Float, val action: () -> Unit) {
        fun has(px: Float, py: Float) = px >= x && px < x + w && py >= y && py < y + h
    }

    val player = Player.decode(savedText)
    var width = 640f
        private set
    var height = 360f
        private set

    /** Space taken by cutouts and system bars. */
    var insetLeft = 0f
    var insetRight = 0f
    var screen: Screen = HomeScreen(this)
        private set

    private val hits = ArrayList<Hit>()
    private var hitTop = 0f
    private var hitBottom = Float.MAX_VALUE
    private var downX = 0f
    private var downY = 0f
    private var lastY = 0f
    private var down: Hit? = null
    private var dragging = false
    private var toast = ""
    private var toastUntil = 0L

    fun save() = host.save(player.encode())

    fun show(s: Screen) {
        screen = s
        hits.clear()
        down = null
        host.invalidate()
    }

    fun toast(s: String) {
        toast = s
        toastUntil = host.now() + 2200
        host.invalidate()
    }

    fun draw(g: Gfx, w: Float, h: Float) {
        width = w
        height = h
        hits.clear()
        hitTop = 0f
        hitBottom = h
        g.fill(Box(0f, 0f, w, h), Theme.night, Theme.dusk)
        screen.draw(g)
        screen.scroll = screen.scroll.coerceIn(0f, maxOf(0f, screen.maxScroll))
        val left = toastUntil - host.now()
        if (left > 0) {
            val tw = g.textWidth(toast, 13f, true) + 32f
            val a = minOf(1f, left / 300f)
            g.fill(Box((w - tw) / 2, h - 46f, tw, 30f, 15f), Theme.ink.fade(0.94f * a))
            g.text(toast, w / 2, h - 26.5f, 13f, Theme.text.fade(a), Align.CENTER, true)
        }
        if (left > 0 || screen.animating) host.invalidate()
    }

    /** Makes an area tappable until the next frame. Later areas sit on top of earlier ones. */
    fun hit(x: Float, y: Float, w: Float, h: Float, action: () -> Unit) {
        val top = maxOf(y, hitTop)
        val bottom = minOf(y + h, hitBottom)
        if (bottom > top) hits += Hit(x, top, w, bottom - top, action)
    }

    /** Draws a scrolling area; only what is inside it can be seen or tapped. */
    fun clipped(g: Gfx, x: Float, y: Float, w: Float, h: Float, block: () -> Unit) {
        g.save()
        g.clip(x, y, w, h)
        hitTop = y
        hitBottom = y + h
        block()
        hitTop = 0f
        hitBottom = height
        g.restore()
    }

    /** Dims what is behind and takes its taps. */
    fun modal(g: Gfx, onOutside: () -> Unit) {
        g.fill(Box(0f, 0f, width, height), 0xB8100C22.toInt())
        hit(0f, 0f, width, height, onOutside)
    }

    fun button(g: Gfx, label: String, x: Float, y: Float, w: Float, h: Float, primary: Boolean = true, size: Float = 14f, action: () -> Unit) {
        val box = Box(x, y, w, h, minOf(h / 2, 14f))
        if (primary) g.fill(box, Theme.pink, Theme.rose) else g.fill(box, Theme.panelHi, Theme.panel)
        g.stroke(box, if (primary) Theme.white.fade(0.6f) else Theme.line, 1.2f)
        g.fitted(label, x + w / 2, y + h / 2 + size * 0.36f, w - 12f, size, Theme.text, Align.CENTER, true)
        hit(x, y, w, h, action)
    }

    fun gems(g: Gfx, y: Float = 12f) {
        val s = "%,d".format(java.util.Locale.ROOT, player.gems)
        val w = g.textWidth(s, 14f, true) + 42f
        val x = width - insetRight - w - 14f
        g.fill(Box(x, y, w, 26f, 13f), Theme.ink.fade(0.7f))
        g.gem(x + 15f, y + 13f, 9f)
        g.text(s, x + 29f, y + 18f, 14f, Theme.text, bold = true)
    }

    fun down(x: Float, y: Float) {
        downX = x
        downY = y
        lastY = y
        dragging = false
        down = hits.lastOrNull { it.has(x, y) }
    }

    fun drag(x: Float, y: Float) {
        if (!dragging && screen.scrolls && abs(y - downY) > 8f) {
            dragging = true
            down = null
        }
        if (dragging) {
            screen.scroll += lastY - y
            host.invalidate()
        }
        lastY = y
    }

    fun up(x: Float, y: Float) {
        val d = down ?: return
        down = null
        if (d.has(x, y)) {
            d.action()
            host.invalidate()
        }
    }

    fun cancel() {
        down = null
        dragging = false
    }

    /** Returns false when there is nowhere left to go back to. */
    fun back(): Boolean {
        if (screen.back()) {
            host.invalidate()
            return true
        }
        if (screen is HomeScreen) return false
        show(HomeScreen(this))
        return true
    }
}

/** A screen with the menu rail down the left side. */
abstract class MenuScreen(ui: GameUi, private val tab: Int) : Screen(ui) {
    val left get() = ui.insetLeft + RAIL + 16f
    val right get() = ui.width - ui.insetRight - 14f

    fun rail(g: Gfx) {
        val x = ui.insetLeft
        g.fill(Box(0f, 0f, x + RAIL, ui.height), Theme.ink.fade(0.75f))
        val items = listOf("Home", "Battle", "Wish", "Waifus")
        val step = ui.height / items.size
        items.forEachIndexed { i, label ->
            val cy = step * (i + 0.5f)
            val color = if (i == tab) Theme.gold else Theme.soft
            if (i == tab) g.fill(Box(x + 5f, cy - 30f, RAIL - 10f, 60f, 12f), Theme.panelHi)
            val cx = x + RAIL / 2
            when (i) {
                0 -> g.fill(Path().move(cx - 12f, cy - 6f).line(cx, cy - 18f).line(cx + 12f, cy - 6f).line(cx + 8f, cy - 6f).line(cx + 8f, cy + 5f)
                    .line(cx - 8f, cy + 5f).line(cx - 8f, cy - 6f).close(), color)
                1 -> g.emblem(com.lexianne.wafuchess.chess.PieceClass.KNIGHT, cx - 12f, cy - 19f, 24f, color)
                2 -> g.fill(star(cx, cy - 6f, 13f, 4, 0.42f), color)
                else -> g.emblem(com.lexianne.wafuchess.chess.PieceClass.QUEEN, cx - 12f, cy - 19f, 24f, color)
            }
            g.text(label, cx, cy + 20f, 11f, color, Align.CENTER, true)
            ui.hit(0f, step * i, x + RAIL, step) {
                if (i != tab) ui.show(
                    when (i) {
                        0 -> HomeScreen(ui)
                        1 -> StageScreen(ui)
                        2 -> WishScreen(ui)
                        else -> CollectionScreen(ui)
                    },
                )
            }
        }
    }

    companion object {
        const val RAIL = 64f
    }
}
