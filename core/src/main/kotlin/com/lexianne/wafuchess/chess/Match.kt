package com.lexianne.wafuchess.chess

/** A waifu's skill as it stands in one match, after ascension discounts. */
data class EquippedSkill(val skill: Skill, val cost: Int)

/** One side's loadout: at most one skill per class, plus starting energy. */
data class Loadout(val skills: Map<PieceClass, EquippedSkill>, val startEnergy: Int = 0) {
    companion object {
        val NONE = Loadout(emptyMap())
    }
}

enum class Outcome { WHITE_WINS, BLACK_WINS, DRAW }

/** A running game: chess position, both energy bars, and the end-of-game rules. */
class Match(val white: Loadout, val black: Loadout, start: Position = Position.start()) {
    var position = start
        private set
    private val energy = intArrayOf(white.startEnergy, black.startEnergy)
    private val seen = HashMap<String, Int>().apply { put(start.key(), 1) }

    val history = ArrayList<Move>()
    var outcome: Outcome? = null
        private set
    var reason = ""
        private set

    fun energy(isWhite: Boolean) = energy[if (isWhite) 0 else 1]
    fun loadout(isWhite: Boolean) = if (isWhite) white else black

    /** Skills the side to move can pay for right now, with at least one legal use. */
    fun skillMoves(): Map<PieceClass, List<Move>> {
        val isWhite = position.whiteToMove
        return loadout(isWhite).skills.filterValues { it.cost <= energy(isWhite) }
            .mapValues { it.value.skill.moves(position) }.filterValues { it.isNotEmpty() }
    }

    fun isLegal(m: Move): Boolean {
        if (outcome != null) return false
        return if (m.isSkill) skillMoves().values.any { m in it } else m in position.legalMoves()
    }

    fun play(m: Move) {
        require(isLegal(m)) { "Illegal move $m" }
        val isWhite = position.whiteToMove
        val i = if (isWhite) 0 else 1
        if (m.isSkill) {
            energy[i] -= loadout(isWhite).skills.getValue(PieceClass.of(position[m.from])).cost
        } else {
            energy[i] = minOf(MAX_ENERGY, energy[i] + if (position.captures(m)) 2 else 1)
        }
        position = position.apply(m)
        history += m
        val times = (seen[position.key()] ?: 0) + 1
        seen[position.key()] = times
        settle(times)
    }

    fun resign(isWhite: Boolean) {
        if (outcome == null) end(if (isWhite) Outcome.BLACK_WINS else Outcome.WHITE_WINS, "Resignation")
    }

    private fun settle(times: Int) {
        // A skill that gets out of mate keeps the game going.
        if (position.legalMoves().isEmpty() && skillMoves().isEmpty()) {
            if (!position.inCheck()) end(Outcome.DRAW, "Stalemate")
            else end(if (position.whiteToMove) Outcome.BLACK_WINS else Outcome.WHITE_WINS, "Checkmate")
        } else if (position.insufficientMaterial()) end(Outcome.DRAW, "Not enough pieces to mate")
        else if (times >= 3) end(Outcome.DRAW, "Same position three times")
        else if (position.halfmoveClock >= 100) end(Outcome.DRAW, "Fifty quiet moves each")
    }

    private fun end(o: Outcome, why: String) {
        outcome = o
        reason = why
    }

    companion object {
        const val MAX_ENERGY = 10
    }
}
