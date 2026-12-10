package org.drynor.core.clan.citadel

import kotlinx.serialization.Serializable
import org.drynor.core.cache.EnumDefinitions
import org.drynor.core.cache.StructDefinitions
import org.drynor.core.gameval.gen.Enum
import org.drynor.core.gameval.gen.Param
import org.drynor.core.gameval.gen.Struct
import org.drynor.core.model.CitadelCustomisation
import world.gregs.voidps.cache.definition.data.StructDefinition
import world.gregs.voidps.type.Tile

@Serializable
enum class CitadelBuildingType(val id: Int, val shownFromTier: Int = 0) {
    WOODCUTTER(1, 1),
    MINE(2, 2),
    KILN(3, 3),
    FURNACE(4, 3),
    LOOM(5, 5),
    BARBECUE(6, 6),
    OBELISK(7, 5),
    KEEP(17),
    STOREHOUSE(18),
    BATTLEFIELD(19),
    ;

    val plot: Boolean get() = this in PLOTS

    companion object {
        val PLOTS: List<CitadelBuildingType> = listOf(WOODCUTTER, MINE, KILN, FURNACE, LOOM, BARBECUE, OBELISK)

        fun forId(id: Int): CitadelBuildingType? = entries.firstOrNull { it.id == id }
    }
}

enum class CitadelJobClass(val id: Int) {
    CITADEL(1),
    STOREHOUSE(2),
    BATTLEFIELD(3),
    SKILL_PLOT(4),
    CUSTOM_SLOT(5),
    ;

    companion object {
        fun forId(id: Int): CitadelJobClass? = entries.firstOrNull { it.id == id }
    }
}

enum class CitadelJobKind(val ids: IntRange) {
    DOWNGRADE(1..299),
    UPKEEP(301..599),
    UPGRADE(601..900),
    ;

    companion object {
        fun of(job: Int): CitadelJobKind? = entries.firstOrNull { job in it.ids }
    }
}

data class CitadelJob(val job: Int, val struct: Int, val jobClass: CitadelJobClass, val index: Int?) {
    val kind: CitadelJobKind? get() = CitadelJobKind.of(job)

    val customisation: Boolean get() = jobClass == CitadelJobClass.CUSTOM_SLOT

    val slot: Int? get() = CitadelSlot.of(jobClass, index)
}

data class CitadelArrival(val x: Int, val y: Int, val level: Int, val facing: Int)

data class CitadelCoord(val x: Int, val y: Int, val level: Int)

enum class CitadelPlotOrientation {
    VERTICAL,
    HORIZONTAL,
    ;

    companion object {
        fun forId(id: Int): CitadelPlotOrientation? = entries.getOrNull(id)
    }
}

data class CitadelPlotSlot(val corner: CitadelCoord, val orientation: CitadelPlotOrientation, val arrival: CitadelArrival?)

data class CitadelPlotParams(val corner: Int, val orientation: Int, val arrival: Int, val facing: Int)

data class CitadelCustomOption(val minTier: Int, val cost: List<Int>)

enum class CitadelLandmark(val coordParam: Int, val facingParam: Int) {
    PORTAL(Param.param_1617, Param.param_1618),
    KEEP(Param.param_1625, Param.param_1626),
    WELCOME(Param.param_1631, Param.param_1632),
    SQUARE(Param.param_1635, Param.param_1636),
    BATTLEFIELD(Param.param_1647, Param.param_1648),
}

interface CitadelTables {
    fun job(job: Int): CitadelJob?

    fun jobs(): List<CitadelJob>

    fun downgradeAffected(job: Int): Int?

    fun upgradeCost(type: CitadelBuildingType, tier: Int): List<Int>

    fun upkeepCost(type: CitadelBuildingType, tier: Int): List<Int>

    fun requirements(type: CitadelBuildingType, tier: Int): List<Int>

    fun layoutStruct(layout: Int, tier: Int): Int

