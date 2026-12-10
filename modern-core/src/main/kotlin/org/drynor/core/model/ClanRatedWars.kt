package org.drynor.core.model

import kotlinx.serialization.Serializable

@Serializable
class ClanWarRecord(
    var rating: Int = INITIAL_RATING,
    var points: Long = 0L,
    var matches: Long = 0L,
    var wins: Long = 0L,
    var draws: Long = 0L,
    var losses: Long = 0L,
) {
    fun copy(): ClanWarRecord = ClanWarRecord(rating, points, matches, wins, draws, losses)

    companion object {
        const val INITIAL_RATING = 1000
    }
}

@Serializable
class ClanRatedWars(
    var free: ClanWarRecord = ClanWarRecord(),
    var members: ClanWarRecord = ClanWarRecord(),
) {
    fun table(membersWorld: Boolean): ClanWarRecord = if (membersWorld) members else free

    fun copy(): ClanRatedWars = ClanRatedWars(free.copy(), members.copy())
}
