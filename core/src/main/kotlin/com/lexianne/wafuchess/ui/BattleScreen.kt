package com.lexianne.wafuchess.ui

import com.lexianne.wafuchess.chess.*
import com.lexianne.wafuchess.gacha.*
import kotlin.math.sin

/** The player is always white, at the bottom of the board. */
class BattleScreen private constructor(ui: GameUi, private val stage: Stage, private val match: Match) : Screen(ui) {
    private val ai = Ai(stage.level, ui.random)
    private val boss = Campaign.loadout(stage)

    private var selected = -1
    private var armed: PieceClass? = null
    private var info: PieceClass? = null
    private var legal: List<Move> = emptyList()
    private var skills: Map<PieceClass, List<Move>> = emptyMap()
    private var promoting: List<Move> = emptyList()
    private var askResign = false
    private var reward = 0

    private var moveStart = 0L
    private var before = match.position
    private var reply: Move? = null
    private var thinking = false

    private val sliding get() = ui.host.now() - moveStart < SLIDE_MS
    override val animating get() = sliding || thinking || reply != null || armed != null

    init {
        refresh()
        if (match.outcome == null && !match.position.whiteToMove) think()
    }

    override fun back(): Boolean {
        when {
            match.outcome != null -> ui.show(StageScreen(ui))
            askResign -> askResign = false
            promoting.isNotEmpty() -> promoting = emptyList()
            selected >= 0 || armed != null -> clearSelection()
            else -> {
                ui.show(StageScreen(ui))
                ui.toast("Battle saved. Resume it any time.")
            }
        }
        return true
    }

    private fun clearSelection() {
        selected = -1
        armed = null
    }

    private fun refresh() {
        val mine = match.outcome == null && match.position.whiteToMove
        legal = if (mine) match.position.legalMoves() else emptyList()
        skills = if (mine) match.skillMoves() else emptyMap()
    }

    private fun options(): List<Move> = armed?.let { skills[it] }.orEmpty().ifEmpty { if (armed == null) legal else emptyList() }

    private fun play(m: Move) {
        before = match.position
        match.play(m)
        moveStart = ui.host.now()
        clearSelection()
        info = if (m.isSkill) PieceClass.of(before[m.from]) else null
        promoting = emptyList()
        val outcome = match.outcome
        if (outcome != null) reward = ui.player.finishMatch(stage, outcome)
        else ui.player.saved = SavedMatch(stage.number, match.white, match.history.map { it.encode() })
        ui.save()
        refresh()
        if (outcome == null && !match.position.whiteToMove) think()
    }

    private fun think() {
        thinking = true
        ui.host.background({ ai.choose(match) }) { m ->
            thinking = false
            reply = m
            ui.host.invalidate()
        }
    }

    private fun tap(sq: Int) {
        if (legal.isEmpty() && skills.isEmpty()) return
        val moves = options().filter { it.from == selected && it.to == sq }
        when {
            selected >= 0 && moves.size > 1 -> promoting = moves
            selected >= 0 && moves.size == 1 -> play(moves.first())
            options().any { it.from == sq } -> selected = if (selected == sq) -1 else sq
            else -> {
                if (selected < 0 && match.position[sq] > 0 && armed == null) ui.toast("That piece has no legal move")
                selected = -1
            }
        }
    }

    override fun draw(g: Gfx) {
        // The opponent's move waits for the player's slide and a short beat.
        reply?.let { m ->
            if (match.outcome != null) reply = null
            else if (ui.host.now() - moveStart > REPLY_MS) {
                reply = null
                play(m)
            }
        }
        // Squarer screens give up some board so that both side panels stay usable.
        val size = minOf(ui.height - 12f, ui.width - ui.insetLeft - ui.insetRight - 2 * MIN_SIDE)
        val side = (ui.width - ui.insetLeft - ui.insetRight - size) / 2
        val bx = ui.insetLeft + side
        opponentPanel(g, ui.insetLeft + 8f, 8f, side - 16f, ui.height - 16f)
        board(g, bx, (ui.height - size) / 2, size)
        playerPanel(g, bx + size + 8f, 8f, side - 16f, ui.height - 16f)
        if (promoting.isNotEmpty()) promotion(g)
        if (askResign) resign(g)
        if (match.outcome != null && !sliding) result(g)
    }

