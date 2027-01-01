package com.lexianne.wafuchess

import com.lexianne.wafuchess.chess.*
import com.lexianne.wafuchess.gacha.*
import com.lexianne.wafuchess.ui.*
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.random.Random
import kotlin.test.*

/** Plays the game through taps, the way a person would, on a desktop canvas. */
class ScreenTest {
    private class Rig(saved: String? = null, val w: Float = 800f, val h: Float = 360f) : Host {
        var time = 1_000_000L
        var stored = saved
        override fun now() = time
        override fun epochDay() = 0L
        override fun save(text: String) { stored = text }
        override fun invalidate() {}
        override fun <T> background(work: () -> T, done: (T) -> Unit) = done(work())

        val ui = GameUi(this, saved, Random(4))
        var texts: List<String> = emptyList()

        fun frame(name: String? = null) {
            val dir = System.getProperty("shots")
            val scale = if (dir != null && name != null) 2f else 0.25f
            val img = BufferedImage((w * scale).toInt(), (h * scale).toInt(), BufferedImage.TYPE_INT_RGB)
            val g = AwtGfx(img, scale)
            ui.draw(g, w, h)
            texts = g.texts
            if (dir != null && name != null) ImageIO.write(img, "png", File(dir).apply { mkdirs() }.resolve("$name.png"))
        }

        fun pass(ms: Long) { time += ms; frame() }
        fun tap(x: Float, y: Float) { frame(); ui.down(x, y); ui.up(x, y); frame() }
        fun sees(s: String) = texts.any { s in it }

        /** Centre of a board square. */
        fun square(s: String) {
            val size = h - 12f
            val x0 = ui.insetLeft + (w - ui.insetLeft - ui.insetRight - size) / 2
            tap(x0 + (s[0] - 'a' + 0.5f) * size / 8, 6f + (7.5f - (s[1] - '1')) * size / 8)
        }
    }

    private fun rich() = Player.decode("gems=99999\nowned=" + Roster.all.joinToString(",") { "${it.id}:2" } + "\nteam=" + Roster.of(5).joinToString(",") { it.id } +
        "\ncleared=" + (1..9).joinToString(","))

    @Test fun playsAnOpeningAndResumesIt() {
        val r = Rig()
        r.frame("home")
        BattleScreen.start(r.ui, Campaign.stages[0])
        r.frame("battle-start")
        r.square("e2")
        r.frame("battle-select")
        r.square("e4")
        assertEquals(1, Player.decode(r.stored).saved!!.moves.size)
        r.pass(700)
        assertEquals(2, Player.decode(r.stored).saved!!.moves.size)
        // A new process picks the battle up from the stored text.
        val again = Rig(r.stored)
        again.frame()
        assertTrue(again.sees("Resume battle"))
        BattleScreen.resume(again.ui)
        again.pass(700)
        assertTrue(again.sees("Your turn"))
    }

    @Test fun usesASkillByTapping() {
        val r = Rig(rich().encode())
        // Ascension 2 on every waifu: six starting energy and five-star skills that cost seven.
        BattleScreen.start(r.ui, Campaign.stages[9])
        r.square("e2"); r.square("e4"); r.pass(700); r.pass(300)
        val before = Player.decode(r.stored).saved!!.moves.size
        assertEquals(2, before)
        val size = r.h - 12f
        val side = (r.w - size) / 2
        r.tap(side + size + 8f + 30f, 8f + 60f) // the pawn skill, top left
        r.frame("battle-skill-armed")
        r.square("e4")
        r.frame("battle-skill-targets")
        r.square("d4")
        val moves = Player.decode(r.stored).saved!!.moves.map(Move::decode)
        assertEquals(MoveKind.SKILL, moves[2].kind)
        r.pass(700); r.pass(300)
        r.frame("battle-midgame")
    }

