package org.drynor.core.clan.citadel

import org.drynor.core.cache.EnumDefinitions
import org.drynor.core.gameval.gen.Enum
import org.drynor.core.gameval.gen.Struct
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BattlefieldTablesCacheTest {

    private val tables = CacheBattlefieldTables

    @Test
    fun `the delete tool is the empty type and wipes`() {
        val delete = assertNotNull(tables.element(BattlefieldRules.EMPTY))
        assertEquals(Struct.clan_field_delete, delete.struct)
        assertEquals(BattlefieldCategory.AREA, delete.category)
        assertTrue(delete.wipes)
    }

    @Test
    fun `categories and option enums come from params 1466 and 1470 to 1472`() {
        val barrier = assertNotNull(tables.keyOf(Struct.clan_field_barrier_tall_grey)?.let(tables::element))
        assertEquals(BattlefieldCategory.BARRIER, barrier.category)
        assertEquals(
            listOf(Enum.clan_field_options_barrier_skill, Enum.clan_field_options_barrier_difficulty, Enum.clan_field_options_respawntime).map { EnumDefinitions.getEnum(it).getSize() },
            barrier.optionCounts,
        )
        val neutralFlag = assertNotNull(tables.keyOf(Struct.clan_field_flagspawngrey)?.let(tables::element))
        assertNull(neutralFlag.optionCount(0))
        assertEquals(BattlefieldCategory.DIRECT, assertNotNull(tables.keyOf(Struct.clan_field_goal_red)?.let(tables::element)).category)
        assertEquals(BattlefieldCategory.DIRECT, assertNotNull(tables.keyOf(Struct.clan_field_portal_red)?.let(tables::element)).category)
    }

    @Test
    fun `every option an element offers fits the bit field its category packs it in`() {
        for (element in tables.elements()) {
            for ((index, field) in element.category.options.withIndex()) {
                val count = element.optionCount(index) ?: continue
                assertTrue(count - 1 <= field.max, "element ${element.key} option ${index + 1} offers $count values in ${field.bits} bits")
            }
        }
    }

    @Test
    fun `every element key fits the 8-bit type field`() {
        assertTrue(tables.elements().all { it.key in 0..UByte.MAX_VALUE.toInt() })
    }
}
