package org.drynor.core.clan.citadel

import org.drynor.core.gameval.gen.Param
import org.drynor.core.gameval.gen.Struct

object TestCitadelTables : CitadelTables {

    private const val NO_COST = 0

    private val keepUpgrades: Map<Int, List<Int>> = mapOf(
        2 to listOf(12_000, 0, 0, 0, 0, 0),
        3 to listOf(17_500, 15_000, 0, 0, 0, 0),
        4 to listOf(17_500, 15_000, 15_000, 0, 0, 0),
        5 to listOf(30_000, 27_500, 25_000, 0, 0, 12_000),
        6 to listOf(60_000, 35_000, 40_000, 0, 50_000, 30_000),
        7 to listOf(110_000, 16_000, 65_000, 120_000, 120_000, 80_000),
    )

    private val wallRequirements: Map<Int, List<Int>> = mapOf(
        0 to listOf(0, 1, 1, 0, 0, 0, 0, 0, 0, 0),
        1 to listOf(0, 1, 1, 0, 0, 0, 0, 0, 0, 0),
        2 to listOf(1, 1, 1, 1, 0, 0, 0, 0, 0, 0),
        3 to listOf(2, 1, 1, 2, 1, 0, 0, 0, 0, 0),
        4 to listOf(3, 1, 1, 2, 2, 2, 2, 0, 0, 0),
        5 to listOf(4, 1, 1, 3, 4, 3, 4, 0, 0, 0),
        6 to listOf(5, 1, 1, 4, 4, 5, 5, 3, 0, 3),
        7 to listOf(6, 1, 1, 6, 6, 6, 6, 6, 6, 6),
    )

    private val typeRequirements: Map<CitadelBuildingType, Map<Int, List<Int>>> = mapOf(
        CitadelBuildingType.STOREHOUSE to mapOf(
            1 to listOf(1, 0, 1, 0, 0, 0, 0, 0, 0, 0),
            2 to listOf(2, 1, 1, 0, 0, 0, 0, 0, 0, 0),
            3 to listOf(3, 2, 1, 0, 0, 0, 0, 0, 0, 0),
        ),
        CitadelBuildingType.BATTLEFIELD to mapOf(
            1 to listOf(1, 1, 0, 0, 0, 0, 0, 0, 0, 0),
            2 to listOf(2, 1, 1, 0, 0, 0, 0, 0, 0, 0),
            3 to listOf(3, 1, 2, 0, 0, 0, 0, 0, 0, 0),
        ),
        CitadelBuildingType.WOODCUTTER to mapOf(
            1 to listOf(1, 1, 1, 0, 0, 0, 0, 0, 0, 0),
            2 to listOf(2, 1, 1, 1, 0, 0, 0, 0, 0, 0),
            3 to listOf(3, 1, 1, 2, 0, 0, 0, 0, 0, 0),
        ),
        CitadelBuildingType.MINE to mapOf(
            1 to listOf(1, 1, 1, 0, 0, 0, 0, 0, 0, 0),
            2 to listOf(2, 1, 1, 0, 1, 0, 0, 0, 0, 0),
            3 to listOf(3, 1, 1, 0, 2, 0, 0, 0, 0, 0),
        ),
    )

    val writtenRequirements: Set<Pair<CitadelBuildingType, Int>> get() = typeRequirements.flatMap { (type, tiers) -> tiers.keys.map { type to it } }.toSet()

