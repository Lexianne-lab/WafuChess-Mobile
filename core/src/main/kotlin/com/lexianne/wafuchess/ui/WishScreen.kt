package com.lexianne.wafuchess.ui

import com.lexianne.wafuchess.gacha.*
import kotlin.math.sin

class WishScreen(ui: GameUi, private var type: BannerType = BannerType.LIMITED) : MenuScreen(ui, 2) {
    private enum class Panel { NONE, RATES, HISTORY }

    private var panel = Panel.NONE
    override val scrolls get() = panel != Panel.NONE

    override fun back(): Boolean = (panel != Panel.NONE).also { panel = Panel.NONE }

    private fun banner() = if (type == BannerType.LIMITED) Gacha.limitedBanner(ui.host.epochDay()) else Gacha.standardBanner

    private fun open(p: Panel) {
        scroll = 0f
        panel = p
    }

    override fun draw(g: Gfx) {
        val b = banner()
        val p = ui.player
        for ((i, t) in BannerType.entries.withIndex()) {
            val x = left + i * 104f
            val on = t == type
            g.fill(Box(x, 10f, 98f, 30f, 15f), if (on) Theme.gold else Theme.panel)
            g.text(if (t == BannerType.LIMITED) "Limited" else "Standard", x + 49f, 30f, 13f, if (on) Theme.ink else Theme.soft, Align.CENTER, true)
            ui.hit(x, 4f, 98f, 42f) { type = t }
        }
        ui.gems(g)

        val w = right - left
        val top = 50f
        val h = ui.height - top - 62f
        val lead = b.featured5 ?: Roster["seraphine"]!!
        val art = Box(left, top, w, h, 18f)
        g.fill(art, lead.look.dress.mix(Theme.night, 0.45f), lead.look.hairColor.mix(Theme.night, 0.4f))
        g.stroke(art, Theme.gold, 1.5f)
        for (i in 0 until 14) g.fill(star(left + 20f + (i * 97f) % (w - 40f), top + 14f + (i * 53f) % (h - 28f), 3f + i % 4, 4, 0.35f), Theme.white.fade(0.3f))
        val side = if (b.featured5 != null) b.featured4 else Gacha.standard5 - lead
        side.forEachIndexed { i, f -> Chibi.draw(g, f, right - 40f - i * 62f, top + h - 104f, 92f) }
        Chibi.draw(g, lead, left + w * 0.56f - (if (side.size > 2) 24f else 0f), top + 8f, h - 14f)
        val tw = w * 0.42f
        g.fitted(b.title, left + 18f, top + 36f, tw, 24f, Theme.text, bold = true)
        if (b.featured5 != null) {
            g.fitted("${lead.name}, ${lead.epithet}", left + 18f, top + 58f, tw, 13f, Theme.gold, bold = true)
            g.stars(5, left + 18f + 5 * 6f, top + 72f, 5.5f)
            g.text("Ends in ${Gacha.daysLeft(ui.host.epochDay())}d · rate up", left + 18f, top + 96f, 12f, Theme.text)
        } else {
            g.fitted("All permanent characters", left + 18f, top + 58f, tw, 13f, Theme.gold, bold = true)
            g.text("Never ends", left + 18f, top + 80f, 12f, Theme.text)
        }
        val pity = p.pityOf(type)
        var ly = top + h - 54f
        g.text("5★ guaranteed within ${Gacha.HARD_PITY_5 - pity.since5}", left + 18f, ly, 12f, Theme.text, bold = true)
        ly += 17f
        g.text("4★ or better within ${maxOf(1, Gacha.HARD_PITY_4 - pity.since4)}", left + 18f, ly, 12f, Theme.text)
        if (b.featured5 != null) {
            g.text(if (pity.guaranteed5) "Next 5★ is ${lead.name}" else "Next 5★: 50% ${lead.name}", left + 18f, ly + 17f, 12f,
                if (pity.guaranteed5) Theme.green else Theme.text)
        }

        val by = ui.height - 52f
        ui.button(g, "Rates", left, by, 70f, 42f, primary = false, size = 13f) { open(Panel.RATES) }
        ui.button(g, "History", left + 78f, by, 78f, 42f, primary = false, size = 13f) { open(Panel.HISTORY) }
        val bw = minOf(170f, (w - 176f) / 2)
        for ((i, n) in listOf(1, 10).withIndex()) {
            ui.button(g, "Wish ×$n · ${n * Gacha.WISH_COST}", right - bw * (2 - i) - 8f * (1 - i), by, bw, 42f, primary = n == 10) { wish(n) }
        }
        rail(g)
        if (panel != Panel.NONE) overlay(g, b)
    }

    private fun wish(n: Int) {
        if (!ui.player.canAfford(n)) {
            ui.toast("Not enough moon gems. Win battles to earn more.")
            return
        }
        val results = ui.player.wish(banner(), n, ui.random)
        ui.save() // before the animation, so that closing the app cannot lose or undo a wish
        ui.show(RevealScreen(ui, results, type))
    }

