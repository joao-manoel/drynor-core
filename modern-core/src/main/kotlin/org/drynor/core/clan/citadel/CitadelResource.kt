package org.drynor.core.clan.citadel

import kotlinx.serialization.Serializable

@Serializable
enum class CitadelResource(val id: Int, val label: String, val producer: CitadelBuildingType, val lockSlot: Int, val goalTier: Int, val minPlotTier: Int = CitadelTables.MIN_TIER) {
    TIMBER(1, "timber", CitadelBuildingType.WOODCUTTER, lockSlot = 0, goalTier = 1),
    STONE(2, "stone", CitadelBuildingType.MINE, lockSlot = 1, goalTier = 2),
    CHARCOAL(3, "charcoal", CitadelBuildingType.KILN, lockSlot = 4, goalTier = 3),
    ORE(4, "ore", CitadelBuildingType.MINE, lockSlot = 2, goalTier = 3, minPlotTier = 3),
    BARS(5, "metal bars", CitadelBuildingType.FURNACE, lockSlot = 7, goalTier = 3),
    PRECIOUS_ORE(6, "precious ore", CitadelBuildingType.MINE, lockSlot = 3, goalTier = 4, minPlotTier = 4),
    PRECIOUS_BARS(7, "precious metal bars", CitadelBuildingType.FURNACE, lockSlot = 8, goalTier = 4, minPlotTier = 4),
    CLOTH(8, "cloth", CitadelBuildingType.LOOM, lockSlot = 6, goalTier = 5),
    RATIONS(9, "rations", CitadelBuildingType.BARBECUE, lockSlot = 5, goalTier = 6),
    MINIONS(10, "minions", CitadelBuildingType.OBELISK, lockSlot = 9, goalTier = 5),
    ;

    val index: Int get() = ordinal

    val key: String get() = name.lowercase()

    val recipe: List<CitadelResource>
        get() = when (this) {
            BARS -> listOf(ORE, CHARCOAL)
            PRECIOUS_BARS -> listOf(PRECIOUS_ORE, CHARCOAL)
            else -> emptyList()
        }

    companion object {
        const val HUNDREDTHS_PER_UNIT = 100L

        fun forId(id: Int): CitadelResource? = entries.firstOrNull { it.id == id }

        fun forKey(key: String): CitadelResource? = entries.firstOrNull { it.key == key.trim().lowercase() }
    }
}