    private val jobList: List<CitadelJob> = listOf(
        CitadelJob(1, Struct.clan_build_citadel_downgrade, CitadelJobClass.CITADEL, null),
        CitadelJob(2, Struct.clan_build_battlefield_downgrade, CitadelJobClass.BATTLEFIELD, null),
        CitadelJob(3, Struct.clan_build_storehouse_downgrade, CitadelJobClass.STOREHOUSE, null),
        CitadelJob(4, Struct.clan_build_plot_1_downgrade, CitadelJobClass.SKILL_PLOT, 1),
        CitadelJob(5, Struct.clan_build_plot_2_downgrade, CitadelJobClass.SKILL_PLOT, 2),
        CitadelJob(6, Struct.clan_build_plot_3_downgrade, CitadelJobClass.SKILL_PLOT, 3),
        CitadelJob(7, Struct.clan_build_plot_4_downgrade, CitadelJobClass.SKILL_PLOT, 4),
        CitadelJob(8, Struct.clan_build_plot_5_downgrade, CitadelJobClass.SKILL_PLOT, 5),
        CitadelJob(9, Struct.clan_build_plot_6_downgrade, CitadelJobClass.SKILL_PLOT, 6),
        CitadelJob(10, Struct.clan_build_plot_7_downgrade, CitadelJobClass.SKILL_PLOT, 7),
        CitadelJob(11, Struct.clan_build_plot_8_downgrade, CitadelJobClass.SKILL_PLOT, 8),
        CitadelJob(12, Struct.clan_build_plot_9_downgrade, CitadelJobClass.SKILL_PLOT, 9),
        CitadelJob(13, Struct.clan_build_plot_10_downgrade, CitadelJobClass.SKILL_PLOT, 10),
        CitadelJob(14, Struct.clan_build_plot_11_downgrade, CitadelJobClass.SKILL_PLOT, 11),
        CitadelJob(15, Struct.clan_build_plot_12_downgrade, CitadelJobClass.SKILL_PLOT, 12),
        CitadelJob(16, Struct.clan_build_hotspot_slot1_reset, CitadelJobClass.CUSTOM_SLOT, 1),
        CitadelJob(17, Struct.clan_build_hotspot_slot2_reset, CitadelJobClass.CUSTOM_SLOT, 2),
        CitadelJob(18, Struct.clan_build_hotspot_slot3_reset, CitadelJobClass.CUSTOM_SLOT, 3),
        CitadelJob(301, Struct.clan_build_citadel_upkeep, CitadelJobClass.CITADEL, null),
        CitadelJob(302, Struct.clan_build_battlefield_upkeep, CitadelJobClass.BATTLEFIELD, null),
        CitadelJob(303, Struct.clan_build_storehouse_upkeep, CitadelJobClass.STOREHOUSE, null),
        CitadelJob(304, Struct.clan_build_plot_1_upkeep, CitadelJobClass.SKILL_PLOT, 1),
        CitadelJob(305, Struct.clan_build_plot_2_upkeep, CitadelJobClass.SKILL_PLOT, 2),
        CitadelJob(306, Struct.clan_build_plot_3_upkeep, CitadelJobClass.SKILL_PLOT, 3),
        CitadelJob(307, Struct.clan_build_plot_4_upkeep, CitadelJobClass.SKILL_PLOT, 4),
        CitadelJob(308, Struct.clan_build_plot_5_upkeep, CitadelJobClass.SKILL_PLOT, 5),
        CitadelJob(309, Struct.clan_build_plot_6_upkeep, CitadelJobClass.SKILL_PLOT, 6),
        CitadelJob(310, Struct.clan_build_plot_7_upkeep, CitadelJobClass.SKILL_PLOT, 7),
        CitadelJob(311, Struct.clan_build_plot_8_upkeep, CitadelJobClass.SKILL_PLOT, 8),
        CitadelJob(312, Struct.clan_build_plot_9_upkeep, CitadelJobClass.SKILL_PLOT, 9),
        CitadelJob(313, Struct.clan_build_plot_10_upkeep, CitadelJobClass.SKILL_PLOT, 10),
        CitadelJob(314, Struct.clan_build_plot_11_upkeep, CitadelJobClass.SKILL_PLOT, 11),
        CitadelJob(315, Struct.clan_build_plot_12_upkeep, CitadelJobClass.SKILL_PLOT, 12),
        CitadelJob(601, Struct.clan_build_citadel_upgrade, CitadelJobClass.CITADEL, null),
        CitadelJob(602, Struct.clan_build_battlefield_upgrade, CitadelJobClass.BATTLEFIELD, null),
        CitadelJob(603, Struct.clan_build_storehouse_upgrade, CitadelJobClass.STOREHOUSE, null),
        CitadelJob(604, Struct.clan_build_plot_1_upgrade, CitadelJobClass.SKILL_PLOT, 1),
        CitadelJob(605, Struct.clan_build_plot_2_upgrade, CitadelJobClass.SKILL_PLOT, 2),
        CitadelJob(606, Struct.clan_build_plot_3_upgrade, CitadelJobClass.SKILL_PLOT, 3),
        CitadelJob(607, Struct.clan_build_plot_4_upgrade, CitadelJobClass.SKILL_PLOT, 4),
        CitadelJob(608, Struct.clan_build_plot_5_upgrade, CitadelJobClass.SKILL_PLOT, 5),
        CitadelJob(609, Struct.clan_build_plot_6_upgrade, CitadelJobClass.SKILL_PLOT, 6),
        CitadelJob(610, Struct.clan_build_plot_7_upgrade, CitadelJobClass.SKILL_PLOT, 7),
        CitadelJob(611, Struct.clan_build_plot_8_upgrade, CitadelJobClass.SKILL_PLOT, 8),
        CitadelJob(612, Struct.clan_build_plot_9_upgrade, CitadelJobClass.SKILL_PLOT, 9),
        CitadelJob(613, Struct.clan_build_plot_10_upgrade, CitadelJobClass.SKILL_PLOT, 10),
        CitadelJob(614, Struct.clan_build_plot_11_upgrade, CitadelJobClass.SKILL_PLOT, 11),
        CitadelJob(615, Struct.clan_build_plot_12_upgrade, CitadelJobClass.SKILL_PLOT, 12),
        CitadelJob(616, Struct.clan_build_hotspot_slot1_upgrade, CitadelJobClass.CUSTOM_SLOT, 1),
        CitadelJob(617, Struct.clan_build_hotspot_slot2_upgrade, CitadelJobClass.CUSTOM_SLOT, 2),
        CitadelJob(618, Struct.clan_build_hotspot_slot3_upgrade, CitadelJobClass.CUSTOM_SLOT, 3),
    )

