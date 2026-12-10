package org.drynor.core.model

import kotlinx.serialization.Serializable

@Serializable
class ClanEvent(
    var type: Int = 0,
    var subtype: Int = 0,
    var place: Int = 0,
    var world: Int = 0,
    var runeday: Int = 0,
    var time: Int = 0,
    var minimumRank: ClanRank = ClanRank.NONE,
    var mandatory: Boolean = false,
    var forumQfc: Long = Clan.NO_FORUM_QFC,
) {
    fun empty(): Boolean = type == 0 || place == 0 || world == 0

    fun copy(): ClanEvent = ClanEvent(type, subtype, place, world, runeday, time, minimumRank, mandatory, forumQfc)

    private fun fields(): List<Any> = listOf(type, subtype, place, world, runeday, time, minimumRank, mandatory, forumQfc)

    override fun equals(other: Any?): Boolean = other is ClanEvent && fields() == other.fields()

    override fun hashCode(): Int = fields().hashCode()
}
