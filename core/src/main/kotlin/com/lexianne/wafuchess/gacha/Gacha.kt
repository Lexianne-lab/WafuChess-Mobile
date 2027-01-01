package com.lexianne.wafuchess.gacha

import kotlin.random.Random

enum class BannerType { LIMITED, STANDARD }

/** [featured5] and [featured4] are empty on the standard banner. */
data class Banner(
    val type: BannerType,
    val title: String,
    val featured5: Waifu?,
    val featured4: List<Waifu>,
)

/** Pity carries over between limited banners, and is kept apart from the standard banner. */
data class Pity(
    /** Wishes since the last five-star. */
    val since5: Int = 0,
    /** Wishes since the last four-star. */
    val since4: Int = 0,
    val guaranteed5: Boolean = false,
    val guaranteed4: Boolean = false,
)

data class Pull(val waifu: Waifu, val wonFiftyFifty: Boolean? = null)

object Gacha {
    const val WISH_COST = 160
    const val HARD_PITY_5 = 90
    const val HARD_PITY_4 = 10
    const val SOFT_PITY_5 = 74
    private const val BASE_5 = 0.006
    private const val BASE_4 = 0.051

    private const val WEEK_DAYS = 7L

    /** Characters that only appear while featured. */
    val limited5 = listOf("selene", "freyja", "tsukiko").map { Roster[it]!! }
    val standard5 = Roster.of(5) - limited5.toSet()

    val standardBanner = Banner(BannerType.STANDARD, "Eternal Opening", null, emptyList())

    /** The limited banner changes every seven days and repeats after three. */
    fun limitedBanner(epochDay: Long): Banner {
        val i = Math.floorMod(epochDay / WEEK_DAYS, limited5.size.toLong()).toInt()
        val fours = Roster.of(4)
        val title = listOf("Moonlit Gambit", "Stormrider's Fork", "Sovereign's Endgame")[i]
        return Banner(BannerType.LIMITED, title, limited5[i], List(3) { fours[(i * 2 + it) % fours.size] })
    }

    fun daysLeft(epochDay: Long) = (WEEK_DAYS - Math.floorMod(epochDay, WEEK_DAYS)).toInt()

    /** Chance that wish number [n] since the last five-star is a five-star. */
    fun rate5(n: Int): Double = when {
        n >= HARD_PITY_5 -> 1.0
        n >= SOFT_PITY_5 -> BASE_5 + 0.06 * (n - SOFT_PITY_5 + 1)
        else -> BASE_5
    }

    /** Chance that wish number [n] since the last four-star is a four-star, if it is not a five-star. */
    fun rate4(n: Int): Double = when {
        n >= HARD_PITY_4 -> 1.0
        n == HARD_PITY_4 - 1 -> BASE_4 + 0.51
        else -> BASE_4
    }

    fun pull(banner: Banner, pity: Pity, random: Random): Pair<Pull, Pity> {
        val n5 = pity.since5 + 1
        val n4 = pity.since4 + 1
        val roll = random.nextDouble()
        val p5 = rate5(n5)
        if (roll < p5) {
            val next = pity.copy(since5 = 0, since4 = n4)
            val star = banner.featured5 ?: return Pull(standard5.random(random)) to next
            if (pity.guaranteed5) return Pull(star) to next.copy(guaranteed5 = false)
            val won = random.nextBoolean()
            return Pull(if (won) star else standard5.random(random), won) to next.copy(guaranteed5 = !won)
        }
        if (roll < p5 + rate4(n4)) {
            val next = pity.copy(since5 = n5, since4 = 0)
            val fours = Roster.of(4)
            if (banner.featured4.isEmpty()) return Pull(fours.random(random)) to next
            val featured = pity.guaranteed4 || random.nextBoolean()
            val pool = if (featured) banner.featured4 else fours - banner.featured4.toSet()
            return Pull(pool.random(random)) to next.copy(guaranteed4 = !featured)
        }
        return Pull(Roster.of(3).random(random)) to pity.copy(since5 = n5, since4 = n4)
    }
}