    fun landmarkArrival(layout: Int, tier: Int, landmark: CitadelLandmark): CitadelArrival?

    fun npcCoord(layout: Int, tier: Int, param: Int): CitadelCoord?

    fun plotSlot(layout: Int, tier: Int, plot: Int): CitadelPlotSlot?

    fun customGrade(type: Int, grade: Int): List<List<CitadelCustomOption>?>?

    companion object {
        const val MIN_TIER = 1
        const val MAX_TIER = 7
        const val LAYOUTS = 4
        const val PLOT_SLOTS = 12

        private val PLOT_SLOTS_BY_TIER = listOf(2, 2, 4, 4, 8, 8, 12)

        fun plotSlots(tier: Int): Int {
            require(tier in MIN_TIER..MAX_TIER) { "tier $tier is not a citadel tier" }
            return PLOT_SLOTS_BY_TIER[tier - MIN_TIER]
        }

        fun requireLayout(layout: Int, tier: Int) {
            require(layout in 0 until LAYOUTS) { "layout $layout is not a citadel layout" }
            require(tier in MIN_TIER..MAX_TIER) { "tier $tier is not a citadel tier" }
        }
    }
}

object CacheCitadelTables : CitadelTables {

    private const val NO_COORD = -1
    private const val ABSENT_COORD = 0
    private const val ABSENT_INT = -1
    private const val UNTIERED_OPTION = 1

    private val CUSTOM_RESOURCE_PARAMS: List<Pair<Int, Int>> = listOf(
        Param.clan_custom_if_resource_type1 to Param.clan_custom_if_resource_cost1,
        Param.clan_custom_if_resource_type2 to Param.clan_custom_if_resource_cost2,
        Param.clan_custom_if_resource_type3 to Param.clan_custom_if_resource_cost3,
    )

    val PLOT_PARAMS: List<CitadelPlotParams> = listOf(
        CitadelPlotParams(Param.param_1651, Param.param_1652, Param.param_1653, Param.param_1654),
        CitadelPlotParams(Param.param_1657, Param.param_1658, Param.param_1659, Param.param_1660),
        CitadelPlotParams(Param.param_1663, Param.param_1664, Param.param_1665, Param.param_1666),
        CitadelPlotParams(Param.param_1669, Param.param_1670, Param.param_1671, Param.param_1672),
        CitadelPlotParams(Param.param_1675, Param.param_1676, Param.param_1677, Param.param_1678),
        CitadelPlotParams(Param.param_1681, Param.param_1682, Param.param_1683, Param.param_1684),
        CitadelPlotParams(Param.param_1687, Param.param_1688, Param.param_1689, Param.param_1690),
        CitadelPlotParams(Param.param_1693, Param.param_1694, Param.param_1695, Param.param_1696),
        CitadelPlotParams(Param.param_1699, Param.param_1700, Param.param_1701, Param.param_1702),
        CitadelPlotParams(Param.param_1705, Param.param_1706, Param.param_1707, Param.param_1708),
        CitadelPlotParams(Param.param_1711, Param.param_1712, Param.param_1713, Param.param_1714),
        CitadelPlotParams(Param.param_1717, Param.param_1718, Param.param_1719, Param.param_1720),
    )

    val COST_PARAMS: List<List<Int>> = listOf(
        listOf(Param.param_1483, Param.param_1484, Param.param_1485, Param.param_1486, Param.param_1487, Param.param_1488, Param.param_1489),
        listOf(Param.param_1490, Param.param_1491, Param.param_1492, Param.param_1493, Param.param_1494, Param.param_1495, Param.param_1496),
        listOf(Param.param_1497, Param.param_1498, Param.param_1499, Param.param_1500, Param.param_1501, Param.param_1502, Param.param_1503),
        listOf(Param.param_1504, Param.param_1505, Param.param_1506, Param.param_1507, Param.param_1508, Param.param_1509, Param.param_1510),
        listOf(Param.param_1511, Param.param_1512, Param.param_1513, Param.param_1514, Param.param_1515, Param.param_1516, Param.param_1517),
        listOf(Param.param_1518, Param.param_1519, Param.param_1520, Param.param_1521, Param.param_1522, Param.param_1523, Param.param_1524),
    )