    private fun overlay(g: Gfx, b: Banner) {
        ui.modal(g) { panel = Panel.NONE }
        val w = 500f
        val x = (ui.width - w) / 2
        val h = ui.height - 32f
        g.fill(Box(x, 16f, w, h, 18f), Theme.panelHi, Theme.panel)
        ui.hit(x, 16f, w, h) {}
        g.text(if (panel == Panel.RATES) "${b.title}: rates" else "Wish history", x + 22f, 46f, 18f, Theme.text, bold = true)
        ui.button(g, "Close", x + w - 88f, 26f, 70f, 30f, primary = false, size = 12f) { panel = Panel.NONE }
        ui.clipped(g, x, 64f, w, h - 56f) {
            var y = 80f - scroll
            if (panel == Panel.RATES) {
                fun para(s: String, color: Int = Theme.text) {
                    y = g.paragraph(s, x + 22f, y, w - 44f, 12.5f, color) + 5f
                }
                para("5★: 0.6% per wish, 1.6% on average with pity.", Theme.gold)
                para("From wish ${Gacha.SOFT_PITY_5} without a 5★ the chance grows by 6 points each wish. Wish ${Gacha.HARD_PITY_5} is always a 5★.")
                para("4★: 5.1% per wish, about 13% on average with pity.", Theme.rarity(4).mix(Theme.white, 0.4f))
                para("The ninth wish without a 4★ has a 56.1% chance. The tenth is always a 4★ or better.")
                para("3★: every other wish.", Theme.rarity(3).mix(Theme.white, 0.4f))
                if (b.featured5 != null) {
                    para("Each 5★ has a 50% chance to be ${b.featured5.name}. If it is not, your next 5★ on a limited banner is the featured one.")
                    para("Each 4★ has a 50% chance to be ${b.featured4.joinToString(", ") { it.name }}. If it is not, your next 4★ on a limited banner is one of those featured.")
                    para("If you lose the 50%, the 5★ is one of: ${Gacha.standard5.joinToString(", ") { it.name }}.")
                } else {
                    para("5★ characters, equal chance: ${Gacha.standard5.joinToString(", ") { it.name }}.")
                    para("4★ characters, equal chance: ${Roster.of(4).joinToString(", ") { it.name }}.")
                }
                para("Pity carries over between limited banners. The standard banner counts its own.")
                para("After ascension ${Player.MAX_ASCENSION}, a duplicate returns gems: ${Player.refundFor(5)} for 5★, ${Player.refundFor(4)} for 4★, ${Player.refundFor(3)} for 3★.")
                para("Moon gems are only earned by playing. Nothing is sold for real money.", Theme.soft)
            } else {
                val log = ui.player.wishLog.filter { it.first == type }
                if (log.isEmpty()) g.text("No wishes on this banner yet.", x + 22f, y, 12.5f, Theme.soft)
                log.forEachIndexed { i, (_, id) ->
                    val waifu = Roster[id]!!
                    g.text("${i + 1}", x + 22f, y, 12f, Theme.soft)
                    g.text("${waifu.name} · ${waifu.piece.label}", x + 60f, y, 12.5f, Theme.rarity(waifu.stars).mix(Theme.white, 0.3f), bold = waifu.stars > 3)
                    g.text("${waifu.stars}★", x + w - 24f, y, 12.5f, Theme.gold, Align.RIGHT)
                    y += 20f
                }
            }
            maxScroll = y + scroll - 64f - (h - 66f)
        }
    }
}

/** A falling star in the colour of the best result, then each character, then a summary. */
class RevealScreen(ui: GameUi, private val results: List<PullResult>, private val type: BannerType) : Screen(ui) {
    private val best = results.maxOf { it.waifu.stars }
    private var step = -1 // -1 is the star, then one per character, then the summary
    private var since = ui.host.now()
    override val animating get() = step < results.size

    override fun back(): Boolean {
        if (step < results.size && results.size > 1) go(results.size) else ui.show(WishScreen(ui, type))
        return true
    }

    private fun go(n: Int) {
        step = n
        since = ui.host.now()
        if (n >= results.size && results.size == 1) ui.show(WishScreen(ui, type))
    }

    override fun draw(g: Gfx) {
        val t = (ui.host.now() - since) / 1000f
        if (step == -1 && t > 1.8f) go(0)
        ui.hit(0f, 0f, ui.width, ui.height) { if (step < results.size) go(step + 1) else ui.show(WishScreen(ui, type)) }
        when {
            step == -1 -> fall(g, t)
            step < results.size -> single(g, results[step], t)
            else -> summary(g)
        }
        if (step < results.size && results.size > 1) {
            ui.button(g, "Skip", ui.width - ui.insetRight - 84f, 14f, 70f, 34f, primary = false, size = 13f) { go(results.size) }
        }
    }

