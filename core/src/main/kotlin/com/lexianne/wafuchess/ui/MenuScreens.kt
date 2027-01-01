package com.lexianne.wafuchess.ui

import com.lexianne.wafuchess.chess.PieceClass
import com.lexianne.wafuchess.gacha.*
import kotlin.math.sin

class HomeScreen(ui: GameUi) : MenuScreen(ui, 0) {
    override val animating get() = true

    override fun draw(g: Gfx) {
        val p = ui.player
        val t = ui.host.now() % 100_000 / 1000f
        for (i in 0 until 26) {
            val a = 0.35f + 0.3f * sin(t * 1.3f + i * 2.1f)
            g.fill(star((i * 137.5f) % ui.width, (i * i * 37.7f) % (ui.height * 0.8f), 2f + i % 3, 4, 0.35f), Theme.white.fade(a))
        }
        val hero = PieceClass.entries.map { p.teamWaifu(it) }.maxBy { it.stars * 10 + it.piece.id }
        val split = left + (right - left) * 0.5f
        val cx = (left + split) / 2
        val size = ui.height * 0.66f
        g.fill(Oval(cx - size * 0.36f, ui.height * 0.9f - 16f, size * 0.72f, 30f), Theme.ink.fade(0.45f))
        Chibi.draw(g, hero, cx, ui.height * 0.9f - size + 4f * sin(t * 2f), size)
        g.fitted("WafuChess", left, 42f, split - left, 32f, Theme.gold, bold = true)
        g.fitted("“${hero.quote}”", cx, 66f, split - left, 11.5f, Theme.soft, Align.CENTER)
        ui.gems(g)

        val x = split + 10f
        val w = right - x
        val top = 52f
        val h = (ui.height - top - 16f - 20f) / 3
        val saved = p.saved
        val next = Campaign.stages.firstOrNull { it.number !in p.cleared } ?: Campaign.stages.last()
        card(g, x, top, w, h, if (saved != null) "Resume battle" else "Battle",
            if (saved != null) Campaign.stages[saved.stage - 1].title else "Stage ${next.number}: ${next.title}", true) {
            if (saved != null) BattleScreen.resume(ui) else ui.show(StageScreen(ui))
        }
        val banner = Gacha.limitedBanner(ui.host.epochDay())
        card(g, x, top + h + 10f, w, h, "Wish", "${banner.title} · ${banner.featured5!!.name} ★★★★★", false) { ui.show(WishScreen(ui)) }
        val day = ui.host.epochDay()
        val can = p.canClaimDaily(day)
        card(g, x, top + 2 * (h + 10f), w, h, if (can) "Claim daily gift" else "Daily gift claimed",
            if (can) "+${Player.DAILY_GEMS} moon gems" else "Come back tomorrow", false) {
            if (p.claimDaily(day)) {
                ui.save()
                ui.toast("+${Player.DAILY_GEMS} moon gems")
            }
        }
        rail(g)
    }

    private fun card(g: Gfx, x: Float, y: Float, w: Float, h: Float, title: String, sub: String, primary: Boolean, action: () -> Unit) {
        val box = Box(x, y, w, h, 16f)
        if (primary) g.fill(box, Theme.pink, Theme.rose) else g.fill(box, Theme.panelHi, Theme.panel)
        g.stroke(box, if (primary) Theme.white.fade(0.5f) else Theme.line, 1.2f)
        g.fitted(title, x + 18f, y + h / 2 - 2f, w - 36f, 20f, Theme.text, bold = true)
        g.fitted(sub, x + 18f, y + h / 2 + 18f, w - 36f, 12.5f, if (primary) Theme.text else Theme.soft)
        ui.hit(x, y, w, h, action)
    }
}

class StageScreen(ui: GameUi) : MenuScreen(ui, 1) {
    override val scrolls get() = true
    private var confirm: Stage? = null

    override fun back(): Boolean = (confirm != null).also { confirm = null }

