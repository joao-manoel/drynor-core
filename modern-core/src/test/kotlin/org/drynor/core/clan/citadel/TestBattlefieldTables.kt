package org.drynor.core.clan.citadel

import org.drynor.core.gameval.gen.Struct

object TestBattlefieldTables : BattlefieldTables {
    const val DELETE = 0
    const val PORTAL_RED = 2
    const val WATER = 6
    const val BARRIER = 8
    const val SPIKES = 16
    const val FLAG_RED = 37
    const val UNKNOWN = 99

    private val elements = listOf(
        BattlefieldElementType(DELETE, Struct.clan_field_delete, BattlefieldCategory.AREA, listOf(null, null, null)),
        BattlefieldElementType(PORTAL_RED, Struct.clan_field_portal_red, BattlefieldCategory.DIRECT, listOf(null, null, null)),
        BattlefieldElementType(WATER, Struct.clan_field_water, BattlefieldCategory.AREA, listOf(null, null, null)),
        BattlefieldElementType(BARRIER, Struct.clan_field_barrier_tall_grey, BattlefieldCategory.BARRIER, listOf(5, 6, 12)),
        BattlefieldElementType(SPIKES, Struct.clan_field_spikes, BattlefieldCategory.AREA, listOf(16, null, null)),
        BattlefieldElementType(FLAG_RED, Struct.clan_field_flagspawnred, BattlefieldCategory.SPAWN, listOf(2, 2, 2)),
    )

    override fun elements(): List<BattlefieldElementType> = elements
}
