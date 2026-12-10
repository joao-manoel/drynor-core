package org.drynor.core.clan.rcw

import kotlinx.serialization.Serializable
import org.drynor.core.clan.ClanDecision
import org.drynor.core.clan.ClanRules
import org.drynor.core.model.Clan
import org.drynor.core.model.CitadelPermission

@Serializable
data class RatedClanWarSide(val clanName: String, val participants: Int, val kills: Int)

@Serializable
data class RatedClanWarResult(
    val challenger: RatedClanWarSide,
    val challenged: RatedClanWarSide,
    val forfeited: String? = null,
)

data class RatedClanWarsLock(val worldId: Int, val opponent: String)

data class RatedClanWarsRecorded(val challenger: RatedClanWarsOutcome, val challenged: RatedClanWarsOutcome)

object RatedClanWars {
    const val MIN_SIDE = 10
    const val DEBUG_MIN_SIDE = 1
    const val MAX_SIDE = 500
    const val MIN_MINUTES = 30
    const val MAX_MINUTES = 120
    const val COUNTDOWN_TICKS = 200

    const val NOT_IN_CLAN = "You must be in a clan to take part in Rated Clan Wars."
    const val NO_PERMISSION = "Your rank is not high enough to lead your clan in Rated Clan Wars."
    const val NO_OPPONENT = "That clan does not exist."
    const val SAME_CLAN = "You can't challenge your own clan."
    const val OPPONENT_CANNOT_LEAD = "That player can't lead their clan in Rated Clan Wars."
    const val NOT_ON_WORLD = "You must be on a world to log in your Clan Battlemaster."
    const val LOGGED_IN_ELSEWHERE = "Your Clan Battlemaster is already logged in on another world."
    const val OPPONENT_ELSEWHERE = "Their Clan Battlemaster is logged in on another world."
    const val OPPONENT_BUSY = "That clan is arranging a match with another clan."
    const val NOT_ARRANGED = "That match was not arranged on this world."
    const val INVALID_RESULT = "That match result is not valid."
    const val TOO_MANY = "No more than $MAX_SIDE clanmates may take part."

    fun minimumSide(debug: Boolean): Int = if (debug) DEBUG_MIN_SIDE else MIN_SIDE

    fun tooFew(minimum: Int): String = "You need at least $minimum clanmates with badges in the Clan Camp."

    fun mayLead(clan: Clan, username: String): Boolean =
        ClanRules.isMember(clan, username) && CitadelPermission.LEAD_RATED_CLAN_WARS.granted(clan, ClanRules.rankOf(clan, username))

    fun judgeLead(clan: Clan?, username: String): ClanDecision = when {
        clan == null || !ClanRules.isMember(clan, username) -> ClanDecision.Denied(NOT_IN_CLAN)
        !mayLead(clan, username) -> ClanDecision.Denied(NO_PERMISSION)
        else -> ClanDecision.Allowed
    }

    private fun sameClan(a: Clan, b: Clan): Boolean = a.name.equals(b.name, ignoreCase = true)

    fun judgeChallenge(own: Clan?, leader: String, opponent: Clan?, opponentLeader: String): ClanDecision {
        val lead = judgeLead(own, leader)
        if (own == null || lead is ClanDecision.Denied) return lead
        return when {
            opponent == null -> ClanDecision.Denied(NO_OPPONENT)
            sameClan(own, opponent) -> ClanDecision.Denied(SAME_CLAN)
            !mayLead(opponent, opponentLeader) -> ClanDecision.Denied(OPPONENT_CANNOT_LEAD)
            else -> ClanDecision.Allowed
        }
    }

    fun judgeLogIn(own: Clan?, leader: String, opponent: Clan?, worldId: Int?, ownLock: RatedClanWarsLock?, opponentLock: RatedClanWarsLock?): ClanDecision {
        val lead = judgeLead(own, leader)
        if (own == null || lead is ClanDecision.Denied) return lead
        return when {
            opponent == null -> ClanDecision.Denied(NO_OPPONENT)
            sameClan(own, opponent) -> ClanDecision.Denied(SAME_CLAN)
            worldId == null -> ClanDecision.Denied(NOT_ON_WORLD)
            ownLock != null && ownLock.worldId != worldId -> ClanDecision.Denied(LOGGED_IN_ELSEWHERE)
            opponentLock != null && opponentLock.worldId != worldId -> ClanDecision.Denied(OPPONENT_ELSEWHERE)
            opponentLock != null && !opponentLock.opponent.equals(own.name, ignoreCase = true) -> ClanDecision.Denied(OPPONENT_BUSY)
            else -> ClanDecision.Allowed
        }
    }