    private fun fall(g: Gfx, t: Float) {
        for (i in 0 until 40) g.fill(star((i * 137.5f) % ui.width, (i * i * 37.7f) % ui.height, 1.5f + i % 3, 4, 0.35f), Theme.white.fade(0.5f))
        // The colour shows only near the end, as a small moment of suspense.
        val color = Theme.rarity(3).mix(Theme.rarity(best), ((t - 0.9f) / 0.4f).coerceIn(0f, 1f))
        val k = (t / 1.5f).coerceIn(0f, 1f)
        val x = ui.width * (0.95f - 0.45f * k)
        val y = ui.height * (0.05f + 0.45f * k)
        g.fill(Path().move(x, y - 7f).line(x + 210f, y - 200f).line(x + 7f, y + 3f).close(), color.fade(0.1f), color.fade(0.85f))
        g.fill(star(x, y, 20f + 4f * sin(t * 20f), 4, 0.4f), Theme.white, color)
        if (t > 1.5f) {
            val r = (t - 1.5f) / 0.3f
            g.fill(Oval(x - ui.width * r, y - ui.width * r, ui.width * r * 2, ui.width * r * 2), color.fade(0.9f))
        }
    }

    private fun single(g: Gfx, r: PullResult, t: Float) {
        val w = r.waifu
        val color = Theme.rarity(w.stars)
        val cx = ui.width * 0.34f
        val cy = ui.height * 0.5f
        g.fill(Box(0f, 0f, ui.width, ui.height), color.mix(Theme.night, 0.55f), Theme.night)
        g.save()
        g.translate(cx, cy)
        g.rotate(t * 12f)
        g.fill(star(0f, 0f, ui.height * 0.6f, 12, 0.55f), color.fade(0.28f))
        g.restore()
        val pop = (t / 0.25f).coerceIn(0f, 1f)
        val size = ui.height * 0.8f
        g.save()
        g.translate(cx, cy)
        g.scale(0.7f + 0.3f * pop, 0.7f + 0.3f * pop)
        Chibi.draw(g, w, 0f, -size / 2, size)
        g.restore()
        val x = ui.width * 0.58f
        val tw = ui.width - ui.insetRight - x - 20f
        g.stars(w.stars, x + w.stars * 11f, ui.height * 0.27f, 10f)
        g.fitted(w.name, x, ui.height * 0.42f, tw, 36f, Theme.text, bold = true)
        g.fitted(w.epithet, x, ui.height * 0.49f, tw, 14f, Theme.soft)
        g.emblem(w.piece, x, ui.height * 0.53f, 22f, Theme.gold)
        g.fitted("${w.piece.label} · ${w.skill.title}", x + 30f, ui.height * 0.53f + 16f, tw - 30f, 14f, Theme.gold, bold = true)
        val note = when {
            r.isNew -> "New!"
            r.refund > 0 -> "Fully ascended · +${r.refund} gems"
            else -> "Ascension ${r.ascension}"
        }
        g.text(note, x, ui.height * 0.68f, 15f, Theme.green, bold = true)
        r.wonFiftyFifty?.let { won -> g.fitted(if (won) "You won the 50/50" else "50/50 lost: next 5★ is the featured one", x, ui.height * 0.75f, tw, 12.5f, Theme.text) }
        g.text("Tap to continue", x, ui.height * 0.92f, 12f, Theme.soft)
    }

    private fun summary(g: Gfx) {
        val cols = 5
        val cw = minOf(120f, (ui.width - ui.insetLeft - ui.insetRight - 40f) / cols)
        val ch = (ui.height - 50f) / 2
        val x0 = (ui.width - cw * cols) / 2
        results.sortedByDescending { it.waifu.stars }.forEachIndexed { i, r ->
            val x = x0 + i % cols * cw + 4f
            val y = 10f + i / cols * ch
            val color = Theme.rarity(r.waifu.stars)
            g.fill(Box(x, y, cw - 8f, ch - 8f, 12f), color.fade(0.8f), Theme.panel)
            g.stroke(Box(x, y, cw - 8f, ch - 8f, 12f), color, 1.6f)
            val size = ch - 54f
            Chibi.draw(g, r.waifu, x + cw / 2 - 4f, y + 6f, size)
            g.fitted(r.waifu.name, x + cw / 2 - 4f, y + ch - 32f, cw - 16f, 12.5f, Theme.text, Align.CENTER, true)
            g.stars(r.waifu.stars, x + cw / 2 - 4f, y + ch - 20f, 4.5f)
            if (r.isNew) {
                g.fill(Box(x + cw - 46f, y + 5f, 34f, 15f, 7.5f), Theme.green)
                g.text("NEW", x + cw - 29f, y + 16f, 10f, Theme.ink, Align.CENTER, true)
            }
        }
        g.text("Tap to return", ui.width / 2, ui.height - 14f, 12f, Theme.soft, Align.CENTER)
    }
}
