package com.lexianne.wafuchess.chess

import com.lexianne.wafuchess.chess.PieceClass.*
import kotlin.math.abs

/**
 * A waifu's ultimate. Using one costs energy and takes the whole turn: one piece of the waifu's
 * class makes a move that normal chess does not allow. A skill can never take a king or leave
 * your own king in check.
 */
enum class Skill(val piece: PieceClass, val cost: Int, val title: String, val text: String) {
    FORCED_MARCH(PAWN, 4, "Forced March", "A pawn marches two squares forward from anywhere, if the path is clear."),
    SHIELD_BASH(PAWN, 6, "Shield Bash", "A pawn captures the enemy standing directly in front of it."),
    ROYAL_AMBITION(PAWN, 8, "Royal Ambition", "A pawn moves or captures one square in any direction, like a king."),

    LONG_JUMP(KNIGHT, 4, "Long Jump", "A knight leaps three squares and one sideways to an empty square."),
    PARADE_STEP(KNIGHT, 6, "Parade Step", "A knight moves or captures one square in any direction."),
    TWIN_GALLOP(KNIGHT, 8, "Twin Gallop", "A knight makes two leaps in one turn and may capture on the second."),

    SIDE_PRAYER(BISHOP, 4, "Side Prayer", "A bishop shifts one square straight to an empty square, changing colour."),
    GHOST_HYMN(BISHOP, 6, "Ghost Hymn", "A bishop passes through one of your own pieces on a diagonal."),
    DIVINE_CROSS(BISHOP, 8, "Divine Cross", "A bishop moves or captures in straight lines, like a rook."),

    SWIVEL(ROOK, 4, "Swivel", "A rook shifts one square diagonally to an empty square."),
    OPEN_GATE(ROOK, 6, "Open Gate", "A rook passes through one of your own pieces in a straight line."),
    SIEGE_BREAKER(ROOK, 8, "Siege Breaker", "A rook vaults over any one piece, friend or foe, and may capture beyond it."),

    WALTZ(QUEEN, 4, "Waltz", "The queen leaps like a knight to an empty square."),
    BLADE_DANCE(QUEEN, 6, "Blade Dance", "The queen leaps like a knight and may capture."),
    STARFALL(QUEEN, 8, "Starfall", "The queen vaults over any one piece in any direction and may capture beyond it."),

    DASH(KING, 4, "Dash", "The king dashes two squares in a line through an empty square."),
    BODY_DOUBLE(KING, 6, "Body Double", "The king swaps places with one of your rooks."),
    ROYAL_DECREE(KING, 8, "Royal Decree", "The king swaps places with any of your knights, bishops, rooks or queens.");

    /** Every legal use of this skill for the side to move, leaving out what normal chess allows. */
    fun moves(pos: Position): List<Move> {
        val out = LinkedHashSet<Move>()
        for (sq in 0..63) if (pos[sq] == piece.id * pos.side) collect(pos, sq, out)
        if (out.isEmpty()) return emptyList()
        val normal = pos.legalMoves().mapTo(HashSet()) { it.from * 64 + it.to }
        return out.filter { (it.kind == MoveKind.SWAP || it.from * 64 + it.to !in normal) && pos.isSafe(it) }
    }

    private fun collect(pos: Position, sq: Int, out: MutableSet<Move>) {
        val s = pos.side
        val f = fileOf(sq)
        val r = rankOf(sq)

        fun step(df: Int, dr: Int, capture: Boolean = true, quiet: Boolean = true) {
            if (!onBoard(f + df, r + dr)) return
            val to = square(f + df, r + dr)
            val target = pos[to] * s
            if (target > 0 || (target < 0 && !capture) || (target == 0 && !quiet)) return
            if (piece == PAWN) {
                val last = if (s > 0) 7 else 0
                if (rankOf(to) == 7 - last) return // pawns never stand on their own back rank
                out += Move(sq, to, if (rankOf(to) == last) QUEEN.id else 0, MoveKind.SKILL)
            } else {
                out += Move(sq, to, 0, MoveKind.SKILL)
            }
        }

        /** Slides that must pass over exactly one blocking piece. */
        fun vault(first: Int, end: Int, overEnemies: Boolean) {
            for (i in first until end) {
                val (df, dr) = Position.ROYAL[i]
                var passed = false
                var n = 1
                while (onBoard(f + df * n, r + dr * n)) {
                    val t = pos[square(f + df * n, r + dr * n)] * s
                    if (passed) step(df * n, dr * n)
                    if (t != 0) {
                        if (passed || (t < 0 && !overEnemies)) break
                        passed = true
                    }
                    n++
                }
            }
        }

        fun swap(ids: IntRange) {
            for (to in 0..63) if (pos[to] * s in ids) out += Move(sq, to, 0, MoveKind.SWAP)
        }

        when (this) {
            FORCED_MARCH -> if (onBoard(f, r + 2 * s) && pos[square(f, r + s)] == 0) step(0, 2 * s, capture = false)
            SHIELD_BASH -> step(0, s, quiet = false)
            ROYAL_AMBITION, PARADE_STEP -> Position.ROYAL.forEach { (df, dr) -> step(df, dr) }
            LONG_JUMP -> for (df in -3..3) for (dr in -3..3) {
                if (abs(df) + abs(dr) == 4 && (abs(df) == 3 || abs(dr) == 3)) step(df, dr, capture = false)
            }
            TWIN_GALLOP -> for ((af, ar) in Position.KNIGHT) {
                if (!onBoard(f + af, r + ar) || pos[square(f + af, r + ar)] != 0) continue
                for ((bf, br) in Position.KNIGHT) if (af + bf != 0 || ar + br != 0) step(af + bf, ar + br)
            }
            SIDE_PRAYER -> for (i in 0 until 4) step(Position.ROYAL[i][0], Position.ROYAL[i][1], capture = false)
            SWIVEL -> for (i in 4 until 8) step(Position.ROYAL[i][0], Position.ROYAL[i][1], capture = false)
            GHOST_HYMN -> vault(4, 8, overEnemies = false)
            OPEN_GATE -> vault(0, 4, overEnemies = false)
            SIEGE_BREAKER -> vault(0, 4, overEnemies = true)
            STARFALL -> vault(0, 8, overEnemies = true)
            DIVINE_CROSS -> for (i in 0 until 4) {
                val (df, dr) = Position.ROYAL[i]
                var n = 1
                while (onBoard(f + df * n, r + dr * n)) {
                    step(df * n, dr * n)
                    if (pos[square(f + df * n, r + dr * n)] != 0) break
                    n++
                }
            }
            WALTZ -> Position.KNIGHT.forEach { (df, dr) -> step(df, dr, capture = false) }
            BLADE_DANCE -> Position.KNIGHT.forEach { (df, dr) -> step(df, dr) }
            DASH -> Position.ROYAL.forEach { (df, dr) ->
                if (onBoard(f + df, r + dr) && pos[square(f + df, r + dr)] == 0) step(2 * df, 2 * dr, capture = false)
            }
            BODY_DOUBLE -> swap(4..4)
            ROYAL_DECREE -> swap(2..5)
        }
    }
}
