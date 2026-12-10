package org.drynor.core.clan.citadel

import org.drynor.core.gameval.gen.Param

object CitadelHotspots {
    val COORD_PARAMS: Map<CitadelDestination, Int> = mapOf(
        CitadelDestination.HOTSPOT_2X2_1 to Param.citadel_2x2_hotspot_1_relative_coord,
        CitadelDestination.HOTSPOT_2X2_2 to Param.citadel_2x2_hotspot_2_relative_coord,
        CitadelDestination.HOTSPOT_2X2_3 to Param.citadel_2x2_hotspot_3_relative_coord,
        CitadelDestination.HOTSPOT_2X2_4 to Param.citadel_2x2_hotspot_4_relative_coord,
        CitadelDestination.HOTSPOT_2X2_5 to Param.citadel_2x2_hotspot_5_relative_coord,
        CitadelDestination.HOTSPOT_2X2_6 to Param.citadel_2x2_hotspot_6_relative_coord,
        CitadelDestination.HOTSPOT_2X2_7 to Param.citadel_2x2_hotspot_7_relative_coord,
        CitadelDestination.HOTSPOT_2X2_8 to Param.citadel_2x2_hotspot_8_relative_coord,
        CitadelDestination.HOTSPOT_3X3_1 to Param.citadel_3x3_hotspot_1_relative_coord,
        CitadelDestination.HOTSPOT_3X3_2 to Param.citadel_3x3_hotspot_2_relative_coord,
        CitadelDestination.HOTSPOT_3X3_3 to Param.citadel_3x3_hotspot_3_relative_coord,
        CitadelDestination.HOTSPOT_3X3_4 to Param.citadel_3x3_hotspot_4_relative_coord,
        CitadelDestination.HOTSPOT_3X3_5 to Param.citadel_3x3_hotspot_5_relative_coord,
        CitadelDestination.HOTSPOT_4X4_1 to Param.citadel_4x4_hotspot_1_relative_coord,
        CitadelDestination.HOTSPOT_4X4_2 to Param.citadel_4x4_hotspot_2_relative_coord,
        CitadelDestination.HOTSPOT_4X4_3 to Param.citadel_4x4_hotspot_3_relative_coord,
        CitadelDestination.HOTSPOT_4X4_4 to Param.citadel_4x4_hotspot_4_relative_coord,
        CitadelDestination.HOTSPOT_4X4_5 to Param.citadel_4x4_hotspot_5_relative_coord,
        CitadelDestination.HOTSPOT_5X5_1 to Param.citadel_5x5_hotspot_1_relative_coord,
    )

    fun coord(tables: CitadelTables, layout: Int, tier: Int, destination: CitadelDestination): CitadelCoord? {
        val param = COORD_PARAMS[destination] ?: return null
        return tables.npcCoord(layout, tier, param)?.takeUnless(::unplaced)
    }

    fun unplaced(coord: CitadelCoord): Boolean = coord.x == 0 && coord.y == 0 && coord.level == 0
}
