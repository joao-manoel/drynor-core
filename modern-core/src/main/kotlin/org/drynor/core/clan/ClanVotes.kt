package org.drynor.core.clan

import kotlinx.serialization.Serializable
import org.drynor.core.model.Clan
import org.drynor.core.model.CitadelPermission
import org.drynor.core.model.ClanRank
import org.drynor.core.model.ClanVoteResult
import java.util.concurrent.TimeUnit

@Serializable
class ClanVote(
    val id: Int,
    val starter: String,
    val startedAt: Long,
    val durationMinutes: Int,
    val minimumRank: ClanRank,
    var yes: Int = 0,
    var no: Int = 0,
    val voters: MutableSet<String> = LinkedHashSet(),
) {
    val endsAt: Long get() = startedAt + TimeUnit.MINUTES.toMillis(durationMinutes.toLong())

    fun open(now: Long): Boolean = now < endsAt

    fun minutesLeft(now: Long): Int {
        val remaining = (endsAt - now).coerceAtLeast(0)
        return ((remaining + ClanVotes.MINUTE_MILLIS - 1) / ClanVotes.MINUTE_MILLIS).toInt()
    }

    fun copy(): ClanVote = ClanVote(id, starter, startedAt, durationMinutes, minimumRank, yes, no, voters.toMutableSet())

    fun result(): ClanVoteResult = ClanVoteResult(id, starter, durationMinutes, minimumRank, yes, no, voters.toMutableSet())
}

object ClanVotes {
    const val NO_VOTE = 0
    val MINUTE_MILLIS: Long = TimeUnit.MINUTES.toMillis(1)
    val DURATIONS: IntRange = 1..10
    val MINIMUM_RANKS: List<ClanRank> = listOf(
        ClanRank.RECRUIT, ClanRank.CORPORAL, ClanRank.SERGEANT, ClanRank.LIEUTENANT, ClanRank.CAPTAIN, ClanRank.GENERAL, ClanRank.ADMIN,
    )

    const val NO_PERMISSION = "You do not have permission to start a clan vote."
    const val ALREADY_OPEN = "A clan vote is already in progress."
    const val BAD_DURATION = "Choose how long the vote will last."
    const val BAD_RANK = "Choose the lowest rank that may vote."
    const val NOT_OPEN = "There is no clan vote in progress."
    const val ALREADY_VOTED = "You have already voted."
    const val RANK_TOO_LOW = "Your rank is too low to vote on this."

    fun mayStart(clan: Clan, username: String): Boolean =
        ClanRules.isMember(clan, username) && CitadelPermission.START_VOTE.granted(clan, ClanRules.rankOf(clan, username))

    fun mayVote(clan: Clan, username: String, minimumRank: ClanRank): Boolean =
        ClanRules.isMember(clan, username) && ClanRules.rankOf(clan, username).ordinal >= minimumRank.ordinal

    fun startRefusal(clan: Clan, username: String, voteOpen: Boolean, durationMinutes: Int, minimumRank: ClanRank): String? = when {
        !ClanRules.isMember(clan, username) -> ClanRules.NOT_IN_CLAN
        !mayStart(clan, username) -> NO_PERMISSION
        voteOpen -> ALREADY_OPEN
        durationMinutes !in DURATIONS -> BAD_DURATION
        minimumRank !in MINIMUM_RANKS -> BAD_RANK
        else -> null
    }

    fun judgeStart(clan: Clan, username: String, voteOpen: Boolean, durationMinutes: Int, minimumRank: ClanRank): ClanDecision =
        decide(startRefusal(clan, username, voteOpen, durationMinutes, minimumRank))

    fun start(clan: Clan, starter: String, durationMinutes: Int, minimumRank: ClanRank, now: Long): ClanVote =
        ClanVote(nextId(clan.lastVote, now), starter, now, durationMinutes, minimumRank)

    fun nextId(last: ClanVoteResult?, now: Long): Int = maxOf((last?.id ?: NO_VOTE) + 1, TimeUnit.MILLISECONDS.toMinutes(now).toInt())

    fun castRefusal(clan: Clan, username: String, voteOpen: Boolean, voters: Collection<String>, minimumRank: ClanRank): String? = when {
        !ClanRules.isMember(clan, username) -> ClanRules.NOT_IN_CLAN
        !voteOpen -> NOT_OPEN
        username in voters -> ALREADY_VOTED
        !mayVote(clan, username, minimumRank) -> RANK_TOO_LOW
        else -> null
    }

    fun judgeCast(clan: Clan, username: String, voteOpen: Boolean, voters: Collection<String>, minimumRank: ClanRank): ClanDecision =
        decide(castRefusal(clan, username, voteOpen, voters, minimumRank))

    fun judgeCast(clan: Clan, username: String, vote: ClanVote?, now: Long): ClanDecision =
        judgeCast(clan, username, vote?.open(now) == true, vote?.voters.orEmpty(), vote?.minimumRank ?: ClanRank.RECRUIT)

    fun cast(clan: Clan, username: String, vote: ClanVote?, yes: Boolean, now: Long): ClanDecision {
        val decision = judgeCast(clan, username, vote, now)
        if (!decision.allowed || vote == null) return decision
        vote.voters += username
        if (yes) vote.yes++ else vote.no++
        return decision
    }

    private fun decide(refusal: String?): ClanDecision = refusal?.let { ClanDecision.Denied(it) } ?: ClanDecision.Allowed
}


/** Runtime projection of the persisted vote; no separate transport or cache owns it. */
data class ClanVoteSnapshot(
    val clanName: String, val id: Int, val starter: String, val durationMinutes: Int,
    val minimumRank: ClanRank, val yes: Int, val no: Int, val voters: Set<String>,
    val inProgress: Boolean, val minutesLeft: Int,
)
