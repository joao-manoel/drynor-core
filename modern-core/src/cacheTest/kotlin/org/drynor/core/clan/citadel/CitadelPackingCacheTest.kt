package org.drynor.core.clan.citadel

import org.drynor.core.clan.ClanPackets
import org.drynor.core.clan.ClanVarKind
import org.drynor.core.clan.ClanVarLayout
import org.drynor.core.gameval.gen.Varbitclan
import org.drynor.core.gameval.gen.Varclan
import org.drynor.core.model.ClanCitadel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CitadelPackingCacheTest {

    private val cache = ClanVarLayout.cache

    @Test
    fun `the written-down test layout is the cache's geometry`() {
        for (id in 0 until CitadelTestLayout.layout.size) {
            val written = CitadelTestLayout.layout[id] ?: continue
            assertEquals(cache[id], written, "varclan $id")
        }
    }

    @Test
    fun `every bit view the cache holds is a typed citadel field or the battlefield working copy`() {
        for (id in 0 until cache.size) {
            val view = cache[id]?.takeIf { it.kind == ClanVarKind.BIT } ?: continue
            assertTrue(CitadelPacking.typed(id) || view.baseVar in ClanPackets.BATTLEFIELD_WORKING_COPY, "varbitclan $id sits outside the typed ranges")
        }
    }

    @Test
    fun `every packed id is defined by the cache with the kind the packing writes`() {
        val bits = buildList {
            for (building in listOf(CitadelVars.KEEP, CitadelVars.STOREHOUSE, CitadelVars.BATTLEFIELD)) addAll(listOf(building.tier, building.down, building.dilapidated, building.debt))
            for (plot in CitadelVars.PLOTS) addAll(listOf(plot.type, plot.tier, plot.down, plot.dilapidated, plot.debt, plot.destination))
            for (slot in CitadelVars.CUSTOM_SLOTS) addAll(listOf(slot.type, slot.tier, slot.hotspot, slot.multi, slot.reset, slot.destination) + slot.options)
            for (built in CitadelVars.CUSTOMISATIONS) addAll(listOf(built.type, built.tier, built.hotspot, built.multi, built.resourceId) + built.options)
            addAll(CitadelVars.BUILD_QUEUE)
            addAll(CitadelVars.PLOT_LOCKS)
        }
        val ints = buildList {
            for (building in listOf(CitadelVars.KEEP, CitadelVars.STOREHOUSE, CitadelVars.BATTLEFIELD)) addAll(building.partPay)
            for (plot in CitadelVars.PLOTS) addAll(plot.partPay)
            for (slot in CitadelVars.CUSTOM_SLOTS) addAll(slot.partPay)
            addAll(CitadelVars.RESOURCES)
            addAll(CitadelVars.GOALS)
            addAll(listOf(Varclan.clan_core_next_update_minute, Varclan.varclan_2136, Varclan.varclan_2744, Varclan.varclan_2811))
        }
        for (id in bits) assertEquals(ClanVarKind.BIT, cache[id]?.kind, "varbitclan $id")
        for (id in ints) assertEquals(ClanVarKind.INT, cache[id]?.kind, "varclan $id")
        assertEquals(bits.size + ints.size, (bits + ints).toSet().size, "an id is packed twice")
    }
    @Test
    fun `the max seed preset packs every one of its fields into the cache layout`() {
        val packed = CitadelPacking.pack(CitadelPreset.MAX.seed(ClanCitadel()), cache)
        val keepTier = cache.of(Varbitclan.clan_stronghold_tier)
        assertEquals(Varclan.clan_stronghold_plot_4, keepTier.baseVar)
        assertEquals(CitadelTables.MAX_TIER, keepTier.read(packed.getValue(keepTier.baseVar)))
        for ((slot, type) in CitadelPreset.PLOT_TYPES.withIndex()) {
            val plot = CitadelVars.PLOTS[slot]
            assertEquals(type.id, cache.of(plot.type).read(packed[cache.of(plot.type).baseVar] ?: 0), "plot ${slot + 1} type")
            assertEquals(CitadelTables.MAX_TIER, cache.of(plot.tier).read(packed[cache.of(plot.tier).baseVar] ?: 0), "plot ${slot + 1} tier")
        }
    }
}
