package org.drynor.core.clan.citadel

import org.drynor.core.cache.EnumDefinitions
import org.drynor.core.cache.StructDefinitions
import org.drynor.core.gameval.gen.Enum
import org.drynor.core.gameval.gen.Param
import org.drynor.core.gameval.gen.Struct

data class BattlefieldField(val shift: Int, val bits: Int) {
    val max: Int get() = (1 shl bits) - 1

    fun read(props: Int): Int = (props ushr shift) and max

    fun write(props: Int, value: Int): Int = props or ((value and max) shl shift)
}

enum class BattlefieldCategory(val id: Int, val options: List<BattlefieldField>) {
    DIRECT(NO_CATEGORY, listOf(BattlefieldField(0, BattlefieldElementWord.PROPS_BITS))),
    AREA(1, listOf(BattlefieldField(14, 4))),
    BARRIER(2, listOf(BattlefieldField(0, 8), BattlefieldField(8, 6), BattlefieldField(14, 4))),
    POWER_UP(3, listOf(BattlefieldField(0, 8), BattlefieldField(8, 5), BattlefieldField(13, 5))),
    TAG_MARKER(4, listOf(BattlefieldField(0, 8), BattlefieldField(8, 6))),
    MONSTER(5, listOf(BattlefieldField(0, 8), BattlefieldField(8, 4), BattlefieldField(12, 6))),
    SPAWN(6, listOf(BattlefieldField(0, 6), BattlefieldField(6, 4), BattlefieldField(10, 8))),
    ;

    companion object {
        val WIDTH = BattlefieldField(0, 7)
        val HEIGHT = BattlefieldField(7, 7)

        fun of(id: Int): BattlefieldCategory = entries.firstOrNull { it != DIRECT && it.id == id } ?: DIRECT
    }
}

private const val NO_CATEGORY = -1

data class BattlefieldElementType(val key: Int, val struct: Int, val category: BattlefieldCategory, val optionCounts: List<Int?>) {
    val wipes: Boolean get() = struct == Struct.clan_field_delete

    fun optionCount(index: Int): Int? = optionCounts.getOrNull(index)
}

interface BattlefieldTables {
    fun elements(): List<BattlefieldElementType>

    fun element(key: Int): BattlefieldElementType? = elements().firstOrNull { it.key == key }

    fun keyOf(struct: Int): Int? = elements().firstOrNull { it.struct == struct }?.key
}

object CacheBattlefieldTables : BattlefieldTables {
    private const val ABSENT = -1

    private val OPTION_PARAMS = listOf(Param.clan_field_element_option1, Param.clan_field_element_option2, Param.clan_field_element_option3)

    private val byKey: Map<Int, BattlefieldElementType> by lazy {
        val elements = EnumDefinitions.getEnum(Enum.clan_field_elements)
        elements.getValues().keys.sorted().mapNotNull { key ->
            val structId = elements.getInt(key).takeIf { it >= 0 } ?: return@mapNotNull null
            val struct = StructDefinitions.getStruct(structId)
            val counts = OPTION_PARAMS.map { param -> struct.getIntValue(param, ABSENT).takeIf { it >= 0 }?.let { EnumDefinitions.getEnum(it).getSize() } }
            key to BattlefieldElementType(key, structId, BattlefieldCategory.of(struct.getIntValue(Param.clan_field_element_category, ABSENT)), counts)
        }.toMap()
    }

    override fun elements(): List<BattlefieldElementType> = byKey.values.toList()

    override fun element(key: Int): BattlefieldElementType? = byKey[key]
}
