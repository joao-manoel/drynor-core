package org.drynor.core.clan.citadel

import org.drynor.core.clan.ClanAction
import org.drynor.core.clan.ClanDecision
import org.drynor.core.model.CitadelBuilding
import org.drynor.core.model.CitadelPlot
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanCitadel
import org.drynor.core.model.ClanMemberData
import org.drynor.core.model.ClanRank
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CitadelNextWeekTest {

    private val now = 30_000_000L
    private val tickMinute = now + CitadelTick.WEEK_MINUTES
    private val admin = "admin"
    private val member = "member"
    private val tables = TestCitadelTables

    private val woodcutterPlot = CitadelSlot.FIRST_PLOT
    private val minePlot = CitadelSlot.FIRST_PLOT + 1
    private val emptyPlot = CitadelSlot.FIRST_PLOT + 3
    private val beyondTier = CitadelSlot.FIRST_PLOT + 4

    private fun clan(): Clan {
        val clan = Clan(name = "Moves", leaderUsername = "owner")
        clan.members["owner"] = ClanMemberData(rank = ClanRank.OWNER)
        clan.members[admin] = ClanMemberData(rank = ClanRank.ADMIN)
        clan.members[member] = ClanMemberData(rank = ClanRank.RECRUIT)
        clan.citadel = ClanCitadel().apply {
            founded = true
            keep = CitadelBuilding().also { it.tier = 3 }
            storehouse = CitadelBuilding().also { it.tier = 1 }
            battlefield = CitadelBuilding().also { it.tier = 1 }
            plots[0] = CitadelPlot().also { it.type = CitadelBuildingType.WOODCUTTER.id; it.tier = 2 }
            plots[1] = CitadelPlot().also {
                it.type = CitadelBuildingType.MINE.id
                it.tier = 1
                it.partPay[0] = 40
            }
            schedule.nextTickMinute = tickMinute
            planRevision = 5
        }
        return clan
    }

    private fun job(slot: Int, kind: CitadelJobKind): Int = assertNotNull(CitadelQueue.job(tables, slot, kind))

    private fun staying(citadel: ClanCitadel): Boolean =
        citadel.plots.withIndex().all { (index, plot) -> plot.destination == CitadelSlot.FIRST_PLOT + index }

    private fun refusal(decision: ClanDecision): String = assertIs<ClanDecision.Denied>(decision).message

    private fun move(clan: Clan, actor: String, slot: Int, destination: Int) =
        CitadelRules.move(clan, actor, ClanAction.MoveBuilding(slot, destination, clan.citadel.planRevision), now)

    @Test
    fun `the tick applies next week's layout and day or night and moves a plot with its queued jobs`() {
        val clan = clan()
        val citadel = clan.citadel
        CitadelQueue.insert(citadel, job(minePlot, CitadelJobKind.UPGRADE), tables)
        assertEquals(ClanDecision.Allowed, move(clan, "owner", minePlot, emptyPlot))
        assertEquals(ClanDecision.Allowed, CitadelRules.setNextLayout(clan, "owner", ClanAction.SetNextLayout(2, false, citadel.planRevision), now))

        val report = assertNotNull(CitadelTick.run(citadel, tickMinute, tables, CitadelTickEconomy(CitadelGate.parse("visitors"))))

        assertEquals(2, citadel.layout)
        assertFalse(citadel.daytime)
        assertEquals(listOf(minePlot), report.moved)
        assertEquals(0, citadel.plots[1].type)
        val moved = citadel.plots[emptyPlot - CitadelSlot.FIRST_PLOT]
        assertEquals(CitadelBuildingType.MINE.id, moved.type)
        assertEquals(40, moved.partPay[0])
        assertEquals(listOf(job(emptyPlot, CitadelJobKind.UPGRADE)), citadel.buildQueue)
        assertTrue(staying(citadel))
        assertTrue(CitadelNextWeek.moves(citadel).isEmpty())
    }

    @Test
    fun `a tick without the tick key still applies next week's map and moves`() {
        val clan = clan()
        val citadel = clan.citadel
        assertEquals(ClanDecision.Allowed, move(clan, "owner", minePlot, emptyPlot))
        assertEquals(ClanDecision.Allowed, CitadelRules.setNextLayout(clan, "owner", ClanAction.SetNextLayout(1, false, citadel.planRevision), now))
        val revision = citadel.planRevision

        val report = assertNotNull(CitadelTick.run(citadel, tickMinute, tables))

        assertEquals(1, citadel.layout)
        assertFalse(citadel.daytime)
        assertEquals(listOf(minePlot), report.moved)
        assertEquals(CitadelBuildingType.MINE.id, citadel.plots[emptyPlot - CitadelSlot.FIRST_PLOT].type)
        assertTrue(staying(citadel))
        assertEquals(revision + 1, citadel.planRevision)
    }

    @Test
    fun `moves that share a plot settle in plot order and the later one is dropped`() {
        val clan = clan()
        val citadel = clan.citadel
        assertEquals(ClanDecision.Allowed, move(clan, "owner", woodcutterPlot, emptyPlot))
        assertEquals(ClanDecision.Allowed, move(clan, "owner", minePlot, emptyPlot))

        val report = CitadelTickReport()
        CitadelNextWeek.apply(citadel, tables, report)

        assertEquals(listOf(woodcutterPlot), report.moved)
        assertEquals(CitadelBuildingType.WOODCUTTER.id, citadel.plots[emptyPlot - CitadelSlot.FIRST_PLOT].type)
        assertEquals(CitadelBuildingType.MINE.id, citadel.plots[1].type)
        assertTrue(staying(citadel))
    }

    @Test
    fun `a move onto a built plot swaps the two plots and their jobs`() {
        val citadel = clan().citadel
        val woodcutterDown = job(woodcutterPlot, CitadelJobKind.DOWNGRADE)
        val mineUp = job(minePlot, CitadelJobKind.UPGRADE)
        citadel.plots[0].down = 1
        CitadelQueue.insert(citadel, woodcutterDown, tables)
        CitadelQueue.insert(citadel, mineUp, tables)
        citadel.plots[1].destination = woodcutterPlot

        CitadelNextWeek.apply(citadel, tables, CitadelTickReport())

        assertEquals(CitadelBuildingType.MINE.id, citadel.plots[0].type)
        assertEquals(CitadelBuildingType.WOODCUTTER.id, citadel.plots[1].type)
        assertEquals(1, CitadelSlot.down(citadel, minePlot))
        assertEquals(listOf(job(minePlot, CitadelJobKind.DOWNGRADE), job(woodcutterPlot, CitadelJobKind.UPGRADE)), citadel.buildQueue)
        assertTrue(CitadelQueue.grouped(citadel.buildQueue, tables))
    }

    @Test
    fun `a move the keep tier no longer reaches is dropped and its destination reset`() {
        val citadel = clan().citadel
        citadel.plots[1].destination = beyondTier

        val report = CitadelTickReport()
        CitadelNextWeek.apply(citadel, tables, report)

        assertTrue(report.moved.isEmpty())
        assertEquals(CitadelBuildingType.MINE.id, citadel.plots[1].type)
        assertEquals(minePlot, citadel.plots[1].destination)
    }

    @Test
    fun `core buildings and unbought plots cannot move`() {
        val clan = clan()
        for (slot in listOf(CitadelSlot.KEEP, CitadelSlot.STOREHOUSE, CitadelSlot.BATTLEFIELD)) {
            assertEquals(CitadelRules.CANNOT_MOVE, refusal(move(clan, "owner", slot, emptyPlot)))
        }
        assertEquals(CitadelRules.MOVE_NOT_BOUGHT, refusal(move(clan, "owner", emptyPlot, minePlot)))
        assertEquals(5, clan.citadel.planRevision)
    }

    @Test
    fun `a move needs the upgrade or the downgrade permission`() {
        val clan = clan()
        assertEquals(CitadelRules.NO_BUILD_PERMISSION, refusal(move(clan, member, minePlot, emptyPlot)))

        clan.permissions.upgradeCitadel.remove(ClanRank.ADMIN)
        assertEquals(ClanDecision.Allowed, CitadelRules.judgeMove(clan, admin, ClanAction.MoveBuilding(minePlot, emptyPlot, 5), now))

        clan.permissions.downgradeCitadel.remove(ClanRank.ADMIN)
        assertEquals(CitadelRules.NO_BUILD_PERMISSION, refusal(move(clan, admin, minePlot, emptyPlot)))
        assertEquals(CitadelRules.NO_BUILD_PERMISSION, refusal(CitadelRules.cancelMove(clan, admin, ClanAction.CancelBuildingMove(minePlot, 5), now)))
    }

    @Test
    fun `a destination must be another reachable plot`() {
        val clan = clan()
        assertEquals(CitadelRules.MOVE_TO_PLOT, refusal(move(clan, "owner", minePlot, CitadelSlot.KEEP)))
        assertEquals(CitadelRules.MOVE_TO_PLOT, refusal(move(clan, "owner", minePlot, minePlot)))
        assertEquals(CitadelRules.PLOT_UNAVAILABLE, refusal(move(clan, "owner", minePlot, beyondTier)))

        assertEquals(ClanDecision.Allowed, move(clan, "owner", minePlot, emptyPlot))
        assertEquals(emptyPlot, CitadelSlot.destination(clan.citadel, minePlot))
        assertEquals(6, clan.citadel.planRevision)
        assertEquals(CitadelRules.ALREADY_MOVING, refusal(move(clan, "owner", minePlot, woodcutterPlot)))
        assertEquals(ClanDecision.Allowed, move(clan, "owner", woodcutterPlot, minePlot))
    }

    @Test
    fun `cancelling a move resets the destination to the plot itself`() {
        val clan = clan()
        assertEquals(CitadelRules.NO_MOVE, refusal(CitadelRules.cancelMove(clan, "owner", ClanAction.CancelBuildingMove(minePlot, 5), now)))
        assertEquals(ClanDecision.Allowed, move(clan, "owner", minePlot, emptyPlot))

        assertEquals(ClanDecision.Allowed, CitadelRules.cancelMove(clan, "owner", ClanAction.CancelBuildingMove(minePlot, clan.citadel.planRevision), now))

        assertFalse(CitadelSlot.moving(clan.citadel, minePlot))
        assertEquals(minePlot, clan.citadel.plots[1].destination)
        assertEquals(7, clan.citadel.planRevision)
    }

    @Test
    fun `next week's layout needs the upgrade permission, a real layout and the current build list`() {
        val clan = clan()
        val citadel = clan.citadel
        assertEquals(CitadelRules.NO_BUILD_PERMISSION, refusal(CitadelRules.setNextLayout(clan, member, ClanAction.SetNextLayout(1, true, 5), now)))
        assertEquals(CitadelRules.BAD_LAYOUT, refusal(CitadelRules.setNextLayout(clan, "owner", ClanAction.SetNextLayout(CitadelTables.LAYOUTS, true, 5), now)))
        assertEquals(CitadelRules.STALE_PLAN, refusal(CitadelRules.setNextLayout(clan, "owner", ClanAction.SetNextLayout(1, true, 4), now)))

        assertEquals(ClanDecision.Allowed, CitadelRules.setNextLayout(clan, "owner", ClanAction.SetNextLayout(0, true, 5), now))
        assertEquals(5, citadel.planRevision)

        assertEquals(ClanDecision.Allowed, CitadelRules.setNextLayout(clan, admin, ClanAction.SetNextLayout(3, false, 5), now))
        assertEquals(3, citadel.nextLayout)
        assertFalse(citadel.nextDaytime)
        assertEquals(0, citadel.layout)
        assertEquals(6, citadel.planRevision)
    }
}
