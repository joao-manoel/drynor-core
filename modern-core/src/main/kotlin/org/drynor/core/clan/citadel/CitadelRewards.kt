package org.drynor.core.clan.citadel

import org.drynor.core.Constants
import org.drynor.core.clan.ClanDecision
import org.drynor.core.clan.ClanRules
import org.drynor.core.model.CitadelFealty
import org.drynor.core.model.CitadelMemberCycle
import org.drynor.core.model.Clan
import org.drynor.core.model.Rights

enum class CitadelRingState(val id: Int) {
    NONE(0),
    ELIGIBLE(1),
    CLAIMED(2),
}

object CitadelRewards {
    const val RING_COLLECTIONS = 500
    const val RING_CHARGE_LEVEL = 40
    const val RING_XP_BONUS = 0.5
    const val NO_FEALTY = 0
    const val MAX_FEALTY = 3
    const val REWARD_FEALTY = MAX_FEALTY
    private const val FEALTY_GAIN = 1
    private const val FEALTY_LOSS = 1L

    const val RING_EARNED = "You have gathered enough for your clan's citadel this week to earn a clan ring. Speak to the Quartermaster in the keep to claim it."
    const val RING_NOT_EARNED = "You haven't gathered enough for your clan's citadel this week to earn a clan ring."
    const val RING_ALREADY_CLAIMED = "You have already claimed your clan ring this week."
    const val RING_NOT_IN_CITADEL = "You must be in your clan's citadel to claim your clan ring."
    const val FEALTY_TOO_LOW = "Your clan fealty must be rank 3 in order to claim the reward."
    const val REWARD_NOT_VISITED = "Your clan cloak can only draw power from the citadel in a week you have visited it."
    const val REWARD_ALREADY_CLAIMED = "Your clan cloak has already drawn power from the citadel this week."
    const val BAD_SKILL = "That isn't a skill."
    const val NOT_A_MEMBER = "That player is not a member of the clan."
    const val BAD_COLLECTIONS = "That isn't a valid number of collections."

    fun rankOf(fealty: CitadelFealty?): Int = (fealty?.rank ?: NO_FEALTY).coerceIn(NO_FEALTY, MAX_FEALTY)

    fun ringEligible(record: CitadelMemberCycle?, cycleId: Long): Boolean =
        record != null && record.cycleId == cycleId && record.collections >= RING_COLLECTIONS

    fun ringState(clan: Clan, username: String): CitadelRingState {
        val cycleId = clan.citadel.schedule.cycleId
        val record = clan.members[username]?.citadel
        return when {
            record?.ringClaimedCycle == cycleId -> CitadelRingState.CLAIMED
            ringEligible(record, cycleId) -> CitadelRingState.ELIGIBLE
            else -> CitadelRingState.NONE
        }
    }

    fun lampClaimed(clan: Clan, username: String): Boolean =
        CitadelRules.currentCycle(clan, username)?.lampClaimedCycle == clan.citadel.schedule.cycleId

    fun ringRefusal(clan: Clan?, actor: String, rights: Rights, actorCitadel: String?): String? {
        if (clan == null || !ClanRules.isMember(clan, actor)) return ClanRules.NOT_IN_CLAN
        if (!clan.citadel.founded) return ClanRules.NO_CITADEL
        CitadelRules.zoneRefusal(clan, actor, rights, CitadelZone.KEEP)?.let { return it }
        if (actorCitadel != clan.name) return RING_NOT_IN_CITADEL
        return recordRingRefusal(clan, actor)
    }

    fun judgeRing(clan: Clan?, actor: String, rights: Rights, actorCitadel: String?): ClanDecision = decide(ringRefusal(clan, actor, rights, actorCitadel))

    fun recordRingRefusal(clan: Clan?, actor: String): String? {
        if (clan == null || !ClanRules.isMember(clan, actor)) return ClanRules.NOT_IN_CLAN
        if (!clan.citadel.founded) return ClanRules.NO_CITADEL
        return when (ringState(clan, actor)) {
            CitadelRingState.CLAIMED -> RING_ALREADY_CLAIMED
            CitadelRingState.NONE -> RING_NOT_EARNED
            CitadelRingState.ELIGIBLE -> null
        }
    }

    fun recordRing(clan: Clan?, actor: String): ClanDecision {
        val decision = decide(recordRingRefusal(clan, actor))
        if (!decision.allowed || clan == null) return decision
        val record = CitadelRules.currentCycle(clan, actor) ?: return ClanDecision.Denied(RING_NOT_EARNED)
        record.ringClaimedCycle = clan.citadel.schedule.cycleId
        return decision
    }

