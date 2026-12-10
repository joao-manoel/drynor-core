package org.drynor.core.clan.citadel

import org.drynor.core.cache.EnumDefinitions
import org.drynor.core.cache.StructDefinitions
import org.drynor.core.gameval.gen.Enum
import org.drynor.core.gameval.gen.Loc
import org.drynor.core.gameval.gen.Param
import org.drynor.core.gameval.gen.Struct
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CitadelTablesCacheTest {

    private val firstCostParam = Param.clan_build_plot_index

    @Test
    fun `the cost params are clan_build_job_cost's formula`() {
        for ((column, params) in CacheCitadelTables.COST_PARAMS.withIndex()) {
            for ((index, param) in params.withIndex()) {
                val tier = index + CitadelTables.MIN_TIER
                assertEquals(firstCostParam + tier + CitadelTables.MAX_TIER * column, param, "column ${column + 1} tier $tier")
            }
        }
    }

    @Test
    fun `the requirement params are the ten building tiers in cs2_4722's order`() {
        assertEquals((Param.clan_build_req_wall_tier..Param.clan_build_req_summoning_tier).toList(), CacheCitadelTables.REQUIREMENT_PARAMS)
    }

    @Test
    fun `a tier 7 keep costs what struct 2031 holds`() {
        assertEquals(listOf(110_000, 16_000, 65_000, 120_000, 120_000, 80_000), CacheCitadelTables.upgradeCost(CitadelBuildingType.KEEP, 7))
    }

    @Test
    fun `the tier 7 walls requirements come from enum 4013 and struct 2048`() {
        assertEquals(Enum.clan_build_reqs_walls, EnumDefinitions.getEnum(Enum.clan_build_hotspot_type_to_reqs_enum).getInt(CitadelBuildingType.KEEP.id))
        assertEquals(Struct.clan_build_req_walls_7, EnumDefinitions.getEnum(Enum.clan_build_reqs_walls).getInt(7))
        assertEquals(listOf(6, 1, 1, 6, 6, 6, 6, 6, 6, 6), CacheCitadelTables.requirements(CitadelBuildingType.KEEP, 7))
    }

    @Test
    fun `the job enum names the job structs and their class and index`() {
        assertEquals(CitadelJob(601, Struct.clan_build_citadel_upgrade, CitadelJobClass.CITADEL, null), CacheCitadelTables.job(601))
        assertEquals(CitadelJob(1, Struct.clan_build_citadel_downgrade, CitadelJobClass.CITADEL, null), CacheCitadelTables.job(1))
        assertEquals(CitadelJob(2, Struct.clan_build_battlefield_downgrade, CitadelJobClass.BATTLEFIELD, null), CacheCitadelTables.job(2))
        assertEquals(CitadelJob(604, Struct.clan_build_plot_1_upgrade, CitadelJobClass.SKILL_PLOT, 1), CacheCitadelTables.job(604))
        assertNull(CacheCitadelTables.job(19))
    }

    @Test
    fun `a customisation reset job is keyed by the enum, not the struct's job id`() {
        val reset = assertNotNull(CacheCitadelTables.job(16))
        assertEquals(CitadelJob(16, Struct.clan_build_hotspot_slot1_reset, CitadelJobClass.CUSTOM_SLOT, 1), reset)
        assertEquals(616, StructDefinitions.getStruct(reset.struct).getIntValue(Param.clan_build_job_id))
    }

    @Test
    fun `the written-down tables agree with the cache`() {
        for (tier in 2..CitadelTables.MAX_TIER) {
            assertEquals(CacheCitadelTables.upgradeCost(CitadelBuildingType.KEEP, tier), TestCitadelTables.upgradeCost(CitadelBuildingType.KEEP, tier), "keep tier $tier")
        }
        for (tier in 0..CitadelTables.MAX_TIER) {
            assertEquals(CacheCitadelTables.requirements(CitadelBuildingType.KEEP, tier), TestCitadelTables.requirements(CitadelBuildingType.KEEP, tier), "walls tier $tier")
        }
    }

    @Test
    fun `the written-down jobs are the job enum's, with their struct ids`() {
        assertEquals(CacheCitadelTables.jobs(), TestCitadelTables.jobs())
        for (job in CacheCitadelTables.jobs().filterNot { it.customisation && it.kind == CitadelJobKind.DOWNGRADE }) {
            assertEquals(job.job, StructDefinitions.getStruct(job.struct).getIntValue(Param.clan_build_job_id), "job ${job.job}")
        }
    }

    @Test
    fun `every building slot has one downgrade, upkeep and upgrade job as cs2_4961 maps them`() {
        for (slot in CitadelSlot.BUILDINGS) {
            for (kind in CitadelJobKind.entries) {
                assertEquals(1, CacheCitadelTables.jobs().count { it.slot == slot && it.kind == kind && !it.customisation }, "slot $slot $kind")
            }
        }
        assertEquals(listOf(1, 3, 2), listOf(CitadelSlot.KEEP, CitadelSlot.STOREHOUSE, CitadelSlot.BATTLEFIELD).map { CitadelQueue.downgradeJob(CacheCitadelTables, it) })
        assertEquals(listOf(601, 603, 602), listOf(CitadelSlot.KEEP, CitadelSlot.STOREHOUSE, CitadelSlot.BATTLEFIELD).map { CitadelQueue.upgradeJob(CacheCitadelTables, it) })
        assertEquals(615, CitadelQueue.upgradeJob(CacheCitadelTables, CitadelSlot.LAST_PLOT))
    }

    @Test
    fun `enum 4011 sends each downgrade to its own building's upkeep job and agrees with the written-down tables`() {
        for (job in CacheCitadelTables.jobs().filter { it.kind == CitadelJobKind.DOWNGRADE && !it.customisation }) {
            val upkeep = assertNotNull(CacheCitadelTables.downgradeAffected(job.job), "downgrade ${job.job}")
            assertEquals(job.slot, CacheCitadelTables.job(upkeep)?.slot)
            assertEquals(upkeep, TestCitadelTables.downgradeAffected(job.job))
        }
    }

    @Test
    fun `the written-down building requirements agree with the cache`() {
        for ((type, tier) in TestCitadelTables.writtenRequirements) {
            assertEquals(CacheCitadelTables.requirements(type, tier), TestCitadelTables.requirements(type, tier), "$type tier $tier")
        }
        assertEquals(2, CacheCitadelTables.requirements(CitadelBuildingType.KEEP, 4)[CacheCitadelTables.REQUIREMENT_PARAMS.indexOf(Param.clan_build_req_mining_tier)])
    }

    @Test
    fun `the layout enums pair the tiers onto one struct per layout and tier pair`() {
        for (layout in 0 until CitadelTables.LAYOUTS) {
            for (tier in CitadelTables.MIN_TIER..CitadelTables.MAX_TIER) {
                assertEquals(TestCitadelTables.layoutStruct(layout, tier), CacheCitadelTables.layoutStruct(layout, tier), "layout $layout tier $tier")
            }
        }
    }

    @Test
    fun `the portal arrival is param 1617 with facing 1618 and agrees with the written-down tables`() {
        assertEquals(CitadelArrival(113, 10, 0, 3), CacheCitadelTables.landmarkArrival(0, CitadelTables.MAX_TIER, CitadelLandmark.PORTAL))
        for (layout in 0 until CitadelTables.LAYOUTS) {
            for (tier in CitadelTables.MIN_TIER..CitadelTables.MAX_TIER) {
                assertEquals(TestCitadelTables.landmarkArrival(layout, tier, CitadelLandmark.PORTAL), CacheCitadelTables.landmarkArrival(layout, tier, CitadelLandmark.PORTAL), "layout $layout tier $tier")
            }
        }
    }

    private val npcCoordParams = (Param.citadel_welcome_avalani..Param.citadel_npc_guard_south).toList()

    @Test
    fun `the npc layout enums name one struct per layout and tier`() {
        assertEquals(Struct.citadel_npc_layout_1_tier_1, CacheCitadelTables.npcLayoutStruct(0, CitadelTables.MIN_TIER))
        assertEquals(Struct.citadel_npc_layout_1_tier_7, CacheCitadelTables.npcLayoutStruct(0, CitadelTables.MAX_TIER))
        assertEquals(Struct.citadel_npc_layout_4_tier_1, CacheCitadelTables.npcLayoutStruct(3, CitadelTables.MIN_TIER))
        assertEquals(Struct.citadel_npc_layout_4_tier_7, CacheCitadelTables.npcLayoutStruct(3, CitadelTables.MAX_TIER))
        val structs = (0 until CitadelTables.LAYOUTS).flatMap { layout -> (CitadelTables.MIN_TIER..CitadelTables.MAX_TIER).map { CacheCitadelTables.npcLayoutStruct(layout, it) } }
        assertEquals(structs.size, structs.distinct().size)
    }

    @Test
    fun `the written-down npc coords agree with the cache`() {
        for ((layout, tier) in TestCitadelTables.writtenNpcLayouts)
            for (param in npcCoordParams)
                assertEquals(CacheCitadelTables.npcCoord(layout, tier, param), TestCitadelTables.npcCoord(layout, tier, param), "layout $layout tier $tier param $param")
    }

    @Test
    fun `the layout 0 tier 7 hotspots sit where cs2_5117's struct places them and absent ones have no coord`() {
        val layout = 0
        val tier = CitadelTables.MAX_TIER
        assertEquals(CitadelCoord(37, 35, 0), CitadelHotspots.coord(CacheCitadelTables, layout, tier, CitadelDestination.HOTSPOT_2X2_1))
        assertEquals(CitadelCoord(89, 34, 0), CitadelHotspots.coord(CacheCitadelTables, layout, tier, CitadelDestination.HOTSPOT_2X2_8))
        assertEquals(CitadelCoord(27, 48, 0), CitadelHotspots.coord(CacheCitadelTables, layout, tier, CitadelDestination.HOTSPOT_4X4_5))
        assertEquals(CitadelCoord(115, 0, 1), CitadelHotspots.coord(CacheCitadelTables, layout, tier, CitadelDestination.HOTSPOT_3X3_1))
        assertNull(CitadelHotspots.coord(CacheCitadelTables, layout, CitadelTables.MIN_TIER, CitadelDestination.HOTSPOT_2X2_3))
        assertNull(CitadelHotspots.coord(CacheCitadelTables, layout, CitadelTables.MIN_TIER, CitadelDestination.HOTSPOT_4X4_3))
    }

    @Test
    fun `every layout places the 5x5 hotspot only at tier 7 and the five 3x3 hotspots on plane 1 at every tier`() {
        val statues = CitadelDestination.entries.filter { it.kind == CitadelCustomKind.HOTSPOT_3X3 }
        assertEquals(5, statues.size)
        for (layout in 0 until CitadelTables.LAYOUTS) {
            for (tier in CitadelTables.MIN_TIER..CitadelTables.MAX_TIER) {
                val perch = CitadelHotspots.coord(CacheCitadelTables, layout, tier, CitadelDestination.HOTSPOT_5X5_1)
                if (tier == CitadelTables.MAX_TIER) assertNotNull(perch, "layout $layout") else assertNull(perch, "layout $layout tier $tier")
                for (statue in statues) assertEquals(1, assertNotNull(CitadelHotspots.coord(CacheCitadelTables, layout, tier, statue), "layout $layout tier $tier $statue").level)
            }
        }
    }

    @Test
    fun `each portal statue enum names a loc per grade and the perch enum a dragon per option`() {
        assertEquals(Loc.clan_custom_statue_top_left_basic_north_facing, EnumDefinitions.getEnum(Enum.clan_custom_statue_north_facing_1).getInt(CitadelCustomisations.BASIC))
        assertEquals(Loc.clan_custom_statue_top_right_grand_west_facing, EnumDefinitions.getEnum(Enum.clan_custom_statue_west_facing_5).getInt(CitadelCustomisations.GRAND))
        for (id in Enum.clan_custom_statue_north_facing_1..Enum.clan_custom_statue_west_facing_5)
            for (grade in CitadelCustomisations.BASIC..CitadelCustomisations.GRAND)
                assertTrue(EnumDefinitions.getEnum(id).getInt(grade) >= 0, "enum $id grade $grade")
        for (id in Enum.clan_custom_statue_basic_model..Enum.clan_custom_statue_grand_model)
            assertEquals(CitadelCustomisations.MAX_OPTION, EnumDefinitions.getEnum(id).length, "enum $id")
        assertEquals(DRAGONS, EnumDefinitions.getEnum(Enum.clan_custom_dragon_perch).length)
    }

    private companion object {
        const val DRAGONS = 5
    }
}
