package com.lexianne.wafuchess.gacha

import com.lexianne.wafuchess.chess.*

/** One opponent. [team] lists the waifus whose skills she may use. */
data class Stage(
    val number: Int,
    val title: String,
    val boss: Waifu,
    val level: AiLevel,
    val team: List<Waifu>,
    val startEnergy: Int,
    val firstClear: Int,
)

object Campaign {
    const val WIN_GEMS = 80
    const val DRAW_GEMS = 30

    private fun team(vararg ids: String) = ids.map { Roster[it]!! }

    val stages = listOf(
        stage(1, "Training Yard", "poppy", AiLevel(1, 260), emptyList(), 0, 320),
        stage(2, "Hay and Hooves", "mira", AiLevel(1, 160), team("mira"), 0, 320),
        stage(3, "Candlelit Chapel", "clemence", AiLevel(1, 80), team("clemence", "poppy"), 0, 320),
        stage(4, "The Old Gate", "petra", AiLevel(2, 120), team("petra", "mira"), 0, 480),
        stage(5, "Shield Wall", "tansy", AiLevel(2, 80), team("tansy", "sable", "clemence"), 1, 480),
        stage(6, "Midnight Joust", "sable", AiLevel(2, 40), team("tansy", "sable", "lyra", "petra"), 1, 480),
        stage(7, "Crimson Duel", "scarlet", AiLevel(3, 60), team("scarlet", "sable", "lyra", "isolde"), 2, 800),
        stage(8, "Fortress Valka", "valka", AiLevel(3, 30), team("valka", "scarlet", "tansy", "sable", "lyra"), 2, 800),
        stage(9, "Eye of the Storm", "freyja", AiLevel(3, 15), team("freyja", "valka", "scarlet", "aurelia", "isolde"), 3, 1120),
        stage(10, "Moon Palace", "selene", AiLevel(4, 5), team("selene", "freyja", "seraphine", "valka", "aurelia", "tsukiko"), 4, 1600),
    )

    private fun stage(n: Int, title: String, boss: String, level: AiLevel, team: List<Waifu>, energy: Int, gems: Int) =
        Stage(n, title, Roster[boss]!!, level, team, energy, gems)

    fun loadout(stage: Stage) =
        Loadout(stage.team.associate { it.piece to EquippedSkill(it.skill, it.skill.cost) }, stage.startEnergy)
}