    override fun draw(g: Gfx) {
        g.text("Campaign", left, 32f, 22f, Theme.text, bold = true)
        ui.gems(g)
        val p = ui.player
        val cols = 2
        val w = (right - left - 10f) / cols
        val h = 84f
        maxScroll = (Campaign.stages.size + 1) / 2 * (h + 10f) - (ui.height - 50f) + 8f
        ui.clipped(g, left - 2f, 48f, right - left + 4f, ui.height - 48f) {
            Campaign.stages.forEachIndexed { i, s ->
                val x = left + (i % cols) * (w + 10f)
                val y = 50f + i / cols * (h + 10f) - scroll
                val open = p.isUnlocked(s)
                val cleared = s.number in p.cleared
                val box = Box(x, y, w, h, 14f)
                g.fill(box, if (open) Theme.panelHi else Theme.panel, Theme.panel)
                g.stroke(box, if (p.saved?.stage == s.number) Theme.gold else Theme.line.fade(if (open) 1f else 0.5f), 1.2f)
                Chibi.draw(g, s.boss, x + 40f, y + 6f, h - 12f, silhouette = !open)
                val tx = x + 78f
                val tw = w - 88f
                g.fitted("${s.number}. ${s.title}", tx, y + 24f, tw, 14f, if (open) Theme.text else Theme.soft, bold = true)
                val skills = if (s.team.isEmpty()) "No skills" else "${s.team.size} skill" + if (s.team.size > 1) "s" else ""
                g.fitted("vs ${s.boss.name} · $skills", tx, y + 42f, tw, 11.5f, Theme.soft)
                val status = when {
                    p.saved?.stage == s.number -> "In progress"
                    !open -> "Clear stage ${s.number - 1} first"
                    cleared -> "Cleared · win +${Campaign.WIN_GEMS}"
                    else -> "First clear +${s.firstClear}"
                }
                if (open) g.gem(tx + 6f, y + 62f, 6f)
                g.fitted(status, tx + if (open) 16f else 0f, y + 66f, tw - 16f, 11.5f, if (cleared) Theme.green else if (open) Theme.gold else Theme.soft, bold = true)
                ui.hit(x, y, w, h) {
                    when {
                        !open -> ui.toast("Clear stage ${s.number - 1} first")
                        p.saved?.stage == s.number -> BattleScreen.resume(ui)
                        p.saved != null -> confirm = s
                        else -> BattleScreen.start(ui, s)
                    }
                }
            }
        }
        rail(g)
        confirm?.let { s ->
            ui.modal(g) { confirm = null }
            val bw = 340f
            val x = (ui.width - bw) / 2
            val y = ui.height / 2 - 75f
            g.fill(Box(x, y, bw, 150f, 18f), Theme.panelHi, Theme.panel)
            ui.hit(x, y, bw, 150f) {}
            g.text("Leave your current battle?", ui.width / 2, y + 36f, 17f, Theme.text, Align.CENTER, true)
            g.text("It counts as a loss, with no reward.", ui.width / 2, y + 60f, 12.5f, Theme.soft, Align.CENTER)
            ui.button(g, "Keep it", x + 20f, y + 90f, 145f, 42f, primary = false) { confirm = null }
            ui.button(g, "Start stage ${s.number}", x + 175f, y + 90f, 145f, 42f) { BattleScreen.start(ui, s) }
        }
    }
}

class CollectionScreen(ui: GameUi) : MenuScreen(ui, 3) {
    private var selected: Waifu = ui.player.teamWaifu(PieceClass.QUEEN)