    fun sideRefusal(present: Int, minimum: Int): String? = when {
        present < minimum -> tooFew(minimum)
        present > MAX_SIDE -> TOO_MANY
        else -> null
    }

    fun durationMinutes(challengers: Int, challenged: Int): Int = maxOf(challengers, challenged).coerceIn(MIN_MINUTES, MAX_MINUTES)

    fun forfeits(started: Int, remaining: Int): Boolean = started > 0 && remaining * 2 <= started

    fun forfeiter(challenger: String, challengerStarted: Int, challengerLeft: Int, challenged: String, challengedStarted: Int, challengedLeft: Int): String? {
        val challengerForfeits = forfeits(challengerStarted, challengerLeft)
        val challengedForfeits = forfeits(challengedStarted, challengedLeft)
        return when {
            challengerForfeits && !challengedForfeits -> challenger
            challengedForfeits && !challengerForfeits -> challenged
            else -> null
        }
    }

    fun transmit(ticks: Int, barrierDown: Boolean): Int = (ticks.coerceAtLeast(0) and TIME_MASK) or (if (barrierDown) BARRIER_DOWN else 0)

    private const val TIME_MASK = 0x7FFFFFFF
    private const val BARRIER_DOWN = 1 shl 31

    fun judgeResult(
        result: RatedClanWarResult,
        actor: String,
        challenger: Clan?,
        challenged: Clan?,
        worldId: Int?,
        minimum: Int,
        locks: (String) -> RatedClanWarsLock?,
    ): ClanDecision {
        if (challenger == null || challenged == null || sameClan(challenger, challenged)) return ClanDecision.Denied(INVALID_RESULT)
        if (!ClanRules.isMember(challenger, actor) && !ClanRules.isMember(challenged, actor)) return ClanDecision.Denied(NOT_IN_CLAN)
        val challengerLock = locks(challenger.name)
        val challengedLock = locks(challenged.name)
        val arranged = worldId != null &&
            challengerLock?.worldId == worldId && challengerLock.opponent.equals(challenged.name, ignoreCase = true) &&
            challengedLock?.worldId == worldId && challengedLock.opponent.equals(challenger.name, ignoreCase = true)
        if (!arranged) return ClanDecision.Denied(NOT_ARRANGED)
        val sides = listOf(result.challenger, result.challenged)
        val valid = sides.all { it.participants in minimum..MAX_SIDE && it.kills >= 0 } &&
            (result.forfeited == null || sides.any { it.clanName.equals(result.forfeited, ignoreCase = true) })
        return if (valid) ClanDecision.Allowed else ClanDecision.Denied(INVALID_RESULT)
    }

    fun record(result: RatedClanWarResult, challenger: Clan, challenged: Clan, membersWorld: Boolean): RatedClanWarsRecorded {
        val challengerTable = challenger.ratedClanWars.table(membersWorld)
        val challengedTable = challenged.ratedClanWars.table(membersWorld)
        val challengerShare = when {
            result.forfeited.equals(challenger.name, ignoreCase = true) -> 0.0
            result.forfeited.equals(challenged.name, ignoreCase = true) -> 1.0
            else -> RatedClanWarsRating.share(result.challenger.kills, result.challenged.kills)
        }
        val challengerOutcome = RatedClanWarsRating.outcome(challengerShare, challengerTable.rating, challengedTable.rating, result.challenged.participants)
        val challengedOutcome = RatedClanWarsRating.outcome(1.0 - challengerShare, challengedTable.rating, challengerTable.rating, result.challenger.participants)
        RatedClanWarsRating.apply(challengerTable, challengerOutcome)
        RatedClanWarsRating.apply(challengedTable, challengedOutcome)
        return RatedClanWarsRecorded(challengerOutcome, challengedOutcome)
    }
}
