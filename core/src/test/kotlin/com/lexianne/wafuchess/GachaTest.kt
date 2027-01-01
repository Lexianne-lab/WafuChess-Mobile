package com.lexianne.wafuchess

import com.lexianne.wafuchess.chess.*
import com.lexianne.wafuchess.gacha.*
import kotlin.random.Random
import kotlin.test.*

class GachaTest {
    private val limited = Gacha.limitedBanner(0)

    /** Always rolls the worst result that is still allowed. */
    private val unlucky = object : Random() {
        override fun nextBits(bitCount: Int) = if (bitCount == 0) 0 else -1 ushr (32 - bitCount)
        override fun nextDouble() = 1.0 - 1e-12
        override fun nextBoolean() = false
        override fun nextInt(until: Int) = 0
    }

    private fun run(banner: Banner, n: Int, r: Random): List<Pull> {
        var pity = Pity()
        return List(n) { Gacha.pull(banner, pity, r).also { pity = it.second }.first }
    }

    @Test fun rosterCoversEveryClassAtEveryRarity() {
        assertEquals(18, Roster.all.map { it.piece to it.stars }.toSet().size)
        assertEquals(Roster.all.size, Roster.all.map { it.id }.toSet().size)
    }

    @Test fun worstLuckStillHitsHardPity() {
        val pulls = run(limited, 180, unlucky)
        assertEquals(listOf(89, 179), pulls.indices.filter { pulls[it].waifu.stars == 5 })
        // The first 50/50 is lost, so the second five-star has to be the featured one.
        assertNotEquals(limited.featured5, pulls[89].waifu)
        assertEquals(limited.featured5, pulls[179].waifu)
        assertEquals(9, pulls.indexOfFirst { it.waifu.stars == 4 })
    }

    @Test fun softPityCurve() {
        assertEquals(0.006, Gacha.rate5(73))
        assertEquals(0.066, Gacha.rate5(74), 1e-9)
        assertEquals(1.0, Gacha.rate5(90))
        assertEquals(0.051, Gacha.rate4(8))
        assertEquals(0.561, Gacha.rate4(9), 1e-9)
    }

    @Test fun longRunRatesMatchTheGenre() {
        val n = 1_000_000
        val pulls = run(limited, n, Random(42))
        assertEquals(0.016, pulls.count { it.waifu.stars == 5 } / n.toDouble(), 0.0005)
        assertEquals(0.13, pulls.count { it.waifu.stars == 4 } / n.toDouble(), 0.002)
        val rolls = pulls.mapNotNull { it.wonFiftyFifty }
        assertEquals(0.5, rolls.count { it } / rolls.size.toDouble(), 0.02)
        var last4 = -1
        pulls.forEachIndexed { i, p ->
            if (p.waifu.stars == 4) last4 = i
            assertTrue(i - last4 <= 11, "more than ten wishes without a four-star or better")
        }
    }

    @Test fun limitedCharactersStayOffOtherBanners() {
        val std = run(Gacha.standardBanner, 20_000, Random(1)).map { it.waifu }.toSet()
        assertTrue(std.none { it in Gacha.limited5 })
        val lim = run(limited, 20_000, Random(1)).map { it.waifu }.filter { it in Gacha.limited5 }.toSet()
        assertEquals(setOf(limited.featured5), lim)
    }

    @Test fun bannersRotateWeekly() {
        assertEquals(3, (0L until 21).map { Gacha.limitedBanner(it).featured5 }.toSet().size)
        assertEquals(Gacha.limitedBanner(0), Gacha.limitedBanner(6))
        assertEquals(1, Gacha.daysLeft(6))
    }

    @Test fun wishesCostGemsAndStopWhenBroke() {
        val p = Player()
        assertEquals(10, p.wish(limited, 10, Random(3)).size)
        assertTrue(p.gems < Gacha.WISH_COST * 10)
        val before = p.gems
        assertTrue(p.wish(limited, 10, Random(3)).isEmpty())
        assertEquals(before, p.gems)
    }

    @Test fun duplicatesAscendThenRefund() {
        val p = Player.decode("gems=1600000\nowned=poppy:0")
        var refunds = 0
        repeat(300) { p.wish(Gacha.standardBanner, 10, Random(it)).forEach { r -> refunds += r.refund } }
        assertEquals(6, p.owned["poppy"])
        assertTrue(refunds > 0)
        assertEquals(1, Player.costAt(Roster["poppy"]!!, 6))
        assertEquals(1600000 - 3000 * 160 + refunds, p.gems)
        assertTrue(p.loadout().startEnergy <= Player.MAX_START_ENERGY)
    }

    @Test fun dailyGiftOncePerDay() {
        val p = Player()
        assertTrue(p.claimDaily(10))
        assertFalse(p.claimDaily(10))
        assertFalse(p.claimDaily(9))
        assertTrue(p.claimDaily(11))
    }

    @Test fun saveRoundTrips() {
        val p = Player()
        p.wish(limited, 10, Random(5))
        p.claimDaily(20)
        val loadout = p.loadout()
        val m = Match(loadout, Campaign.loadout(Campaign.stages[1]))
        val r = Random(9)
        repeat(30) { if (m.outcome == null) m.play((m.position.legalMoves() + m.skillMoves().values.flatten()).random(r)) }
        p.saved = SavedMatch(2, loadout, m.history.map { it.encode() })
        val q = Player.decode(p.encode())
        assertEquals(p.encode(), q.encode())
        val back = q.saved!!.restore()!!
        assertEquals(m.position.key(), back.position.key())
        assertEquals(m.energy(true), back.energy(true))
    }

    @Test fun brokenSavesDoNotCrash() {
        for (s in listOf("", "garbage", "gems=abc\nowned=,,x:9\nteam=selene\npity.LIMITED=1", "match.stage=99", "match.stage=1\nmatch.moves=5")) {
            val p = Player.decode(s)
            PieceClass.entries.forEach { assertTrue(p.owns(p.teamWaifu(it))) }
        }
        assertNull(Player.decode("match.stage=1\nmatch.moves=5").saved!!.restore())
    }

    @Test fun rewardsArePaidOnce() {
        val p = Player()
        val s = Campaign.stages[0]
        p.saved = SavedMatch(1, p.loadout(), emptyList())
        assertEquals(s.firstClear, p.finishMatch(s, Outcome.WHITE_WINS))
        assertEquals(0, p.finishMatch(s, Outcome.WHITE_WINS))
        assertTrue(p.isUnlocked(Campaign.stages[1]))
        p.saved = SavedMatch(1, p.loadout(), emptyList())
        assertEquals(Campaign.WIN_GEMS, p.finishMatch(s, Outcome.WHITE_WINS))
    }
}
