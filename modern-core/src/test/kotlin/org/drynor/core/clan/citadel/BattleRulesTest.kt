package org.drynor.core.clan.citadel

import org.drynor.core.clan.ClanDecision
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanMemberData
import org.drynor.core.model.CitadelPermission
import org.drynor.core.model.ClanRank
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BattleRulesTest {

    private val tables = TestBattleRuleTables
    private val dropdown = BattleDropdown(tables)

    private fun clan(tier: Int = 1): Clan {
        val clan = Clan(name = "Field", leaderUsername = "owner")
        clan.members["owner"] = ClanMemberData(rank = ClanRank.OWNER)
        clan.members["recruit"] = ClanMemberData(rank = ClanRank.RECRUIT)
        clan.citadel.founded = true
        clan.citadel.battlefield.tier = tier
        return clan
    }

    @Test
    fun `dropdown offsets are the running option counts in rule order`() {
        assertEquals(listOf(0, 4, 6, 8, 12, 15, 31, 47, 55, 59, 61, 63, 67, 69, 71, 73, 75, 77), dropdown.offsets)
        assertEquals(79, dropdown.size)
    }

    @Test
    fun `a dropdown slot decodes to the rule whose offset is the largest not above it`() {
        assertEquals(BattleRuleChoice(BattleRule.LAYOUT, 3), dropdown.decode(3))
        assertEquals(BattleRuleChoice(BattleRule.TEAMS, 2), dropdown.decode(14))
        assertEquals(BattleRuleChoice(BattleRule.TEAM_POINTS, 0), dropdown.decode(15))
        assertEquals(BattleRuleChoice(BattleRule.MAGIC, 3), dropdown.decode(66))
        assertEquals(BattleRuleChoice(BattleRule.NIGHT, 1), dropdown.decode(78))
        assertNull(dropdown.decode(79))
        assertNull(dropdown.decode(-1))
    }

    @Test
    fun `selecting a rule rewrites only that rule's bits of varp 1736`() {
        var word = BattleRule.NIGHT.write(0, 1)
        word = BattleRules.select(word, BattleRuleChoice(BattleRule.TEAM_POINTS, 4), 2, tables)!!
        word = BattleRules.select(word, BattleRuleChoice(BattleRule.TEAM_POINTS, 15), 2, tables)!!

        assertEquals(15, BattleRule.TEAM_POINTS.read(word))
        assertEquals(1, BattleRule.NIGHT.read(word))
        assertEquals(0, BattleRule.TEAMS.read(word))
        assertEquals(BattleRule.NIGHT.write(BattleRule.TEAM_POINTS.write(0, 15), 1), word)
    }

    @Test
    fun `a layout above the allowed slots cannot be selected or loaded`() {
        assertNull(BattleRules.select(0, BattleRuleChoice(BattleRule.LAYOUT, 2), 2, tables))
        assertEquals(1, BattleRule.LAYOUT.read(BattleRules.select(0, BattleRuleChoice(BattleRule.LAYOUT, 1), 2, tables)!!))
        assertEquals(ClanDecision.Denied(BattlefieldRules.LOCKED), BattleRules.judgeLayout(clan(tier = 3), 2))
        assertEquals(ClanDecision.Allowed, BattleRules.judgeLayout(clan(tier = 4), 2))
    }

    @Test
    fun `a value outside the rule's options is refused`() {
        assertNull(BattleRules.select(0, BattleRuleChoice(BattleRule.TEAMS, 3), 4, tables))
    }

    @Test
    fun `settings decode end conditions and kill rewards from the rule word`() {
        var word = BattleRule.TEAMS.write(0, BattleTeams.ENFORCED.ordinal)
        word = BattleRule.TEAM_POINTS.write(word, 4)
        word = BattleRule.PLAYER_POINTS.write(word, 1)
        word = BattleRule.TIME_LIMIT.write(word, 7)
        word = BattleRule.KILL_REWARD.write(word, 1)
        word = BattleRule.MAGIC.write(word, BattleMagic.BINDING.ordinal)
        val settings = BattleSettings(word, tables)

        assertEquals(BattleTeams.ENFORCED, settings.teams)
        assertEquals(50, settings.teamTarget)
        assertEquals(5, settings.playerTarget)
        assertEquals(120, settings.timeLimitMinutes)
        assertTrue(settings.killRewardsKey)
        assertEquals(0, settings.killPoints)
        assertEquals(BattleMagic.BINDING, settings.magic)
    }

    @Test
    fun `without teams there is no team target`() {
        val settings = BattleSettings(BattleRule.TEAM_POINTS.write(0, 4), tables)

        assertNull(settings.teamTarget)
        assertNull(settings.timeLimitMinutes)
        assertNull(settings.playerTarget)
    }

    @Test
    fun `only members whose rank may start battles start one`() {
        val clan = clan()
        clan.permissions.startBattle = mutableSetOf(ClanRank.OWNER)

        assertEquals(ClanDecision.Denied(BattleRules.NOT_IN_CLAN), BattleRules.judgeStart(clan, "guest"))
        assertEquals(ClanDecision.Denied(BattleRules.NO_PERMISSION), BattleRules.judgeStart(clan, "recruit"))
        assertEquals(ClanDecision.Allowed, BattleRules.judgeStart(clan, "owner"))
        assertTrue(CitadelPermission.START_BATTLE.granted(clan, ClanRank.OWNER))
    }

    @Test
    fun `a clan without a battlefield cannot start a battle`() {
        assertEquals(ClanDecision.Denied(BattlefieldRules.NO_BATTLEFIELD), BattleRules.judgeStart(clan(tier = 0), "owner"))
    }

    @Test
    fun `the player cap grows with the battlefield tier`() {
        assertEquals(listOf(0, 20, 30, 40, 60, 80, 100, 120), (0..7).map(BattleRules::playerCap))
        assertEquals(120, BattleRules.playerCap(9))
    }
}
