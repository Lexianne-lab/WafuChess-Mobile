package com.lexianne.wafuchess.gacha

import com.lexianne.wafuchess.chess.*
import kotlin.random.Random

/** A match in progress, stored as its moves so that it can be replayed after a restart. */
data class SavedMatch(val stage: Int, val loadout: Loadout, val moves: List<Int>)

data class PullResult(val waifu: Waifu, val isNew: Boolean, val ascension: Int, val refund: Int, val wonFiftyFifty: Boolean?)

/** Everything the player owns. Call [encode] after each change and store the text. */
class Player {
    var gems = 1600
        private set

    /** Waifu id to ascension level. A first copy is level 0 and each duplicate adds one. */
    val owned = LinkedHashMap<String, Int>()
    val team = HashMap<PieceClass, String>()
    val pity = HashMap<BannerType, Pity>()
    val cleared = HashSet<Int>()

    /** Most recent first, as banner type and waifu id. */
    val wishLog = ArrayList<Pair<BannerType, String>>()
    var lastDaily = -1L
        private set
    var saved: SavedMatch? = null

    init {
        for (w in Roster.starters) {
            owned[w.id] = 0
            team[w.piece] = w.id
        }
    }

    fun pityOf(type: BannerType) = pity[type] ?: Pity()
    fun teamWaifu(piece: PieceClass): Waifu = Roster[team.getValue(piece)]!!
    fun owns(w: Waifu) = w.id in owned
    fun canAfford(wishes: Int) = gems >= wishes * Gacha.WISH_COST
    fun isUnlocked(stage: Stage) = stage.number == 1 || (stage.number - 1) in cleared

    fun setTeam(w: Waifu) {
        if (owns(w)) team[w.piece] = w.id
    }

    fun wish(banner: Banner, count: Int, random: Random): List<PullResult> {
        if (!canAfford(count)) return emptyList()
        gems -= count * Gacha.WISH_COST
        return List(count) {
            val (pull, next) = Gacha.pull(banner, pityOf(banner.type), random)
            pity[banner.type] = next
            val w = pull.waifu
            wishLog.add(0, banner.type to w.id)
            if (wishLog.size > LOG_SIZE) wishLog.removeAt(wishLog.lastIndex)
            val before = owned[w.id]
            val refund = if (before == MAX_ASCENSION) refundFor(w.stars) else 0
            gems += refund
            val level = if (before == null) 0 else minOf(MAX_ASCENSION, before + 1)
            owned[w.id] = level
            PullResult(w, before == null, level, refund, pull.wonFiftyFifty)
        }
    }

    fun canClaimDaily(epochDay: Long) = epochDay > lastDaily

    fun claimDaily(epochDay: Long): Boolean {
        if (!canClaimDaily(epochDay)) return false
        lastDaily = epochDay
        gems += DAILY_GEMS
        return true
    }

    /** Ascension 1, 3 and 5 add starting energy; 2, 4 and 6 make the skill cheaper. */
    fun loadout(): Loadout {
        var energy = 0
        val skills = PieceClass.entries.associateWith { piece ->
            val w = teamWaifu(piece)
            val level = owned[w.id] ?: 0
            energy += (level + 1) / 2
            EquippedSkill(w.skill, costAt(w, level))
        }
        return Loadout(skills, minOf(MAX_START_ENERGY, energy))
    }

    /** Ends the saved match and pays its reward. Returns the gems won. */
    fun finishMatch(stage: Stage, outcome: Outcome): Int {
        if (saved == null) return 0
        saved = null
        val won = when (outcome) {
            Outcome.WHITE_WINS -> if (cleared.add(stage.number)) stage.firstClear else Campaign.WIN_GEMS
            Outcome.DRAW -> Campaign.DRAW_GEMS
            Outcome.BLACK_WINS -> 0
        }
        gems += won
        return won
    }

    fun encode(): String = buildString {
        appendLine("v=1")
        appendLine("gems=$gems")
        appendLine("owned=" + owned.entries.joinToString(",") { "${it.key}:${it.value}" })
        appendLine("team=" + team.values.joinToString(","))
        for ((t, p) in pity) appendLine("pity.$t=${p.since5},${p.since4},${p.guaranteed5},${p.guaranteed4}")
        appendLine("cleared=" + cleared.joinToString(","))
        appendLine("log=" + wishLog.joinToString(",") { "${it.first.ordinal}:${it.second}" })
        appendLine("daily=$lastDaily")
        saved?.let { s ->
            appendLine("match.stage=${s.stage}")
            appendLine("match.energy=${s.loadout.startEnergy}")
            appendLine("match.skills=" + s.loadout.skills.values.joinToString(",") { "${it.skill}:${it.cost}" })
            appendLine("match.moves=" + s.moves.joinToString(","))
        }
    }

    companion object {
        const val MAX_ASCENSION = 6
        const val MAX_START_ENERGY = 6
        const val DAILY_GEMS = 320
        private const val LOG_SIZE = 100

        fun refundFor(stars: Int) = when (stars) {
            5 -> 800
            4 -> 80
            else -> 16
        }

        fun costAt(w: Waifu, ascension: Int) = w.skill.cost - ascension / 2

        /** Reads a save. Anything unreadable falls back to its starting value. */
        fun decode(text: String?): Player {
            val p = Player()
            if (text == null) return p
            val map = text.lines().filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') }
            fun items(key: String) = map[key].orEmpty().split(",").filter { it.isNotEmpty() }
            map["gems"]?.toIntOrNull()?.let { p.gems = maxOf(0, it) }
            map["daily"]?.toLongOrNull()?.let { p.lastDaily = it }
            for (e in items("owned")) {
                val w = Roster[e.substringBefore(':')] ?: continue
                p.owned[w.id] = (e.substringAfter(':').toIntOrNull() ?: 0).coerceIn(0, MAX_ASCENSION)
            }
            for (id in items("team")) Roster[id]?.let { p.setTeam(it) }
            for (t in BannerType.entries) {
                val v = items("pity.$t")
                if (v.size == 4) p.pity[t] = Pity(v[0].toIntOrNull() ?: 0, v[1].toIntOrNull() ?: 0, v[2] == "true", v[3] == "true")
            }
            items("cleared").mapNotNullTo(p.cleared) { it.toIntOrNull() }
            for (e in items("log")) {
                val type = BannerType.entries.getOrNull(e.substringBefore(':').toIntOrNull() ?: -1) ?: continue
                Roster[e.substringAfter(':')]?.let { p.wishLog += type to it.id }
            }
            map["match.stage"]?.toIntOrNull()?.takeIf { n -> Campaign.stages.any { it.number == n } }?.let { stage ->
                val skills = items("match.skills").mapNotNull { e ->
                    val skill = Skill.entries.find { it.name == e.substringBefore(':') } ?: return@mapNotNull null
                    skill.piece to EquippedSkill(skill, e.substringAfter(':').toIntOrNull() ?: skill.cost)
                }.toMap()
                val energy = map["match.energy"]?.toIntOrNull() ?: 0
                p.saved = SavedMatch(stage, Loadout(skills, energy), items("match.moves").mapNotNull { it.toIntOrNull() })
            }
            return p
        }
    }
}

/** Rebuilds the match, or returns null if the save no longer makes sense. */
fun SavedMatch.restore(): Match? = try {
    Match(loadout, Campaign.loadout(Campaign.stages.first { it.number == stage })).also { m ->
        moves.forEach { m.play(Move.decode(it)) }
    }
} catch (_: RuntimeException) {
    null
}
