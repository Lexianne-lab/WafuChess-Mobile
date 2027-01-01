package com.lexianne.wafuchess.chess

import kotlin.math.abs

/** The six chess classes a waifu can belong to. [id] is the absolute board code. */
enum class PieceClass(val id: Int, val value: Int) {
    PAWN(1, 100), KNIGHT(2, 320), BISHOP(3, 330), ROOK(4, 500), QUEEN(5, 900), KING(6, 0);

    val label = name.lowercase().replaceFirstChar { it.uppercase() }

    companion object {
        fun of(piece: Int) = entries[abs(piece) - 1]
    }
}

enum class MoveKind { NORMAL, DOUBLE, EN_PASSANT, CASTLE, SKILL, SWAP }

data class Move(val from: Int, val to: Int, val promo: Int = 0, val kind: MoveKind = MoveKind.NORMAL) {
    val isSkill get() = kind == MoveKind.SKILL || kind == MoveKind.SWAP

    fun encode() = from or (to shl 6) or (promo shl 12) or (kind.ordinal shl 16)

    companion object {
        fun decode(code: Int) =
            Move(code and 63, (code shr 6) and 63, (code shr 12) and 15, MoveKind.entries[(code shr 16) and 15])
    }
}

fun fileOf(sq: Int) = sq and 7
fun rankOf(sq: Int) = sq shr 3
fun square(file: Int, rank: Int) = rank * 8 + file
fun onBoard(file: Int, rank: Int) = file in 0..7 && rank in 0..7

/**
 * An immutable chess position. Squares run a1 = 0 to h8 = 63; white pieces are positive and
 * black pieces are negative [PieceClass.id] codes.
 */
