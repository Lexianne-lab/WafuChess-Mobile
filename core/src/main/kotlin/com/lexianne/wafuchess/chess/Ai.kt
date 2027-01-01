package com.lexianne.wafuchess.chess

import kotlin.math.abs
import kotlin.random.Random

/** How strongly the opponent plays. [noise] is random centipawn error added to each choice. */
data class AiLevel(val depth: Int, val noise: Int, val nodeLimit: Int = 150_000)

/** Alpha-beta search. Skills are considered for the move being chosen, not deeper in the tree. */
class Ai(private val level: AiLevel, private val random: Random = Random.Default) {
    private var nodes = 0

    private class OutOfNodes : Exception() {
        override fun fillInStackTrace(): Throwable = this
    }

    fun choose(match: Match): Move? {
        val pos = match.position
        val skills = match.skillMoves().values.flatten()
        val moves = (pos.legalMoves() + skills).sortedByDescending { order(pos, it) }
        if (moves.isEmpty()) return null
        nodes = 0
        var ranked = moves
        var best = moves.first()
        for (depth in 1..level.depth) {
            try {
                val scores = HashMap<Move, Int>()
                var alpha = -INF
                for (m in ranked) {
                    // The wider window keeps near-best scores exact enough for noise to choose among them.
                    val raw = -search(pos.apply(m), depth - 1, -INF, -(alpha - level.noise), 1)
                    val score = raw - (if (m.isSkill) SKILL_PENALTY else 0)
                    scores[m] = score
                    alpha = maxOf(alpha, score)
                }
                ranked = ranked.sortedByDescending { scores[it] }
                best = if (alpha > MATE - 100 || level.noise == 0) ranked.first()
                else ranked.maxBy { scores.getValue(it) + random.nextInt(level.noise + 1) }
            } catch (_: OutOfNodes) {
                break
            }
        }
        return best
    }

    private fun search(pos: Position, depth: Int, alphaIn: Int, beta: Int, ply: Int): Int {
        if (++nodes > level.nodeLimit) throw OutOfNodes()
        if (pos.halfmoveClock >= 100 || pos.insufficientMaterial()) return 0
        if (depth <= 0) return quiesce(pos, alphaIn, beta)
        var alpha = alphaIn
        var any = false
        for (m in pos.pseudoMoves(false).sortedByDescending { order(pos, it) }) {
            val next = pos.apply(m)
            if (next.inCheck(pos.whiteToMove)) continue
            any = true
            val score = -search(next, depth - 1, -beta, -alpha, ply + 1)
            if (score >= beta) return score
            if (score > alpha) alpha = score
        }
        if (!any) return if (pos.inCheck()) -MATE + ply else 0
        return alpha
    }

    private fun quiesce(pos: Position, alphaIn: Int, beta: Int): Int {
        if (++nodes > level.nodeLimit) throw OutOfNodes()
        val stand = evaluate(pos)
        if (stand >= beta) return stand
        var alpha = maxOf(alphaIn, stand)
        for (m in pos.pseudoMoves(true).sortedByDescending { order(pos, it) }) {
            val next = pos.apply(m)
            if (next.inCheck(pos.whiteToMove)) continue
            val score = -quiesce(next, -beta, -alpha)
            if (score >= beta) return score
            if (score > alpha) alpha = score
        }
        return alpha
    }

    private fun order(pos: Position, m: Move): Int {
        val target = if (m.kind == MoveKind.SWAP) 0 else abs(pos[m.to])
        val capture = if (target == 0) 0 else 10_000 + VALUES[target] * 10 - VALUES[abs(pos[m.from])]
        return capture + m.promo * 1000
    }

    companion object {
        private const val INF = 1_000_000
        private const val MATE = 100_000
        private const val SKILL_PENALTY = 60
        private val VALUES = intArrayOf(0) + PieceClass.entries.map { it.value }

        /** Centipawns from the point of view of the side to move. */
        fun evaluate(pos: Position): Int {
            var total = 0
            var heavy = 0
            for (sq in 0..63) if (abs(pos[sq]) in 2..5) heavy += VALUES[abs(pos[sq])]
            val endgame = heavy < 2600
            for (sq in 0..63) {
                val p = pos[sq]
                if (p == 0) continue
                val white = p > 0
                val rank = if (white) rankOf(sq) else 7 - rankOf(sq)
                val file = fileOf(sq)
                // 0 on the rim to 6 on the four centre squares
                val centre = minOf(file, 7 - file) + minOf(rank, 7 - rank)
                val placed = when (abs(p)) {
                    1 -> rank * (if (endgame) 14 else 5) + (if (file in 3..4 && rank in 3..4) 20 else 0)
                    2 -> centre * 9 - 30
                    3 -> centre * 5 - (if (rank == 0) 15 else 0)
                    4 -> (if (rank == 6) 20 else 0) + (if (file in 3..4) 5 else 0)
                    5 -> centre * 2
                    else -> if (endgame) centre * 10 else -rank * 25 + (if (file == 6 || file == 2) 25 else 0) - centre * 4
                }
                val v = VALUES[abs(p)] + placed
                total += if (white) v else -v
            }
            return if (pos.whiteToMove) total else -total
        }
    }
}
