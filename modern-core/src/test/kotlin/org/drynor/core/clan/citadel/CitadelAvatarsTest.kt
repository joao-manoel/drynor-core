package org.drynor.core.clan.citadel

import kotlinx.serialization.json.Json
import org.drynor.core.clan.ClanAction
import org.drynor.core.clan.ClanDecision
import org.drynor.core.clan.ClanRules
import org.drynor.core.model.CitadelAvatar
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanMemberData
import org.drynor.core.model.ClanRank
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CitadelAvatarsTest {

    private val owner = "owner"
    private val admin = "admin"
    private val member = "member"

    private fun clan(keepTier: Int = CitadelTables.MAX_TIER, stocked: Boolean = true): Clan {
        val clan = Clan(name = "Avatars", leaderUsername = owner)
        clan.members[owner] = ClanMemberData(rank = ClanRank.OWNER)
        clan.members[admin] = ClanMemberData(rank = ClanRank.ADMIN)
        clan.members[member] = ClanMemberData(rank = ClanRank.RECRUIT)
        clan.citadel = CitadelPreset.MAX.seed(clan.citadel)
        clan.citadel.keep.tier = keepTier
        clan.citadel.schedule.cycleId = 3L
        clan.citadel.resources.indices.forEach { clan.citadel.resources[it] = if (stocked) 10_000_000L else 0L }
        return clan
    }

    private fun build(clan: Clan, habitat: CitadelAvatarHabitat, actor: String = owner) =
        CitadelAvatars.build(clan, actor, ClanAction.BuildAvatarHabitat(habitat, clan.citadel.planRevision))

    private fun buildUpTo(clan: Clan, habitat: CitadelAvatarHabitat) {
        for (grade in CitadelAvatarHabitat.entries.filter { it.grade > (clan.citadel.avatar?.habitat ?: 0) && it.grade <= habitat.grade }) assertEquals(ClanDecision.Allowed, build(clan, grade))
    }

    private fun refusal(decision: ClanDecision): String = assertIs<ClanDecision.Denied>(decision).message

    @Test
    fun `a habitat is paid once from the pool and an unaffordable one leaves the pool untouched`() {
        val poor = clan(stocked = false)
        poor.citadel.resources[CitadelResource.TIMBER.index] = CitadelAvatarHabitat.BASIC.costHundredths(CitadelResource.TIMBER) - 1

        assertEquals(CitadelAvatars.CANNOT_AFFORD, refusal(build(poor, CitadelAvatarHabitat.BASIC)))
        assertEquals(CitadelAvatarHabitat.BASIC.costHundredths(CitadelResource.TIMBER) - 1, poor.citadel.resources[CitadelResource.TIMBER.index])
        assertNull(poor.citadel.avatar)

        val rich = clan()
        val before = rich.citadel.resources.toList()
        val stale = ClanAction.BuildAvatarHabitat(CitadelAvatarHabitat.BASIC, rich.citadel.planRevision)
        assertEquals(ClanDecision.Allowed, CitadelAvatars.build(rich, owner, stale))
        assertIs<ClanDecision.Denied>(CitadelAvatars.build(rich, owner, stale))

        val spent = before.zip(rich.citadel.resources) { was, now -> was - now }
        assertEquals(CitadelResource.entries.map { CitadelAvatarHabitat.BASIC.costHundredths(it) }, spent)
        assertTrue(rich.citadel.resources.all { it >= 0L })
    }

    @Test
    fun `every grade's pool payment leaves the pool exactly short of its cost and never negative`() {
        val clan = clan(stocked = false)
        for (habitat in CitadelAvatarHabitat.entries) for (resource in habitat.cost.keys) CitadelRules.addToPool(clan, resource, habitat.costHundredths(resource))

        buildUpTo(clan, CitadelAvatarHabitat.GRAND)

        assertTrue(clan.citadel.resources.all { it == 0L })
        assertEquals(CitadelAvatarHabitat.GRAND.grade, clan.citadel.avatar?.habitat)
        assertEquals(CitadelAvatars.TOP_GRADE, refusal(build(clan, CitadelAvatarHabitat.GRAND)))
    }

    @Test
    fun `grades unlock in order and only at citadel tiers 1, 3 and 7`() {
        val clan = clan(keepTier = 2)

        assertEquals("Your clan must build a basic habitat next.", refusal(build(clan, CitadelAvatarHabitat.MEDIUM)))
        assertEquals(ClanDecision.Allowed, build(clan, CitadelAvatarHabitat.BASIC))
        assertEquals("Your citadel must be tier 3 to build a medium avatar habitat.", refusal(build(clan, CitadelAvatarHabitat.MEDIUM)))
        clan.citadel.keep.tier = 3
        assertEquals("Your clan must build a medium habitat next.", refusal(build(clan, CitadelAvatarHabitat.GRAND)))
        assertEquals(ClanDecision.Allowed, build(clan, CitadelAvatarHabitat.MEDIUM))
        assertEquals("Your citadel must be tier 7 to build a grand avatar habitat.", refusal(build(clan, CitadelAvatarHabitat.GRAND)))
        clan.citadel.keep.tier = 7
        assertEquals(ClanDecision.Allowed, build(clan, CitadelAvatarHabitat.GRAND))
        assertEquals(listOf(1, 3, 7), CitadelAvatarHabitat.entries.map { it.citadelTier })
    }

    @Test
    fun `only admins manage the avatar and a stale plan is refused`() {
        val clan = clan()

        assertEquals(CitadelAvatars.NO_PERMISSION, refusal(build(clan, CitadelAvatarHabitat.BASIC, actor = member)))
        assertEquals(CitadelRules.STALE_PLAN, refusal(CitadelAvatars.build(clan, owner, ClanAction.BuildAvatarHabitat(CitadelAvatarHabitat.BASIC, clan.citadel.planRevision + 1))))
        assertEquals(CitadelAvatars.NO_HABITAT, refusal(CitadelAvatars.setBuffs(clan, owner, ClanAction.SetAvatarBuffs(listOf(CitadelAvatarBuff.SKILLING)))))
        assertEquals(ClanDecision.Allowed, build(clan, CitadelAvatarHabitat.BASIC, actor = admin))
        assertEquals(CitadelAvatars.NO_PERMISSION, refusal(CitadelAvatars.remove(clan, member)))
        assertEquals(ClanDecision.Allowed, CitadelAvatars.remove(clan, admin))
        assertNull(clan.citadel.avatar)
    }

    @Test
    fun `buff slots never exceed the habitat grade and never repeat a buff`() {
        val clan = clan()
        buildUpTo(clan, CitadelAvatarHabitat.BASIC)

        assertEquals(ClanDecision.Allowed, CitadelAvatars.setBuffs(clan, owner, ClanAction.SetAvatarBuffs(listOf(CitadelAvatarBuff.SKILLING))))
        assertEquals(CitadelAvatars.BAD_SLOT, refusal(CitadelAvatars.setBuffs(clan, owner, ClanAction.SetAvatarBuffs(listOf(CitadelAvatarBuff.SKILLING, CitadelAvatarBuff.PROTECTOR)))))

        buildUpTo(clan, CitadelAvatarHabitat.MEDIUM)
        assertEquals(CitadelAvatars.DUPLICATE_BUFF, refusal(CitadelAvatars.setBuffs(clan, owner, ClanAction.SetAvatarBuffs(listOf(CitadelAvatarBuff.SKILLING, CitadelAvatarBuff.SKILLING)))))
        assertEquals(ClanDecision.Allowed, CitadelAvatars.setBuffs(clan, owner, ClanAction.SetAvatarBuffs(listOf(CitadelAvatarBuff.PROTECTOR, CitadelAvatarBuff.SKILLING))))
        assertEquals(ClanDecision.Allowed, CitadelAvatars.setBuffs(clan, owner, ClanAction.SetAvatarBuffs(listOf(CitadelAvatarBuff.SKILLING, CitadelAvatarBuff.PROTECTOR))))
        assertEquals(CitadelAvatars.BAD_SLOT, refusal(CitadelAvatars.setBuffs(clan, owner, ClanAction.SetAvatarBuffs(listOf(CitadelAvatarBuff.SKILLING, CitadelAvatarBuff.PROTECTOR, CitadelAvatarBuff.HEAL_OVER_TIME)))))

        clan.citadel.avatar?.buffs?.set(2, CitadelAvatarBuff.HEAL_OVER_TIME.id)
        assertEquals(listOf(CitadelAvatarBuff.SKILLING, CitadelAvatarBuff.PROTECTOR), CitadelAvatars.buffs(clan.citadel))
        assertTrue(CitadelAvatarHabitat.entries.all { it.buffSlots <= CitadelAvatar.BUFF_SLOTS })
    }

    @Test
    fun `any member summons their own avatar once a habitat exists`() {
        val clan = clan()

        assertEquals(CitadelAvatars.NO_HABITAT, CitadelAvatars.summonRefusal(clan, member, alreadySummoned = false, recovering = false, buff = null))
        buildUpTo(clan, CitadelAvatarHabitat.BASIC)

        assertNull(CitadelAvatars.summonRefusal(clan, member, alreadySummoned = false, recovering = false, buff = null))
        assertNull(CitadelAvatars.summonRefusal(clan, owner, alreadySummoned = false, recovering = false, buff = null))
        assertEquals(ClanRules.NOT_IN_CLAN, CitadelAvatars.summonRefusal(clan, "stranger", alreadySummoned = false, recovering = false, buff = null))
        assertEquals(CitadelAvatars.ALREADY_SUMMONED, CitadelAvatars.summonRefusal(clan, member, alreadySummoned = true, recovering = false, buff = null))
        assertEquals(CitadelAvatars.RECOVERING, CitadelAvatars.summonRefusal(clan, member, alreadySummoned = false, recovering = true, buff = null))
        assertEquals(CitadelAvatars.BAD_BUFF, CitadelAvatars.summonRefusal(clan, member, alreadySummoned = false, recovering = false, buff = CitadelAvatarBuff.SKILLING))
    }

    @Test
    fun `members benefit for the week they cap and the next, never on probation`() {
        val clan = clan()
        val ledger = CitadelBatchLedger()
        val cap = CitadelRules.memberCapHundredths(clan.citadel.storehouse.tier)
        val woodcutter = clan.citadel.plots.indexOfFirst { it.type == CitadelBuildingType.WOODCUTTER.id } + 1

        assertFalse(CitadelAvatars.benefits(clan, member))
        CitadelRules.contribute(clan, member, ClanAction.ContributeResources(CitadelResource.TIMBER, woodcutter, cap - 1, 1, 3L, 1L), ledger)
        assertFalse(CitadelAvatars.benefits(clan, member))
        CitadelRules.contribute(clan, member, ClanAction.ContributeResources(CitadelResource.TIMBER, woodcutter, 1, 1, 3L, 2L), ledger)
        assertTrue(CitadelAvatars.benefits(clan, member))

        clan.citadel.schedule.cycleId = 4L
        assertTrue(CitadelAvatars.benefits(clan, member))
        clan.citadel.schedule.cycleId = 5L
        assertFalse(CitadelAvatars.benefits(clan, member))

        clan.citadel.schedule.cycleId = 4L
        clan.members[member]?.firstWeek = true
        assertFalse(CitadelAvatars.benefits(clan, member))
    }

    @Test
    fun `the head, body and base always keep an element`() {
        val clan = clan()
        buildUpTo(clan, CitadelAvatarHabitat.BASIC)

        assertEquals(CitadelAvatars.MISSING_PART, refusal(CitadelAvatars.setAppearance(clan, owner, ClanAction.SetAvatarAppearance(mapOf(CitadelAvatarPart.BASE to CitadelAvatarElement.NONE)))))
        assertEquals(ClanDecision.Allowed, CitadelAvatars.setAppearance(clan, owner, ClanAction.SetAvatarAppearance(mapOf(CitadelAvatarPart.LEFT_FRILL to CitadelAvatarElement.NONE, CitadelAvatarPart.HEAD to CitadelAvatarElement.WATER))))
        assertEquals(CitadelAvatarElement.NONE, CitadelAvatars.element(clan.citadel, CitadelAvatarPart.LEFT_FRILL))
        assertEquals(CitadelAvatarElement.WATER, CitadelAvatars.element(clan.citadel, CitadelAvatarPart.HEAD))
        assertEquals(CitadelAvatarElement.DEFAULT, CitadelAvatars.element(clan.citadel, CitadelAvatarPart.BODY))

        clan.citadel.avatar?.appearance?.set(CitadelAvatarPart.BODY.index, CitadelAvatarElement.NONE.id)
        assertEquals(CitadelAvatarElement.DEFAULT, CitadelAvatars.element(clan.citadel, CitadelAvatarPart.BODY))
    }

    @Test
    fun `a build tick never changes the avatar`() {
        val clan = clan()
        buildUpTo(clan, CitadelAvatarHabitat.GRAND)
        CitadelAvatars.setBuffs(clan, owner, ClanAction.SetAvatarBuffs(listOf(null, null, CitadelAvatarBuff.SKILL_PLOT)))
        CitadelAvatars.setAppearance(clan, owner, ClanAction.SetAvatarAppearance(mapOf(CitadelAvatarPart.HEAD to CitadelAvatarElement.LAVA)))
        val citadel = clan.citadel
        citadel.schedule.nextTickMinute = TICK_MINUTE
        val before = Json.encodeToString(CitadelAvatar.serializer(), assertNotNull(citadel.avatar))

        assertNotNull(CitadelTick.run(citadel, TICK_MINUTE, TestCitadelTables, CitadelTickEconomy(CitadelGate.parse("upkeep,dilapidation,spoilage"))))

        assertEquals(before, Json.encodeToString(CitadelAvatar.serializer(), assertNotNull(citadel.avatar)))
    }

    private fun gather(clan: Clan, resource: CitadelResource, seq: Long, hundredths: Long = CitadelAvatars.gatherHundredths(clan.citadel), ledger: CitadelBatchLedger = CitadelBatchLedger()) =
        CitadelAvatars.gather(clan, member, ClanAction.AvatarGather(resource, hundredths, clan.citadel.schedule.cycleId, seq), ledger)

    private fun emptyPoolWithHabitat(): Clan = clan().also { clan ->
        buildUpTo(clan, CitadelAvatarHabitat.BASIC)
        clan.citadel.resources.indices.forEach { clan.citadel.resources[it] = 0L }
    }

    private fun choose(clan: Clan, resource: CitadelResource?, actor: String = admin) =
        CitadelAvatars.setGatherResource(clan, actor, ClanAction.SetAvatarGatherResource(resource))

    @Test
    fun `the shared avatar cap follows the storehouse tier and habitat grade and a tier 7 storehouse gathers 15 a collection`() {
        val clan = clan()
        val caps = mutableListOf<List<Long>>()
        val amounts = mutableListOf<Long>()
        for (habitat in CitadelAvatarHabitat.entries) {
            buildUpTo(clan, habitat)
            caps += (CitadelTables.MIN_TIER..CitadelTables.MAX_TIER).map { tier ->
                clan.citadel.storehouse.tier = tier
                CitadelAvatars.gatherCapHundredths(clan.citadel) / CitadelResource.HUNDREDTHS_PER_UNIT
            }
        }
        for (tier in CitadelTables.MIN_TIER..CitadelTables.MAX_TIER) {
            clan.citadel.storehouse.tier = tier
            amounts += CitadelAvatars.gatherHundredths(clan.citadel) / CitadelResource.HUNDREDTHS_PER_UNIT
        }

        assertEquals(listOf(1000L, 1200L, 1400L, 1700L, 2000L, 2350L, 2700L), caps[0])
        assertEquals(listOf(2000L, 2400L, 2800L, 3400L, 4000L, 4700L, 5400L), caps[1])
        assertEquals(listOf(3000L, 3600L, 4200L, 5100L, 6000L, 7050L, 8100L), caps[2])
        assertEquals(listOf(6L, 7L, 8L, 9L, 11L, 13L, 15L), amounts)
    }

    @Test
    fun `avatar gathering fills the pool up to the shared cap without touching anyone's own cap`() {
        val clan = emptyPoolWithHabitat()
        assertEquals(CitadelAvatars.NO_PERMISSION, refusal(choose(clan, CitadelResource.TIMBER, actor = member)))
        assertEquals(CitadelAvatars.CANNOT_GATHER, refusal(choose(clan, CitadelResource.MINIONS)))
        assertEquals(ClanDecision.Dropped, gather(clan, CitadelResource.TIMBER, 1L))
        assertEquals(ClanDecision.Allowed, choose(clan, CitadelResource.TIMBER))

        val ledger = CitadelBatchLedger()
        val cap = CitadelAvatars.gatherCapHundredths(clan.citadel)
        assertIs<ClanDecision.Contributed>(gather(clan, CitadelResource.TIMBER, 1L, hundredths = cap, ledger = ledger))
        assertIs<ClanDecision.Contributed>(gather(clan, CitadelResource.TIMBER, 1L, ledger = ledger))
        assertEquals(CitadelAvatars.gatherHundredths(clan.citadel), clan.citadel.resources[CitadelResource.TIMBER.index])

        var seq = 2L
        while (CitadelAvatars.remainingGatherHundredths(clan.citadel) > 0L) assertIs<ClanDecision.Contributed>(gather(clan, CitadelResource.TIMBER, seq++, ledger = ledger))
        assertEquals(cap, clan.citadel.resources[CitadelResource.TIMBER.index])
        assertEquals(CitadelAvatars.GATHER_CAP_REACHED, refusal(gather(clan, CitadelResource.TIMBER, seq++, ledger = ledger)))
        assertNull(clan.members[member]?.citadel)
        assertFalse(CitadelAvatars.benefits(clan, member))

        clan.citadel.schedule.cycleId++
        assertEquals(0L, CitadelAvatars.gatheredHundredths(clan.citadel))
        assertIs<ClanDecision.Contributed>(gather(clan, CitadelResource.TIMBER, seq, ledger = ledger))
    }

    @Test
    fun `avatar smelting consumes ore and charcoal like a member and gathers nothing without them`() {
        val clan = emptyPoolWithHabitat()
        assertEquals(ClanDecision.Allowed, choose(clan, CitadelResource.BARS))
        assertEquals(CitadelRules.NO_INPUTS, refusal(CitadelAvatars.judgeGather(clan, member, ClanAction.AvatarGather(CitadelResource.BARS, 1L, clan.citadel.schedule.cycleId, 0L))))
        assertEquals(CitadelRules.NO_INPUTS, refusal(gather(clan, CitadelResource.BARS, 1L)))

        val heldUnits = 4L
        CitadelRules.addToPool(clan, CitadelResource.ORE, heldUnits * CitadelResource.HUNDREDTHS_PER_UNIT)
        CitadelRules.addToPool(clan, CitadelResource.CHARCOAL, CitadelAvatars.gatherHundredths(clan.citadel))
        assertIs<ClanDecision.Contributed>(gather(clan, CitadelResource.BARS, 2L))

        assertEquals(heldUnits * CitadelResource.HUNDREDTHS_PER_UNIT, clan.citadel.resources[CitadelResource.BARS.index])
        assertEquals(0L, clan.citadel.resources[CitadelResource.ORE.index])
        assertEquals(CitadelAvatars.gatherHundredths(clan.citadel) - heldUnits * CitadelResource.HUNDREDTHS_PER_UNIT, clan.citadel.resources[CitadelResource.CHARCOAL.index])
        assertEquals(heldUnits * CitadelResource.HUNDREDTHS_PER_UNIT, CitadelAvatars.gatheredHundredths(clan.citadel))
    }

    private companion object {
        const val TICK_MINUTE = 29_000_000L
    }
}
