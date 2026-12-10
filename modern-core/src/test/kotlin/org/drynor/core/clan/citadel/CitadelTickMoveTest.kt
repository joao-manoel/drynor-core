package org.drynor.core.clan.citadel

import org.drynor.core.clan.ClanAction
import org.drynor.core.clan.ClanDecision
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanCitadel
import org.drynor.core.model.ClanMemberData
import org.drynor.core.model.ClanRank
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CitadelTickMoveTest {

    private val nowMinute = 29_000_000L
    private val tickMinute = nowMinute + CitadelTick.WEEK_MINUTES / 2
    private val plentiful = 1_000_000L * CitadelResource.HUNDREDTHS_PER_UNIT

    private val tables = object : CitadelTables by TestCitadelTables {
        override fun upkeepCost(type: CitadelBuildingType, tier: Int): List<Int> =
            listOf(10 * tier, 5 * tier, 2 * tier, tier, tier, 0)
    }

    private fun clan(cycleId: Long = 3L, resources: Long = plentiful): Clan {
        val clan = Clan(name = "Movers", leaderUsername = "owner")
        clan.members["owner"] = ClanMemberData(rank = ClanRank.OWNER)
        clan.members["overseer"] = ClanMemberData(rank = ClanRank.OVERSEER)
        clan.members["admin"] = ClanMemberData(rank = ClanRank.ADMIN)
        clan.citadel = CitadelPreset.MAX.seed(ClanCitadel()).apply {
            schedule.cycleId = cycleId
            schedule.nextTickMinute = tickMinute
            for (index in this.resources.indices) this.resources[index] = resources
        }
        return clan
    }

    private fun move(clan: Clan, minutes: Int = CitadelTickMove.MIN_MINUTES_LATER, actor: String = "owner", upkeep: Boolean = false, now: Long = nowMinute) =
        CitadelTickMove.move(clan, actor, ClanAction.MoveBuildTick(minutes), now, tables, upkeep)

    @Test
    fun `a move pushes the tick back by the chosen minutes and marks the cycle`() {
        val clan = clan()

        assertEquals(ClanDecision.Allowed, move(clan, minutes = 2 * CitadelTickMove.MIN_MINUTES_LATER))

        assertEquals(tickMinute + 2 * CitadelTickMove.MIN_MINUTES_LATER, clan.citadel.schedule.nextTickMinute)
        assertTrue(clan.citadel.schedule.movedThisCycle)
    }

    @Test
    fun `a second move in one cycle is refused until the tick has run`() {
        val clan = clan()
        assertEquals(ClanDecision.Allowed, move(clan))
        val moved = clan.citadel.schedule.nextTickMinute

        assertEquals(ClanDecision.Denied(CitadelTickMove.ALREADY_MOVED), move(clan))
        assertEquals(moved, clan.citadel.schedule.nextTickMinute)

        val tick = requireNotNull(moved)
        CitadelTick.run(clan.citadel, tick, tables)
        clan.citadel.schedule.nextTickMinute = tick + CitadelTick.WEEK_MINUTES
        assertFalse(clan.citadel.schedule.movedThisCycle)
        assertEquals(ClanDecision.Allowed, move(clan, now = tick + 1))
    }

    @Test
    fun `a move is never more than six days nor less than one day`() {
        assertEquals(ClanDecision.Denied(CitadelTickMove.BAD_TIME), move(clan(), minutes = CitadelTickMove.MAX_MINUTES_LATER + 1))
        assertEquals(ClanDecision.Denied(CitadelTickMove.BAD_TIME), move(clan(), minutes = CitadelTickMove.MIN_MINUTES_LATER - 1))
        assertEquals(ClanDecision.Denied(CitadelTickMove.BAD_TIME), move(clan(), minutes = -CitadelTickMove.MIN_MINUTES_LATER))
        val random = Random(37)
        repeat(200) {
            val clan = clan()
            move(clan, minutes = random.nextInt(-CitadelTickMove.MAX_MINUTES_LATER, 2 * CitadelTickMove.MAX_MINUTES_LATER))
            val moved = requireNotNull(clan.citadel.schedule.nextTickMinute) - tickMinute
            assertTrue(moved == 0L || moved in CitadelTickMove.MIN_MINUTES_LATER..CitadelTickMove.MAX_MINUTES_LATER, "moved by $moved minutes")
        }
    }

    @Test
    fun `with upkeep off a move leaves the pool unchanged even when it is empty`() {
        val full = clan()
        val pool = full.citadel.resources.toList()
        assertEquals(ClanDecision.Allowed, move(full))
        assertEquals(pool, full.citadel.resources)

        val empty = clan(resources = 0L)
        assertEquals(ClanDecision.Allowed, move(empty))
        assertTrue(empty.citadel.resources.all { it == 0L })
    }

    @Test
    fun `with upkeep on a move needs a week's upkeep in the pool and charges exactly that`() {
        val empty = clan(resources = 0L)
        assertEquals(ClanDecision.Denied(CitadelTickMove.NO_UPKEEP), move(empty, upkeep = true))
        assertEquals(tickMinute, empty.citadel.schedule.nextTickMinute)
        assertFalse(empty.citadel.schedule.movedThisCycle)

        val clan = clan()
        val week = CitadelTickMove.weeklyUpkeep(clan.citadel, tables)
        assertTrue(week.any { it > 0 })
        val before = clan.citadel.resources.toList()
        assertEquals(ClanDecision.Allowed, move(clan, upkeep = true))
        for ((column, resource) in CitadelFunding.PAID.withIndex()) {
            assertEquals(before[resource.index] - week[column] * CitadelResource.HUNDREDTHS_PER_UNIT, clan.citadel.resources[resource.index], resource.key)
        }
        assertEquals(before[CitadelResource.MINIONS.index], clan.citadel.resources[CitadelResource.MINIONS.index])
    }

    @Test
    fun `only ranks holding the move permission may move and only after the first week`() {
        assertEquals(ClanDecision.Denied(CitadelTickMove.NO_PERMISSION), move(clan(), actor = "admin"))
        assertEquals(ClanDecision.Allowed, move(clan(), actor = "overseer"))
        assertEquals(ClanDecision.Denied(CitadelTickMove.TOO_NEW), move(clan(cycleId = 0L)))
    }

    @Test
    fun `a dormant or imminent tick cannot be moved`() {
        val dormant = clan().also { it.citadel.schedule.nextTickMinute = null }
        assertEquals(ClanDecision.Denied(CitadelTickMove.NOT_SCHEDULED), move(dormant))
        assertEquals(ClanDecision.Denied(CitadelTickMove.TICK_DUE), move(clan(), now = CitadelTick.kickoutStartMinute(tickMinute)))
    }
}