    private val jobs: Map<Int, CitadelJob> = jobList.associateBy { it.job }

    private val layoutStructs: List<List<Int>> = listOf(
        listOf(Struct.struct_2403, Struct.struct_2404, Struct.struct_2405, Struct.struct_2406),
        listOf(Struct.struct_2407, Struct.struct_2408, Struct.struct_2409, Struct.struct_2410),
        listOf(Struct.struct_2411, Struct.struct_2412, Struct.struct_2413, Struct.struct_2414),
        listOf(Struct.struct_2415, Struct.struct_2416, Struct.struct_2417, Struct.struct_2418),
    )

    private val tierPairs = listOf(0, 0, 1, 1, 2, 2, 3)

    private val portalArrivals: List<CitadelArrival> = listOf(
        CitadelArrival(113, 10, 0, 3),
        CitadelArrival(113, 40, 0, 3),
        CitadelArrival(30, 14, 0, 0),
        CitadelArrival(64, 14, 0, 0),
    )

    private fun npcCoords(vararg coords: Pair<Int, Pair<Int, Int>>): Map<Int, CitadelCoord> =
        coords.associate { (param, xy) -> param to CitadelCoord(xy.first, xy.second, 0) }

    private val npcLayouts: Map<Pair<Int, Int>, Map<Int, CitadelCoord>> = mapOf(
        (0 to 1) to npcCoords(
            Param.citadel_welcome_avalani to (99 to 10),
            Param.citadel_npc_guard_1_male to (75 to 99), Param.citadel_npc_guard_2_male to (92 to 68), Param.citadel_npc_guard_3_male to (57 to 15),
            Param.citadel_npc_guard_4_male to (58 to 34), Param.citadel_npc_guard_5_male to (74 to 53), Param.citadel_npc_guard_6_male to (95 to 18),
            Param.citadel_npc_guard_7_male to (43 to 92),
            Param.citadel_npc_guard_1_female to (84 to 90), Param.citadel_npc_guard_2_female to (23 to 30), Param.citadel_npc_guard_3_female to (51 to 50),
            Param.citadel_npc_guard_4_female to (67 to 35), Param.citadel_npc_guard_5_female to (70 to 15), Param.citadel_npc_guard_6_female to (43 to 70),
            Param.citadel_npc_guard_7_female to (56 to 99),
            Param.citadel_npc_head_guard to (70 to 69), Param.citadel_npc_quartermaster to (58 to 69), Param.citadel_npc_battlemaster to (10 to 12),
            Param.citadel_npc_artisan to (69 to 18), Param.citadel_npc_guard_east to (61 to 27), Param.citadel_npc_guard_west to (64 to 27),
        ),
        (0 to 7) to npcCoords(
            Param.citadel_welcome_avalani to (91 to 18),
            Param.citadel_npc_guard_1_male to (84 to 99), Param.citadel_npc_guard_2_male to (100 to 78), Param.citadel_npc_guard_3_male to (12 to 115),
            Param.citadel_npc_guard_4_male to (60 to 35), Param.citadel_npc_guard_5_male to (34 to 41), Param.citadel_npc_guard_6_male to (71 to 15),
            Param.citadel_npc_guard_7_male to (93 to 41),
            Param.citadel_npc_guard_1_female to (28 to 91), Param.citadel_npc_guard_2_female to (44 to 98), Param.citadel_npc_guard_3_female to (115 to 115),
            Param.citadel_npc_guard_4_female to (66 to 35), Param.citadel_npc_guard_5_female to (91 to 58), Param.citadel_npc_guard_6_female to (43 to 61),
            Param.citadel_npc_guard_7_female to (55 to 15),
            Param.citadel_npc_head_guard to (72 to 69), Param.citadel_npc_quartermaster to (56 to 69), Param.citadel_npc_battlemaster to (10 to 12),
            Param.citadel_npc_artisan to (69 to 18), Param.citadel_npc_guard_east to (61 to 27), Param.citadel_npc_guard_west to (64 to 27),
        ),
    )