    private fun waifu(piece: Int): Waifu {
        val cls = PieceClass.of(piece)
        if (piece > 0) {
            // Uses the team the battle began with, even if the collection changed since.
            val skill = match.white.skills[cls]?.skill
            return Roster.all.first { it.skill == (skill ?: ui.player.teamWaifu(cls).skill) }
        }
        if (stage.boss.piece == cls) return stage.boss
        return stage.team.find { it.piece == cls } ?: Roster.starters.first { it.piece == cls }
    }

    private fun board(g: Gfx, x: Float, y: Float, size: Float) {
        val s = size / 8
        fun sx(sq: Int) = x + fileOf(sq) * s
        fun sy(sq: Int) = y + (7 - rankOf(sq)) * s
        g.fill(Box(x - 3f, y - 3f, size + 6f, size + 6f, 5f), Theme.gold, Theme.amber)
        val pos = match.position
        val last = match.history.lastOrNull()
        val checked = if (match.outcome == null || match.reason == "Checkmate") {
            listOf(true, false).filter { pos.inCheck(it) }.map { pos.kingSquare(it) }
        } else emptyList()
        for (sq in 0..63) {
            val cell = Box(sx(sq), sy(sq), s + 0.4f, s + 0.4f)
            g.fill(cell, if ((fileOf(sq) + rankOf(sq)) % 2 == 0) Theme.darkSq else Theme.lightSq)
            if (last != null && (sq == last.from || sq == last.to)) g.fill(cell, (if (last.isSkill) Theme.pink else Theme.gold).fade(0.55f))
            if (sq in checked) g.fill(cell, Theme.red.fade(0.75f))
            if (sq == selected) g.fill(cell, Theme.green.fade(0.75f))
            ui.hit(sx(sq), sy(sq), s, s) { tap(sq) }
        }
        val opts = options()
        if (armed != null && selected < 0) {
            val a = 0.55f + 0.35f * sin(ui.host.now() % 10_000 / 160f)
            for (sq in opts.map { it.from }.toSet()) g.stroke(Box(sx(sq) + 1.5f, sy(sq) + 1.5f, s - 3f, s - 3f, 6f), Theme.rose.fade(a), 3f)
        }
        val k = ((ui.host.now() - moveStart) / SLIDE_MS.toFloat()).coerceIn(0f, 1f)
        val moving = if (sliding) last else null
        if (moving != null && before.captures(moving) && moving.kind != MoveKind.EN_PASSANT) {
            piece(g, before[moving.to], sx(moving.to), sy(moving.to), s)
        }
        for (sq in 0..63) {
            val p = pos[sq]
            if (p == 0 || sq == moving?.to || (moving?.kind == MoveKind.SWAP && sq == moving.from)) continue
            piece(g, p, sx(sq), sy(sq), s)
        }
        if (moving != null) {
            fun slide(p: Int, from: Int, to: Int) =
                piece(g, p, sx(from) + (sx(to) - sx(from)) * k, sy(from) + (sy(to) - sy(from)) * k, s)
            if (moving.kind == MoveKind.SWAP) slide(pos[moving.from], moving.to, moving.from)
            slide(before[moving.from], moving.from, moving.to)
        }
        for (m in opts.filter { it.from == selected }.distinctBy { it.to }) {
            val cx = sx(m.to) + s / 2
            val cy = sy(m.to) + s / 2
            val color = if (m.isSkill) Theme.rose else 0xFF2E9E6B.toInt()
            if (pos[m.to] != 0 || m.kind == MoveKind.EN_PASSANT) g.stroke(Oval(cx - s * 0.44f, cy - s * 0.44f, s * 0.88f, s * 0.88f), color, 3.5f)
            else {
                g.fill(Oval(cx - s * 0.16f, cy - s * 0.16f, s * 0.32f, s * 0.32f), color)
                g.stroke(Oval(cx - s * 0.16f, cy - s * 0.16f, s * 0.32f, s * 0.32f), Theme.white, 1.4f)
            }
        }
    }