    val REQUIREMENT_PARAMS: List<Int> = listOf(
        Param.clan_build_req_wall_tier, Param.clan_build_req_warehouse_tier, Param.clan_build_req_battlefield_tier,
        Param.clan_build_req_woodcutting_tier, Param.clan_build_req_mining_tier, Param.clan_build_req_firemaking_tier,
        Param.clan_build_req_smithing_tier, Param.clan_build_req_crafting_tier, Param.clan_build_req_cooking_tier,
        Param.clan_build_req_summoning_tier,
    )

    private val jobList: List<CitadelJob> by lazy {
        EnumDefinitions.getEnum(Enum.clan_build_jobinfo).getValues().keys.sorted().mapNotNull(::job)
    }

    override fun job(job: Int): CitadelJob? {
        val structId = EnumDefinitions.getEnum(Enum.clan_build_jobinfo).getInt(job).takeIf { it >= 0 } ?: return null
        val struct = StructDefinitions.getStruct(structId)
        val jobClass = CitadelJobClass.forId(struct.getIntValue(Param.clan_build_plot_type)) ?: return null
        return CitadelJob(job, structId, jobClass, struct.params?.get(Param.clan_build_plot_index) as? Int)
    }

    override fun jobs(): List<CitadelJob> = jobList

    override fun downgradeAffected(job: Int): Int? =
        EnumDefinitions.getEnum(Enum.clan_build_downgrade_affected).getInt(job).takeIf { CitadelJobKind.of(it) == CitadelJobKind.UPKEEP }

    override fun upgradeCost(type: CitadelBuildingType, tier: Int): List<Int> = costs(
        when (type) {
            CitadelBuildingType.KEEP -> Struct.struct_2031
            CitadelBuildingType.STOREHOUSE -> Struct.struct_2032
            CitadelBuildingType.BATTLEFIELD -> Struct.struct_2033
            else -> EnumDefinitions.getEnum(Enum.clan_build_skillplot_costs).getInt(type.id)
        },
        tier,
    )

    override fun upkeepCost(type: CitadelBuildingType, tier: Int): List<Int> = costs(
        when (type) {
            CitadelBuildingType.KEEP -> Struct.struct_2021
            CitadelBuildingType.STOREHOUSE -> Struct.struct_2022
            CitadelBuildingType.BATTLEFIELD -> Struct.struct_2023
            else -> EnumDefinitions.getEnum(Enum.clan_build_skillplot_upkeep).getInt(type.id)
        },
        tier,
    )

    override fun requirements(type: CitadelBuildingType, tier: Int): List<Int> {
        require(tier in 0..CitadelTables.MAX_TIER) { "tier $tier is not a citadel tier" }
        val byTier = EnumDefinitions.getEnum(EnumDefinitions.getEnum(Enum.clan_build_hotspot_type_to_reqs_enum).getInt(type.id))
        val struct = StructDefinitions.getStruct(byTier.getInt(tier))
        return REQUIREMENT_PARAMS.map { struct.getIntValue(it) }
    }

    override fun layoutStruct(layout: Int, tier: Int): Int {
        CitadelTables.requireLayout(layout, tier)
        val byTier = EnumDefinitions.getEnum(Enum.citadel_layout_index_to_tier_enum).getInt(layout)
        return EnumDefinitions.getEnum(byTier).getInt(tier)
    }

    override fun landmarkArrival(layout: Int, tier: Int, landmark: CitadelLandmark): CitadelArrival? {
        val struct = StructDefinitions.getStruct(layoutStruct(layout, tier))
        if (struct.getIntValue(landmark.coordParam, ABSENT_COORD) == ABSENT_COORD) return null
        return arrival(struct, landmark.coordParam, landmark.facingParam)
    }

