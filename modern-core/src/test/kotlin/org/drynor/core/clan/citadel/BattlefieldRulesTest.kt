package org.drynor.core.clan.citadel

import org.drynor.core.clan.ClanAction
import org.drynor.core.clan.ClanDecision
import org.drynor.core.clan.ClanRules
import org.drynor.core.model.BattlefieldLayout
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanMemberData
import org.drynor.core.model.ClanRank
import kotlin.test.Test
import kotlin.test.assertEquals

class BattlefieldRulesTest {

    private val tables = TestBattlefieldTables

    private fun clan(tier: Int = 1): Clan {
        val clan = Clan(name = "Field", leaderUsername = "owner")
        clan.members["owner"] = ClanMemberData(rank = ClanRank.OWNER)
        clan.members["recruit"] = ClanMemberData(rank = ClanRank.RECRUIT)
        clan.citadel.founded = true
        clan.citadel.battlefield.tier = tier
        return clan
    }

    private fun layout(vararg placed: Triple<Int, Int, Int>): Pair<List<Int>, List<Int>> {
        val copy = BattlefieldWorkingCopy(tables)
        for ((key, x, z) in placed) copy.place(key, x, z, 1, 1, emptyList())
        return copy.toLayout()
    }

    private fun save(slot: Int, layout: Pair<List<Int>, List<Int>> = layout(Triple(TestBattlefieldTables.PORTAL_RED, 3, 4)), expected: Long = 0L) =
        ClanAction.SaveBattlefieldLayout(slot, layout.first, layout.second, expected)

    @Test
    fun `a save writes the slot and moves its revision on`() {
        val clan = clan()

        assertEquals(ClanDecision.Allowed, BattlefieldRules.judgeSave(clan, "owner", save(1), tables))
        BattlefieldRules.save(clan.citadel, save(1))

        assertEquals(2, clan.citadel.battlefieldLayouts.size)
        assertEquals(1L, clan.citadel.battlefieldLayouts[1].revision)
        assertEquals(save(1).elements, clan.citadel.battlefieldLayouts[1].elements)
        assertEquals(0L, clan.citadel.battlefieldLayouts[0].revision)
    }

    @Test
    fun `a save against a stale slot revision is refused`() {
        val clan = clan()
        BattlefieldRules.save(clan.citadel, save(0))

        assertEquals(ClanDecision.Denied(BattlefieldRules.STALE), BattlefieldRules.judgeSave(clan, "owner", save(0, expected = 0L), tables))
        assertEquals(ClanDecision.Allowed, BattlefieldRules.judgeSave(clan, "owner", save(0, expected = 1L), tables))
        assertEquals(ClanDecision.Allowed, BattlefieldRules.judgeSaveContent(clan, "owner", save(0, expected = 0L), tables))
    }

    @Test
    fun `slots beyond what the battlefield tier allows are refused and stay locked after a downgrade`() {
        val clan = clan(tier = 7)
        BattlefieldRules.save(clan.citadel, save(3))
        clan.citadel.battlefield.tier = 3

        assertEquals(2, BattlefieldRules.allowedSlots(clan.citadel))
        assertEquals(ClanDecision.Denied(BattlefieldRules.LOCKED), BattlefieldRules.judgeSave(clan, "owner", save(2), tables))
        assertEquals(ClanDecision.Denied(BattlefieldRules.LOCKED), BattlefieldRules.judgeSlot(clan, "owner", 3))
        assertEquals(1L, clan.citadel.battlefieldLayouts[3].revision)
        assertEquals(ClanDecision.Denied(BattlefieldRules.INVALID), BattlefieldRules.judgeSave(clan, "owner", save(BattlefieldRules.SLOTS), tables))
    }

    @Test
    fun `layout slots follow the battlefield tier`() {
        assertEquals(listOf(0, 2, 2, 2, 3, 3, 3, 4), (0..CitadelTables.MAX_TIER).map(BattlefieldRules::allowedSlots))
    }

    @Test
    fun `a save with an element key enum 3943 does not hold is refused`() {
        val (elements, types) = layout(Triple(TestBattlefieldTables.PORTAL_RED, 1, 1))
        val unknown = types.toMutableList().also { it[0] = TestBattlefieldTables.UNKNOWN }

        assertEquals(ClanDecision.Denied(BattlefieldRules.INVALID), BattlefieldRules.judgeSave(clan(), "owner", save(0, elements to unknown), tables))
    }

    @Test
    fun `a save whose element leaves the grid or whose settings do not fit is refused`() {
        val clan = clan()
        val (elements, types) = layout(Triple(TestBattlefieldTables.BARRIER, 1, 1))
        val outside = elements.toMutableList().also { it[0] = BattlefieldElementWord.word(BattlefieldElementWord.GRID, 1, 0) }
        val badOption = elements.toMutableList().also { it[0] = BattlefieldElementWord.word(1, 1, BattlefieldCategory.BARRIER.options[0].write(0, 5)) }
        val stray = elements.toMutableList().also { it[1] = BattlefieldElementWord.word(1, 1, 0) }

        assertEquals(ClanDecision.Denied(BattlefieldRules.INVALID), BattlefieldRules.judgeSave(clan, "owner", save(0, outside to types), tables))
        assertEquals(ClanDecision.Denied(BattlefieldRules.INVALID), BattlefieldRules.judgeSave(clan, "owner", save(0, badOption to types), tables))
        assertEquals(ClanDecision.Denied(BattlefieldRules.INVALID), BattlefieldRules.judgeSave(clan, "owner", save(0, stray to types), tables))
        assertEquals(ClanDecision.Denied(BattlefieldRules.INVALID), BattlefieldRules.judgeSave(clan, "owner", save(0, elements.dropLast(1) to types), tables))
    }

    @Test
    fun `only ranks holding edit battlefield may save`() {
        val clan = clan()

        assertEquals(ClanDecision.Denied(BattlefieldRules.NO_PERMISSION), BattlefieldRules.judgeSave(clan, "recruit", save(0), tables))
        assertEquals(ClanDecision.Denied(BattlefieldRules.NOT_IN_CLAN), BattlefieldRules.judgeSave(clan, "stranger", save(0), tables))
        assertEquals(ClanDecision.Denied(ClanRules.NO_CITADEL), BattlefieldRules.judgeSave(Clan(name = "Bare", leaderUsername = "owner"), "owner", save(0), tables))
    }

    @Test
    fun `an empty layout is a valid save`() {
        val empty = BattlefieldLayout()

        assertEquals(ClanDecision.Allowed, BattlefieldRules.judgeSave(clan(), "owner", save(0, empty.elements to empty.types), tables))
    }
}