    private fun piece(g: Gfx, p: Int, x: Float, y: Float, s: Float) {
        val mine = p > 0
        val plate = Oval(x + s * 0.1f, y + s * 0.66f, s * 0.8f, s * 0.3f)
        g.fill(plate, if (mine) Theme.white else Theme.ink, if (mine) Theme.gold else 0xFF4B2F7A.toInt())
        g.stroke(plate, if (mine) Theme.amber else 0xFF9D7BE0.toInt(), 1.4f)
        Chibi.draw(g, waifu(p), x + s * 0.5f, y + s * 0.01f, s * 0.92f, flip = !mine)
        // The class badge keeps pieces readable whatever the characters look like.
        val b = s * 0.36f
        val bx = x + s - b - s * 0.02f
        val by = y + s - b - s * 0.02f
        g.fill(Oval(bx, by, b, b), if (mine) Theme.white else Theme.ink)
        g.stroke(Oval(bx, by, b, b), if (mine) Theme.amber else 0xFF9D7BE0.toInt(), 1.1f)
        g.emblem(PieceClass.of(p), bx + b * 0.17f, by + b * 0.14f, b * 0.66f, if (mine) Theme.ink else Theme.white)
    }

    private fun energy(g: Gfx, x: Float, y: Float, w: Float, value: Int, color: Int) {
        val step = w / Match.MAX_ENERGY
        for (i in 0 until Match.MAX_ENERGY) g.fill(Box(x + i * step, y, step - 2f, 8f, 2.5f), if (i < value) color else Theme.night)
    }

    private fun opponentPanel(g: Gfx, x: Float, y: Float, w: Float, h: Float) {
        g.fill(Box(x, y, w, h, 14f), Theme.panelHi.fade(0.9f), Theme.panel.fade(0.9f))
        Chibi.draw(g, stage.boss, x + 34f, y + 6f, 64f, flip = true)
        g.fitted(stage.boss.name, x + 66f, y + 28f, w - 74f, 15f, Theme.text, bold = true)
        g.fitted("Stage ${stage.number}", x + 66f, y + 45f, w - 74f, 11f, Theme.soft)
        g.text("Energy ${match.energy(false)}", x + 10f, y + 86f, 10.5f, Theme.soft)
        energy(g, x + 10f, y + 91f, w - 20f, match.energy(false), 0xFF9D7BE0.toInt())
        var ty = y + 118f
        for (e in boss.skills.values) {
            val ready = e.cost <= match.energy(false)
            g.emblem(e.skill.piece, x + 9f, ty - 11f, 13f, if (ready) Theme.red else Theme.soft)
            g.fitted(e.skill.title, x + 27f, ty, w - 52f, 11f, if (ready) Theme.text else Theme.soft, bold = ready)
            g.text("${e.cost}", x + w - 10f, ty, 11f, if (ready) Theme.red else Theme.soft, Align.RIGHT, true)
            ty += 17f
        }
        val turn = match.position.whiteToMove
        val status = when {
            match.outcome != null -> match.reason
            turn && match.position.inCheck() -> "You are in check!"
            turn -> "Your turn"
            else -> "${stage.boss.name} is thinking"
        }
        g.fitted(status, x + w / 2, y + h - 58f, w - 12f, 13f, if (turn) Theme.gold else Theme.soft, Align.CENTER, true)
        val half = (w - 26f) / 2
        ui.button(g, "Menu", x + 10f, y + h - 44f, half, 36f, primary = false, size = 12f) {
            ui.show(StageScreen(ui))
            ui.toast("Battle saved. Resume it any time.")
        }
        ui.button(g, "Resign", x + 16f + half, y + h - 44f, half, 36f, primary = false, size = 12f) { askResign = true }
    }