class Position(
    private val board: ByteArray,
    val whiteToMove: Boolean,
    /** Bit 1: white short, 2: white long, 4: black short, 8: black long. */
    val castling: Int,
    /** Square a pawn just jumped over, or -1. */
    val enPassant: Int,
    val halfmoveClock: Int,
) {
    val side get() = if (whiteToMove) 1 else -1

    operator fun get(sq: Int): Int = board[sq].toInt()

    /** Plays [m] without checking it. */
    fun apply(m: Move): Position {
        val b = board.copyOf()
        val piece = b[m.from].toInt()
        val target = b[m.to].toInt()
        if (m.kind == MoveKind.SWAP) {
            b[m.from] = target.toByte()
            b[m.to] = piece.toByte()
        } else {
            b[m.from] = 0
            b[m.to] = (if (m.promo != 0) m.promo * side else piece).toByte()
        }
        when (m.kind) {
            MoveKind.EN_PASSANT -> b[m.to - 8 * side] = 0
            MoveKind.CASTLE -> {
                val short = m.to > m.from
                val rookFrom = if (short) m.from + 3 else m.from - 4
                b[(m.from + m.to) / 2] = b[rookFrom]
                b[rookFrom] = 0
            }
            else -> {}
        }
        var ep = -1
        if (m.kind == MoveKind.DOUBLE) {
            // Recorded only when an enemy pawn could use it, so that repetitions compare equal.
            val f = fileOf(m.to)
            if ((f > 0 && b[m.to - 1].toInt() == -side) || (f < 7 && b[m.to + 1].toInt() == -side)) {
                ep = (m.from + m.to) / 2
            }
        }
        val capture = m.kind == MoveKind.EN_PASSANT || (target != 0 && m.kind != MoveKind.SWAP)
        val reset = capture || abs(piece) == PieceClass.PAWN.id
        return Position(
            b, !whiteToMove, castling and castleMask(m.from) and castleMask(m.to), ep,
            if (reset) 0 else halfmoveClock + 1,
        )
    }

    fun captures(m: Move) = m.kind == MoveKind.EN_PASSANT || (m.kind != MoveKind.SWAP && this[m.to] != 0)

    fun kingSquare(white: Boolean): Int {
        val king = (if (white) 6 else -6).toByte()
        return board.indexOf(king)
    }

    fun inCheck(white: Boolean = whiteToMove) = attacked(kingSquare(white), byWhite = !white)

    fun attacked(sq: Int, byWhite: Boolean): Boolean {
        val s = if (byWhite) 1 else -1
        val f = fileOf(sq)
        val r = rankOf(sq)
        for (df in intArrayOf(-1, 1)) {
            if (onBoard(f + df, r - s) && this[square(f + df, r - s)] == s) return true
        }
        for (d in KNIGHT) if (onBoard(f + d[0], r + d[1]) && this[square(f + d[0], r + d[1])] == 2 * s) return true
        for ((i, d) in ROYAL.withIndex()) {
            var nf = f + d[0]
            var nr = r + d[1]
            var first = true
            while (onBoard(nf, nr)) {
                val p = this[square(nf, nr)] * s
                if (p != 0) {
                    if (p == 5 || p == (if (i < 4) 4 else 3) || (first && p == 6)) return true
                    break
                }
                first = false
                nf += d[0]
                nr += d[1]
            }
        }
        return false
    }

    /** Whether the side to move may play [m] without capturing a king or exposing its own. */
    fun isSafe(m: Move): Boolean {
        if (m.kind != MoveKind.SWAP && abs(this[m.to]) == 6) return false
        return !apply(m).inCheck(whiteToMove)
    }

    fun legalMoves(): List<Move> = pseudoMoves(capturesOnly = false).filter(::isSafe)

    fun pseudoMoves(capturesOnly: Boolean): List<Move> {
        val out = ArrayList<Move>(48)
        for (sq in 0..63) {
            val p = this[sq] * side
            if (p <= 0) continue
            when (p) {
                1 -> pawnMoves(sq, capturesOnly, out)
                2 -> steps(sq, KNIGHT, capturesOnly, out)
                3 -> slides(sq, 4, 8, capturesOnly, out)
                4 -> slides(sq, 0, 4, capturesOnly, out)
                5 -> slides(sq, 0, 8, capturesOnly, out)
                6 -> {
                    steps(sq, ROYAL, capturesOnly, out)
                    if (!capturesOnly) castles(sq, out)
                }
            }
        }
        return out
    }

    private fun pawnMoves(sq: Int, capturesOnly: Boolean, out: MutableList<Move>) {
        val f = fileOf(sq)
        val r = rankOf(sq)
        val lastRank = if (whiteToMove) 7 else 0
        fun add(to: Int, kind: MoveKind = MoveKind.NORMAL) {
            if (rankOf(to) == lastRank) for (promo in 5 downTo 2) out += Move(sq, to, promo)
            else out += Move(sq, to, 0, kind)
        }
        val nr = r + side
        if (nr !in 0..7) return
        val ahead = square(f, nr)
        if (this[ahead] == 0 && (!capturesOnly || nr == lastRank)) {
            add(ahead)
            if (r == (if (whiteToMove) 1 else 6) && this[ahead + 8 * side] == 0) add(ahead + 8 * side, MoveKind.DOUBLE)
        }
        for (df in intArrayOf(-1, 1)) {
            if (!onBoard(f + df, nr)) continue
            val to = square(f + df, nr)
            if (this[to] * side < 0) add(to) else if (to == enPassant) add(to, MoveKind.EN_PASSANT)
        }
    }

    private fun steps(sq: Int, deltas: Array<IntArray>, capturesOnly: Boolean, out: MutableList<Move>) {
        for (d in deltas) {
            val f = fileOf(sq) + d[0]
            val r = rankOf(sq) + d[1]
            if (!onBoard(f, r)) continue
            val t = this[square(f, r)] * side
            if (t < 0 || (t == 0 && !capturesOnly)) out += Move(sq, square(f, r))
        }
    }

    private fun slides(sq: Int, first: Int, end: Int, capturesOnly: Boolean, out: MutableList<Move>) {
        for (i in first until end) {
            var f = fileOf(sq) + ROYAL[i][0]
            var r = rankOf(sq) + ROYAL[i][1]
            while (onBoard(f, r)) {
                val t = this[square(f, r)] * side
                if (t < 0 || (t == 0 && !capturesOnly)) out += Move(sq, square(f, r))
                if (t != 0) break
                f += ROYAL[i][0]
                r += ROYAL[i][1]
            }
        }
    }

    private fun castles(sq: Int, out: MutableList<Move>) {
        val rights = if (whiteToMove) castling else castling shr 2
        if (rights and 3 == 0 || attacked(sq, !whiteToMove)) return
        if (rights and 1 != 0 && this[sq + 1] == 0 && this[sq + 2] == 0 && !attacked(sq + 1, !whiteToMove)) {
            out += Move(sq, sq + 2, 0, MoveKind.CASTLE)
        }
        if (rights and 2 != 0 && this[sq - 1] == 0 && this[sq - 2] == 0 && this[sq - 3] == 0 &&
            !attacked(sq - 1, !whiteToMove)
        ) {
            out += Move(sq, sq - 2, 0, MoveKind.CASTLE)
        }
    }

    /** Two positions with the same key count as a repetition. */
    fun key() = String(board, Charsets.ISO_8859_1) + "$whiteToMove$castling,$enPassant"

    /** Neither side has enough pieces left to ever give mate. */
    fun insufficientMaterial(): Boolean {
        var minors = 0
        for (b in board) when (abs(b.toInt())) {
            1, 4, 5 -> return false
            2, 3 -> minors++
        }
        return minors <= 1
    }

    companion object {
        val KNIGHT = arrayOf(
            intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
            intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2),
        )

        /** Four straight directions, then four diagonal ones. */
        val ROYAL = arrayOf(
            intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
            intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1),
        )

        private fun castleMask(sq: Int) = when (sq) {
            0 -> 2.inv()
            4 -> 3.inv()
            7 -> 1.inv()
            56 -> 8.inv()
            60 -> 12.inv()
            63 -> 4.inv()
            else -> -1
        }

        fun start() = fromFen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")

        fun fromFen(fen: String): Position {
            val parts = fen.trim().split(" ")
            val b = ByteArray(64)
            parts[0].split("/").forEachIndexed { i, row ->
                var f = 0
                for (c in row) {
                    if (c.isDigit()) f += c.digitToInt()
                    else {
                        val id = "pnbrqk".indexOf(c.lowercaseChar()) + 1
                        b[square(f++, 7 - i)] = (if (c.isUpperCase()) id else -id).toByte()
                    }
                }
            }
            val rights = parts.getOrElse(2) { "-" }.sumOf { c -> "KQkq".indexOf(c).let { if (it < 0) 0 else 1 shl it } }
            val ep = parts.getOrElse(3) { "-" }.let { if (it == "-") -1 else square(it[0] - 'a', it[1] - '1') }
            return Position(b, parts[1] == "w", rights, ep, parts.getOrNull(4)?.toIntOrNull() ?: 0)
        }
    }
}