    @Test fun winningPaysTheReward() {
        val p = Player()
        val moves = listOf("e2e4", "f7f6", "d2d4", "g7g5")
        var pos = Position.start()
        val played = moves.map { s ->
            val m = pos.legalMoves().first { it.from == square(s[0] - 'a', s[1] - '1') && it.to == square(s[2] - 'a', s[3] - '1') }
            pos = pos.apply(m)
            m.encode()
        }
        p.saved = SavedMatch(1, p.loadout(), played)
        val r = Rig(p.encode())
        BattleScreen.resume(r.ui)
        r.square("d1"); r.square("h5")
        r.pass(300)
        r.frame("battle-won")
        assertTrue(r.sees("Victory!"))
        val after = Player.decode(r.stored)
        assertEquals(1600 + 320, after.gems)
        assertNull(after.saved)
        assertTrue(1 in after.cleared)
    }

    @Test fun promotionAsksForAPiece() {
        val p = Player()
        var pos = Position.start()
        val played = listOf("a2a4", "b7b5", "a4b5", "a7a6", "b5a6", "c8b7", "a6b7", "h7h6").map { s ->
            val m = pos.legalMoves().first { it.from == square(s[0] - 'a', s[1] - '1') && it.to == square(s[2] - 'a', s[3] - '1') }
            pos = pos.apply(m)
            m.encode()
        }
        p.saved = SavedMatch(1, p.loadout(), played)
        val r = Rig(p.encode())
        BattleScreen.resume(r.ui)
        r.square("b7"); r.square("a8")
        r.frame("battle-promotion")
        assertTrue(r.sees("Promote to"))
        r.tap(400f + 45f, 180f) // third choice: bishop
        val last = Move.decode(Player.decode(r.stored).saved!!.moves[8])
        assertEquals(PieceClass.BISHOP.id, last.promo)
    }

    @Test fun wishingSavesBeforeTheAnimation() {
        val r = Rig()
        r.ui.show(WishScreen(r.ui))
        r.frame("wish")
        r.tap(r.w - 60f, r.h - 30f) // ten wishes
        val p = Player.decode(r.stored)
        assertEquals(10, p.wishLog.size)
        assertTrue(p.gems < 1600)
        r.pass(1100)
        r.frame("reveal-star")
        r.pass(900)
        r.pass(600)
        r.frame("reveal-single")
        r.tap(r.w - 50f, 30f) // skip
        r.frame("reveal-summary")
        assertTrue(r.sees("Tap to return"))
        r.tap(300f, 200f)
        assertTrue(r.sees("Limited"))
        r.tap(r.w - 60f, r.h - 30f)
        assertTrue(r.sees("Not enough moon gems. Win battles to earn more."))
        assertEquals(10, Player.decode(r.stored).wishLog.size)
    }

    @Test fun everyMenuDraws() {
        for ((w, h) in listOf(800f to 360f, 640f to 480f, 640f to 360f)) {
            val r = Rig(rich().encode(), w, h)
            val tag = "${w.toInt()}x${h.toInt()}"
            r.frame("home-$tag")
            r.ui.show(StageScreen(r.ui)); r.frame("stages-$tag")
            r.ui.show(CollectionScreen(r.ui)); r.frame("waifus-$tag")
            r.ui.show(WishScreen(r.ui)); r.frame("wish-$tag")
            r.tap(64f + 16f + 30f, h - 30f); r.frame("rates-$tag")
            assertTrue(r.sees("5★: 0.6% per wish, 1.6% on average with pity."))
            assertTrue(r.ui.back())
            BattleScreen.start(r.ui, Campaign.stages[9]); r.frame("battle-$tag")
        }
        val fresh = Rig()
        fresh.ui.show(CollectionScreen(fresh.ui)); fresh.frame("waifus-new")
        fresh.ui.show(StageScreen(fresh.ui)); fresh.frame("stages-new")
    }

    @Test fun backAlwaysLeadsHome() {
        val r = Rig()
        assertFalse(r.ui.back())
        BattleScreen.start(r.ui, Campaign.stages[0])
        r.frame()
        assertTrue(r.ui.back())
        assertTrue(r.ui.back())
        assertIs<HomeScreen>(r.ui.screen)
        assertFalse(r.ui.back())
    }
}
