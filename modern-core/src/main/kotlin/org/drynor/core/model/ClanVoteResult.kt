package org.drynor.core.model

import kotlinx.serialization.Serializable

@Serializable
class ClanVoteResult(
    var id: Int = 0,
    var starter: String = "",
    var durationMinutes: Int = 0,
    var minimumRank: ClanRank = ClanRank.RECRUIT,
    var yes: Int = 0,
    var no: Int = 0,
    var voters: MutableSet<String> = mutableSetOf(),
) {
    fun copy(): ClanVoteResult = ClanVoteResult(id, starter, durationMinutes, minimumRank, yes, no, voters.toMutableSet())
}