    fun npcLayoutStruct(layout: Int, tier: Int): Int {
        CitadelTables.requireLayout(layout, tier)
        val byTier = EnumDefinitions.getEnum(Enum.citadel_npc_layout_index_to_tier_enum).getInt(layout)
        return EnumDefinitions.getEnum(byTier).getInt(tier)
    }

    override fun npcCoord(layout: Int, tier: Int, param: Int): CitadelCoord? {
        val coord = StructDefinitions.getStruct(npcLayoutStruct(layout, tier)).getIntValue(param, NO_COORD)
        return if (coord == NO_COORD) null else CitadelCoord(Tile.x(coord), Tile.y(coord), Tile.level(coord))
    }

    override fun plotSlot(layout: Int, tier: Int, plot: Int): CitadelPlotSlot? {
        require(plot in 1..CitadelTables.PLOT_SLOTS) { "plot $plot is not a citadel plot slot" }
        val params = PLOT_PARAMS[plot - 1]
        val struct = StructDefinitions.getStruct(layoutStruct(layout, tier))
        val corner = struct.getIntValue(params.corner, ABSENT_COORD).takeIf { it != ABSENT_COORD } ?: return null
        val orientation = CitadelPlotOrientation.forId(struct.getIntValue(params.orientation, ABSENT_INT)) ?: return null
        val arrival = if (struct.getIntValue(params.arrival, ABSENT_COORD) == ABSENT_COORD) null else arrival(struct, params.arrival, params.facing)
        return CitadelPlotSlot(CitadelCoord(Tile.x(corner), Tile.y(corner), Tile.level(corner)), orientation, arrival)
    }

    override fun customGrade(type: Int, grade: Int): List<List<CitadelCustomOption>?>? {
        val grades = entry(Enum.clan_custom_category_enums, type) ?: return null
        val sections = entry(grades, grade) ?: return null
        return (1..CitadelCustomisation.OPTIONS).map { section -> entry(sections, section)?.let(::customOptions) }
    }

    private fun entry(enum: Int, key: Int): Int? = (EnumDefinitions.getEnum(enum).getValues()[key] as? Int)?.takeIf { it >= 0 }

    private fun customOptions(section: Int): List<CitadelCustomOption> =
        (1..EnumDefinitions.getEnum(section).getSize()).map { option -> customOption(entry(section, option)) }

    private fun customOption(structId: Int?): CitadelCustomOption {
        val cost = IntArray(CitadelFunding.PAID.size)
        val struct = structId?.let(StructDefinitions::getStruct) ?: return CitadelCustomOption(UNTIERED_OPTION, cost.toList())
        for ((typeParam, costParam) in CUSTOM_RESOURCE_PARAMS) {
            val column = CitadelFunding.PAID.indexOfFirst { it.id == struct.getIntValue(typeParam) }
            if (column >= 0) cost[column] += struct.getIntValue(costParam)
        }
        return CitadelCustomOption(struct.getIntValue(Param.clan_custom_if_tier, UNTIERED_OPTION), cost.toList())
    }

    private fun arrival(struct: StructDefinition, coordParam: Int, facingParam: Int): CitadelArrival {
        val coord = struct.getIntValue(coordParam)
        return CitadelArrival(Tile.x(coord), Tile.y(coord), Tile.level(coord), struct.getIntValue(facingParam))
    }

    private fun costs(structId: Int, tier: Int): List<Int> {
        require(tier in CitadelTables.MIN_TIER..CitadelTables.MAX_TIER) { "tier $tier is not a citadel tier" }
        val struct = StructDefinitions.getStruct(structId)
        return COST_PARAMS.map { column -> struct.getIntValue(column[tier - CitadelTables.MIN_TIER]) }
    }
}
