package org.drynor.core.clan.citadel

import org.drynor.core.clan.ClanPackets
import org.drynor.core.gameval.gen.Varbitclan
import org.drynor.core.gameval.gen.Varclan
import org.drynor.core.model.CitadelCustomisation
import org.drynor.core.model.ClanCitadel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CitadelPackingTest {

    private val layout = CitadelTestLayout.layout

    private fun pack(citadel: ClanCitadel) = CitadelPacking.pack(citadel, layout)

    private fun read(packed: Map<Int, Int>, id: Int): Int {
        val view = layout.of(id)
        return view.read(packed[view.baseVar] ?: 0)
    }

    private fun populated(): ClanCitadel = ClanCitadel().apply {
        founded = true
        layout = 3
        nextLayout = 2
        keep.tier = 7
        keep.down = 2
        keep.partPay = MutableList(ClanCitadel.PART_PAY_RESOURCES) { 500 + it }
        storehouse.tier = 4
        battlefield.tier = 2
        plots.forEachIndexed { index, plot ->
            plot.type = index % 7 + 1
            plot.tier = index % 7 + 1
            plot.down = 1
            plot.destination = index + 1
            plot.partPay = MutableList(ClanCitadel.PART_PAY_RESOURCES) { 10 * index + it + 1 }
        }
        buildQueue = MutableList(ClanCitadel.MAX_BUILD_JOBS) { 601 + it % 18 }
        customSlots.forEachIndexed { index, slot ->
            slot.type = 200 + index
            slot.tier = 3
            slot.hotspot = 1
            slot.reset = true
            slot.options = mutableListOf(31, 30, 29)
            slot.destination = 113
            slot.partPay = MutableList(ClanCitadel.PART_PAY_RESOURCES) { 7 }
        }
        customisations = CitadelDestination.entries.mapTo(ArrayList()) { destination ->
            CitadelCustomisation().apply {
                this.destination = destination.id
                type = 255
                tier = 3
                hotspot = 3
                multi = 3
                resourceId = 3
                options = mutableListOf(31, 31, 31)
            }
        }
        resources = MutableList(ClanCitadel.RESOURCES) { 100L * (it + 1) }
        goals = MutableList(ClanCitadel.RESOURCES) { 1000 + it }
        primaryTarget = 4
        plotLocks = MutableList(ClanCitadel.RESOURCES) { 3 }
        schedule.nextTickMinute = 29_000_000L
        cycle.visitorCount = 25
        signpostViewing = 4
    }

    @Test
    fun `a clan with no citadel packs nothing`() {
        assertTrue(pack(ClanCitadel()).isEmpty())
    }

    @Test
    fun `a tier 7 keep is bits 16 to 19 of 2575`() {
        val packed = pack(ClanCitadel().apply { keep.tier = 7 })
        assertEquals(mapOf(Varclan.clan_stronghold_plot_4 to (7 shl 16)), packed)
        assertEquals(7, read(packed, Varbitclan.clan_stronghold_tier))
    }

    @Test
    fun `layout 3 is bits 14 to 19 of 2583`() {
        val packed = pack(ClanCitadel().apply { layout = 3 })
        assertEquals(mapOf(Varclan.clan_stronghold_plot_5 to (3 shl 14)), packed)
    }

    @Test
    fun `a full 31 job queue spans 2088 to 2098 in order`() {
        val queue = List(ClanCitadel.MAX_BUILD_JOBS) { 601 + it }
        val packed = pack(ClanCitadel().apply { buildQueue = queue.toMutableList() })
        assertEquals((Varclan.clan_build_priority_varclan_1..Varclan.clan_build_priority_varclan_11).toSet(), packed.keys)
        assertEquals(queue, CitadelVars.BUILD_QUEUE.map { read(packed, it) })
    }

    @Test
    fun `a job id above 1023 or a 32nd job is refused`() {
        assertFailsWith<IllegalArgumentException> { pack(ClanCitadel().apply { buildQueue = mutableListOf(1024) }) }
        assertFailsWith<IllegalArgumentException> { pack(ClanCitadel().apply { buildQueue = MutableList(ClanCitadel.MAX_BUILD_JOBS + 1) { 601 } }) }
    }

    @Test
    fun `resources clamp their hundredths into an int`() {
        val citadel = ClanCitadel().apply {
            resources[0] = Long.MAX_VALUE
            resources[1] = -5L
            resources[9] = 12_345L
        }
        val packed = pack(citadel)
        assertEquals(Int.MAX_VALUE, packed[Varclan.clan_stronghold_timber])
        assertEquals(null, packed[Varclan.clan_stronghold_stone])
        assertEquals(12_345, packed[Varclan.clan_stronghold_minions])
    }

    @Test
    fun `a built building packs as working until something marks it dilapidated`() {
        val citadel = ClanCitadel().apply { keep.tier = 1 }
        val working = pack(citadel)
        assertEquals(0, read(working, Varbitclan.clan_stronghold_upkeep))
        assertEquals(0, read(working, Varbitclan.clan_stronghold_debt))

        citadel.keep.dilapidated = true
        citadel.keep.debt = true
        citadel.plots[0].dilapidated = true
        val dilapidated = pack(citadel)
        assertEquals(1, read(dilapidated, Varbitclan.clan_stronghold_upkeep))
        assertEquals(1, read(dilapidated, Varbitclan.clan_stronghold_debt))
        assertEquals(1, read(dilapidated, Varbitclan.clan_stronghold_plot_1_upkeep))
    }

    @Test
    fun `the day bit needs a founded citadel`() {
        assertTrue(pack(ClanCitadel().apply { daytime = true }).isEmpty())
        assertEquals(1, read(pack(ClanCitadel().apply { founded = true }), Varbitclan.clan_stronghold_day))
    }

    @Test
    fun `every field reads back where the client looks for it`() {
        val citadel = populated()
        val packed = pack(citadel)
        assertEquals(3, read(packed, Varbitclan.clan_stronghold_layout))
        assertEquals(2, read(packed, Varbitclan.clan_stronghold_main_next_map_layout_varclan))
        assertEquals(2, read(packed, Varbitclan.clan_stronghold_down))
        assertEquals(4, read(packed, Varbitclan.clan_stronghold_storehouse_tier))
        assertEquals(2, read(packed, Varbitclan.clan_stronghold_gamesmaster_tier))
        assertEquals(citadel.plots.map { it.type }, CitadelVars.PLOTS.map { read(packed, it.type) })
        assertEquals(citadel.plots.map { it.tier }, CitadelVars.PLOTS.map { read(packed, it.tier) })
        assertEquals(citadel.plots.map { it.destination }, CitadelVars.PLOTS.map { read(packed, it.destination) })
        assertEquals(citadel.plots[11].partPay, CitadelVars.PLOTS[11].partPay.map { packed[it] })
        assertEquals(citadel.keep.partPay, CitadelVars.KEEP.partPay.map { packed[it] })
        assertEquals(1, read(packed, CitadelVars.CUSTOM_SLOTS[2].reset))
        assertEquals(113, read(packed, CitadelVars.CUSTOM_SLOTS[2].destination))
        assertEquals(listOf(31, 30, 29), CitadelVars.CUSTOM_SLOTS[0].options.map { read(packed, it) })
        for (ids in CitadelVars.CUSTOMISATIONS) assertEquals(255, read(packed, ids.type), "type of ${ids.destination}")
        assertEquals(citadel.resources.map { it.toInt() }, CitadelVars.RESOURCES.map { packed[it] })
        assertEquals(citadel.goals, CitadelVars.GOALS.map { packed[it] })
        assertEquals(citadel.plotLocks, CitadelVars.PLOT_LOCKS.map { read(packed, it) })
        assertEquals(4, packed[Varclan.varclan_2744])
        assertEquals(29_000_000, packed[Varclan.clan_core_next_update_minute])
        assertEquals(25, packed[Varclan.varclan_2136])
        assertEquals(4, packed[Varclan.varclan_2811])
    }

    @Test
    fun `packing never emits the battlefield working copy or anything outside the typed ranges`() {
        val packed = pack(populated())
        assertTrue(packed.keys.none { it in ClanPackets.BATTLEFIELD_WORKING_COPY })
        assertTrue(packed.keys.all { CitadelPacking.typed(it) }, "untyped keys ${packed.keys.filterNot { CitadelPacking.typed(it) }}")
    }

    @Test
    fun `a customisation for an unknown destination is refused`() {
        val citadel = ClanCitadel().apply { customisations += CitadelCustomisation().apply { destination = 99; type = 1 } }
        assertFailsWith<IllegalArgumentException> { pack(citadel) }
    }
}
