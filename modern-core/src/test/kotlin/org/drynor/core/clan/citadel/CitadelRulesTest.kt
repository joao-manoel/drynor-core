package org.drynor.core.clan.citadel

import org.drynor.core.clan.ClanAction
import org.drynor.core.clan.ClanDecision
import org.drynor.core.clan.ClanRules
import org.drynor.core.model.CitadelBuilding
import org.drynor.core.model.CitadelMemberCycle
import org.drynor.core.model.CitadelPlot
import org.drynor.core.model.ClanCitadel
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanMemberData
import org.drynor.core.model.ClanRank
import org.drynor.core.model.Rights
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CitadelRulesTest {

    private val member = "member"
    private val cycleId = 3L
    private val woodcutterSlot = 1
    private val obeliskSlot = 7
    private val mineSlot = 2
    private val furnaceSlot = 4

    private fun clan(storehouseTier: Int = 1): Clan {
        val clan = Clan(name = "Pool", leaderUsername = "owner")
        clan.members["owner"] = ClanMemberData(rank = ClanRank.OWNER)
        clan.members[member] = ClanMemberData(rank = ClanRank.RECRUIT)
        clan.citadel = CitadelPreset.MAX.seed(clan.citadel)
        clan.citadel.storehouse.tier = storehouseTier
        clan.citadel.schedule.cycleId = cycleId
        return clan
    }

    private var batch = 0L

    private fun contribution(resource: CitadelResource, hundredths: Long, slot: Int = woodcutterSlot, cycle: Long = cycleId, seq: Long = ++batch) =
        ClanAction.ContributeResources(resource, slot, hundredths, collections = 1, cycleId = cycle, batchSeq = seq)

    private fun smelt(units: Int, output: CitadelResource = CitadelResource.BARS, inputs: List<CitadelResource> = output.recipe, cycle: Long = cycleId, seq: Long = ++batch) =
        ClanAction.ConsumeAndProduce(inputs, output, units, furnaceSlot, cycleId = cycle, batchSeq = seq)

    private fun pool(clan: Clan, vararg resources: CitadelResource): List<Long> = resources.map { clan.citadel.resources[it.index] }

    private val cap = CitadelRules.memberCapHundredths(CitadelTables.MIN_TIER)

    private fun cycleOf(clan: Clan): CitadelMemberCycle = assertNotNull(clan.members[member]?.citadel)

    @Test
    fun `the member cap is cs2_4976 in hundredths raised to the weekly cap and nothing without a storehouse`() {
        val storehouseCaps = listOf(100_000L, 120_000L, 140_000L, 170_000L, 200_000L, 235_000L, 270_000L)
        assertEquals(storehouseCaps, (1..7).map(CitadelRules::storehouseCapHundredths))
        assertEquals(storehouseCaps.map { maxOf(it, CitadelRules.weeklyCapHundredths) }, (1..7).map(CitadelRules::memberCapHundredths))
        assertEquals(0L, CitadelRules.memberCapHundredths(0))
        assertEquals(0L, CitadelRules.memberCapHundredths(8))
        assertEquals((1..7).map { CitadelRules.memberCapHundredths(it) / 10 }, (1..7).map(CitadelRules::minionCapHundredths))
    }

    @Test
    fun `the cap is never exceeded and the last batch is clamped to what is left`() {
        val clan = clan()
        val ledger = CitadelBatchLedger()

        assertEquals(ClanDecision.Contributed(10_000L), CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, cap - 10_000L), ledger))
        assertEquals(ClanDecision.Contributed(0L), CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, 50_000L), ledger))
        val refused = assertIs<ClanDecision.Denied>(CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, 100L), ledger))

        assertEquals(CitadelRules.CAP_REACHED, refused.message)
        assertEquals(cap, cycleOf(clan).gatheredHundredths)
        assertEquals(cap, clan.citadel.resources[CitadelResource.TIMBER.index])
    }

    @Test
    fun `the cap is shared across every resource`() {
        val clan = clan()
        val ledger = CitadelBatchLedger()

        CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, cap - 40_000L), ledger)
        assertEquals(ClanDecision.Contributed(0L), CitadelRules.contribute(clan, member, contribution(CitadelResource.STONE, 60_000L, slot = 2), ledger))

        assertEquals(40_000L, clan.citadel.resources[CitadelResource.STONE.index])
        assertEquals(listOf(cap - 40_000L, 40_000L), cycleOf(clan).byResource.take(2))
    }

    @Test
    fun `minions take at most a tenth of the cap`() {
        val clan = clan(storehouseTier = 7)
        val ledger = CitadelBatchLedger()

        assertEquals(ClanDecision.Contributed(243_000L), CitadelRules.contribute(clan, member, contribution(CitadelResource.MINIONS, 100_000L, slot = obeliskSlot), ledger))
        val refused = assertIs<ClanDecision.Denied>(CitadelRules.contribute(clan, member, contribution(CitadelResource.MINIONS, 100L, slot = obeliskSlot), ledger))

        assertEquals(CitadelRules.MINION_CAP_REACHED, refused.message)
        assertEquals(27_000L, cycleOf(clan).minionsHundredths)
        assertEquals(27_000L, clan.citadel.resources[CitadelResource.MINIONS.index])
        assertEquals(ClanDecision.Contributed(143_000L), CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, 100_000L), ledger))
    }

    @Test
    fun `a stale cycle is dropped and changes nothing`() {
        val clan = clan()
        assertEquals(ClanDecision.Dropped, CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, 500L, cycle = cycleId - 1), CitadelBatchLedger()))

        assertNull(clan.members[member]?.citadel)
        assertEquals(0L, clan.citadel.resources.sum())
    }

    @Test
    fun `a batch seen this cycle is ignored and a new cycle forgets the seen batches`() {
        val clan = clan()
        val ledger = CitadelBatchLedger()

        CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, 500L, seq = 9), ledger)
        assertEquals(ClanDecision.Contributed(cap - 500L), CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, 500L, seq = 9), ledger))
        assertEquals(500L, clan.citadel.resources[CitadelResource.TIMBER.index])

        clan.citadel.schedule.cycleId = cycleId + 1
        CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, 500L, cycle = cycleId + 1, seq = 9), ledger)
        assertEquals(1_000L, clan.citadel.resources[CitadelResource.TIMBER.index])
    }

    @Test
    fun `a contribution never lowers another resource`() {
        val clan = clan(storehouseTier = 7)
        val ledger = CitadelBatchLedger()
        for (resource in CitadelResource.entries) clan.citadel.resources[resource.index] = 1_000_000L + resource.id
        val before = clan.citadel.resources.toList()

        CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, 5_000L), ledger)

        for (resource in CitadelResource.entries) {
            val expected = before[resource.index] + if (resource == CitadelResource.TIMBER) 5_000L else 0L
            assertEquals(expected, clan.citadel.resources[resource.index], resource.key)
        }
    }

    @Test
    fun `a new cycle resets the gathering counters but keeps the ring and lamp state`() {
        val clan = clan()
        clan.members[member]?.citadel = CitadelMemberCycle().also {
            it.cycleId = cycleId - 1
            it.gatheredHundredths = 100_000L
            it.collections = 40
            it.ringClaimedCycle = cycleId - 1
            it.lampClaimedCycle = cycleId - 1
        }

        CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, 700L), CitadelBatchLedger())

        val cycle = cycleOf(clan)
        assertEquals(cycleId, cycle.cycleId)
        assertEquals(700L, cycle.gatheredHundredths)
        assertEquals(1, cycle.collections)
        assertEquals(cycleId - 1, cycle.ringClaimedCycle)
        assertEquals(cycleId - 1, cycle.lampClaimedCycle)
    }

    @Test
    fun `the pool saturates instead of overflowing`() {
        val clan = clan()
        clan.citadel.resources[CitadelResource.TIMBER.index] = Long.MAX_VALUE - 10L

        CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, 500L), CitadelBatchLedger())

        assertEquals(Long.MAX_VALUE, clan.citadel.resources[CitadelResource.TIMBER.index])
    }

    @Test
    fun `a contribution needs a member, a built plot of the producing type and a positive amount`() {
        val clan = clan()
        val ledger = CitadelBatchLedger()

        assertEquals(ClanRules.NOT_IN_CLAN, assertIs<ClanDecision.Denied>(CitadelRules.contribute(clan, "stranger", contribution(CitadelResource.TIMBER, 500L), ledger)).message)
        assertEquals(CitadelRules.NO_PLOT, assertIs<ClanDecision.Denied>(CitadelRules.contribute(clan, member, contribution(CitadelResource.STONE, 500L), ledger)).message)
        assertEquals(CitadelRules.NO_PLOT, assertIs<ClanDecision.Denied>(CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, 500L, slot = 12), ledger)).message)
        assertEquals(CitadelRules.BAD_AMOUNT, assertIs<ClanDecision.Denied>(CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, 0L), ledger)).message)
        assertTrue(clan.citadel.resources.all { it == 0L })
    }

    @Test
    fun `mine ore needs plot tier 3 and precious ore plot tier 4`() {
        val clan = clan(storehouseTier = CitadelTables.MAX_TIER)
        val ledger = CitadelBatchLedger()
        val mine = clan.citadel.plots[mineSlot - 1]
        assertEquals(CitadelBuildingType.MINE.id, mine.type)

        mine.tier = 2
        assertIs<ClanDecision.Contributed>(CitadelRules.contribute(clan, member, contribution(CitadelResource.STONE, 100L, slot = mineSlot), ledger))
        assertEquals(CitadelRules.NO_PLOT, assertIs<ClanDecision.Denied>(CitadelRules.contribute(clan, member, contribution(CitadelResource.ORE, 100L, slot = mineSlot), ledger)).message)

        mine.tier = 3
        assertIs<ClanDecision.Contributed>(CitadelRules.contribute(clan, member, contribution(CitadelResource.ORE, 100L, slot = mineSlot), ledger))
        assertEquals(CitadelRules.NO_PLOT, assertIs<ClanDecision.Denied>(CitadelRules.contribute(clan, member, contribution(CitadelResource.PRECIOUS_ORE, 100L, slot = mineSlot), ledger)).message)

        mine.tier = 4
        assertIs<ClanDecision.Contributed>(CitadelRules.contribute(clan, member, contribution(CitadelResource.PRECIOUS_ORE, 100L, slot = mineSlot), ledger))
        assertEquals(listOf(100L, 100L, 100L), listOf(CitadelResource.STONE, CitadelResource.ORE, CitadelResource.PRECIOUS_ORE).map { clan.citadel.resources[it.index] })
    }

    @Test
    fun `smelting turns one ore and one charcoal into one bar that counts toward the cap and the ring`() {
        val clan = clan()
        CitadelRules.addToPool(clan, CitadelResource.ORE, 1_000L)
        CitadelRules.addToPool(clan, CitadelResource.CHARCOAL, 1_500L)

        assertEquals(ClanDecision.Contributed(cap - 400L), CitadelRules.consumeAndProduce(clan, member, smelt(4), CitadelBatchLedger()))

        assertEquals(listOf(600L, 1_100L, 400L), pool(clan, CitadelResource.ORE, CitadelResource.CHARCOAL, CitadelResource.BARS))
        assertEquals(400L, cycleOf(clan).gatheredHundredths)
        assertEquals(400L, cycleOf(clan).byResource[CitadelResource.BARS.index])
        assertEquals(4, cycleOf(clan).collections)
    }

    @Test
    fun `consume never drives the pool negative`() {
        val clan = clan()
        val ledger = CitadelBatchLedger()
        CitadelRules.addToPool(clan, CitadelResource.ORE, 300L)
        CitadelRules.addToPool(clan, CitadelResource.CHARCOAL, 1_000L)

        assertIs<ClanDecision.Contributed>(CitadelRules.consumeAndProduce(clan, member, smelt(5), ledger))
        assertEquals(listOf(0L, 700L, 300L), pool(clan, CitadelResource.ORE, CitadelResource.CHARCOAL, CitadelResource.BARS))
        assertEquals(3, cycleOf(clan).collections)

        assertEquals(CitadelRules.NO_INPUTS, assertIs<ClanDecision.Denied>(CitadelRules.consumeAndProduce(clan, member, smelt(1), ledger)).message)

        assertEquals(listOf(0L, 700L, 300L), pool(clan, CitadelResource.ORE, CitadelResource.CHARCOAL, CitadelResource.BARS))
        assertTrue(clan.citadel.resources.all { it >= 0L })
    }

    @Test
    fun `output is refused when inputs are missing`() {
        val clan = clan()
        CitadelRules.addToPool(clan, CitadelResource.CHARCOAL, 10_000L)

        assertEquals(CitadelRules.NO_INPUTS, assertIs<ClanDecision.Denied>(CitadelRules.judgeConsumeAndProduce(clan, member, smelt(1))).message)
        assertEquals(CitadelRules.NO_INPUTS, assertIs<ClanDecision.Denied>(CitadelRules.consumeAndProduce(clan, member, smelt(1), CitadelBatchLedger())).message)

        assertEquals(listOf(0L, 10_000L, 0L), pool(clan, CitadelResource.ORE, CitadelResource.CHARCOAL, CitadelResource.BARS))
        assertNull(clan.members[member]?.citadel)
    }

    @Test
    fun `a duplicate production batch is ignored`() {
        val clan = clan()
        val ledger = CitadelBatchLedger()
        CitadelRules.addToPool(clan, CitadelResource.ORE, 1_000L)
        CitadelRules.addToPool(clan, CitadelResource.CHARCOAL, 1_000L)

        CitadelRules.consumeAndProduce(clan, member, smelt(2, seq = 40), ledger)
        assertEquals(ClanDecision.Contributed(cap - 200L), CitadelRules.consumeAndProduce(clan, member, smelt(2, seq = 40), ledger))

        assertEquals(listOf(800L, 800L, 200L), pool(clan, CitadelResource.ORE, CitadelResource.CHARCOAL, CitadelResource.BARS))
    }

    @Test
    fun `production is clamped to the member cap and needs the recipe`() {
        val clan = clan()
        val ledger = CitadelBatchLedger()
        CitadelRules.addToPool(clan, CitadelResource.ORE, 1_000L)
        CitadelRules.addToPool(clan, CitadelResource.CHARCOAL, 1_000L)
        CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, cap - 250L), ledger)

        assertEquals(CitadelRules.BAD_RECIPE, assertIs<ClanDecision.Denied>(CitadelRules.consumeAndProduce(clan, member, smelt(1, inputs = listOf(CitadelResource.ORE)), ledger)).message)
        assertEquals(CitadelRules.BAD_RECIPE, assertIs<ClanDecision.Denied>(CitadelRules.consumeAndProduce(clan, member, smelt(1, output = CitadelResource.TIMBER, inputs = listOf(CitadelResource.ORE)), ledger)).message)
        assertEquals(ClanDecision.Contributed(50L), CitadelRules.consumeAndProduce(clan, member, smelt(5), ledger))
        assertEquals(CitadelRules.CAP_REACHED, assertIs<ClanDecision.Denied>(CitadelRules.consumeAndProduce(clan, member, smelt(1), ledger)).message)

        assertEquals(listOf(800L, 800L, 200L), pool(clan, CitadelResource.ORE, CitadelResource.CHARCOAL, CitadelResource.BARS))
    }

    @Test
    fun `produced resources are never contributed directly`() {
        val clan = clan()
        val ledger = CitadelBatchLedger()

        for (resource in listOf(CitadelResource.BARS, CitadelResource.PRECIOUS_BARS)) {
            assertEquals(CitadelRules.BAD_RECIPE, assertIs<ClanDecision.Denied>(CitadelRules.judgeContribution(clan, member, contribution(resource, 1_000L, slot = furnaceSlot))).message)
            assertEquals(CitadelRules.BAD_RECIPE, assertIs<ClanDecision.Denied>(CitadelRules.contribute(clan, member, contribution(resource, 1_000L, slot = furnaceSlot), ledger)).message)
        }

        assertEquals(listOf(0L, 0L), pool(clan, CitadelResource.BARS, CitadelResource.PRECIOUS_BARS))
        assertNull(clan.members[member]?.citadel)
    }

    @Test
    fun `precious bars need furnace plot tier 4`() {
        val clan = clan()
        val ledger = CitadelBatchLedger()
        CitadelRules.addToPool(clan, CitadelResource.PRECIOUS_ORE, 1_000L)
        CitadelRules.addToPool(clan, CitadelResource.CHARCOAL, 1_000L)
        val furnace = clan.citadel.plots[furnaceSlot - 1]
        assertEquals(CitadelBuildingType.FURNACE.id, furnace.type)

        furnace.tier = 3
        assertEquals(CitadelRules.NO_PLOT, assertIs<ClanDecision.Denied>(CitadelRules.consumeAndProduce(clan, member, smelt(1, output = CitadelResource.PRECIOUS_BARS), ledger)).message)
        furnace.tier = 4
        assertIs<ClanDecision.Contributed>(CitadelRules.consumeAndProduce(clan, member, smelt(1, output = CitadelResource.PRECIOUS_BARS), ledger))

        assertEquals(listOf(900L, 900L, 100L), pool(clan, CitadelResource.PRECIOUS_ORE, CitadelResource.CHARCOAL, CitadelResource.PRECIOUS_BARS))
    }

    @Test
    fun `staff adjust a founded citadel's pool and it never goes below zero`() {
        val clan = clan()
        assertIs<ClanDecision.Denied>(CitadelRules.staffAdjustResources(Rights.PLAYER, clan))
        assertIs<ClanDecision.Denied>(CitadelRules.staffAdjustResources(Rights.ADMIN, null))
        assertEquals(ClanDecision.Allowed, CitadelRules.staffAdjustResources(Rights.ADMIN, clan))

        CitadelRules.addToPool(clan, CitadelResource.CLOTH, 3_000L)
        CitadelRules.addToPool(clan, CitadelResource.CLOTH, -5_000L)

        assertEquals(0L, clan.citadel.resources[CitadelResource.CLOTH.index])
    }

    @Test
    fun `a probationer is refused at a plot and counts as no visitor`() {
        val clan = clan()
        clan.members.getValue(member).firstWeek = true

        assertEquals(CitadelRules.PROBATION, assertIs<ClanDecision.Denied>(CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, 500L), CitadelBatchLedger())).message)
        assertFalse(CitadelRules.recordVisit(clan, member))
        assertEquals(0, clan.citadel.cycle.visitorCount)
        assertTrue(clan.citadel.resources.all { it == 0L })
    }

    @Test
    fun `a member counts once per cycle and guests never count`() {
        val clan = clan()

        assertTrue(CitadelRules.recordVisit(clan, member))
        assertFalse(CitadelRules.recordVisit(clan, member))
        assertFalse(CitadelRules.recordVisit(clan, "stranger"))
        assertTrue(CitadelRules.recordVisit(clan, "owner"))

        assertEquals(2, clan.citadel.cycle.visitorCount)
    }

    @Test
    fun `probation ends only once a tick has run after the join`() {
        val clan = clan()
        val joinMinute = 1_000L
        clan.members[member] = ClanMemberData(rank = ClanRank.RECRUIT, joinDate = joinMinute * CitadelTick.MILLIS_PER_MINUTE, firstWeek = true)

        clan.citadel.schedule.lastTickMinute = joinMinute - 1
        assertFalse(CitadelRules.endProbation(clan, member))
        clan.citadel.schedule.lastTickMinute = joinMinute
        assertFalse(CitadelRules.endProbation(clan, member))
        clan.citadel.schedule.lastTickMinute = joinMinute + 1
        assertTrue(CitadelRules.endProbation(clan, member))

        assertFalse(CitadelRules.onProbation(clan.members.getValue(member)))
        assertFalse(CitadelRules.endProbation(clan, member))
    }

    @Test
    fun `members joining before the first tick are exempt from probation`() {
        val clan = clan()
        clan.citadel.schedule.cycleId = 0L
        assertFalse(CitadelRules.joinsOnProbation(clan))
        clan.citadel.schedule.cycleId = 1L
        assertTrue(CitadelRules.joinsOnProbation(clan))
    }

    @Test
    fun `founding gives a dormant tier-1 citadel with one tier-1 woodcutting plot and frees the founders from probation`() {
        val clan = Clan(name = "Fresh", leaderUsername = "owner")
        clan.members["owner"] = ClanMemberData(rank = ClanRank.OWNER)
        clan.members[member] = ClanMemberData(rank = ClanRank.RECRUIT, firstWeek = true)
        clan.members["late"] = ClanMemberData(rank = ClanRank.RECRUIT, firstWeek = true)
        clan.citadel.signpostViewing = 2
        val planRevision = clan.citadel.planRevision

        CitadelRules.found(clan, listOf("owner", member), language = 2)

        val citadel = clan.citadel
        assertTrue(citadel.founded)
        assertEquals(2, citadel.language)
        assertEquals(listOf(1, 1, 1), listOf(citadel.keep.tier, citadel.storehouse.tier, citadel.battlefield.tier))
        assertEquals(CitadelBuildingType.WOODCUTTER.id to 1, citadel.plots[0].type to citadel.plots[0].tier)
        assertTrue(citadel.plots.drop(1).all { it.type == 0 && it.tier == 0 })
        assertEquals(0 to true, citadel.layout to citadel.daytime)
        assertNull(citadel.schedule.nextTickMinute)
        assertEquals(2, citadel.signpostViewing)
        assertEquals(planRevision + 1, citadel.planRevision)
        assertFalse(CitadelRules.onProbation(clan.members.getValue(member)))
        assertTrue(CitadelRules.onProbation(clan.members.getValue("late")))
    }

    @Test
    fun `a language the clan setting cannot hold founds in the default language`() {
        val clan = Clan(name = "Fresh", leaderUsername = "owner")
        CitadelRules.found(clan, listOf("owner"), language = 8)
        assertEquals(0, clan.citadel.language)
    }

    private fun lock(clan: Clan, resource: CitadelResource): CitadelPlotLock = CitadelPlotLock.of(clan.citadel, resource)

    @Test
    fun `an armed lock locks its plot at the goal and every target lock clears once all targets are met`() {
        val clan = clan()
        val ledger = CitadelBatchLedger()
        CitadelRules.setGoal(clan.citadel, CitadelResource.TIMBER, 100)
        CitadelRules.setGoal(clan.citadel, CitadelResource.STONE, 100)
        CitadelRules.setPlotLock(clan.citadel, CitadelResource.TIMBER, CitadelPlotLock.ARMED)
        CitadelRules.setPlotLock(clan.citadel, CitadelResource.STONE, CitadelPlotLock.ARMED)
        CitadelRules.setPlotLock(clan.citadel, CitadelResource.MINIONS, CitadelPlotLock.MANUAL)

        CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, 9_900L), ledger)
        assertEquals(CitadelPlotLock.ARMED, lock(clan, CitadelResource.TIMBER))
        CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, 100L), ledger)
        assertEquals(CitadelPlotLock.REACHED, lock(clan, CitadelResource.TIMBER))
        assertEquals(CitadelPlotLock.ARMED, lock(clan, CitadelResource.STONE))

        CitadelRules.contribute(clan, member, contribution(CitadelResource.STONE, 10_000L, slot = mineSlot), ledger)

        assertEquals(CitadelPlotLock.NONE, lock(clan, CitadelResource.TIMBER))
        assertEquals(CitadelPlotLock.NONE, lock(clan, CitadelResource.STONE))
        assertEquals(CitadelPlotLock.MANUAL, lock(clan, CitadelResource.MINIONS))
    }

    @Test
    fun `a lock can't be armed once every target is met`() {
        val clan = clan()
        CitadelRules.setGoal(clan.citadel, CitadelResource.TIMBER, 100)
        CitadelRules.addToPool(clan, CitadelResource.TIMBER, 15_000L)

        assertEquals(CitadelRules.TARGETS_MET, assertIs<ClanDecision.Denied>(CitadelRules.judgePlotLock(clan, "owner", CitadelPlotLock.ARMED)).message)
        assertEquals(ClanDecision.Allowed, CitadelRules.judgePlotLock(clan, "owner", CitadelPlotLock.MANUAL))
    }

    @Test
    fun `clearing a reached resource's goal unlocks its plot`() {
        val clan = clan()
        CitadelRules.setGoal(clan.citadel, CitadelResource.TIMBER, 100)
        CitadelRules.setGoal(clan.citadel, CitadelResource.STONE, 100)
        CitadelRules.setPlotLock(clan.citadel, CitadelResource.TIMBER, CitadelPlotLock.ARMED)
        CitadelRules.setPlotLock(clan.citadel, CitadelResource.STONE, CitadelPlotLock.ARMED)
        CitadelRules.addToPool(clan, CitadelResource.TIMBER, 10_000L)
        CitadelRules.settleLocks(clan.citadel)
        assertEquals(CitadelPlotLock.REACHED, lock(clan, CitadelResource.TIMBER))

        CitadelRules.setGoal(clan.citadel, CitadelResource.TIMBER, 0)

        assertEquals(CitadelPlotLock.NONE, lock(clan, CitadelResource.TIMBER))
        assertEquals(CitadelPlotLock.ARMED, lock(clan, CitadelResource.STONE))
        CitadelRules.setGoal(clan.citadel, CitadelResource.STONE, 0)
        assertEquals(CitadelPlotLock.ARMED, lock(clan, CitadelResource.STONE))
    }

    @Test
    fun `a helper pool edit and its revert settle the plot locks`() {
        val clan = clan()
        CitadelRules.setGoal(clan.citadel, CitadelResource.TIMBER, 100)
        CitadelRules.setGoal(clan.citadel, CitadelResource.STONE, 100)
        CitadelRules.setPlotLock(clan.citadel, CitadelResource.TIMBER, CitadelPlotLock.ARMED)

        val edited = CitadelHelper.edited(clan.citadel, ClanAction.StaffEditCitadel(clan.name, CitadelHelperField.RESOURCE, CitadelResource.TIMBER.index, 10_000L))
        assertEquals(CitadelPlotLock.REACHED.value, edited.plotLocks[CitadelResource.TIMBER.lockSlot])
        assertEquals(CitadelPlotLock.ARMED, lock(clan, CitadelResource.TIMBER))

        val met = clan()
        CitadelRules.setGoal(met.citadel, CitadelResource.TIMBER, 100)
        CitadelRules.setGoal(met.citadel, CitadelResource.STONE, 100)
        CitadelRules.addToPool(met, CitadelResource.TIMBER, 10_000L)
        CitadelRules.addToPool(met, CitadelResource.STONE, 10_000L)
        val short = CitadelHelper.edited(met.citadel, ClanAction.StaffEditCitadel(met.name, CitadelHelperField.RESOURCE, CitadelResource.STONE.index, 0L))
        CitadelPlotLock.set(short, CitadelResource.TIMBER, CitadelPlotLock.REACHED)

        val reverted = CitadelHelper.reverted(short, nowMinute = 0L)
        assertEquals(CitadelPlotLock.NONE.value, reverted.plotLocks[CitadelResource.TIMBER.lockSlot])
    }

    @Test
    fun `lock slots follow the client's varclan bit order`() {
        val citadel = clan().citadel
        for (resource in CitadelResource.entries) CitadelPlotLock.set(citadel, resource, CitadelPlotLock.MANUAL)
        assertEquals(List(ClanCitadel.RESOURCES) { CitadelPlotLock.MANUAL.value }, citadel.plotLocks)
        assertEquals(CitadelResource.entries.size, CitadelResource.entries.map { it.lockSlot }.toSet().size)
    }

    @Test
    fun `a locked plot refuses contributions and production until it is unlocked`() {
        val clan = clan()
        val ledger = CitadelBatchLedger()
        CitadelRules.addToPool(clan, CitadelResource.ORE, 1_000L)
        CitadelRules.addToPool(clan, CitadelResource.CHARCOAL, 1_000L)
        CitadelRules.setPlotLock(clan.citadel, CitadelResource.TIMBER, CitadelPlotLock.MANUAL)
        CitadelRules.setPlotLock(clan.citadel, CitadelResource.BARS, CitadelPlotLock.MANUAL)

        val refused = assertIs<ClanDecision.Denied>(CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, 100L), ledger))
        assertEquals(CitadelRules.PLOT_LOCKED, refused.message)
        assertEquals(CitadelRules.PLOT_LOCKED, assertIs<ClanDecision.Denied>(CitadelRules.judgeConsumeAndProduce(clan, member, smelt(1))).message)
        assertEquals(CitadelRules.PLOT_LOCKED, assertIs<ClanDecision.Denied>(CitadelRules.consumeAndProduce(clan, member, smelt(1), ledger)).message)
        assertEquals(listOf(0L, 1_000L, 0L), pool(clan, CitadelResource.TIMBER, CitadelResource.ORE, CitadelResource.BARS))
        assertIs<ClanDecision.Contributed>(CitadelRules.contribute(clan, member, contribution(CitadelResource.STONE, 100L, slot = mineSlot), ledger))

        CitadelRules.setPlotLock(clan.citadel, CitadelResource.TIMBER, CitadelPlotLock.NONE)
        assertIs<ClanDecision.Contributed>(CitadelRules.contribute(clan, member, contribution(CitadelResource.TIMBER, 100L), ledger))
    }

    @Test
    fun `goals need the gathering permission, the keep tier and presence in the clan's own citadel`() {
        val clan = clan()
        clan.citadel.keep.tier = 2

        assertEquals(CitadelRules.NO_GOAL_PERMISSION, assertIs<ClanDecision.Denied>(CitadelRules.judgeGoal(clan, member, clan.name, CitadelResource.TIMBER, 20_000)).message)
        assertEquals(CitadelRules.OUTSIDE_CITADEL_GOAL, assertIs<ClanDecision.Denied>(CitadelRules.judgeGoal(clan, "owner", null, CitadelResource.TIMBER, 20_000)).message)
        assertEquals(CitadelRules.goalTierMessage(CitadelResource.CHARCOAL), assertIs<ClanDecision.Denied>(CitadelRules.judgeGoal(clan, "owner", clan.name, CitadelResource.CHARCOAL, 1)).message)
        assertEquals(CitadelRules.BAD_GOAL, assertIs<ClanDecision.Denied>(CitadelRules.judgeGoal(clan, "owner", clan.name, CitadelResource.TIMBER, -1)).message)
        assertEquals(ClanDecision.Allowed, CitadelRules.judgeGoal(clan, "owner", clan.name, CitadelResource.STONE, 20_000))
        assertEquals(CitadelRules.NO_GOAL, assertIs<ClanDecision.Denied>(CitadelRules.judgePrimaryTarget(clan, "owner", clan.name, CitadelResource.STONE)).message)
    }

    @Test
    fun `clearing the primary target's goal clears the primary target`() {
        val citadel = clan().citadel
        CitadelRules.setGoal(citadel, CitadelResource.STONE, 500)
        citadel.primaryTarget = CitadelResource.STONE.id

        CitadelRules.setGoal(citadel, CitadelResource.TIMBER, 0)
        assertEquals(CitadelResource.STONE.id, citadel.primaryTarget)
        CitadelRules.setGoal(citadel, CitadelResource.STONE, 0)
        assertEquals(CitadelRules.NO_PRIMARY_TARGET, citadel.primaryTarget)
    }

    @Test
    fun `players can arm, manually lock and unlock a plot but never set the reached state`() {
        val clan = clan()
        for (lock in listOf(CitadelPlotLock.NONE, CitadelPlotLock.ARMED, CitadelPlotLock.MANUAL)) assertEquals(ClanDecision.Allowed, CitadelRules.judgePlotLock(clan, "owner", lock))
        assertEquals(CitadelRules.BAD_LOCK, assertIs<ClanDecision.Denied>(CitadelRules.judgePlotLock(clan, "owner", CitadelPlotLock.REACHED)).message)
        assertEquals(CitadelRules.NO_LOCK_PERMISSION, assertIs<ClanDecision.Denied>(CitadelRules.judgePlotLock(clan, member, CitadelPlotLock.MANUAL)).message)
    }

    private val now = 30_000_000L
    private val admin = "admin"

    private fun ordersClan(keepTier: Int = 3): Clan {
        val clan = Clan(name = "Orders", leaderUsername = "owner")
        clan.members["owner"] = ClanMemberData(rank = ClanRank.OWNER)
        clan.members[admin] = ClanMemberData(rank = ClanRank.ADMIN)
        clan.members[member] = ClanMemberData(rank = ClanRank.RECRUIT)
        clan.citadel = ClanCitadel().apply {
            founded = true
            keep = CitadelBuilding().also { it.tier = keepTier }
            storehouse = CitadelBuilding().also { it.tier = 1 }
            battlefield = CitadelBuilding().also { it.tier = 1 }
            plots[0] = CitadelPlot().also { it.type = CitadelBuildingType.WOODCUTTER.id; it.tier = 2 }
            plots[1] = CitadelPlot().also { it.type = CitadelBuildingType.MINE.id; it.tier = 1 }
            schedule.nextTickMinute = now + CitadelTick.WEEK_MINUTES
            planRevision = 5
        }
        return clan
    }

    private fun upgrade(clan: Clan, slot: Int, type: CitadelBuildingType? = null, revision: Long = clan.citadel.planRevision) =
        ClanAction.QueueBuildingUpgrade(slot, type, revision)

    private fun downgrade(clan: Clan, slot: Int, down: Int) = ClanAction.SetBuildingDowngrade(slot, down, clan.citadel.planRevision)

    private fun queue(clan: Clan, actor: String, action: ClanAction.QueueBuildingUpgrade, upkeep: Boolean = false) =
        CitadelRules.queueUpgrade(clan, actor, action, now, TestCitadelTables, upkeep)

    private fun refusal(decision: ClanDecision): String = assertIs<ClanDecision.Denied>(decision).message

    private val woodcutterPlot = CitadelSlot.FIRST_PLOT
    private val minePlot = CitadelSlot.FIRST_PLOT + 1
    private val emptyPlot = CitadelSlot.FIRST_PLOT + 2

    @Test
    fun `within six hours of the tick only the owner may order, and a dormant schedule counts as within`() {
        val clan = ordersClan()
        clan.citadel.schedule.nextTickMinute = now + CitadelRules.OWNER_WINDOW_MINUTES - 1

        assertEquals(CitadelRules.OWNER_WINDOW, refusal(CitadelRules.judgeUpgrade(clan, admin, upgrade(clan, CitadelSlot.STOREHOUSE), now, TestCitadelTables)))
        assertEquals(ClanDecision.Allowed, CitadelRules.judgeUpgrade(clan, "owner", upgrade(clan, CitadelSlot.STOREHOUSE), now, TestCitadelTables))

        clan.citadel.schedule.nextTickMinute = now + CitadelRules.OWNER_WINDOW_MINUTES
        assertEquals(ClanDecision.Allowed, CitadelRules.judgeUpgrade(clan, admin, upgrade(clan, CitadelSlot.STOREHOUSE), now, TestCitadelTables))

        clan.citadel.schedule.nextTickMinute = null
        assertEquals(CitadelRules.OWNER_WINDOW, refusal(CitadelRules.judgeUpgrade(clan, admin, upgrade(clan, CitadelSlot.STOREHOUSE), now, TestCitadelTables)))
        assertEquals(CitadelRules.OWNER_WINDOW, refusal(CitadelRules.judgeDowngrade(clan, admin, downgrade(clan, CitadelSlot.KEEP, 1), now, TestCitadelTables)))
        assertEquals(ClanDecision.Allowed, CitadelRules.judgeDowngrade(clan, "owner", downgrade(clan, CitadelSlot.KEEP, 1), now, TestCitadelTables))
    }

    @Test
    fun `upgrades need the upgrade permission and downgrades the downgrade permission`() {
        val clan = ordersClan()
        assertEquals(CitadelRules.NO_BUILD_PERMISSION, refusal(CitadelRules.judgeUpgrade(clan, member, upgrade(clan, CitadelSlot.STOREHOUSE), now, TestCitadelTables)))
        assertEquals(CitadelRules.NO_BUILD_PERMISSION, refusal(CitadelRules.judgeDowngrade(clan, member, downgrade(clan, CitadelSlot.KEEP, 1), now, TestCitadelTables)))

        clan.permissions.downgradeCitadel.remove(ClanRank.ADMIN)
        assertEquals(ClanDecision.Allowed, CitadelRules.judgeUpgrade(clan, admin, upgrade(clan, CitadelSlot.STOREHOUSE), now, TestCitadelTables))
        assertEquals(CitadelRules.NO_BUILD_PERMISSION, refusal(CitadelRules.judgeDowngrade(clan, admin, downgrade(clan, CitadelSlot.KEEP, 1), now, TestCitadelTables)))
        assertEquals(ClanDecision.Allowed, CitadelRules.judgeDowngrade(clan, "owner", downgrade(clan, CitadelSlot.KEEP, 1), now, TestCitadelTables))
    }

    @Test
    fun `the owner and a jmod always hold the build permissions and the owner window`() {
        val clan = ordersClan()
        val jmod = "jmod"
        clan.members[jmod] = ClanMemberData(rank = ClanRank.JMOD)
        for (rank in listOf(ClanRank.OWNER, ClanRank.JMOD)) {
            clan.permissions.upgradeCitadel.remove(rank)
            clan.permissions.downgradeCitadel.remove(rank)
        }
        for (schedule in listOf(now + CitadelRules.OWNER_WINDOW_MINUTES - 1, null)) {
            clan.citadel.schedule.nextTickMinute = schedule
            for (actor in listOf("owner", jmod)) {
                assertEquals(ClanDecision.Allowed, CitadelRules.judgeUpgrade(clan, actor, upgrade(clan, CitadelSlot.STOREHOUSE), now, TestCitadelTables))
                assertEquals(ClanDecision.Allowed, CitadelRules.judgeDowngrade(clan, actor, downgrade(clan, CitadelSlot.KEEP, 1), now, TestCitadelTables))
            }
        }
    }

    @Test
    fun `an order against a stale build list is refused and changes nothing`() {
        val clan = ordersClan()
        val stale = upgrade(clan, CitadelSlot.STOREHOUSE, revision = clan.citadel.planRevision - 1)

        assertEquals(CitadelRules.STALE_PLAN, refusal(queue(clan, "owner", stale)))
        assertTrue(clan.citadel.buildQueue.isEmpty())
        assertEquals(5, clan.citadel.planRevision)

        assertEquals(ClanDecision.Allowed, queue(clan, "owner", upgrade(clan, CitadelSlot.STOREHOUSE)))
        assertEquals(6, clan.citadel.planRevision)
        assertEquals(CitadelRules.STALE_PLAN, refusal(queue(clan, "owner", upgrade(clan, CitadelSlot.BATTLEFIELD, revision = 5))))
    }

    @Test
    fun `the storehouse and the battlefield exclude each other and at most two plots upgrade a week`() {
        val clan = ordersClan(keepTier = 7)
        clan.citadel.storehouse.tier = 2
        clan.citadel.battlefield.tier = 2
        assertEquals(ClanDecision.Allowed, queue(clan, "owner", upgrade(clan, CitadelSlot.STOREHOUSE)))
        assertEquals(CitadelRules.CANCEL_STOREHOUSE, refusal(queue(clan, "owner", upgrade(clan, CitadelSlot.BATTLEFIELD))))

        assertEquals(ClanDecision.Allowed, queue(clan, "owner", upgrade(clan, woodcutterPlot)))
        assertEquals(ClanDecision.Allowed, queue(clan, "owner", upgrade(clan, minePlot)))
        assertEquals(CitadelRules.CANCEL_PLOT, refusal(queue(clan, "owner", upgrade(clan, emptyPlot, CitadelBuildingType.KILN))))
        assertEquals(CitadelRules.CANCEL_PLOT, refusal(CitadelRules.judgeBuy(clan, "owner", CitadelBuildingType.KILN, clan.citadel.planRevision, now, TestCitadelTables)))
        assertEquals(CitadelRules.ALREADY_UPGRADING, refusal(queue(clan, "owner", upgrade(clan, minePlot))))
        assertTrue(CitadelQueue.grouped(clan.citadel.buildQueue, TestCitadelTables))
    }

    @Test
    fun `a new plot takes an empty visible slot, an unlocked type and one plot per type`() {
        val clan = ordersClan(keepTier = 1)
        assertEquals(CitadelRules.typeLockedMessage(CitadelBuildingType.MINE), refusal(CitadelRules.judgeBuy(clan, "owner", CitadelBuildingType.MINE, clan.citadel.planRevision, now, TestCitadelTables)))

        clan.citadel.plots[1] = CitadelPlot()
        clan.citadel.keep.tier = 2
        assertEquals(CitadelRules.PLOT_UNAVAILABLE, refusal(queue(clan, "owner", upgrade(clan, emptyPlot, CitadelBuildingType.MINE))))
        assertEquals(CitadelRules.PLOT_TAKEN, refusal(queue(clan, "owner", upgrade(clan, woodcutterPlot, CitadelBuildingType.MINE))))
        assertEquals(CitadelRules.DUPLICATE_PLOT, refusal(queue(clan, "owner", upgrade(clan, minePlot, CitadelBuildingType.WOODCUTTER))))

        assertEquals(ClanDecision.Allowed, queue(clan, "owner", upgrade(clan, minePlot, CitadelBuildingType.MINE)))
        assertEquals(CitadelBuildingType.MINE.id, clan.citadel.plots[1].type)
        assertEquals(0, clan.citadel.plots[1].tier)
        assertEquals(listOf(CitadelQueue.upgradeJob(TestCitadelTables, minePlot)), clan.citadel.buildQueue)
        assertEquals(CitadelRules.ALREADY_UPGRADING, refusal(queue(clan, "owner", upgrade(clan, minePlot))))

        val cancel = ClanAction.CancelBuildingUpgrade(requireNotNull(CitadelQueue.upgradeJob(TestCitadelTables, minePlot)), expectedPlanRevision = clan.citadel.planRevision)
        assertEquals(ClanDecision.Allowed, CitadelRules.cancelUpgrade(clan, "owner", cancel, now, TestCitadelTables, upkeep = false))
        assertEquals(0, clan.citadel.plots[1].type)
        assertTrue(clan.citadel.buildQueue.isEmpty())
    }

    @Test
    fun `an upgrade must meet the requirement tables and never pass the keep`() {
        val clan = ordersClan(keepTier = 1)
        clan.citadel.plots[0].tier = 1
        val refused = refusal(queue(clan, "owner", upgrade(clan, woodcutterPlot)))
        assertEquals(CitadelRules.UNMET_REQUIREMENTS + "Your citadel is one tier too low.", refused)

        clan.citadel.keep.tier = 3
        clan.citadel.plots[0].tier = 3
        assertEquals(CitadelRules.ABOVE_KEEP, refusal(queue(clan, "owner", upgrade(clan, woodcutterPlot))))
    }

    @Test
    fun `downgrades step down, clamp at the woodcutter and core floor and respect the walls`() {
        val clan = ordersClan()
        assertEquals(CitadelRules.WALLS_REQUIREMENT, refusal(CitadelRules.judgeDowngrade(clan, "owner", downgrade(clan, minePlot, 1), now, TestCitadelTables)))

        clan.citadel.keep.tier = 2
        clan.citadel.plots[0].tier = 3
        assertEquals(ClanDecision.Allowed, CitadelRules.setDowngrade(clan, "owner", downgrade(clan, woodcutterPlot, 5), now, TestCitadelTables, upkeep = false))
        assertEquals(2, clan.citadel.plots[0].down)
        assertEquals(CitadelRules.CANNOT_DOWNGRADE, refusal(CitadelRules.judgeDowngrade(clan, "owner", downgrade(clan, woodcutterPlot, 3), now, TestCitadelTables)))
        assertEquals(listOf(CitadelQueue.downgradeJob(TestCitadelTables, woodcutterPlot)), clan.citadel.buildQueue)
        assertEquals(CitadelRules.CANNOT_UPGRADE, refusal(queue(clan, "owner", upgrade(clan, woodcutterPlot))))

        assertEquals(CitadelRules.CANNOT_DOWNGRADE, refusal(CitadelRules.judgeDowngrade(clan, "owner", downgrade(clan, CitadelSlot.STOREHOUSE, 1), now, TestCitadelTables)))

        assertEquals(ClanDecision.Allowed, CitadelRules.setDowngrade(clan, "owner", downgrade(clan, woodcutterPlot, 0), now, TestCitadelTables, upkeep = false))
        assertEquals(0, clan.citadel.plots[0].down)
        assertTrue(clan.citadel.buildQueue.isEmpty())
        assertEquals(CitadelRules.NO_DOWNGRADE, refusal(CitadelRules.judgeDowngrade(clan, "owner", downgrade(clan, woodcutterPlot, 0), now, TestCitadelTables)))
    }

    @Test
    fun `losing a building or the keep's plots asks for the loss confirm`() {
        val clan = ordersClan(keepTier = 2)
        clan.citadel.keep.tier = 3
        assertTrue(CitadelRules.downgradeLoses(clan.citadel, minePlot, 1))
        assertFalse(CitadelRules.downgradeLoses(clan.citadel, woodcutterPlot, 1))
        assertFalse(CitadelRules.downgradeLoses(clan.citadel, CitadelSlot.KEEP, 1))

        clan.citadel.plots[2] = CitadelPlot().also { it.type = CitadelBuildingType.KILN.id; it.tier = 1 }
        assertTrue(CitadelRules.downgradeLoses(clan.citadel, CitadelSlot.KEEP, 1))
    }

    @Test
    fun `no order ever queues an upkeep job while upkeep is off`() {
        val clan = ordersClan(keepTier = 7)
        assertEquals(ClanDecision.Allowed, queue(clan, "owner", upgrade(clan, CitadelSlot.STOREHOUSE)))
        assertEquals(ClanDecision.Allowed, queue(clan, "owner", upgrade(clan, emptyPlot, CitadelBuildingType.KILN)))
        assertEquals(ClanDecision.Allowed, CitadelRules.setDowngrade(clan, "owner", downgrade(clan, CitadelSlot.KEEP, 1), now, TestCitadelTables, upkeep = false))

        assertEquals(3, clan.citadel.buildQueue.size)
        assertTrue(clan.citadel.buildQueue.none { CitadelJobKind.of(it) == CitadelJobKind.UPKEEP })
        assertTrue(CitadelQueue.grouped(clan.citadel.buildQueue, TestCitadelTables))

        assertEquals(ClanDecision.Allowed, queue(clan, "owner", upgrade(clan, minePlot), upkeep = true))
        assertEquals(CitadelSlot.BUILDINGS.count { CitadelSlot.tier(clan.citadel, it) > 0 }, clan.citadel.buildQueue.count { CitadelJobKind.of(it) == CitadelJobKind.UPKEEP })
        assertTrue(CitadelQueue.grouped(clan.citadel.buildQueue, TestCitadelTables))
    }
}
