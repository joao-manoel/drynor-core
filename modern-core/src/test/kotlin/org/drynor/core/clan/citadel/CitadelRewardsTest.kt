package org.drynor.core.clan.citadel

import org.drynor.core.Constants
import org.drynor.core.clan.ClanDecision
import org.drynor.core.clan.ClanRules
import org.drynor.core.model.CitadelFealty
import org.drynor.core.model.CitadelMemberCycle
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanMemberData
import org.drynor.core.model.ClanRank
import org.drynor.core.model.Rights
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CitadelRewardsTest {

    private val member = "member"
    private val skill = Constants.WOODCUTTING

    private fun clan(cycleId: Long = 3L): Clan {
        val clan = Clan(name = "Rewards", leaderUsername = "owner")
        clan.members["owner"] = ClanMemberData(rank = ClanRank.OWNER)
        clan.members[member] = ClanMemberData(rank = ClanRank.RECRUIT)
        clan.citadel = CitadelPreset.MAX.seed(clan.citadel)
        clan.citadel.schedule.cycleId = cycleId
        return clan
    }

    private fun gathered(clan: Clan, collections: Int = CitadelRewards.RING_COLLECTIONS) {
        val record = CitadelRules.cycleFor(assertMember(clan), clan.citadel.schedule.cycleId)
        record.collections = collections
        assertMember(clan).citadel = record
    }

    private fun assertMember(clan: Clan): ClanMemberData = clan.members.getValue(member)

    private fun nextCycle(clan: Clan) {
        clan.citadel.schedule.cycleId++
    }

    private fun claimRing(clan: Clan): ClanDecision {
        val decision = CitadelRewards.judgeRing(clan, member, Rights.PLAYER, clan.name)
        return if (decision.allowed) CitadelRewards.recordRing(clan, member) else decision
    }

    private fun enter(fealty: CitadelFealty, clan: Clan) {
        CitadelRewards.judgeFealty(fealty, clan.name, assertMember(clan).citadel, clan.citadel.schedule.cycleId)
        CitadelRules.recordEntry(clan, member)
    }

    @Test
    fun `fealty never rises above three nor falls below zero whatever the weeks bring`() {
        val random = Random(38)
        repeat(50) {
            val clan = clan()
            val fealty = CitadelFealty()
            repeat(40) {
                if (random.nextInt(4) != 0) {
                    enter(fealty, clan)
                    if (random.nextBoolean()) gathered(clan, random.nextInt(2 * CitadelRewards.RING_COLLECTIONS))
                }
                nextCycle(clan)
                assertTrue(fealty.rank in CitadelRewards.NO_FEALTY..CitadelRewards.MAX_FEALTY, "rank ${fealty.rank}")
            }
        }
    }

    @Test
    fun `a qualifying week raises fealty on the first entry after the tick and a missed week lowers it`() {
        val clan = clan()
        val fealty = CitadelFealty()
        enter(fealty, clan)
        gathered(clan)
        assertEquals(0, fealty.rank)

        nextCycle(clan)
        enter(fealty, clan)
        assertEquals(1, fealty.rank)
        enter(fealty, clan)
        assertEquals(1, fealty.rank, "a second entry in one cycle judged again")
        gathered(clan)

        nextCycle(clan)
        enter(fealty, clan)
        assertEquals(2, fealty.rank)
        gathered(clan, CitadelRewards.RING_COLLECTIONS - 1)

        nextCycle(clan)
        enter(fealty, clan)
        assertEquals(1, fealty.rank)

        repeat(3) { nextCycle(clan) }
        enter(fealty, clan)
        assertEquals(0, fealty.rank)
    }

    @Test
    fun `the shown rank is the rank the next entry stores, so missed weeks never overstate it`() {
        val clan = clan()
        val fealty = CitadelFealty().apply {
            rank = CitadelRewards.MAX_FEALTY
            judgedClan = clan.name
            judgedCycle = clan.citadel.schedule.cycleId
        }
        assertEquals(CitadelRewards.MAX_FEALTY, CitadelRewards.currentRank(fealty, clan, member))
        gathered(clan)

        nextCycle(clan)
        assertEquals(CitadelRewards.MAX_FEALTY, CitadelRewards.currentRank(fealty, clan, member))
        repeat(2) { nextCycle(clan) }
        val shown = CitadelRewards.currentRank(fealty, clan, member)
        assertEquals(1, shown)
        assertEquals(CitadelRewards.MAX_FEALTY, fealty.rank, "projecting the rank stored it")

        enter(fealty, clan)
        assertEquals(shown, fealty.rank)
    }

    @Test
    fun `fealty is kept unjudged when its holder starts in another clan`() {
        val fealty = CitadelFealty().apply {
            rank = 2
            judgedClan = "Elsewhere"
            judgedCycle = 40L
        }
        val clan = clan()

        enter(fealty, clan)

        assertEquals(2, fealty.rank)
        assertEquals(clan.name, fealty.judgedClan)
        assertEquals(clan.citadel.schedule.cycleId, fealty.judgedCycle)
    }

    @Test
    fun `the ring is claimed once per cycle and again only after a new qualifying week`() {
        val clan = clan()
        assertEquals(ClanDecision.Denied(CitadelRewards.RING_NOT_EARNED), claimRing(clan))
        gathered(clan)
        assertEquals(CitadelRingState.ELIGIBLE, CitadelRewards.ringState(clan, member))

        assertEquals(ClanDecision.Allowed, claimRing(clan))
        assertEquals(ClanDecision.Denied(CitadelRewards.RING_ALREADY_CLAIMED), claimRing(clan))
        assertEquals(CitadelRingState.CLAIMED, CitadelRewards.ringState(clan, member))

        nextCycle(clan)
        assertEquals(ClanDecision.Denied(CitadelRewards.RING_NOT_EARNED), claimRing(clan))
        gathered(clan)
        assertEquals(ClanDecision.Allowed, claimRing(clan))
        assertEquals(clan.citadel.schedule.cycleId, assertMember(clan).citadel?.ringClaimedCycle)
    }

    @Test
    fun `the ring is claimed only inside the clan's own citadel with keep access`() {
        val clan = clan()
        gathered(clan)
        assertEquals(ClanDecision.Denied(CitadelRewards.RING_NOT_IN_CITADEL), CitadelRewards.judgeRing(clan, member, Rights.PLAYER, null))
        assertMember(clan).banFromKeep = true
        assertEquals(ClanDecision.Denied(CitadelRules.BANNED), claimRing(clan))
        assertEquals(ClanDecision.Denied(ClanRules.NOT_IN_CLAN), CitadelRewards.judgeRing(clan, "stranger", Rights.PLAYER, clan.name))
    }

    @Test
    fun `the fealty reward is claimed once per cycle at rank three after entering`() {
        val clan = clan()
        val claim = { rank: Int -> CitadelRewards.judgeFealtyReward(clan, member, rank, skill).takeUnless { it.allowed } ?: CitadelRewards.recordFealtyReward(clan, member, rank) }
        assertEquals(ClanDecision.Denied(CitadelRewards.FEALTY_TOO_LOW), claim(CitadelRewards.MAX_FEALTY - 1))
        assertEquals(ClanDecision.Denied(CitadelRewards.REWARD_NOT_VISITED), claim(CitadelRewards.REWARD_FEALTY))

        CitadelRules.recordEntry(clan, member)
        assertFalse(CitadelRewards.lampClaimed(clan, member))
        assertEquals(ClanDecision.Allowed, claim(CitadelRewards.REWARD_FEALTY))
        assertTrue(CitadelRewards.lampClaimed(clan, member))
        assertEquals(ClanDecision.Denied(CitadelRewards.REWARD_ALREADY_CLAIMED), claim(CitadelRewards.REWARD_FEALTY))

        nextCycle(clan)
        assertEquals(ClanDecision.Denied(CitadelRewards.REWARD_NOT_VISITED), claim(CitadelRewards.REWARD_FEALTY))
        CitadelRules.recordEntry(clan, member)
        assertEquals(ClanDecision.Allowed, claim(CitadelRewards.REWARD_FEALTY))
        assertEquals(ClanDecision.Denied(CitadelRewards.BAD_SKILL), CitadelRewards.judgeFealtyReward(clan, member, CitadelRewards.REWARD_FEALTY, -1))
    }

    @Test
    fun `the fealty reward is the Shattered Heart lamp formula`() {
        assertEquals(listOf(99, 100, 2_599, 9_703), listOf(1, 2, 51, 99).map(CitadelRewards::fealtyRewardXp))
    }

    @Test
    fun `an entry keeps the ring and reward claims of the cycle it carries over from`() {
        val clan = clan()
        assertMember(clan).citadel = CitadelMemberCycle().apply {
            cycleId = 2L
            ringClaimedCycle = 2L
            lampClaimedCycle = 2L
        }

        assertTrue(CitadelRules.recordEntry(clan, member))
        assertFalse(CitadelRules.recordEntry(clan, member))

        val record = assertMember(clan).citadel
        assertEquals(3L, record?.cycleId)
        assertEquals(3L, record?.lastEntryCycle)
        assertEquals(2L, record?.ringClaimedCycle)
        assertEquals(2L, record?.lampClaimedCycle)
    }
}
