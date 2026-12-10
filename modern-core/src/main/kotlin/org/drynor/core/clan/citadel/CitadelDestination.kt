package org.drynor.core.clan.citadel

enum class CitadelCustomType(val id: Int, val grades: IntRange = CitadelCustomisations.BASIC..CitadelCustomisations.GRAND) {
    STATUE(1),
    COMBAT_PILLAR(10),
    COMBAT_STATUE(11),
    WEAPON_RACK(12),
    TOPIARY(20),
    FOUNTAIN(21),
    DRAGON_PERCH(30, CitadelCustomisations.GRAND..CitadelCustomisations.GRAND),
    ;

    companion object {
        fun forId(id: Int): CitadelCustomType? = entries.firstOrNull { it.id == id }
    }
}

enum class CitadelCustomKind(val hotspot: Boolean, val types: List<CitadelCustomType>) {
    BLANKET(false, emptyList()),
    HOTSPOT_2X2(true, listOf(CitadelCustomType.COMBAT_PILLAR, CitadelCustomType.COMBAT_STATUE, CitadelCustomType.WEAPON_RACK)),
    HOTSPOT_3X3(true, listOf(CitadelCustomType.STATUE)),
    HOTSPOT_4X4(true, listOf(CitadelCustomType.TOPIARY, CitadelCustomType.FOUNTAIN)),
    HOTSPOT_5X5(true, listOf(CitadelCustomType.DRAGON_PERCH)),
}

enum class CitadelDestination(val id: Int, val minTier: Int, val kind: CitadelCustomKind = CitadelCustomKind.BLANKET) {
    PLANT(103, 2),
    KEEP_FLAG(105, 5),
    PARTY_CHAIR(100, 3),
    PARTY_TABLE(101, 3),
    SUNDIAL(104, 3),
    FLAG(102, 4),
    KEEP_FIRE(109, 2),
    TAPESTRY(106, 3),
    BANNERS(107, 3),
    SHIELDS(108, 4),
    KEEP_GROUND_FLOOR_WINDOWS(110, 4),
    KEEP_FIRST_FLOOR_WINDOWS(111, 4),
    KEEP_DOORS(112, 3),
    KEEP_WALL_PATTERN(113, 1),
    HOTSPOT_2X2_1(21, 1, CitadelCustomKind.HOTSPOT_2X2),
    HOTSPOT_2X2_2(22, 1, CitadelCustomKind.HOTSPOT_2X2),
    HOTSPOT_2X2_3(23, 2, CitadelCustomKind.HOTSPOT_2X2),
    HOTSPOT_2X2_4(24, 2, CitadelCustomKind.HOTSPOT_2X2),
    HOTSPOT_2X2_5(25, 4, CitadelCustomKind.HOTSPOT_2X2),
    HOTSPOT_2X2_6(26, 4, CitadelCustomKind.HOTSPOT_2X2),
    HOTSPOT_2X2_7(27, 6, CitadelCustomKind.HOTSPOT_2X2),
    HOTSPOT_2X2_8(28, 6, CitadelCustomKind.HOTSPOT_2X2),
    HOTSPOT_4X4_1(41, 1, CitadelCustomKind.HOTSPOT_4X4),
    HOTSPOT_4X4_2(42, 1, CitadelCustomKind.HOTSPOT_4X4),
    HOTSPOT_4X4_3(43, 4, CitadelCustomKind.HOTSPOT_4X4),
    HOTSPOT_4X4_4(44, 4, CitadelCustomKind.HOTSPOT_4X4),
    HOTSPOT_4X4_5(45, 6, CitadelCustomKind.HOTSPOT_4X4),
    HOTSPOT_3X3_1(31, 1, CitadelCustomKind.HOTSPOT_3X3),
    HOTSPOT_3X3_2(32, 1, CitadelCustomKind.HOTSPOT_3X3),
    HOTSPOT_3X3_3(33, 1, CitadelCustomKind.HOTSPOT_3X3),
    HOTSPOT_3X3_4(34, 1, CitadelCustomKind.HOTSPOT_3X3),
    HOTSPOT_3X3_5(35, 1, CitadelCustomKind.HOTSPOT_3X3),
    HOTSPOT_5X5_1(51, 6, CitadelCustomKind.HOTSPOT_5X5),
    ;

    fun accepts(type: Int): Boolean = if (kind == CitadelCustomKind.BLANKET) type == id else kind.types.any { it.id == type }

    companion object {
        fun forId(id: Int): CitadelDestination? = entries.firstOrNull { it.id == id }
    }
}
