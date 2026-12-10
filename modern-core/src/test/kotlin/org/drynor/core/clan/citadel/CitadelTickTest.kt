package org.drynor.core.clan.citadel

import kotlinx.serialization.json.Json
import org.drynor.core.model.CitadelCustomisation
import org.drynor.core.model.CitadelCycle
import org.drynor.core.model.CitadelPlot
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanCitadel
import org.drynor.core.model.ClanMemberData
import org.drynor.core.model.ClanRank
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CitadelTickTest {

    private val tickMinute = 29_000_000L

    private val tables = object : CitadelTables by TestCitadelTables {
        override fun upgradeCost(type: CitadelBuildingType, tier: Int): List<Int> =
            listOf(100 * tier, 50 * tier, 20 * tier, 10 * tier, 10 * tier, 5 * tier)

        override fun upkeepCost(type: CitadelBuildingType, tier: Int): List<Int> =
            listOf(10 * tier, 5 * tier, 2 * tier, 0, 0, 0)

        override fun npcCoord(layout: Int, tier: Int, param: Int): CitadelCoord? =
            if (param in CitadelHotspots.COORD_PARAMS.values) CitadelCoord(37, 35, 0) else TestCitadelTables.npcCoord(layout, tier, param)
    }

    private fun fountain(citadel: ClanCitadel, number: Int, destination: CitadelDestination, grade: Int, options: List<Int> = listOf(1, 0, 0)): Int {
        citadel.customSlots[number - 1].apply {
            type = CitadelCustomType.FOUNTAIN.id
            tier = grade
            hotspot = CitadelCustomisations.MAP_HOTSPOT
            this.destination = destination.id
            this.options = options.toMutableList()
        }
        val job = requireNotNull(CitadelQueue.customJob(tables, number, CitadelJobKind.UPGRADE))
        CitadelQueue.insert(citadel, job, tables)
        return job
    }

    private val defaultKeys = CitadelGate.parse("")
    private val everyKey = CitadelGate.parse("upkeep,dilapidation,spoilage,visitors")

    private fun economy(gate: CitadelGate = defaultKeys) = CitadelTickEconomy(gate)

    private fun job(slot: Int, kind: CitadelJobKind): Int = requireNotNull(CitadelQueue.job(tables, slot, kind))

    private fun encoded(citadel: ClanCitadel): String = Json.encodeToString(ClanCitadel.serializer(), citadel)

    private fun tiers(citadel: ClanCitadel): List<Int> = CitadelSlot.BUILDINGS.map { CitadelSlot.tier(citadel, it) }

    private fun due(): ClanCitadel = ClanCitadel().apply {
        founded = true
        schedule.nextTickMinute = tickMinute
        schedule.cycleId = 4
        schedule.movedThisCycle = true
        cycle.visitorCount = 3
        cycle.visitors += listOf("a", "b", "c")
        cycle.plotUpgrades = 2
        cycle.storehouseOrBattlefieldUpgraded = true
        helperBackup = ClanCitadel()
    }

    private fun tierTwo(): ClanCitadel = due().apply {
        keep.tier = 2
        storehouse.tier = 1
        battlefield.tier = 1
        plots[0] = CitadelPlot().also { it.type = CitadelBuildingType.WOODCUTTER.id; it.tier = 1 }
        plots[1] = CitadelPlot().also { it.type = CitadelBuildingType.MINE.id; it.tier = 1 }
        cycle = CitadelCycle()
    }

    private fun random(seed: Int, upkeep: Boolean): ClanCitadel {
        val random = Random(seed)
        val citadel = ClanCitadel().apply {
            founded = true
            schedule.nextTickMinute = tickMinute
            keep.tier = random.nextInt(CitadelTables.MIN_TIER, CitadelTables.MAX_TIER + 1)
            storehouse.tier = random.nextInt(CitadelTables.MIN_TIER, keep.tier + 1)
            battlefield.tier = random.nextInt(CitadelTables.MIN_TIER, keep.tier + 1)
            val types = (CitadelBuildingType.PLOTS - CitadelBuildingType.WOODCUTTER).shuffled(random).iterator()
            for (index in 0 until CitadelTables.plotSlots(keep.tier)) {
                if (index > 0 && (random.nextBoolean() || !types.hasNext())) continue
                plots[index] = CitadelPlot().also {
                    it.type = if (index == 0) CitadelBuildingType.WOODCUTTER.id else types.next().id
                    it.tier = random.nextInt(CitadelTables.MIN_TIER, keep.tier + 1)
                    it.partPay = MutableList(ClanCitadel.PART_PAY_RESOURCES) { random.nextInt(0, 300) }
                }
            }
            keep.partPay = MutableList(ClanCitadel.PART_PAY_RESOURCES) { random.nextInt(0, 300) }
            resources = MutableList(ClanCitadel.RESOURCES) { if (random.nextInt(4) == 0) 0L else random.nextLong(0L, 2_000_000L) }
            cycle.visitorCount = if (random.nextBoolean()) 0 else random.nextInt(0, 60)
        }
        for (slot in CitadelSlot.BUILDINGS) {
            if (CitadelSlot.tier(citadel, slot) <= 0) continue
            when (random.nextInt(3)) {
                0 -> if (CitadelSlot.maximumDown(citadel, slot) > 0) {
                    CitadelSlot.setDown(citadel, slot, random.nextInt(1, CitadelSlot.maximumDown(citadel, slot) + 1))
                    CitadelQueue.insert(citadel, job(slot, CitadelJobKind.DOWNGRADE), tables)
                }
                1 -> if (CitadelSlot.tier(citadel, slot) < CitadelTables.MAX_TIER) CitadelQueue.insert(citadel, job(slot, CitadelJobKind.UPGRADE), tables)
            }
        }
        CitadelQueue.maintainUpkeep(citadel, tables, upkeep)
        return citadel
    }

    @Test
    fun `a tick advances the cycle once, clears the visitors, weekly limits and helper backup and goes dormant`() {
        val citadel = due()

        assertNotNull(CitadelTick.run(citadel, tickMinute, tables))

        assertEquals(5L, citadel.schedule.cycleId)
        assertEquals(tickMinute, citadel.schedule.lastTickMinute)
        assertNull(citadel.schedule.nextTickMinute)
        assertFalse(citadel.schedule.movedThisCycle)
        assertEquals(0, citadel.cycle.visitorCount)
        assertTrue(citadel.cycle.visitors.isEmpty())
        assertEquals(0, citadel.cycle.plotUpgrades)
        assertFalse(citadel.cycle.storehouseOrBattlefieldUpgraded)
        assertNull(citadel.helperBackup)
    }

    @Test
    fun `a repeated tick for the same or an earlier minute changes nothing`() {
        for (seed in 0 until 50) {
            val citadel = random(seed, upkeep = false)
            CitadelTick.run(citadel, tickMinute, tables, economy())
            citadel.schedule.nextTickMinute = tickMinute
            val after = encoded(citadel)

            assertNull(CitadelTick.run(citadel, tickMinute, tables, economy()))
            assertNull(CitadelTick.run(citadel, tickMinute - 1, tables, economy(everyKey)))

            assertEquals(after, encoded(citadel), "seed $seed")
        }
    }

    @Test
    fun `a tick without the tick key never lowers a tier or spends the pool`() {
        val citadel = CitadelPreset.MAX.seed(due())
        citadel.resources[0] = 12_345L
        citadel.buildQueue += job(CitadelSlot.KEEP, CitadelJobKind.DOWNGRADE)
        CitadelSlot.setDown(citadel, CitadelSlot.KEEP, 2)
        val tiers = tiers(citadel)

        CitadelTick.run(citadel, tickMinute, tables)

        assertEquals(tiers, tiers(citadel))
        assertEquals(12_345L, citadel.resources[0])
    }

    @Test
    fun `with every degradation key off a tick only lowers what was ordered down and only spends what upgrades take`() {
        for (seed in 0 until 300) {
            val citadel = random(seed, upkeep = false)
            val before = citadel.copy()
            val ordered = CitadelSlot.BUILDINGS.filter { CitadelQueue.downgradeJob(tables, it) in before.buildQueue }.toSet()

            val report = assertNotNull(CitadelTick.run(citadel, tickMinute, tables, economy()))

            for (slot in CitadelSlot.BUILDINGS) {
                val was = CitadelSlot.tier(before, slot)
                val now = CitadelSlot.tier(citadel, slot)
                if (slot in ordered) assertTrue(now == CitadelSlot.remainingTier(before, slot) || (CitadelSlot.KEEP in ordered && now == 0), "seed $seed slot $slot")
                else assertTrue(now >= was || CitadelSlot.KEEP in ordered, "seed $seed slot $slot lost a tier")
                assertFalse(CitadelSlot.dilapidated(citadel, slot) || CitadelSlot.debt(citadel, slot), "seed $seed slot $slot")
                assertEquals(0, CitadelSlot.down(citadel, slot), "seed $seed slot $slot")
                assertTrue(CitadelSlot.partPay(citadel, slot)?.all { it >= 0 } != false, "seed $seed slot $slot")
            }
            for (slot in CitadelSlot.BUILDINGS) {
                if (slot in ordered || CitadelSlot.tier(citadel, slot) < CitadelSlot.tier(before, slot)) continue
                val partPay = CitadelSlot.partPay(before, slot) ?: continue
                val fundings = report.fundings.filter { tables.job(it.job)?.slot == slot }
                val expected: List<Int> = if (fundings.any { it.job in report.built }) List(partPay.size) { 0 }
                else partPay.indices.map { column -> partPay[column] + fundings.sumOf { it.spent.getOrElse(column) { 0 } } }
                assertEquals(expected, CitadelSlot.partPay(citadel, slot)?.toList(), "seed $seed slot $slot part-pay")
            }
            assertTrue(citadel.buildQueue.none { CitadelQueue.groupOf(tables, it) == CitadelQueue.Group.UPKEEP }, "seed $seed")
            assertFalse(citadel.schedule.locked)
            assertEquals(0, citadel.schedule.missedUpkeepStreak)
            assertTrue(report.missedUpkeep.isEmpty())

            for ((column, resource) in CitadelFunding.PAID.withIndex()) {
                val taken = report.fundings.sumOf { it.fromStock[column].toLong() } * CitadelResource.HUNDREDTHS_PER_UNIT
                assertEquals(before.resources[resource.index] - taken, citadel.resources[resource.index], "seed $seed $resource")
            }
            val minions = report.fundings.sumOf { funding -> funding.fromMinions.withIndex().sumOf { (column, units) -> units.toLong() * if (CitadelFunding.PAID[column] in setOf(CitadelResource.BARS, CitadelResource.PRECIOUS_BARS)) 3L else 1L } }
            assertEquals(before.resources[CitadelResource.MINIONS.index] - minions * CitadelResource.HUNDREDTHS_PER_UNIT, citadel.resources[CitadelResource.MINIONS.index], "seed $seed minions")
            for (resource in CitadelResource.entries - CitadelFunding.PAID.toSet() - CitadelResource.MINIONS) {
                assertEquals(before.resources[resource.index], citadel.resources[resource.index], "seed $seed $resource")
            }
            assertTrue(citadel.resources.all { it >= 0L }, "seed $seed")
        }
    }

    @Test
    fun `an upgrade's part-pay plus what is still short is its cost, and a built job keeps none`() {
        for (seed in 0 until 300) {
            val citadel = random(seed, upkeep = false)
            val before = citadel.copy()

            val report = assertNotNull(CitadelTick.run(citadel, tickMinute, tables, economy()))

            for (funding in report.fundings) {
                val slot = assertNotNull(tables.job(funding.job)?.slot)
                for (column in funding.cost.indices) {
                    if (funding.paid[column] > funding.cost[column]) continue
                    assertEquals(funding.cost[column], funding.paid[column] + funding.spent[column] + funding.short[column], "seed $seed job ${funding.job}")
                }
                val partPay = assertNotNull(CitadelSlot.partPay(citadel, slot))
                if (funding.job in report.built) {
                    assertTrue(partPay.all { it == 0 }, "seed $seed job ${funding.job}")
                    assertEquals(CitadelSlot.tier(before, slot) + 1, CitadelSlot.tier(citadel, slot))
                    assertFalse(funding.job in citadel.buildQueue)
                } else {
                    assertEquals(funding.paid.indices.map { funding.paid[it] + funding.spent[it] }, partPay.take(funding.paid.size), "seed $seed job ${funding.job}")
                    assertTrue(funding.job in citadel.buildQueue)
                }
            }
        }
    }

    @Test
    fun `with the visitors key, no visitors and no stock a tick changes no tier, stock or part-pay`() {
        for (seed in 0 until 200) {
            val citadel = random(seed, upkeep = false)
            citadel.cycle.visitorCount = 0
            citadel.resources = MutableList(ClanCitadel.RESOURCES) { 0L }
            citadel.buildQueue.removeAll { CitadelQueue.groupOf(tables, it) == CitadelQueue.Group.DOWNGRADES }
            for (slot in CitadelSlot.BUILDINGS) CitadelSlot.setDown(citadel, slot, 0)
            val before = citadel.copy()

            CitadelTick.run(citadel, tickMinute, tables, economy(CitadelGate.parse("visitors")))

            assertEquals(tiers(before), tiers(citadel), "seed $seed")
            assertEquals(before.resources, citadel.resources, "seed $seed")
            for (slot in CitadelSlot.BUILDINGS) assertEquals(CitadelSlot.partPay(before, slot), CitadelSlot.partPay(citadel, slot), "seed $seed slot $slot")
        }
    }

    @Test
    fun `a funded plot upgrade is built and spends only its cost`() {
        val citadel = tierTwo()
        citadel.cycle.visitorCount = 5
        citadel.resources[CitadelResource.TIMBER.index] = 1_000_000L
        citadel.resources[CitadelResource.STONE.index] = 1_000_000L
        citadel.resources[CitadelResource.BARS.index] = 1_000_000L
        citadel.resources[CitadelResource.RATIONS.index] = 1_000_000L
        citadel.resources[CitadelResource.CLOTH.index] = 1_000_000L
        citadel.resources[CitadelResource.PRECIOUS_BARS.index] = 1_000_000L
        val mine = CitadelSlot.FIRST_PLOT + 1
        CitadelQueue.insert(citadel, job(mine, CitadelJobKind.UPGRADE), tables)
        val cost = tables.upgradeCost(CitadelBuildingType.MINE, 2)

        val report = assertNotNull(CitadelTick.run(citadel, tickMinute, tables, economy()))

        assertEquals(listOf(job(mine, CitadelJobKind.UPGRADE)), report.built)
        assertEquals(2, CitadelSlot.tier(citadel, mine))
        assertTrue(citadel.buildQueue.isEmpty())
        for ((column, resource) in CitadelFunding.PAID.withIndex()) {
            assertEquals(1_000_000L - cost[column] * CitadelResource.HUNDREDTHS_PER_UNIT, citadel.resources[resource.index])
        }
        assertEquals(0, citadel.cycle.visitorCount)
    }

    @Test
    fun `visitor counts only hold back an upgrade while the visitors key is on`() {
        for ((setting, built) in listOf("" to true, "visitors" to false)) {
            val citadel = tierTwo()
            citadel.cycle.visitorCount = 0
            for (resource in CitadelFunding.PAID) citadel.resources[resource.index] = 1_000_000L
            val mine = job(CitadelSlot.FIRST_PLOT + 1, CitadelJobKind.UPGRADE)
            CitadelQueue.insert(citadel, mine, tables)

            val report = assertNotNull(CitadelTick.run(citadel, tickMinute, tables, economy(CitadelGate.parse(setting))))

            assertEquals(built, mine in report.built, "setting '$setting'")
            assertEquals(!built, mine in report.gated, "setting '$setting'")
        }
    }

    @Test
    fun `an upgrade above the walls is charged into part-pay and not built`() {
        val citadel = tierTwo()
        citadel.cycle.visitorCount = 5
        citadel.plots[1] = CitadelPlot().also { it.type = CitadelBuildingType.KILN.id; it.tier = 2 }
        citadel.resources[CitadelResource.TIMBER.index] = 1_000_000L
        val kiln = CitadelSlot.FIRST_PLOT + 1
        CitadelQueue.insert(citadel, job(kiln, CitadelJobKind.UPGRADE), tables)

        val report = assertNotNull(CitadelTick.run(citadel, tickMinute, tables, economy()))

        assertEquals(listOf(job(kiln, CitadelJobKind.UPGRADE)), report.partPaid)
        assertEquals(2, CitadelSlot.tier(citadel, kiln))
        assertEquals(tables.upgradeCost(CitadelBuildingType.KILN, 3)[0], citadel.plots[1].partPay[0])
        assertTrue(job(kiln, CitadelJobKind.UPGRADE) in citadel.buildQueue)
    }

    @Test
    fun `a gated plot upgrade does not use up the week's plot upgrades`() {
        val citadel = tierTwo()
        citadel.cycle.visitorCount = 5
        for (resource in CitadelFunding.PAID) citadel.resources[resource.index] = 1_000_000L
        citadel.plots[2] = CitadelPlot().also { it.type = CitadelBuildingType.KILN.id; it.tier = 1 }
        citadel.plots[3] = CitadelPlot().also { it.type = CitadelBuildingType.FURNACE.id; it.tier = 1 }
        val unreachable = listOf(CitadelSlot.FIRST_PLOT + 2, CitadelSlot.FIRST_PLOT + 3).map { job(it, CitadelJobKind.UPGRADE) }
        val mine = job(CitadelSlot.FIRST_PLOT + 1, CitadelJobKind.UPGRADE)
        citadel.buildQueue += unreachable + mine

        val report = assertNotNull(CitadelTick.run(citadel, tickMinute, tables, economy()))

        assertEquals(unreachable, report.gated)
        assertEquals(listOf(mine), report.built)
    }

    @Test
    fun `a customisation is funded after the structures, part-paid while short and leaves the queue at 100 percent`() {
        val citadel = tierTwo()
        citadel.cycle.visitorCount = 5
        citadel.resources[CitadelResource.TIMBER.index] = 150L * CitadelResource.HUNDREDTHS_PER_UNIT
        val customisation = assertNotNull(tables.job(fountain(citadel, 1, CitadelDestination.HOTSPOT_4X4_1, CitadelCustomisations.BASIC)))
        val slot = assertNotNull(CitadelSlot.customSlot(citadel, customisation))
        val cost = listOf(100, 0, 0, 0, 0, 0)
        val priced = CitadelTickEconomy(defaultKeys, customisationCost = { _, _, _ -> cost })

        val first = assertNotNull(CitadelTick.run(citadel, tickMinute, tables, priced))

        assertEquals(listOf(customisation.job), first.builtCustomisations)
        assertFalse(customisation.job in citadel.buildQueue)
        assertTrue(slot.partPay.all { it == 0 })
        assertEquals(50L * CitadelResource.HUNDREDTHS_PER_UNIT, citadel.resources[CitadelResource.TIMBER.index])

        citadel.schedule.nextTickMinute = tickMinute + CitadelTick.WEEK_MINUTES
        citadel.cycle.visitorCount = 5
        fountain(citadel, 1, CitadelDestination.HOTSPOT_4X4_2, CitadelCustomisations.BASIC)
        val second = assertNotNull(CitadelTick.run(citadel, tickMinute + CitadelTick.WEEK_MINUTES, tables, priced))

        assertEquals(listOf(customisation.job), second.partPaid)
        assertEquals(50, slot.partPay[0])
        assertTrue(customisation.job in citadel.buildQueue)
        assertEquals(0L, citadel.resources[CitadelResource.TIMBER.index])
    }

    @Test
    fun `a funded customisation is built at its destination and frees its slot, a reset restores the default for free`() {
        val citadel = tierTwo()
        citadel.cycle.visitorCount = 5
        val destination = CitadelDestination.HOTSPOT_4X4_1.id
        citadel.customisations += CitadelCustomisation().apply {
            this.destination = CitadelDestination.HOTSPOT_4X4_2.id
            type = CitadelCustomType.FOUNTAIN.id
            tier = CitadelCustomisations.BASIC
            options = mutableListOf(1, 0, 0)
        }
        citadel.resources[CitadelResource.STONE.index] = 25_000L * CitadelResource.HUNDREDTHS_PER_UNIT
        val build = assertNotNull(CitadelQueue.customJob(tables, 1, CitadelJobKind.UPGRADE))
        val reset = assertNotNull(CitadelQueue.customJob(tables, 2, CitadelJobKind.DOWNGRADE))
        citadel.customSlots[0].apply {
            type = CitadelCustomType.FOUNTAIN.id
            tier = CitadelCustomisations.BASIC
            hotspot = CitadelCustomisations.MAP_HOTSPOT
            this.destination = destination
            options = mutableListOf(1, 0, 0)
        }
        citadel.customSlots[1].apply {
            this.reset = true
            hotspot = CitadelCustomisations.MAP_HOTSPOT
            this.destination = CitadelDestination.HOTSPOT_4X4_2.id
        }
        CitadelQueue.insert(citadel, build, tables)
        CitadelQueue.insert(citadel, reset, tables)

        val report = assertNotNull(CitadelTick.run(citadel, tickMinute, tables, economy()))

        assertEquals(listOf(build), report.builtCustomisations)
        assertTrue(reset in report.downgraded)
        assertTrue(citadel.buildQueue.isEmpty())
        assertEquals(listOf(destination), citadel.customisations.map { it.destination })
        val built = citadel.customisations.single()
        assertEquals(CitadelCustomType.FOUNTAIN.id, built.type)
        assertEquals(listOf(1, 0, 0), built.options)
        assertTrue(citadel.customSlots.none(CitadelCustomisations::occupied))
        assertEquals(0L, citadel.resources[CitadelResource.STONE.index])
    }

    @Test
    fun `a customisation the keep tier no longer allows waits unpaid and a lower grade never replaces a higher one`() {
        val citadel = CitadelPreset.MAX.seed(due())
        citadel.keep.tier = 6
        citadel.cycle.visitorCount = 50
        for (resource in CitadelFunding.PAID) citadel.resources[resource.index] = 1_000_000L * CitadelResource.HUNDREDTHS_PER_UNIT
        citadel.customisations += CitadelCustomisation().apply {
            destination = CitadelDestination.HOTSPOT_4X4_1.id
            type = CitadelCustomType.FOUNTAIN.id
            tier = CitadelCustomisations.GRAND
            hotspot = CitadelCustomisations.MAP_HOTSPOT
            options = mutableListOf(1, 0, 0)
        }
        val locked = fountain(citadel, 1, CitadelDestination.HOTSPOT_4X4_5, CitadelCustomisations.GRAND)
        val lower = fountain(citadel, 2, CitadelDestination.HOTSPOT_4X4_1, CitadelCustomisations.BASIC)
        CitadelSlot.setDown(citadel, CitadelSlot.KEEP, 1)
        CitadelQueue.insert(citadel, job(CitadelSlot.KEEP, CitadelJobKind.DOWNGRADE), tables)
        val before = citadel.resources.toList()

        val report = assertNotNull(CitadelTick.run(citadel, tickMinute, tables, economy()))

        assertEquals(5, citadel.keep.tier)
        assertEquals(listOf(locked), report.gated)
        assertEquals(listOf(lower), report.dropped)
        assertTrue(locked in citadel.buildQueue)
        assertFalse(lower in citadel.buildQueue)
        assertTrue(CitadelCustomisations.occupied(citadel.customSlots[0]))
        assertFalse(CitadelCustomisations.occupied(citadel.customSlots[1]))
        assertEquals(CitadelCustomisations.GRAND, CitadelCustomisations.built(citadel, CitadelDestination.HOTSPOT_4X4_1)?.tier)
        assertNull(CitadelCustomisations.built(citadel, CitadelDestination.HOTSPOT_4X4_5))
        assertEquals(before, citadel.resources.toList())
    }

    @Test
    fun `an ordered keep downgrade clears the trophy and the plots the lower tier cannot hold`() {
        val citadel = CitadelPreset.MAX.seed(due())
        CitadelSlot.setDown(citadel, CitadelSlot.KEEP, 4)
        CitadelQueue.insert(citadel, job(CitadelSlot.KEEP, CitadelJobKind.DOWNGRADE), tables)

        CitadelTick.run(citadel, tickMinute, tables, economy())

        assertEquals(3, citadel.keep.tier)
        assertFalse(citadel.trophyVexillum)
        val reachable = CitadelTables.plotSlots(3)
        assertTrue(citadel.plots.drop(reachable).all { it.type == 0 && it.tier == 0 })
        assertTrue(citadel.plots.take(reachable).all { it.tier > 0 })
    }

    @Test
    fun `with upkeep on a downgrade that removes a plot removes its upkeep job`() {
        val citadel = tierTwo()
        val mine = CitadelSlot.FIRST_PLOT + 1
        CitadelQueue.maintainUpkeep(citadel, tables, upkeep = true)
        assertTrue(job(mine, CitadelJobKind.UPKEEP) in citadel.buildQueue)
        CitadelSlot.setDown(citadel, mine, 1)
        CitadelQueue.insert(citadel, job(mine, CitadelJobKind.DOWNGRADE), tables)

        CitadelTick.run(citadel, tickMinute, tables, economy(CitadelGate.parse("upkeep")))

        assertEquals(0, citadel.plots[1].type)
        assertFalse(job(mine, CitadelJobKind.UPKEEP) in citadel.buildQueue)
        assertTrue(job(CitadelSlot.KEEP, CitadelJobKind.UPKEEP) in citadel.buildQueue)
    }

    @Test
    fun `with dilapidation on a starved citadel dilapidates, then loses a tier, and the tier-1 tree never dilapidates`() {
        val citadel = tierTwo()
        CitadelQueue.maintainUpkeep(citadel, tables, upkeep = true)

        CitadelTick.run(citadel, tickMinute, tables, economy(everyKey))

        assertTrue(citadel.keep.dilapidated)
        assertFalse(citadel.plots[0].dilapidated)
        assertEquals(2, citadel.keep.tier)
        assertEquals(1, citadel.schedule.missedUpkeepStreak)

        CitadelTick.run(citadel, tickMinute + CitadelTick.WEEK_MINUTES, tables, economy(everyKey))

        assertEquals(1, citadel.keep.tier)
        assertTrue(citadel.keep.dilapidated)
        assertTrue(citadel.storehouse.debt)
        assertTrue(citadel.schedule.locked)
    }

    @Test
    fun `a locked citadel ignores repeated attempts by one member and reopens on the fifth member`() {
        val members = (1..5).map { "member$it" }
        val clan = Clan(name = "Tickers", leaderUsername = members[0], members = members.associateWithTo(mutableMapOf()) { ClanMemberData(ClanRank.ADMIN) })
        clan.citadel = tierTwo().apply {
            keep.tier = 1
            storehouse.tier = 3
            battlefield.tier = 2
            schedule.locked = true
            customisations += CitadelCustomisation()
            plots[0].partPay[0] = 40
        }
        CitadelQueue.insert(clan.citadel, job(CitadelSlot.FIRST_PLOT, CitadelJobKind.UPGRADE), tables)
        CitadelQueue.insert(clan.citadel, job(CitadelSlot.FIRST_PLOT + 1, CitadelJobKind.UPGRADE), tables)

        assertEquals(CitadelReopenAttempt.COUNTED, CitadelRules.attemptReopen(clan, members[0], tables))
        repeat(4) { assertEquals(CitadelReopenAttempt.REFUSED, CitadelRules.attemptReopen(clan, members[0], tables)) }
        assertTrue(clan.citadel.schedule.locked)
        assertEquals(1, clan.citadel.schedule.reopenAttempts.size)

        for (member in members.drop(1).dropLast(1)) assertEquals(CitadelReopenAttempt.COUNTED, CitadelRules.attemptReopen(clan, member, tables))
        assertEquals(CitadelReopenAttempt.REOPENED, CitadelRules.attemptReopen(clan, members.last(), tables))

        val citadel = clan.citadel
        assertFalse(citadel.schedule.locked)
        assertTrue(citadel.keep.dilapidated)
        assertEquals(listOf(1, 1, 1), listOf(citadel.keep.tier, citadel.storehouse.tier, citadel.battlefield.tier))
        assertEquals(CitadelBuildingType.WOODCUTTER.id to 1, citadel.plots[0].type to citadel.plots[0].tier)
        assertTrue(citadel.plots.drop(1).all { it.type == 0 && it.tier == 0 })
        assertTrue(citadel.plots[0].partPay.all { it == 0 })
        assertTrue(citadel.buildQueue.none { tables.job(it)?.slot in CitadelSlot.FIRST_PLOT..CitadelSlot.LAST_PLOT })
        assertTrue(citadel.customisations.isEmpty())
    }

    @Test
    fun `the first entry schedules a week ahead only while dormant and only for a founded citadel`() {
        val citadel = ClanCitadel()
        assertFalse(CitadelTick.scheduleFirstEntry(citadel, 100L))
        assertNull(citadel.schedule.nextTickMinute)

        citadel.founded = true
        assertTrue(CitadelTick.scheduleFirstEntry(citadel, 100L))
        assertEquals(100L + CitadelTick.WEEK_MINUTES, citadel.schedule.nextTickMinute)

        assertFalse(CitadelTick.scheduleFirstEntry(citadel, 200L))
        assertEquals(100L + CitadelTick.WEEK_MINUTES, citadel.schedule.nextTickMinute)
    }

    @Test
    fun `a citadel is due from its tick minute on`() {
        val citadel = due()
        assertNull(CitadelTick.dueMinute(citadel, tickMinute - 1))
        assertEquals(tickMinute, CitadelTick.dueMinute(citadel, tickMinute))
        assertEquals(tickMinute, CitadelTick.dueMinute(citadel, tickMinute + 10_000))
        citadel.schedule.nextTickMinute = null
        assertNull(CitadelTick.dueMinute(citadel, tickMinute))
    }

    @Test
    fun `the kickout window is the three minutes before the tick and counts down to zero`() {
        val tickMillis = tickMinute * CitadelTick.MILLIS_PER_MINUTE
        val windowMillis = CitadelTick.KICKOUT_MINUTES * CitadelTick.MILLIS_PER_MINUTE

        assertFalse(CitadelTick.inKickoutWindow(null, tickMillis))
        assertFalse(CitadelTick.inKickoutWindow(tickMinute, tickMillis - windowMillis - 1))
        assertTrue(CitadelTick.inKickoutWindow(tickMinute, tickMillis - windowMillis))
        assertTrue(CitadelTick.inKickoutWindow(tickMinute, tickMillis - 1))
        assertFalse(CitadelTick.inKickoutWindow(tickMinute, tickMillis))

        assertEquals(180, CitadelTick.remainingSeconds(tickMinute, tickMillis - windowMillis))
        assertEquals(1, CitadelTick.remainingSeconds(tickMinute, tickMillis - 1))
        assertEquals(0, CitadelTick.remainingSeconds(tickMinute, tickMillis))
        assertEquals(0, CitadelTick.remainingSeconds(tickMinute, tickMillis + 5_000))
    }
}
