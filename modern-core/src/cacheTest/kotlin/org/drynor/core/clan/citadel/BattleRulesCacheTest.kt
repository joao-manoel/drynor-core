package org.drynor.core.clan.citadel

import org.drynor.core.cache.EnumDefinitions
import org.drynor.core.cache.VarBitDefinitions
import org.drynor.core.gameval.gen.Enum
import org.drynor.core.gameval.gen.Varp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BattleRulesCacheTest {

    private val tables = CacheBattleRuleTables

    @Test
    fun `rules follow the key order of enum 3921`() {
        val rules = EnumDefinitions.getEnum(Enum.clan_field_rules)
        assertEquals(BattleRule.entries.map { it.enum }, rules.getValues().keys.sorted().map(rules::getInt))
    }

    @Test
    fun `every rule field is its varbit on varp 1736`() {
        for (rule in BattleRule.entries) {
            val varbit = VarBitDefinitions.getDefs(rule.varbit)
            assertEquals(Varp.rand_temp_int_28, varbit.index, rule.name)
            assertEquals(varbit.startBit, rule.field.shift, rule.name)
            assertEquals(varbit.endBit - varbit.startBit + 1, rule.field.bits, rule.name)
        }
    }

    @Test
    fun `every option of a rule fits its field`() {
        for (rule in BattleRule.entries) assertTrue(tables.optionCount(rule) - 1 <= rule.field.max, rule.name)
    }

    @Test
    fun `dropdown offsets match the client's cumulative option counts`() {
        assertEquals(listOf(0, 4, 6, 8, 12, 15, 31, 47, 55, 59, 61, 63, 67, 69, 71, 73, 75, 77), BattleDropdown(tables).offsets)
        assertEquals(79, BattleDropdown(tables).size)
    }

    @Test
    fun `time limits are the minutes enum 3929 shows`() {
        val labels = EnumDefinitions.getEnum(Enum.clan_field_rules_endcondition_timelimit)
        val minutes = labels.getValues().keys.sorted().map { key -> labels.getString(key).takeWhile(Char::isDigit).toIntOrNull() }
        assertEquals(BattleRules.TIME_LIMIT_MINUTES, minutes)
    }

    @Test
    fun `end points and kill rewards come from enums 3928 and 3940`() {
        assertNull(tables.endPoints(0))
        assertEquals(5, tables.endPoints(1))
        assertEquals(65000, tables.endPoints(15))
        assertEquals(listOf(0, BattleSettings.KEY_REWARD, 1, 5), (0..3).map(tables::killReward))
    }
}
