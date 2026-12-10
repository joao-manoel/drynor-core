package org.drynor.core.clan

import org.drynor.core.model.Clan
import org.drynor.core.model.CitadelPermission
import org.drynor.core.model.ClanRank
import java.util.concurrent.TimeUnit

object ClanMeetings {
    const val CAPACITY = 10
    const val ANYONE = 0
    const val HIGHEST_OFFSET = 127
    const val PRIVATE_KEEP_TIER = 2
    const val INVITATION_MINUTES = 15L
    private val MINUTE_MILLIS: Long = TimeUnit.MINUTES.toMillis(1)
    val INVITATION_MILLIS: Long = TimeUnit.MINUTES.toMillis(INVITATION_MINUTES)
    val OFFSETS: IntRange = ANYONE..HIGHEST_OFFSET

    const val NO_PERMISSION = "You do not have permission to start a private meeting."
    const val ADMIN_ONLY = "Only clan admins may start a private meeting in the Clan Camp tent."
    const val KEEP_TIER_TOO_LOW = "The keep meeting rooms can be made private once the citadel reaches tier 2."
    const val ROOM_FULL = "The meeting room is full."
    const val PRIVATE = "This is a private meeting."
    const val EXPIRED = "That invitation has expired."
    const val RANK_TOO_HIGH = "You cannot exclude ranks above your own."

    val INVITABLE_RANKS: List<ClanRank> = listOf(
        ClanRank.RECRUIT, ClanRank.CORPORAL, ClanRank.SERGEANT, ClanRank.LIEUTENANT, ClanRank.CAPTAIN, ClanRank.GENERAL,
        ClanRank.ADMIN, ClanRank.ORGANIZER, ClanRank.COORDINATOR, ClanRank.OVERSEER, ClanRank.DEPUTY_OWNER, ClanRank.OWNER,
    )

    private val PICKABLE: Set<Int> = (listOf(ClanRank.NONE) + INVITABLE_RANKS).mapTo(HashSet(), ::offsetOf)

    fun offsetOf(rank: ClanRank): Int = (rank.iconId + 1).coerceIn(OFFSETS)

    fun offsetOf(clan: Clan, username: String): Int =
        if (ClanRules.isMember(clan, username)) offsetOf(ClanRules.rankOf(clan, username)) else ANYONE

    fun startRefusal(clan: Clan, username: String, adminOnly: Boolean): String? {
        if (!ClanRules.isMember(clan, username)) return NO_PERMISSION
        val rank = ClanRules.rankOf(clan, username)
        if (adminOnly) return if (rank.ordinal >= ClanRank.ADMIN.ordinal) null else ADMIN_ONLY
        return if (CitadelPermission.START_MEETING.granted(clan, rank)) null else NO_PERMISSION
    }

    fun pickRefusal(clan: Clan, username: String, offset: Int): String? = when {
        offset !in PICKABLE -> RANK_TOO_HIGH
        offset > offsetOf(clan, username) -> RANK_TOO_HIGH
        else -> null
    }

    fun meetsMinimum(clan: Clan, username: String, minimum: Int): Boolean =
        minimum == ANYONE || (ClanRules.isMember(clan, username) && offsetOf(clan, username) >= minimum)

    fun mayInviteRank(inviter: ClanRank, rank: ClanRank): Boolean = rank in INVITABLE_RANKS && rank.ordinal <= inviter.ordinal

    fun invitationValid(issuedAtMillis: Long, nowMillis: Long): Boolean = nowMillis - issuedAtMillis in 0 until INVITATION_MILLIS

    fun hasSpace(occupants: Int): Boolean = occupants < CAPACITY

    fun keepRoomMayBePrivate(citadelTier: Int): Boolean = citadelTier >= PRIVATE_KEEP_TIER

    fun minutesLeft(issuedAtMillis: Long, nowMillis: Long): Long {
        val remaining = (issuedAtMillis + INVITATION_MILLIS - nowMillis).coerceAtLeast(0)
        return (remaining + MINUTE_MILLIS - 1) / MINUTE_MILLIS
    }
}
