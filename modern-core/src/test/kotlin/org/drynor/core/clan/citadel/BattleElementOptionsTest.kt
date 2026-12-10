package org.drynor.core.clan.citadel

import org.drynor.core.Constants
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BattleElementOptionsTest {

    @Test
    fun `rewards are nothing, a key, then the point steps`() {
        assertEquals(BattleReward.None, BattleElementOptions.reward(0))
        assertEquals(BattleReward.Key, BattleElementOptions.reward(1))
        assertEquals(listOf(1, 2, 3, 4, 5, 7, 10, 12, 15), (2..10).map { (BattleElementOptions.reward(it) as BattleReward.Points).amount })
        assertEquals(BattleReward.None, BattleElementOptions.reward(11))
    }

    @Test
    fun `respawns are never, a delay in ticks, or the next goal of a colour`() {
        assertEquals(BattleRespawn.Never, BattleElementOptions.respawn(0))
        assertEquals(BattleRespawn.After(0), BattleElementOptions.respawn(1))
        assertEquals(BattleRespawn.After(25), BattleElementOptions.respawn(2))
        assertEquals(BattleRespawn.After(500), BattleElementOptions.respawn(8))
        assertEquals(BattleRespawn.NextGoal(null), BattleElementOptions.respawn(9))
        assertEquals(BattleRespawn.NextGoal(BattleSide.RED), BattleElementOptions.respawn(10))
        assertEquals(BattleRespawn.NextGoal(BattleSide.BLUE), BattleElementOptions.respawn(11))
    }

    @Test
    fun `a goal respawn waits for its own colour`() {
        val respawner = BattleRespawn.NextGoal(BattleSide.RED)
        assertTrue(respawner.matches(BattleSide.RED))
        assertFalse(respawner.matches(BattleSide.BLUE))
        assertTrue(BattleRespawn.NextGoal(null).matches(BattleSide.NEUTRAL))
    }

    @Test
    fun `spike damage is absolute up to 1000 then a share of the maximum`() {
        assertEquals(5, BattleElementOptions.spikeDamage(0).of(990))
        assertEquals(1000, BattleElementOptions.spikeDamage(8).of(990))
        assertEquals(49, BattleElementOptions.spikeDamage(9).of(990))
        assertEquals(990, BattleElementOptions.spikeDamage(15).of(990))
        assertEquals(1, BattleElementOptions.spikeDamage(9).of(10))
    }

    @Test
    fun `stat power-ups set a level from the base and never stack`() {
        val raise = BattleElementOptions.statEffect(5)
        assertEquals(109, raise.target(99))
        assertEquals(raise.target(99), raise.target(99))
        assertEquals(99, BattleElementOptions.statEffect(0).target(99))
        assertEquals(108, BattleElementOptions.statEffect(6).target(99))
        assertEquals(0, BattleElementOptions.statEffect(11).target(5))
        assertEquals(25, BattleElementOptions.statEffect(15).target(99))
        assertEquals(0, BattleElementOptions.statEffect(16).target(99))
    }

    @Test
    fun `power-up stats follow the editor's list`() {
        assertEquals(Constants.ATTACK, BattleElementOptions.powerUpStat(0))
        assertEquals(Constants.AGILITY, BattleElementOptions.powerUpStat(6))
        assertEquals(Constants.SUMMONING, BattleElementOptions.powerUpStat(7))
        assertEquals(BattleAttribute.PRAYER_POINTS, BattleElementOptions.attribute(3))
        assertEquals(listOf(100, 75, 50, 25, 0), (0..4).map(BattleElementOptions::attributePercent))
    }

    @Test
    fun `agility levels, vanish uses and monster levels`() {
        assertEquals(0, BattleElementOptions.agilityLevel(0))
        assertEquals(95, BattleElementOptions.agilityLevel(19))
        assertEquals(99, BattleElementOptions.agilityLevel(20))
        assertEquals(100, BattleElementOptions.agilityLevel(21))
        assertNull(BattleElementOptions.vanishUses(0))
        assertEquals(100, BattleElementOptions.vanishUses(13))
        assertEquals(listOf(30, 60, 90, 120, 150), (0..4).map(BattleElementOptions::monsterLevel))
    }

    @Test
    fun `carrier rules read the spawn options`() {
        assertTrue(BattleElementOptions.ballRule(2).kickable && BattleElementOptions.ballRule(2).carriable)
        assertFalse(BattleElementOptions.ballRule(0).carriable)
        assertEquals(BattleCarrierMovement.FROZEN, BattleElementOptions.ballMovement(2))
        assertEquals(BattleCarrierMovement.NO_RUN, BattleElementOptions.flagMovement(1))
        assertTrue(BattleElementOptions.carrierClimbs(0))
        assertFalse(BattleElementOptions.ownTeamTakesFlag(1))
    }

    @Test
    fun `monsters grow with their level and mages hit hardest`() {
        for (style in BattleMonsterStyle.entries) {
            val stats = (0..4).map { BattleElementOptions.monster(style, it) }
            assertEquals(stats.sortedBy { it.hitpoints }, stats)
            assertTrue(stats.all { it.maxHit > 0 && it.hitpoints > 0 })
        }
        val top = BattleMonsterStyle.entries.map { BattleElementOptions.monster(it, 4).maxHit }
        assertEquals(BattleElementOptions.monster(BattleMonsterStyle.MAGIC, 4).maxHit, top.max())
        assertEquals(210, BattleElementOptions.monster(BattleMonsterStyle.MAGIC, 4).maxHit)
    }

    @Test
    fun `a tackle succeeds in proportion to the tackler's agility`() {
        assertTrue(BattleElementOptions.tackled(50, 50, 0.49))
        assertFalse(BattleElementOptions.tackled(50, 50, 0.51))
        assertFalse(BattleElementOptions.tackled(1, 99, 0.05))
        assertTrue(BattleElementOptions.tackled(99, 1, 0.95))
    }
}