    val writtenNpcLayouts: Set<Pair<Int, Int>> get() = npcLayouts.keys

    private val nothing = List(CacheCitadelTables.COST_PARAMS.size) { NO_COST }

    private fun option(minTier: Int, timber: Int = 0, stone: Int = 0, bars: Int = 0, rations: Int = 0, cloth: Int = 0, preciousBars: Int = 0) =
        CitadelCustomOption(minTier, listOf(timber, stone, bars, rations, cloth, preciousBars))

    private val catalogue: Map<Pair<Int, Int>, List<List<CitadelCustomOption>?>> = mapOf(
        (CitadelCustomType.FOUNTAIN.id to 1) to listOf(listOf(option(2, stone = 25_000)), null, null),
        (CitadelCustomType.FOUNTAIN.id to 2) to listOf(listOf(option(3, stone = 5_000, bars = 7_500), option(3, stone = 15_000, bars = 10_000)), null, null),
        (CitadelCustomType.FOUNTAIN.id to 3) to listOf(
            listOf(
                option(6, stone = 50_000, bars = 10_000, rations = 5_000), option(6, stone = 60_000, bars = 10_000, rations = 6_000),
                option(6, stone = 80_000, bars = 10_000, rations = 8_000), option(6, stone = 100_000, bars = 15_000, rations = 10_000),
            ),
            null,
            null,
        ),
        (CitadelCustomType.TOPIARY.id to 2) to listOf(
            listOf(option(2, timber = 15_000, stone = 10_000), option(2, timber = 15_000, stone = 10_000), option(2, timber = 15_000, stone = 10_000)),
            listOf(option(2, timber = 2_000, stone = 8_000), option(2, timber = 4_000, stone = 12_000)),
            null,
        ),
        (CitadelCustomType.DRAGON_PERCH.id to 3) to listOf(List(5) { option(7, stone = 100_000, preciousBars = 50_000) }, null, null),
        (CitadelDestination.KEEP_WALL_PATTERN.id to 1) to listOf(
            listOf(option(1, timber = 750), option(1, timber = 7_500), option(1, timber = 15_000), option(1, timber = 45_000)),
            null,
            null,
        ),
    )

    override fun job(job: Int): CitadelJob? = jobs[job]

    override fun jobs(): List<CitadelJob> = jobList

    override fun downgradeAffected(job: Int): Int? {
        val downgrade = jobs[job]?.takeIf { it.kind == CitadelJobKind.DOWNGRADE } ?: return null
        return jobList.firstOrNull { it.kind == CitadelJobKind.UPKEEP && it.jobClass == downgrade.jobClass && it.index == downgrade.index }?.job
    }

    override fun upgradeCost(type: CitadelBuildingType, tier: Int): List<Int> =
        if (type == CitadelBuildingType.KEEP) keepUpgrades[tier] ?: nothing else nothing

    override fun upkeepCost(type: CitadelBuildingType, tier: Int): List<Int> = nothing

    override fun layoutStruct(layout: Int, tier: Int): Int {
        CitadelTables.requireLayout(layout, tier)
        return layoutStructs[layout][tierPairs[tier - CitadelTables.MIN_TIER]]
    }

    override fun landmarkArrival(layout: Int, tier: Int, landmark: CitadelLandmark): CitadelArrival? {
        CitadelTables.requireLayout(layout, tier)
        return if (landmark == CitadelLandmark.PORTAL) portalArrivals[layout] else null
    }

    override fun npcCoord(layout: Int, tier: Int, param: Int): CitadelCoord? {
        CitadelTables.requireLayout(layout, tier)
        return npcLayouts[layout to tier]?.get(param)
    }

    override fun plotSlot(layout: Int, tier: Int, plot: Int): CitadelPlotSlot? = null

    override fun customGrade(type: Int, grade: Int): List<List<CitadelCustomOption>?>? = catalogue[type to grade]

    override fun requirements(type: CitadelBuildingType, tier: Int): List<Int> =
        if (type == CitadelBuildingType.KEEP) wallRequirements.getValue(tier)
        else typeRequirements[type]?.get(tier) ?: List(CacheCitadelTables.REQUIREMENT_PARAMS.size) { 0 }
}
