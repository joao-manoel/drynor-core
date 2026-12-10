package org.drynor.core.clan

import org.drynor.core.cache.EnumDefinitions
import org.drynor.core.gameval.gen.Enum

interface ClanEventEnums {
    fun keys(enum: Int): Set<Int>

    fun subtypeEnum(type: Int): Int?

    fun typeName(type: Int): String? = null
}

object CacheClanEventEnums : ClanEventEnums {
    override fun keys(enum: Int): Set<Int> = EnumDefinitions.getEnum(enum).getValues().keys

    override fun subtypeEnum(type: Int): Int? = EnumDefinitions.getEnum(Enum.enum_3689).getValue(type) as? Int

    override fun typeName(type: Int): String? = EnumDefinitions.getEnum(Enum.clan_noticeboard_event_type).getValue(type) as? String
}
