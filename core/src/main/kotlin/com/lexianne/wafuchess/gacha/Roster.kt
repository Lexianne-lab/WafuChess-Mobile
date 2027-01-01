package com.lexianne.wafuchess.gacha

import com.lexianne.wafuchess.chess.PieceClass
import com.lexianne.wafuchess.chess.PieceClass.*
import com.lexianne.wafuchess.chess.Skill

enum class Hair { TWIN_TAILS, LONG, BOB, PONYTAIL, BUNS, DRILLS }

/** Colours and hair that make each chibi recognisable. All colours are ARGB. */
data class Look(val hair: Hair, val hairColor: Int, val eyes: Int, val dress: Int, val trim: Int)

/** One collectible character. Her class decides which chess piece she fights as. */
data class Waifu(
    val id: String,
    val name: String,
    val epithet: String,
    val stars: Int,
    val skill: Skill,
    val look: Look,
    val quote: String,
) {
    val piece: PieceClass get() = skill.piece
}

private fun c(rgb: Int) = rgb or (0xFF shl 24)
private fun look(hair: Hair, color: Int, eyes: Int, dress: Int, trim: Int) = Look(hair, c(color), c(eyes), c(dress), c(trim))

object Roster {
    val all = listOf(
        Waifu("poppy", "Poppy", "Cadet of the Front Line", 3, Skill.FORCED_MARCH,
            look(Hair.BOB, 0xE8895A, 0x4F9A5B, 0x5B8BD9, 0xF4E3B2), "One step at a time. Okay, maybe two!"),
        Waifu("mira", "Mira", "Stable Girl", 3, Skill.LONG_JUMP,
            look(Hair.PONYTAIL, 0x9B6A45, 0x7A4B2A, 0x6FAE7A, 0xF2D39B), "My pony says you look trustworthy."),
        Waifu("clemence", "Clemence", "Chapel Novice", 3, Skill.SIDE_PRAYER,
            look(Hair.LONG, 0xD9C38A, 0x5B7FC7, 0xF3F0E6, 0x8FA8D8), "I lit a candle for every square."),
        Waifu("brynn", "Brynn", "Gate Warden", 3, Skill.SWIVEL,
            look(Hair.BUNS, 0x7D8BA1, 0x3E5C8A, 0x9A8F84, 0xD96C4F), "Nobody gets past. Except you."),
        Waifu("odette", "Odette", "Court Dancer", 3, Skill.WALTZ,
            look(Hair.TWIN_TAILS, 0xF2A7C3, 0xB04A7A, 0xF7D6E6, 0xC85C92), "Follow my lead, and mind the pawns."),
        Waifu("regina", "Regina", "Heir in Training", 3, Skill.DASH,
            look(Hair.DRILLS, 0xF2CF63, 0x3F7D6B, 0xB23A48, 0xF6E7C1), "A ruler never runs. She relocates quickly."),

        Waifu("tansy", "Tansy", "Shieldbearer", 4, Skill.SHIELD_BASH,
            look(Hair.TWIN_TAILS, 0x6BBF8A, 0xD98A2B, 0x3F7F6A, 0xF6D86B), "Shield first, apologies later!"),
        Waifu("sable", "Sable", "Night Lancer", 4, Skill.PARADE_STEP,
            look(Hair.LONG, 0x3B3550, 0xC94F6D, 0x5A4A86, 0xC9B6F2), "I move in shapes you forgot to check."),
        Waifu("lyra", "Lyra", "Choir of Echoes", 4, Skill.GHOST_HYMN,
            look(Hair.BUNS, 0xA9C9F5, 0x6A5BD0, 0xE9EEFB, 0x7C8FE0), "Walls are only very slow music."),
        Waifu("petra", "Petra", "Siege Engineer", 4, Skill.OPEN_GATE,
            look(Hair.BOB, 0xC65A3B, 0x4A7A8C, 0x6B5B4B, 0xF0B24A), "I built that gate. I also have the key."),
        Waifu("scarlet", "Scarlet", "Duelist Queen", 4, Skill.BLADE_DANCE,
            look(Hair.PONYTAIL, 0xD1374A, 0xE0A030, 0x2E2A3E, 0xE85C6B), "First blood is such a rude phrase. Mine, though."),
        Waifu("isolde", "Isolde", "The Clever Crown", 4, Skill.BODY_DOUBLE,
            look(Hair.LONG, 0xEDE3F7, 0x8A5BC7, 0x4B6CB7, 0xF2D27A), "Which of us is the king? Exactly."),

        Waifu("aurelia", "Aurelia", "Dawn Vanguard", 5, Skill.ROYAL_AMBITION,
            look(Hair.DRILLS, 0xFFC94D, 0xE2642F, 0xFFF3DA, 0xE89A2E), "Every queen was once told to stay in line."),
        Waifu("freyja", "Freyja", "Storm Valkyrie", 5, Skill.TWIN_GALLOP,
            look(Hair.TWIN_TAILS, 0x8FE3F0, 0x2D7FD1, 0x2F4F8F, 0xBFF3FF), "Thunder is just my horse arriving twice."),
        Waifu("seraphine", "Seraphine", "Saint of the Long Diagonal", 5, Skill.DIVINE_CROSS,
            look(Hair.LONG, 0xFFF2D0, 0xD9A520, 0xFFFFFF, 0xF2C14E), "Every path is holy if you walk it straight."),
        Waifu("valka", "Valka", "Living Fortress", 5, Skill.SIEGE_BREAKER,
            look(Hair.PONYTAIL, 0xB7BED1, 0xD14B3A, 0x3A4152, 0xFF8A4C), "I do not go around."),
        Waifu("selene", "Selene", "Empress of the Moon", 5, Skill.STARFALL,
            look(Hair.DRILLS, 0xB59BEF, 0xF0C4FF, 0x2B2558, 0xE9D5FF), "The night sky is my board. Do keep up."),
        Waifu("tsukiko", "Tsukiko", "Eternal Sovereign", 5, Skill.ROYAL_DECREE,
            look(Hair.BUNS, 0x2D2A3D, 0xE04F6E, 0xA3283F, 0xF8D477), "Kneel, or trade places with me. Your choice."),
    )

    private val byId = all.associateBy { it.id }
    operator fun get(id: String): Waifu? = byId[id]
    fun of(stars: Int) = all.filter { it.stars == stars }

    /** The free three-star team every new player starts with. */
    val starters = of(3)
}
