package org.drynor.core.clan.citadel

import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.drynor.core.clan.ClanAction
import org.drynor.core.gameval.gen.Varbitclan
import org.drynor.core.model.ClanCitadel
import org.drynor.core.model.ClanRelationship
import org.drynor.core.social.gateway.SocialGatewayWireJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CitadelPresetTest {

    private val layout = CitadelTestLayout.layout

    private fun read(packed: Map<Int, Int>, id: Int): Int {
        val view = layout.of(id)
        return view.read(packed[view.baseVar] ?: 0)
    }

    @Test
    fun `the max preset is a founded tier 7 citadel with one plot per type and the trophy on`() {
        val seeded = CitadelPreset.MAX.seed(ClanCitadel())

        assertTrue(seeded.founded)
        assertTrue(seeded.trophyVexillum)
        assertEquals(0, seeded.layout)
        assertTrue(seeded.daytime)
        for (building in listOf(seeded.keep, seeded.storehouse, seeded.battlefield)) assertEquals(CitadelTables.MAX_TIER, building.tier)
        assertEquals(CitadelPreset.PLOT_TYPES.map { it.id }, seeded.plots.take(CitadelPreset.PLOT_TYPES.size).map { it.type })
        assertEquals(CitadelPreset.PLOT_TYPES.size, seeded.plots.map { it.type }.filter { it != 0 }.distinct().size)
        assertTrue(seeded.plots.take(CitadelPreset.PLOT_TYPES.size).all { it.tier == CitadelTables.MAX_TIER })
        assertTrue(seeded.plots.drop(CitadelPreset.PLOT_TYPES.size).all { it.type == 0 && it.tier == 0 })
        assertEquals(ClanCitadel.PLOTS, seeded.plots.size)
        assertNull(seeded.schedule.nextTickMinute)
        assertTrue(seeded.buildQueue.isEmpty())
    }

    @Test
    fun `the tier 3 night preset is a founded layout 2 night citadel with its four unlocked plots`() {
        val seeded = CitadelPreset.TIER3_NIGHT.seed(CitadelPreset.MAX.seed(ClanCitadel()))

        assertTrue(seeded.founded)
        assertFalse(seeded.trophyVexillum)
        assertEquals(2, seeded.layout)
        assertFalse(seeded.daytime)
        assertEquals(2, seeded.nextLayout)
        assertFalse(seeded.nextDaytime)
        for (building in listOf(seeded.keep, seeded.storehouse, seeded.battlefield)) assertEquals(3, building.tier)
        assertEquals(CitadelPreset.TIER3_PLOT_TYPES.map { it.id }, seeded.plots.take(CitadelPreset.TIER3_PLOT_TYPES.size).map { it.type })
        assertTrue(seeded.plots.take(CitadelPreset.TIER3_PLOT_TYPES.size).all { it.tier == 3 })
        assertTrue(seeded.plots.drop(CitadelPreset.TIER3_PLOT_TYPES.size).all { it.type == 0 && it.tier == 0 })
    }

    @Test
    fun `seeding replaces the build state but keeps the revisions moving and the social state`() {
        val current = ClanCitadel().apply {
            keep.tier = 3
            keep.down = 2
            buildQueue = mutableListOf(601)
            resources[0] = 900L
            schedule.nextTickMinute = 29_000_000L
            signpostViewing = 2
            language = 1
            relationships = mutableListOf(ClanRelationship().apply { clanName = "Other"; relation = 1 })
            revision = 40
            planRevision = 6
        }

        val seeded = CitadelPreset.MAX.seed(current)

        assertEquals(0, seeded.keep.down)
        assertTrue(seeded.buildQueue.isEmpty())
        assertEquals(0L, seeded.resources[0])
        assertNull(seeded.schedule.nextTickMinute)
        assertEquals(2, seeded.signpostViewing)
        assertEquals(1, seeded.language)
        assertEquals(listOf("Other"), seeded.relationships.map { it.clanName })
        assertEquals(40, seeded.revision)
        assertEquals(7, seeded.planRevision)
    }

    @Test
    fun `the max preset packs the keep tier into its base var`() {
        val packed = CitadelPacking.pack(CitadelPreset.MAX.seed(ClanCitadel()), layout)

        assertEquals(CitadelTables.MAX_TIER, read(packed, Varbitclan.clan_stronghold_tier))
    }

    @Test
    fun `a preset travels by name`() {
        val element = SocialGatewayWireJson.json.encodeToJsonElement(ClanAction.serializer(), ClanAction.StaffSeedCitadel("Darkan", CitadelPreset.MAX))
        assertEquals("MAX", element.jsonObject.getValue("preset").jsonPrimitive.content)
        assertEquals(CitadelPreset.MAX, CitadelPreset.forName("max"))
        assertEquals(CitadelPreset.TIER3_NIGHT, CitadelPreset.forName("tier3_night"))
        assertEquals(CitadelPreset.MAX_PLOT3_MINE2, CitadelPreset.forName("max_plot3_mine2"))
        assertNull(CitadelPreset.forName("none"))
    }
}