    private fun playerPanel(g: Gfx, x: Float, y: Float, w: Float, h: Float) {
        g.fill(Box(x, y, w, h, 14f), Theme.panelHi.fade(0.9f), Theme.panel.fade(0.9f))
        g.text("Energy ${match.energy(true)} of ${Match.MAX_ENERGY}", x + 10f, y + 18f, 11f, Theme.text, bold = true)
        energy(g, x + 10f, y + 24f, w - 20f, match.energy(true), Theme.gold)
        val descH = 84f
        val top = y + 40f
        val cw = (w - 14f) / 2
        val ch = (h - 40f - descH) / 3
        PieceClass.entries.forEachIndexed { i, cls ->
            val e = match.white.skills[cls] ?: return@forEachIndexed
            val cx = x + 7f + i % 2 * cw
            val cy = top + i / 2 * ch
            val ready = cls in skills
            val box = Box(cx + 2f, cy + 2f, cw - 4f, ch - 4f, 10f)
            if (armed == cls) g.fill(box, Theme.pink, Theme.rose) else g.fill(box, if (ready) Theme.line else Theme.panel, Theme.panel)
            g.stroke(box, if (ready) Theme.gold else Theme.line, if (ready) 2f else 1f)
            val art = minOf(ch - 20f, (cw - 26f) * 1.2f)
            Chibi.draw(g, waifu(cls.id), cx + (cw - 22f) / 2, cy + 4f + (ch - 20f - art) / 2, art)
            g.emblem(cls, cx + cw - 22f, cy + 6f, 14f, if (ready) Theme.gold else Theme.soft)
            g.text("${e.cost}", cx + cw - 15f, cy + 37f, 14f, if (ready) Theme.gold else Theme.soft, Align.CENTER, true)
            g.fitted(e.skill.title, cx + cw / 2, cy + ch - 7f, cw - 10f, 10f, if (ready) Theme.text else Theme.soft, Align.CENTER, true)
            ui.hit(cx, cy, cw, ch) {
                info = cls
                selected = -1
                armed = if (ready && armed != cls) cls else null
                if (!ready && match.position.whiteToMove && match.outcome == null) {
                    ui.toast(if (match.energy(true) < e.cost) "${e.skill.title} needs ${e.cost} energy" else "${e.skill.title} has no use right now")
                }
            }
        }
        val shown = (armed ?: info)?.let { match.white.skills[it]?.skill }
        val last = match.history.lastOrNull()
        val enemySkill = if (last?.isSkill == true && match.position.whiteToMove && armed == null) match.black.skills[PieceClass.of(before[last.from])]?.skill else null
        val skill = enemySkill ?: shown
        val dy = y + h - descH + 16f
        if (skill == null) {
            g.paragraph("Each move gives 1 energy and a capture gives 2. Tap a glowing skill to use it instead of a move.", x + 10f, dy, w - 20f, 10.5f, Theme.soft)
        } else {
            g.fitted(if (enemySkill != null) "${stage.boss.name} used ${skill.title}" else skill.title, x + 10f, dy, w - 20f, 12f, if (enemySkill != null) Theme.red else Theme.gold, bold = true)
            g.paragraph(skill.text, x + 10f, dy + 15f, w - 20f, 10.5f, Theme.text)
        }
    }