    override fun draw(g: Gfx) {
        val p = ui.player
        g.text("Waifus", left, 32f, 22f, Theme.text, bold = true)
        g.text("${p.owned.size} of ${Roster.all.size}", left + 90f, 32f, 12.5f, Theme.soft)
        ui.gems(g)
        // One column per class and one row per rarity, so that the whole collection shows at once.
        val detail = 190f + (ui.width - 640f).coerceIn(0f, 60f)
        val gridW = right - left - detail - 12f
        val cw = gridW / 6
        val top = 66f
        val ch = (ui.height - top - 10f) / 3
        PieceClass.entries.forEachIndexed { col, piece ->
            g.fitted(piece.label, left + cw * (col + 0.5f), top - 8f, cw - 4f, 11f, Theme.soft, Align.CENTER, true)
            for (row in 0..2) {
                val w = Roster.all.first { it.piece == piece && it.stars == 5 - row }
                val x = left + cw * col + 2f
                val y = top + ch * row + 2f
                val owned = p.owns(w)
                val box = Box(x, y, cw - 4f, ch - 4f, 9f)
                g.fill(box, Theme.rarity(w.stars).fade(if (owned) 0.75f else 0.22f), Theme.panel)
                val inTeam = p.team[piece] == w.id
                g.stroke(box, if (w == selected) Theme.white else if (inTeam) Theme.green else Theme.line, if (w == selected || inTeam) 2f else 1f)
                val size = minOf(ch - 20f, (cw - 8f) * 1.2f)
                Chibi.draw(g, w, x + (cw - 4f) / 2, y + (ch - 18f - size) / 2, size, silhouette = !owned)
                g.stars(w.stars, x + (cw - 4f) / 2, y + ch - 11f, 3.6f, if (owned) Theme.gold else Theme.line)
                ui.hit(x, y, cw - 4f, ch - 4f) { selected = w }
            }
        }
        details(g, right - detail, 48f, detail, ui.height - 58f)
        rail(g)
    }

    private fun details(g: Gfx, x: Float, y: Float, w: Float, h: Float) {
        val p = ui.player
        val s = selected
        val level = p.owned[s.id]
        g.fill(Box(x, y, w, h, 14f), Theme.panelHi, Theme.panel)
        g.stroke(Box(x, y, w, h, 14f), Theme.rarity(s.stars), 1.5f)
        Chibi.draw(g, s, x + 42f, y + 8f, 84f, silhouette = level == null)
        g.fitted(s.name, x + 82f, y + 32f, w - 92f, 18f, Theme.text, bold = true)
        var ty = g.paragraph(s.epithet, x + 82f, y + 48f, w - 90f, 11f, Theme.soft)
        g.text("${s.piece.label} · ${s.stars}★", x + 82f, ty + 2f, 11f, Theme.gold, bold = true)
        val cost = Player.costAt(s, level ?: 0)
        g.fitted(s.skill.title, x + 12f, y + 112f, w - 84f, 14f, Theme.text, bold = true)
        g.text("$cost energy", x + w - 12f, y + 112f, 11f, Theme.green, Align.RIGHT, true)
        ty = g.paragraph(s.skill.text, x + 12f, y + 129f, w - 24f, 11.5f, Theme.soft)
        ty = maxOf(ty + 6f, y + 192f)
        g.text(if (level == null) "Not met yet" else "Ascension $level of ${Player.MAX_ASCENSION}", x + 12f, ty, 11.5f, Theme.gold, bold = true)
        val step = (w - 24f) / Player.MAX_ASCENSION
        for (i in 0 until Player.MAX_ASCENSION) {
            g.fill(Box(x + 12f + i * step, ty + 7f, step - 3f, 5f, 2.5f), if (i < (level ?: 0)) Theme.gold else Theme.night)
        }
        g.paragraph("Duplicates add starting energy and lower the skill cost.", x + 12f, ty + 27f, w - 24f, 10f, Theme.soft)
        val by = y + h - 42f
        when {
            level == null -> ui.button(g, "Go to wishes", x + 12f, by, w - 24f, 32f, primary = false) { ui.show(WishScreen(ui)) }
            p.team[s.piece] == s.id -> g.text("Fighting as your ${s.piece.label.lowercase()}", x + w / 2, by + 21f, 12f, Theme.green, Align.CENTER, true)
            else -> ui.button(g, "Add to team", x + 12f, by, w - 24f, 32f) {
                p.setTeam(s)
                ui.save()
                ui.toast(if (p.saved != null) "${s.name} joins from your next battle" else "${s.name} joined the team")
            }
        }
    }
}