    fun fealtyRewardRefusal(clan: Clan?, actor: String, rank: Int): String? {
        if (clan == null || !ClanRules.isMember(clan, actor)) return ClanRules.NOT_IN_CLAN
        if (rank < REWARD_FEALTY) return FEALTY_TOO_LOW
        if (!clan.citadel.founded) return ClanRules.NO_CITADEL
        val record = CitadelRules.currentCycle(clan, actor)
        if (record == null || record.lastEntryCycle != clan.citadel.schedule.cycleId) return REWARD_NOT_VISITED
        return if (lampClaimed(clan, actor)) REWARD_ALREADY_CLAIMED else null
    }

    fun judgeFealtyReward(clan: Clan?, actor: String, rank: Int, skill: Int): ClanDecision {
        if (skill !in Constants.SKILL_NAME.indices) return ClanDecision.Denied(BAD_SKILL)
        return decide(fealtyRewardRefusal(clan, actor, rank))
    }

    fun recordFealtyReward(clan: Clan?, actor: String, rank: Int): ClanDecision {
        val decision = decide(fealtyRewardRefusal(clan, actor, rank))
        if (!decision.allowed || clan == null) return decision
        val record = CitadelRules.currentCycle(clan, actor) ?: return ClanDecision.Denied(REWARD_NOT_VISITED)
        record.lampClaimedCycle = clan.citadel.schedule.cycleId
        return decision
    }

    fun fealtyRewardXp(level: Int): Int = level * level - 2 * level + 100

    fun judgeFealty(fealty: CitadelFealty, clanName: String, record: CitadelMemberCycle?, cycleId: Long): Boolean {
        val sameClan = fealty.judgedClan == clanName
        val last = fealty.judgedCycle
        if (sameClan && last >= cycleId) return false
        if (sameClan && last >= 0L) {
            val ended = cycleId - last
            val qualified = record != null && record.cycleId in last until cycleId && record.collections >= RING_COLLECTIONS
            if (qualified && record != null) fealty.qualifiedCycle = record.cycleId
            val missed = if (qualified) ended - 1 else ended
            val gained = if (qualified) (fealty.rank + FEALTY_GAIN).coerceAtMost(MAX_FEALTY) else fealty.rank
            fealty.rank = (gained - missed * FEALTY_LOSS).coerceIn(NO_FEALTY.toLong(), MAX_FEALTY.toLong()).toInt()
        }
        fealty.judgedClan = clanName
        fealty.judgedCycle = cycleId
        return true
    }

    fun currentRank(fealty: CitadelFealty?, clan: Clan?, username: String): Int {
        if (fealty == null || clan == null || !clan.citadel.founded) return rankOf(fealty)
        val judged = fealty.copy()
        judgeFealty(judged, clan.name, clan.members[username]?.citadel, clan.citadel.schedule.cycleId)
        return rankOf(judged)
    }

    fun staffCollectionsRefusal(actorRights: Rights, clan: Clan?, username: String, collections: Int): String? {
        if (actorRights.ordinal < CitadelGate.STAFF.ordinal) return ClanRules.NO_PERMISSION
        if (clan == null) return ClanRules.CLAN_NOT_FOUND
        if (!clan.citadel.founded) return ClanRules.CLAN_HAS_NO_CITADEL
        if (!ClanRules.isMember(clan, username)) return NOT_A_MEMBER
        return if (collections < 0) BAD_COLLECTIONS else null
    }

    fun judgeStaffCollections(actorRights: Rights, clan: Clan?, username: String, collections: Int): ClanDecision =
        decide(staffCollectionsRefusal(actorRights, clan, username, collections))

    fun staffSetCollections(actorRights: Rights, clan: Clan?, username: String, collections: Int): ClanDecision {
        val decision = judgeStaffCollections(actorRights, clan, username, collections)
        if (!decision.allowed || clan == null) return decision
        val member = clan.members[username] ?: return ClanDecision.Denied(NOT_A_MEMBER)
        member.citadel = CitadelRules.cycleFor(member, clan.citadel.schedule.cycleId).also { it.collections = collections }
        return decision
    }

    private fun decide(refusal: String?): ClanDecision = refusal?.let { ClanDecision.Denied(it) } ?: ClanDecision.Allowed
}