    private fun promotion(g: Gfx) {
        ui.modal(g) { promoting = emptyList() }
        val cell = 90f
        val w = cell * promoting.size + 24f
        val x = (ui.width - w) / 2
        val y = ui.height / 2 - 80f
        g.fill(Box(x, y, w, 160f, 18f), Theme.panelHi, Theme.panel)
        g.text("Promote to", ui.width / 2, y + 28f, 16f, Theme.text, Align.CENTER, true)
        promoting.forEachIndexed { i, m ->
            val cx = x + 12f + cell * (i + 0.5f)
            g.fill(Box(cx - 41f, y + 42f, 82f, 104f, 12f), Theme.line, Theme.panel)
            Chibi.draw(g, waifu(m.promo), cx, y + 46f, 76f)
            g.text(PieceClass.of(m.promo).label, cx, y + 138f, 12f, Theme.text, Align.CENTER, true)
            ui.hit(cx - 41f, y + 42f, 82f, 104f) { play(m) }
        }
    }

    private fun resign(g: Gfx) {
        ui.modal(g) { askResign = false }
        val w = 320f
        val x = (ui.width - w) / 2
        val y = ui.height / 2 - 70f
        g.fill(Box(x, y, w, 140f, 18f), Theme.panelHi, Theme.panel)
        ui.hit(x, y, w, 140f) {}
        g.text("Resign this battle?", ui.width / 2, y + 36f, 17f, Theme.text, Align.CENTER, true)
        g.text("You will not earn any gems.", ui.width / 2, y + 58f, 12.5f, Theme.soft, Align.CENTER)
        ui.button(g, "Keep fighting", x + 18f, y + 80f, 138f, 42f, primary = false) { askResign = false }
        ui.button(g, "Resign", x + 164f, y + 80f, 138f, 42f) {
            askResign = false
            match.resign(true)
            reply = null
            reward = ui.player.finishMatch(stage, match.outcome!!)
            ui.save()
            clearSelection()
            refresh()
        }
    }

    private fun result(g: Gfx) {
        ui.modal(g) {}
        val won = match.outcome == Outcome.WHITE_WINS
        val w = 400f
        val x = (ui.width - w) / 2
        val y = ui.height / 2 - 105f
        g.fill(Box(x, y, w, 210f, 20f), Theme.panelHi, Theme.panel)
        g.stroke(Box(x, y, w, 210f, 20f), if (won) Theme.gold else Theme.line, 2f)
        val star = if (won) waifu(5) else stage.boss
        Chibi.draw(g, star, x + 82f, y + 18f, 150f)
        val tx = x + 166f
        g.text(if (won) "Victory!" else if (match.outcome == Outcome.DRAW) "Draw" else "Defeat", tx, y + 52f, 28f, if (won) Theme.gold else Theme.text, bold = true)
        g.fitted(match.reason, tx, y + 76f, w - 180f, 13f, Theme.soft)
        if (reward > 0) {
            g.gem(tx + 9f, y + 104f, 9f)
            g.text("+$reward", tx + 24f, y + 110f, 17f, Theme.text, bold = true)
        } else g.fitted("Win to earn moon gems", tx, y + 108f, w - 180f, 12.5f, Theme.text)
        ui.button(g, "Campaign", tx, y + 152f, 104f, 42f, primary = false, size = 13f) { ui.show(StageScreen(ui)) }
        ui.button(g, "Play again", tx + 112f, y + 152f, 104f, 42f, size = 13f) { start(ui, stage) }
    }

    companion object {
        private const val MIN_SIDE = 140f
        private const val SLIDE_MS = 220L
        private const val REPLY_MS = 650L

        fun start(ui: GameUi, stage: Stage) {
            val match = Match(ui.player.loadout(), Campaign.loadout(stage))
            ui.player.saved = SavedMatch(stage.number, match.white, emptyList())
            ui.save()
            ui.show(BattleScreen(ui, stage, match))
        }

        fun resume(ui: GameUi) {
            val saved = ui.player.saved ?: return
            val match = saved.restore()
            if (match == null || match.outcome != null) {
                ui.player.saved = null
                ui.save()
                ui.toast("That battle could not be restored")
                return
            }
            ui.show(BattleScreen(ui, Campaign.stages.first { it.number == saved.stage }, match))
        }
    }
}
