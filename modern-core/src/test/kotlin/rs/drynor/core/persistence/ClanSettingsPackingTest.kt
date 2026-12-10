package rs.drynor.core.persistence

import org.drynor.core.model.Clan
import org.drynor.core.model.ClanSetting
import world.gregs.voidps.cache.definition.cs2.CS2Type
import world.gregs.voidps.cache.definition.data.ClanVarDefinition
import kotlin.test.*

class ClanSettingsPackingTest {
    private val definitions = mapOf(
        3 to ClanVarDefinition(id = 3, type = CS2Type.INT),
        7 to ClanVarDefinition(id = 7, type = CS2Type.INT, baseVar = 3, startBit = 10, endBit = 20),
        11 to ClanVarDefinition(id = 11, type = CS2Type.INT, baseVar = 3, startBit = 24, endBit = 24)
    )
    private val codec = ClanJson(definition = definitions::get)

    @Test fun `named national flag overrides a stale base word in either insertion order`() {
        for (reverse in listOf(false, true)) {
            val fields = listOf(ClanSetting.NATIONAL_FLAG to 31, ClanSetting.HIDE_FLAG to 0, ClanSetting.VAR_3 to 0)
            val clan = Clan().apply {
                settings = (if (reverse) fields.reversed() else fields).associate { it.first.name to it.second }.toMutableMap()
            }
            val wire = codec.wireSettings(clan)
            assertEquals(31, ((wire.getValue(3) as Int) ushr 10) and 2047)
            assertEquals(31, codec.legacy(codec.legacy(clan).toString()).nationalFlag)
        }
    }
    @Test fun `unmodelled base bits and hide flag survive national flag packing`() {
        val clan = Clan().apply { settings = linkedMapOf(
            "NATIONAL_FLAG" to 31, "HIDE_FLAG" to 1, "VAR_3" to Int.MIN_VALUE
        ) }
        val word = codec.wireSettings(clan).getValue(3) as Int
        assertEquals(31, (word ushr 10) and 2047)
        assertEquals(1, (word ushr 24) and 1)
        assertTrue(word < 0)
        assertEquals(31, clan.nationalFlag)
    }
}
