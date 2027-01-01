package com.lexianne.wafuchess

import com.lexianne.wafuchess.chess.*
import kotlin.random.Random
import kotlin.test.*

class ChessTest {
    private fun sq(s: String) = square(s[0] - 'a', s[1] - '1')
    private fun Match.go(vararg moves: String) = moves.forEach { s ->
        play(position.legalMoves().first { it.from == sq(s.take(2)) && it.to == sq(s.drop(2)) })
    }
    private fun perft(p: Position, d: Int): Long =
        if (d == 0) 1 else p.legalMoves().sumOf { perft(p.apply(it), d - 1) }
    private fun targets(s: Skill, fen: String) = s.moves(Position.fromFen(fen)).map { it.to }.toSet()
    private fun with(vararg s: Skill, energy: Int = 10) =
        Loadout(s.associate { it.piece to EquippedSkill(it, it.cost) }, energy)

    /** Published move counts that catch errors in castling, en passant, pins and promotion. */
    @Test fun perftMatchesKnownCounts() {
        assertEquals(197281, perft(Position.start(), 4))
        assertEquals(97862, perft(Position.fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"), 3))
        assertEquals(43238, perft(Position.fromFen("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1"), 4))
        assertEquals(9467, perft(Position.fromFen("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1"), 3))
        assertEquals(62379, perft(Position.fromFen("rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8"), 3))
    }

    @Test fun foolsMateEndsTheGame() {
        val m = Match(Loadout.NONE, Loadout.NONE)
        m.go("f2f3", "e7e5", "g2g4", "d8h4")
        assertEquals(Outcome.BLACK_WINS, m.outcome)
        assertEquals("Checkmate", m.reason)
    }

    @Test fun drawRules() {
        val rep = Match(Loadout.NONE, Loadout.NONE)
        repeat(2) { rep.go("g1f3", "g8f6", "f3g1", "f6g8") }
        assertEquals(Outcome.DRAW, rep.outcome)
        val stale = Match(Loadout.NONE, Loadout.NONE, Position.fromFen("7k/8/5KQ1/8/8/8/8/8 w - - 0 1"))
        stale.go("g6f7")
        assertEquals("Stalemate", stale.reason)
        val bare = Match(Loadout.NONE, Loadout.NONE, Position.fromFen("7k/8/8/8/8/8/6p1/6K1 w - - 0 1"))
        bare.go("g1g2")
        assertEquals(Outcome.DRAW, bare.outcome)
    }

    @Test fun energyIsGainedAndSpent() {
        val m = Match(with(Skill.LONG_JUMP, energy = 3), Loadout.NONE)
        assertTrue(m.skillMoves().isEmpty())
        m.go("e2e4", "d7d5")
        assertEquals(4, m.energy(true))
        val jump = m.skillMoves().getValue(PieceClass.KNIGHT).first { it.from == sq("g1") && it.to == sq("h4") }
        m.play(jump)
        assertEquals(0, m.energy(true))
        assertEquals(2, m.position[sq("h4")])
        m.go("d5e4")
        assertEquals(3, m.energy(false))
    }

    @Test fun skillsReachTheRightSquares() {
        assertEquals(setOf(sq("e5")), targets(Skill.FORCED_MARCH, "k7/8/8/8/8/4P3/8/K7 w - - 0 1"))
        assertEquals(setOf(sq("e5")), targets(Skill.SHIELD_BASH, "k7/8/8/4r3/4P3/8/8/K7 w - - 0 1"))
        assertEquals(setOf(sq("d1"), sq("f1"), sq("d3"), sq("f3")), targets(Skill.SWIVEL, "k7/8/8/8/8/8/4R3/K7 w - - 0 1"))
        // Own pawn on a3: the rook passes through it, captures on a7 and stops there.
        assertEquals(setOf("a4", "a5", "a6", "a7").map(::sq).toSet(), targets(Skill.OPEN_GATE, "7k/p7/8/8/8/P7/8/R6K w - - 0 1").minus(sq("h1")))
        // Over the enemy pawn on a3, capturing on a6, but not over both.
        assertEquals(setOf("a4", "a5", "a6").map(::sq).toSet(), targets(Skill.SIEGE_BREAKER, "7k/8/n7/8/8/p7/8/R1K5 w - - 0 1").filter { fileOf(it) == 0 }.toSet())
        assertEquals(setOf(sq("h1")), targets(Skill.BODY_DOUBLE, "k7/8/8/8/8/8/PPP5/1K5R w - - 0 1"))
    }

    @Test fun skillsNeverTakeKingsOrExposeYourOwn() {
        val r = Random(7)
        repeat(60) { seed ->
            val m = Match(with(*Skill.entries.filter { it.cost == 8 }.toTypedArray()), with(*Skill.entries.filter { it.cost == 6 }.toTypedArray()))
            repeat(80) {
                if (m.outcome != null) return@repeat
                // Every skill is probed on every position, whatever it costs.
                for (s in Skill.entries) for (mv in s.moves(m.position)) {
                    val after = m.position.apply(mv)
                    assertTrue(after.kingSquare(true) >= 0 && after.kingSquare(false) >= 0, "seed $seed $s $mv")
                    assertFalse(after.inCheck(m.position.whiteToMove))
                    for (f in 0..7) { assertNotEquals(1, kotlin.math.abs(after[f])); assertNotEquals(1, kotlin.math.abs(after[56 + f])) }
                }
                m.play((m.position.legalMoves() + m.skillMoves().values.flatten()).random(r))
            }
        }
    }

    @Test fun swappingTheKingRemovesCastling() {
        val p = Position.fromFen("r3k3/8/8/8/8/8/8/R3K2R w KQq - 0 1")
        val swap = Skill.BODY_DOUBLE.moves(p).first { it.to == sq("h1") }
        val after = p.apply(swap)
        assertEquals(6, after[sq("h1")])
        assertEquals(4, after[sq("e1")])
        assertEquals(8, after.castling)
    }

    @Test fun aSkillCanEscapeMate() {
        val fen = "6k1/5ppp/8/8/8/8/8/R6K w - - 0 1"
        val plain = Match(Loadout.NONE, Loadout.NONE, Position.fromFen(fen)).apply { go("a1a8") }
        assertEquals(Outcome.WHITE_WINS, plain.outcome)
        val saved = Match(Loadout.NONE, with(Skill.ROYAL_AMBITION), Position.fromFen(fen)).apply { go("a1a8") }
        // Nothing blocks the back rank here because pawns may not return to it.
        assertEquals(Outcome.WHITE_WINS, saved.outcome)
        val rook = Match(Loadout.NONE, with(Skill.OPEN_GATE), Position.fromFen("6k1/5ppp/8/8/3r4/3p4/8/R6K w - - 0 1")).apply { go("a1a8") }
        assertNull(rook.outcome)
    }

    @Test fun movesSurviveEncoding() {
        for (k in MoveKind.entries) Move(63, 1, 5, k).let { assertEquals(it, Move.decode(it.encode())) }
    }

    @Test fun aiTakesMateAndFreePieces() {
        val mate = Match(Loadout.NONE, Loadout.NONE, Position.fromFen("6k1/5ppp/8/8/8/8/8/R6K w - - 0 1"))
        assertEquals(sq("a8"), Ai(AiLevel(3, 0)).choose(mate)!!.to)
        val free = Match(Loadout.NONE, Loadout.NONE, Position.fromFen("k7/8/8/3q4/8/2N5/8/K7 w - - 0 1"))
        assertEquals(sq("d5"), Ai(AiLevel(2, 30)).choose(free)!!.to)
    }

    @Test fun aiUsesASkillWhenItWinsMaterial() {
        val m = Match(with(Skill.BLADE_DANCE), Loadout.NONE, Position.fromFen("k7/p7/8/5r2/3Q4/8/8/K7 w - - 0 1"))
        // d4 to f5 is a knight leap.
        assertEquals(sq("f5"), Ai(AiLevel(1, 0)).choose(m)!!.to)
    }

    @Test fun strongAiBeatsWeakAi() {
        val m = Match(Loadout.NONE, Loadout.NONE)
        val strong = Ai(AiLevel(3, 5, 40_000), Random(1))
        val weak = Ai(AiLevel(1, 250), Random(2))
        while (m.outcome == null && m.history.size < 240) m.play((if (m.position.whiteToMove) strong else weak).choose(m)!!)
        assertEquals(Outcome.WHITE_WINS, m.outcome, m.reason)
    }
}
