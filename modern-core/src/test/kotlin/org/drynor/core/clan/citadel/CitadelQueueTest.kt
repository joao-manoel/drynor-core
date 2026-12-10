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
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CitadelQueueTest {

    private val tables = TestCitadelTables

    private fun job(slot: Int, kind: CitadelJobKind): Int = requireNotNull(CitadelQueue.job(tables, slot, kind))

    private fun customisation(index: Int): Int = tables.jobs().first { it.customisation && it.kind == CitadelJobKind.UPGRADE && it.index == index }.job

    private fun reset(index: Int): Int = tables.jobs().first { it.customisation && it.kind == CitadelJobKind.DOWNGRADE && it.index == index }.job

    private fun citadel(): ClanCitadel = ClanCitadel().apply {
        founded = true
        keep = CitadelBuilding().also { it.tier = 3 }
        storehouse = CitadelBuilding().also { it.tier = 2 }
        battlefield = CitadelBuilding().also { it.tier = 1 }
        plots[0] = CitadelPlot().also { it.type = CitadelBuildingType.WOODCUTTER.id; it.tier = 2 }
        plots[1] = CitadelPlot().also { it.type = CitadelBuildingType.MINE.id; it.tier = 1 }
    }

    private fun groups(citadel: ClanCitadel): List<CitadelQueue.Group?> = citadel.buildQueue.map { CitadelQueue.groupOf(tables, it) }

    @Test
    fun `jobs insert into their own group whatever order they arrive in`() {
        val citadel = citadel()
        val plotUpgrade = job(CitadelSlot.FIRST_PLOT, CitadelJobKind.UPGRADE)
        val keepUpgrade = job(CitadelSlot.KEEP, CitadelJobKind.UPGRADE)
        val plotDowngrade = job(CitadelSlot.FIRST_PLOT + 1, CitadelJobKind.DOWNGRADE)

        for (id in listOf(customisation(1), plotUpgrade, plotDowngrade, keepUpgrade, reset(2))) assertTrue(CitadelQueue.insert(citadel, id, tables))

        assertEquals(listOf(plotDowngrade, reset(2), plotUpgrade, keepUpgrade, customisation(1)), citadel.buildQueue)
        assertTrue(CitadelQueue.grouped(citadel.buildQueue, tables))
    }

    @Test
    fun `a customisation never sits ahead of a structure upgrade`() {
        val citadel = citadel()
        CitadelQueue.insert(citadel, customisation(1), tables)
        CitadelQueue.insert(citadel, customisation(2), tables)
        CitadelQueue.insert(citadel, job(CitadelSlot.STOREHOUSE, CitadelJobKind.UPGRADE), tables)

        assertEquals(listOf(CitadelQueue.Group.STRUCTURES, CitadelQueue.Group.CUSTOMISATIONS, CitadelQueue.Group.CUSTOMISATIONS), groups(citadel))
        assertFalse(CitadelQueue.grouped(listOf(customisation(1), job(CitadelSlot.KEEP, CitadelJobKind.UPGRADE)), tables))
    }

    @Test
    fun `removing a job leaves the rest gapless and in order`() {
        val citadel = citadel()
        val ids = CitadelSlot.BUILDINGS.map { job(it, CitadelJobKind.DOWNGRADE) }
        for (id in ids) CitadelQueue.insert(citadel, id, tables)

        assertTrue(CitadelQueue.remove(citadel, ids[4]))

        assertEquals(ids - ids[4], citadel.buildQueue)
        assertFalse(0 in citadel.buildQueue)
        assertFalse(CitadelQueue.remove(citadel, ids[4]))
    }

    @Test
    fun `the queue holds at most 31 jobs and never the same job twice`() {
        val citadel = citadel()
        val ids = tables.jobs().filter { it.kind != CitadelJobKind.UPKEEP }.map { it.job }
        val accepted = ids.count { CitadelQueue.insert(citadel, it, tables) }

        assertEquals(ClanCitadel.MAX_BUILD_JOBS, accepted)
        assertEquals(ClanCitadel.MAX_BUILD_JOBS, citadel.buildQueue.size)
        assertTrue(CitadelQueue.insert(citadel, citadel.buildQueue.first(), tables))
        assertEquals(ClanCitadel.MAX_BUILD_JOBS, citadel.buildQueue.size)
        assertTrue(CitadelQueue.grouped(citadel.buildQueue, tables))
    }

    @Test
    fun `normalising drops unknown and repeated jobs and regroups the rest`() {
        val citadel = citadel()
        val keepUpgrade = job(CitadelSlot.KEEP, CitadelJobKind.UPGRADE)
        val keepDowngrade = job(CitadelSlot.KEEP, CitadelJobKind.DOWNGRADE)
        citadel.buildQueue = mutableListOf(keepUpgrade, 0, keepDowngrade, keepUpgrade, 999)

        CitadelQueue.normalise(citadel, tables)

        assertEquals(listOf(keepDowngrade, keepUpgrade), citadel.buildQueue)
    }

    @Test
    fun `without upkeep no upkeep job is ever queued and stale ones are dropped`() {
        val citadel = citadel()
        CitadelQueue.maintainUpkeep(citadel, tables, upkeep = false)
        assertTrue(citadel.buildQueue.isEmpty())

        citadel.buildQueue = mutableListOf(job(CitadelSlot.KEEP, CitadelJobKind.UPKEEP), job(CitadelSlot.KEEP, CitadelJobKind.UPGRADE))
        CitadelQueue.maintainUpkeep(citadel, tables, upkeep = false)

        assertEquals(listOf(job(CitadelSlot.KEEP, CitadelJobKind.UPGRADE)), citadel.buildQueue)
        assertTrue(citadel.buildQueue.none { CitadelJobKind.of(it) == CitadelJobKind.UPKEEP })
    }

    @Test
    fun `with upkeep every built building has one upkeep job between the downgrades and the upgrades`() {
        val citadel = citadel()
        CitadelQueue.insert(citadel, job(CitadelSlot.KEEP, CitadelJobKind.UPGRADE), tables)
        CitadelQueue.insert(citadel, job(CitadelSlot.FIRST_PLOT, CitadelJobKind.DOWNGRADE), tables)

        CitadelQueue.maintainUpkeep(citadel, tables, upkeep = true)

        val built = listOf(CitadelSlot.KEEP, CitadelSlot.STOREHOUSE, CitadelSlot.BATTLEFIELD, CitadelSlot.FIRST_PLOT, CitadelSlot.FIRST_PLOT + 1)
        val upkeep = citadel.buildQueue.filter { CitadelJobKind.of(it) == CitadelJobKind.UPKEEP }
        assertEquals(built.map { job(it, CitadelJobKind.UPKEEP) }.sorted(), upkeep.sorted())
        assertTrue(CitadelQueue.grouped(citadel.buildQueue, tables))
        assertEquals(job(CitadelSlot.FIRST_PLOT, CitadelJobKind.DOWNGRADE), citadel.buildQueue.first())
        assertEquals(job(CitadelSlot.KEEP, CitadelJobKind.UPGRADE), citadel.buildQueue.last())
    }

    @Test
    fun `with upkeep a downgrade to nothing drops the upkeep job enum 4011 names`() {
        val citadel = citadel()
        val mineSlot = CitadelSlot.FIRST_PLOT + 1
        CitadelQueue.maintainUpkeep(citadel, tables, upkeep = true)
        assertTrue(job(mineSlot, CitadelJobKind.UPKEEP) in citadel.buildQueue)

        CitadelSlot.setDown(citadel, mineSlot, 1)
        CitadelQueue.insert(citadel, job(mineSlot, CitadelJobKind.DOWNGRADE), tables)
        CitadelQueue.maintainUpkeep(citadel, tables, upkeep = true)

        assertFalse(job(mineSlot, CitadelJobKind.UPKEEP) in citadel.buildQueue)
        assertTrue(job(CitadelSlot.FIRST_PLOT, CitadelJobKind.UPKEEP) in citadel.buildQueue)
        assertTrue(CitadelQueue.grouped(citadel.buildQueue, tables))
    }

    @Test
    fun `with upkeep a woodcutter downgrade keeps its upkeep because it never drops below tier 1`() {
        val citadel = citadel()
        CitadelSlot.setDown(citadel, CitadelSlot.FIRST_PLOT, 5)
        CitadelQueue.insert(citadel, job(CitadelSlot.FIRST_PLOT, CitadelJobKind.DOWNGRADE), tables)

        CitadelQueue.maintainUpkeep(citadel, tables, upkeep = true)

        assertEquals(1, CitadelSlot.remainingTier(citadel, CitadelSlot.FIRST_PLOT))
        assertTrue(job(CitadelSlot.FIRST_PLOT, CitadelJobKind.UPKEEP) in citadel.buildQueue)
    }

    private fun ordered(citadel: ClanCitadel): List<Int> {
        val ids = listOf(
            job(CitadelSlot.KEEP, CitadelJobKind.DOWNGRADE), job(CitadelSlot.FIRST_PLOT + 1, CitadelJobKind.DOWNGRADE),
            job(CitadelSlot.STOREHOUSE, CitadelJobKind.UPGRADE), job(CitadelSlot.FIRST_PLOT, CitadelJobKind.UPGRADE), job(CitadelSlot.KEEP, CitadelJobKind.UPGRADE),
            customisation(1), customisation(2),
        )
        for (id in ids) CitadelQueue.insert(citadel, id, tables)
        assertEquals(ids, citadel.buildQueue)
        return ids
    }

    @Test
    fun `a reorder moves a job to the target's place within its own group`() {
        val citadel = citadel()
        val ids = ordered(citadel)
        val keepDown = ids[0]
        val mineDown = ids[1]
        val storehouseUp = ids[2]
        val woodcutterUp = ids[3]
        val keepUp = ids[4]
        val first = ids[5]
        val second = ids[6]

        assertTrue(CitadelQueue.move(citadel, keepUp, citadel.buildQueue.indexOf(storehouseUp), tables))
        assertEquals(listOf(keepDown, mineDown, keepUp, storehouseUp, woodcutterUp, first, second), citadel.buildQueue)

        assertTrue(CitadelQueue.move(citadel, keepUp, CitadelQueue.lastIndexOf(citadel.buildQueue, CitadelQueue.Group.STRUCTURES, tables), tables))
        assertEquals(listOf(keepDown, mineDown, storehouseUp, woodcutterUp, keepUp, first, second), citadel.buildQueue)

        assertTrue(CitadelQueue.move(citadel, keepDown, 1, tables))
        assertTrue(CitadelQueue.move(citadel, second, citadel.buildQueue.indexOf(first), tables))
        assertEquals(listOf(mineDown, keepDown, storehouseUp, woodcutterUp, keepUp, second, first), citadel.buildQueue)
        assertTrue(CitadelQueue.grouped(citadel.buildQueue, tables))
    }

    @Test
    fun `a reorder across the D37 boundary or into another group is refused and changes nothing`() {
        val citadel = citadel()
        val ids = ordered(citadel)
        val keepDown = ids[0]
        val storehouseUp = ids[2]
        val keepUp = ids[4]
        val first = ids[5]

        assertFalse(CitadelQueue.move(citadel, keepUp, citadel.buildQueue.indexOf(first), tables))
        assertFalse(CitadelQueue.move(citadel, first, citadel.buildQueue.indexOf(storehouseUp), tables))
        assertFalse(CitadelQueue.move(citadel, keepDown, citadel.buildQueue.indexOf(storehouseUp), tables))
        assertFalse(CitadelQueue.move(citadel, storehouseUp, 0, tables))
        assertFalse(CitadelQueue.move(citadel, keepUp, ids.size, tables))
        assertFalse(CitadelQueue.move(citadel, job(CitadelSlot.BATTLEFIELD, CitadelJobKind.UPGRADE), 2, tables))
        assertNull(CitadelQueue.moved(citadel.buildQueue, keepUp, -1, tables))
        assertEquals(ids, citadel.buildQueue)
    }

    private val now = 30_000_000L

    private fun clan(): Clan {
        val clan = Clan(name = "Queue", leaderUsername = "owner")
        clan.members["owner"] = ClanMemberData(rank = ClanRank.OWNER)
        clan.members["deputy"] = ClanMemberData(rank = ClanRank.DEPUTY_OWNER)
        clan.members["admin"] = ClanMemberData(rank = ClanRank.ADMIN)
        clan.members["recruit"] = ClanMemberData(rank = ClanRank.RECRUIT)
        clan.citadel = citadel().apply {
            schedule.nextTickMinute = now + CitadelTick.WEEK_MINUTES
            planRevision = 5
        }
        return clan
    }

    private fun reorder(clan: Clan, actor: String, action: ClanAction.ReorderBuildJob, upkeep: Boolean = false) =
        CitadelRules.reorder(clan, actor, action, now, tables, upkeep)

    @Test
    fun `a reorder against a stale build list is refused and changes nothing`() {
        val clan = clan()
        val ids = ordered(clan.citadel)
        val keepUp = ids[4]
        val storehouseAt = clan.citadel.buildQueue.indexOf(ids[2])

        val stale = ClanAction.ReorderBuildJob(keepUp, storehouseAt, clan.citadel.planRevision - 1)
        assertEquals(CitadelRules.STALE_PLAN, assertIs<ClanDecision.Denied>(reorder(clan, "owner", stale)).message)
        assertEquals(ids, clan.citadel.buildQueue)
        assertEquals(5, clan.citadel.planRevision)

        assertEquals(ClanDecision.Allowed, reorder(clan, "owner", ClanAction.ReorderBuildJob(keepUp, storehouseAt, 5)))
        assertEquals(keepUp, clan.citadel.buildQueue[storehouseAt])
        assertEquals(6, clan.citadel.planRevision)
        assertEquals(CitadelRules.STALE_PLAN, assertIs<ClanDecision.Denied>(reorder(clan, "owner", ClanAction.ReorderBuildJob(keepUp, storehouseAt + 1, 5))).message)
    }

    @Test
    fun `a reorder needs the group's permission and upkeep jobs move only with upkeep on and for the owner or deputy`() {
        val clan = clan()
        val ids = ordered(clan.citadel)
        val revision = clan.citadel.planRevision

        assertEquals(CitadelRules.NO_BUILD_PERMISSION, assertIs<ClanDecision.Denied>(reorder(clan, "recruit", ClanAction.ReorderBuildJob(ids[4], 2, revision))).message)
        assertEquals(CitadelRules.NO_BUILD_PERMISSION, assertIs<ClanDecision.Denied>(reorder(clan, "recruit", ClanAction.ReorderBuildJob(ids[1], 0, revision))).message)
        assertEquals(CitadelRules.CANNOT_REORDER, assertIs<ClanDecision.Denied>(reorder(clan, "owner", ClanAction.ReorderBuildJob(ids[4], ids.indexOf(ids[5]), revision))).message)
        assertEquals(CitadelRules.NOT_QUEUED, assertIs<ClanDecision.Denied>(reorder(clan, "owner", ClanAction.ReorderBuildJob(job(CitadelSlot.BATTLEFIELD, CitadelJobKind.UPGRADE), 2, revision))).message)
        assertEquals(CitadelRules.CANNOT_REORDER, assertIs<ClanDecision.Denied>(reorder(clan, "owner", ClanAction.ReorderBuildJob(job(CitadelSlot.KEEP, CitadelJobKind.UPKEEP), 2, revision))).message)

        CitadelQueue.maintainUpkeep(clan.citadel, tables, upkeep = true)
        val upkeep = clan.citadel.buildQueue.filter { CitadelJobKind.of(it) == CitadelJobKind.UPKEEP }
        val last = upkeep.last()
        val firstAt = clan.citadel.buildQueue.indexOf(upkeep.first())
        assertEquals(CitadelRules.CANNOT_REORDER, assertIs<ClanDecision.Denied>(reorder(clan, "owner", ClanAction.ReorderBuildJob(last, firstAt, revision))).message)
        assertEquals(CitadelRules.NO_BUILD_PERMISSION, assertIs<ClanDecision.Denied>(reorder(clan, "admin", ClanAction.ReorderBuildJob(last, firstAt, revision), upkeep = true)).message)
        assertEquals(ClanDecision.Allowed, reorder(clan, "deputy", ClanAction.ReorderBuildJob(last, firstAt, revision), upkeep = true))
        assertEquals(last, clan.citadel.buildQueue[firstAt])
        assertTrue(CitadelQueue.grouped(clan.citadel.buildQueue, tables))
    }
}
