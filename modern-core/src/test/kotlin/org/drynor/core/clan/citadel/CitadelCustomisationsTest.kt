package org.drynor.core.clan.citadel

import org.drynor.core.clan.ClanAction
import org.drynor.core.clan.ClanDecision
import org.drynor.core.clan.ClanRules
import org.drynor.core.gameval.gen.Param
import org.drynor.core.model.CitadelCustomisation
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanMemberData
import org.drynor.core.model.ClanRank
import org.drynor.core.model.Rights
import kotlin.test.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CitadelCustomisationsTest {

    private val placed = CitadelCoord(37, 35, 0)
    private val hotspotParams = setOf(Param.citadel_2x2_hotspot_1_relative_coord, Param.citadel_3x3_hotspot_1_relative_coord, Param.citadel_5x5_hotspot_1_relative_coord)

    private fun tables(coord: CitadelCoord?) = object : CitadelTables by TestCitadelTables {
        override fun npcCoord(layout: Int, tier: Int, param: Int): CitadelCoord? =
            if (param in hotspotParams) coord else TestCitadelTables.npcCoord(layout, tier, param)
    }

    private fun clan(): Clan {
        val clan = Clan(name = "Decor", leaderUsername = "owner")
        clan.members["owner"] = ClanMemberData(rank = ClanRank.OWNER)
        clan.citadel = CitadelPreset.MAX.seed(clan.citadel)
        return clan
    }

    private fun statue(tier: Int = CitadelCustomisations.MEDIUM) = ClanAction.StaffSetCustomisation(
        "Decor", CitadelDestination.HOTSPOT_2X2_1.id, CitadelCustomType.COMBAT_STATUE.id, tier, listOf(2, 0, 0),
    )

    private fun banners(type: Int = CitadelDestination.BANNERS.id) = ClanAction.StaffSetCustomisation(
        "Decor", CitadelDestination.BANNERS.id, type, CitadelCustomisations.MEDIUM, listOf(1, 1, 0),
    )

    @Test
    fun `a zero hotspot coord is refused and never placed at the origin`() {
        val origin = tables(CitadelCoord(0, 0, 0))

        assertNull(CitadelHotspots.coord(origin, 0, CitadelTables.MAX_TIER, CitadelDestination.HOTSPOT_2X2_1))
        assertEquals(placed, CitadelHotspots.coord(tables(placed), 0, CitadelTables.MAX_TIER, CitadelDestination.HOTSPOT_2X2_1))
        assertEquals(ClanDecision.Denied(CitadelCustomisations.NO_HOTSPOT), CitadelCustomisations.judgeStaff(Rights.ADMIN, clan(), statue(), origin))
    }

    @Test
    fun `a destination with no hotspot param has no coord`() {
        assertNull(CitadelHotspots.coord(tables(placed), 0, CitadelTables.MAX_TIER, CitadelDestination.BANNERS))
    }

    @Test
    fun `only staff set customisations and only of a type the destination takes`() {
        val tables = tables(placed)
        val clan = clan()

        assertEquals(ClanDecision.Denied(ClanRules.NO_PERMISSION), CitadelCustomisations.judgeStaff(Rights.PLAYER, clan, banners(), tables))
        assertEquals(ClanDecision.Denied(CitadelCustomisations.WRONG_TYPE), CitadelCustomisations.judgeStaff(Rights.ADMIN, clan, banners(CitadelDestination.SHIELDS.id), tables))
        assertEquals(ClanDecision.Denied(CitadelCustomisations.WRONG_TYPE), CitadelCustomisations.judgeStaff(Rights.ADMIN, clan, statue().copy(type = CitadelCustomType.FOUNTAIN.id), tables))
        assertEquals(ClanDecision.Denied(CitadelCustomisations.BAD_OPTIONS), CitadelCustomisations.judgeStaff(Rights.ADMIN, clan, statue().copy(options = listOf(1)), tables))
        assertTrue(CitadelCustomisations.judgeStaff(Rights.ADMIN, clan, statue(), tables).allowed)
    }

    @Test
    fun `a dragon perch is built only at grand and a portal statue at every grade`() {
        val tables = tables(placed)
        val clan = clan()
        val perch = ClanAction.StaffSetCustomisation("Decor", CitadelDestination.HOTSPOT_5X5_1.id, CitadelCustomType.DRAGON_PERCH.id, CitadelCustomisations.GRAND, listOf(3, 0, 0))
        val statue = ClanAction.StaffSetCustomisation("Decor", CitadelDestination.HOTSPOT_3X3_1.id, CitadelCustomType.STATUE.id, CitadelCustomisations.BASIC, listOf(22, 0, 0))

        assertTrue(CitadelCustomisations.judgeStaff(Rights.ADMIN, clan, perch, tables).allowed)
        assertEquals(ClanDecision.Denied(CitadelCustomisations.NO_GRADE), CitadelCustomisations.judgeStaff(Rights.ADMIN, clan, perch.copy(tier = CitadelCustomisations.BASIC), tables))
        assertEquals(ClanDecision.Denied(CitadelCustomisations.NO_GRADE), CitadelCustomisations.judgeStaff(Rights.ADMIN, clan, perch.copy(tier = CitadelCustomisations.MEDIUM), tables))
        assertTrue(CitadelCustomisations.judgeStaff(Rights.ADMIN, clan, perch.copy(tier = CitadelCustomisations.CLEARED), tables).allowed)
        for (grade in CitadelCustomisations.BASIC..CitadelCustomisations.GRAND)
            assertTrue(CitadelCustomisations.judgeStaff(Rights.ADMIN, clan, statue.copy(tier = grade), tables).allowed, "statue grade $grade")
    }

    @Test
    fun `keep windows, doors and wall pattern are drawn blankets`() {
        val tables = tables(placed)
        val clan = clan()
        val keep = listOf(
            CitadelDestination.KEEP_GROUND_FLOOR_WINDOWS,
            CitadelDestination.KEEP_FIRST_FLOOR_WINDOWS,
            CitadelDestination.KEEP_DOORS,
            CitadelDestination.KEEP_WALL_PATTERN,
        )

        for (destination in keep) {
            val built = ClanAction.StaffSetCustomisation("Decor", destination.id, destination.id, CitadelCustomisations.GRAND, listOf(3, 0, 0))
            assertTrue(CitadelCustomisations.judgeStaff(Rights.ADMIN, clan, built, tables).allowed)
            assertEquals(ClanDecision.Denied(CitadelCustomisations.WRONG_TYPE), CitadelCustomisations.judgeStaff(Rights.ADMIN, clan, built.copy(type = CitadelDestination.BANNERS.id), tables))
        }
    }

    @Test
    fun `setting a destination replaces what was built there and grade zero clears it`() {
        val citadel = clan().citadel
        CitadelCustomisations.set(citadel, statue(CitadelCustomisations.BASIC))
        CitadelCustomisations.set(citadel, statue(CitadelCustomisations.GRAND))
        CitadelCustomisations.set(citadel, banners())

        val built = assertNotNull(CitadelCustomisations.built(citadel, CitadelDestination.HOTSPOT_2X2_1))
        assertEquals(2, citadel.customisations.size)
        assertEquals(CitadelCustomisations.GRAND, built.tier)
        assertEquals(1, built.hotspot)
        assertEquals(0, assertNotNull(CitadelCustomisations.built(citadel, CitadelDestination.BANNERS)).hotspot)

        CitadelCustomisations.set(citadel, statue(CitadelCustomisations.CLEARED))

        assertNull(CitadelCustomisations.built(citadel, CitadelDestination.HOTSPOT_2X2_1))
        assertEquals(1, citadel.customisations.size)
    }

    private val now = 1_000L

    private fun ordering(perchFromTier: Int = CitadelTables.MIN_TIER) = object : CitadelTables by TestCitadelTables {
        override fun npcCoord(layout: Int, tier: Int, param: Int): CitadelCoord? = when (param) {
            Param.citadel_5x5_hotspot_1_relative_coord -> placed.takeIf { tier >= perchFromTier }
            in CitadelHotspots.COORD_PARAMS.values -> placed
            else -> TestCitadelTables.npcCoord(layout, tier, param)
        }
    }

    private fun order(
        clan: Clan,
        destination: CitadelDestination = CitadelDestination.HOTSPOT_4X4_1,
        type: Int = CitadelCustomType.FOUNTAIN.id,
        grade: Int = CitadelCustomisations.GRAND,
        options: List<Int> = listOf(1, 0, 0),
        slot: Int = 1,
    ) = ClanAction.QueueCustomisation(slot, destination.id, type, grade, CitadelCustomisations.hotspotFlag(destination), options, clan.citadel.planRevision)

    private fun build(clan: Clan, destination: CitadelDestination, type: Int, grade: Int, options: List<Int>) {
        clan.citadel.customisations += CitadelCustomisation().apply {
            this.destination = destination.id
            this.type = type
            tier = grade
            hotspot = CitadelCustomisations.hotspotFlag(destination)
            this.options = options.toMutableList()
        }
    }

    private fun refusal(decision: ClanDecision): String? = (decision as? ClanDecision.Denied)?.message

    @Test
    fun `the selection codes follow the client's validation`() {
        val tables = ordering()
        val fountain = CitadelCustomType.FOUNTAIN.id
        val topiary = CitadelCustomType.TOPIARY.id

        assertEquals(CitadelCustomisations.VALID, CitadelCustomisations.selectedCode(tables, 7, fountain, CitadelCustomisations.GRAND, listOf(1, 0, 0)))
        assertEquals(CitadelCustomisations.CITADEL_TOO_LOW, CitadelCustomisations.selectedCode(tables, 5, fountain, CitadelCustomisations.GRAND, listOf(1, 0, 0)))
        assertEquals(CitadelCustomisations.INCOMPLETE, CitadelCustomisations.selectedCode(tables, 7, fountain, CitadelCustomisations.GRAND, listOf(0, 0, 0)))
        assertEquals(CitadelCustomisations.INCOMPLETE, CitadelCustomisations.selectedCode(tables, 7, fountain, CitadelCustomisations.GRAND, listOf(5, 0, 0)))
        assertEquals(CitadelCustomisations.INCOMPLETE, CitadelCustomisations.selectedCode(tables, 7, topiary, CitadelCustomisations.MEDIUM, listOf(1, 0, 0)))
        assertEquals(CitadelCustomisations.VALID, CitadelCustomisations.selectedCode(tables, 7, topiary, CitadelCustomisations.MEDIUM, listOf(1, 2, 0)))
        assertEquals(CitadelCustomisations.RESET_QUEUED, CitadelCustomisations.selectedCode(tables, 7, 0, 0, emptyList(), reset = true))
        assertEquals(CitadelCustomisations.INVALID, CitadelCustomisations.selectedCode(tables, 7, 0, CitadelCustomisations.BASIC, listOf(1, 0, 0)))
        assertEquals(CitadelCustomisations.INVALID, CitadelCustomisations.selectedCode(tables, 7, fountain, CitadelCustomisations.GRAND + 1, listOf(1, 0, 0)))

        val clan = clan()
        build(clan, CitadelDestination.HOTSPOT_4X4_1, fountain, CitadelCustomisations.GRAND, listOf(1, 0, 0))
        val destination = CitadelDestination.HOTSPOT_4X4_1.id
        assertEquals(CitadelCustomisations.ALREADY_BUILT, CitadelCustomisations.code(clan.citadel, tables, destination, fountain, CitadelCustomisations.GRAND, listOf(1, 0, 0)))
        assertEquals(CitadelCustomisations.VALID, CitadelCustomisations.code(clan.citadel, tables, destination, fountain, CitadelCustomisations.GRAND, listOf(2, 0, 0)))
    }

    @Test
    fun `a queued customisation holds its slot and job until cancelled`() {
        val tables = ordering()
        val clan = clan()
        val citadel = clan.citadel
        val revision = citadel.planRevision
        val job = assertNotNull(CitadelQueue.customJob(tables, 1, CitadelJobKind.UPGRADE))

        assertEquals(ClanDecision.Allowed, CitadelCustomisations.queue(clan, "owner", order(clan, options = listOf(1, 7, 0)), now, tables, upkeep = false))

        assertTrue(job in citadel.buildQueue)
        assertTrue(CitadelCustomisations.occupied(citadel.customSlots[0]))
        assertEquals(listOf(1, 0, 0), citadel.customSlots[0].options)
        assertEquals(CitadelDestination.HOTSPOT_4X4_1.id, citadel.customSlots[0].destination)
        assertEquals(revision + 1, citadel.planRevision)
        assertTrue(CitadelQueue.grouped(citadel.buildQueue, tables))
        assertEquals(CitadelCustomisations.SLOT_BUSY, refusal(CitadelCustomisations.judgeQueue(clan, "owner", order(clan, CitadelDestination.HOTSPOT_4X4_2), now, tables)))
        assertEquals(CitadelCustomisations.TARGETED, refusal(CitadelCustomisations.judgeQueue(clan, "owner", order(clan, slot = 2), now, tables)))
        assertEquals(CitadelRules.STALE_PLAN, refusal(CitadelCustomisations.judgeQueue(clan, "owner", order(clan, slot = 2).copy(expectedPlanRevision = revision), now, tables)))

        assertEquals(ClanDecision.Allowed, CitadelCustomisations.cancel(clan, "owner", ClanAction.CancelCustomisation(1, citadel.planRevision), now, tables, upkeep = false))

        assertFalse(job in citadel.buildQueue)
        assertFalse(CitadelCustomisations.occupied(citadel.customSlots[0]))
        assertEquals(CitadelCustomisations.NO_CUSTOMISATION, refusal(CitadelCustomisations.judgeCancel(clan, "owner", ClanAction.CancelCustomisation(1, citadel.planRevision), now)))
    }

    @Test
    fun `an order the client would disable is refused`() {
        val tables = ordering()
        val clan = clan()
        val fountain = CitadelCustomType.FOUNTAIN.id
        build(clan, CitadelDestination.HOTSPOT_4X4_1, fountain, CitadelCustomisations.GRAND, listOf(1, 0, 0))

        assertEquals(CitadelCustomisations.ALREADY_BUILT_THERE, refusal(CitadelCustomisations.judgeQueue(clan, "owner", order(clan), now, tables)))
        assertEquals(CitadelCustomisations.NO_DOWNGRADE, refusal(CitadelCustomisations.judgeQueue(clan, "owner", order(clan, grade = CitadelCustomisations.MEDIUM), now, tables)))
        assertEquals(CitadelCustomisations.INCOMPLETE_SELECTION, refusal(CitadelCustomisations.judgeQueue(clan, "owner", order(clan, CitadelDestination.HOTSPOT_4X4_2, options = listOf(0, 0, 0)), now, tables)))
        assertEquals(CitadelCustomisations.WRONG_TYPE, refusal(CitadelCustomisations.judgeQueue(clan, "owner", order(clan, CitadelDestination.HOTSPOT_2X2_1), now, tables)))
        assertTrue(CitadelCustomisations.judgeQueue(clan, "owner", order(clan, options = listOf(2, 0, 0)), now, tables).allowed)
        assertEquals(CitadelCustomisations.BAD_OPTIONS, refusal(CitadelCustomisations.judgeQueue(clan, "owner", order(clan, CitadelDestination.HOTSPOT_4X4_2, options = listOf(1, 40, 0)), now, tables)))
        assertEquals(CitadelCustomisations.BAD_OPTIONS, refusal(CitadelCustomisations.judgeQueue(clan, "owner", order(clan, CitadelDestination.HOTSPOT_4X4_2, options = listOf(1, -1, 0)), now, tables)))

        clan.citadel.keep.tier = 5
        assertEquals(CitadelCustomisations.CITADEL_TOO_LOW_FOR_OPTION, refusal(CitadelCustomisations.judgeQueue(clan, "owner", order(clan, CitadelDestination.HOTSPOT_4X4_2), now, tables)))
        assertEquals(CitadelCustomisations.LOCKED_DESTINATION, refusal(CitadelCustomisations.judgeQueue(clan, "owner", order(clan, CitadelDestination.HOTSPOT_4X4_5), now, tables)))
    }

    @Test
    fun `a tier-6 citadel cannot order the 5x5 perch while the hotspot has no coord below tier 7`() {
        val tables = ordering(perchFromTier = CitadelTables.MAX_TIER)
        val clan = clan()
        clan.citadel.keep.tier = 6
        val perch = order(clan, CitadelDestination.HOTSPOT_5X5_1, CitadelCustomType.DRAGON_PERCH.id)

        assertEquals(CitadelCustomisations.NO_HOTSPOT, refusal(CitadelCustomisations.judgeQueue(clan, "owner", perch, now, tables)))

        clan.citadel.keep.tier = CitadelTables.MAX_TIER
        assertTrue(CitadelCustomisations.judgeQueue(clan, "owner", perch, now, tables).allowed)
    }

    @Test
    fun `a hotspot reset is queued only at a hotspot the keep tier unlocks and cancels for free`() {
        val tables = ordering()
        val clan = clan()
        val citadel = clan.citadel
        val reset = ClanAction.QueueHotspotReset(2, CitadelDestination.HOTSPOT_4X4_1.id, citadel.planRevision)

        assertEquals(CitadelCustomisations.CANNOT_RESET, refusal(CitadelCustomisations.judgeReset(clan, "owner", reset.copy(destination = CitadelDestination.BANNERS.id), now, tables)))
        assertEquals(CitadelCustomisations.NO_HOTSPOT, refusal(CitadelCustomisations.judgeReset(clan, "owner", reset.copy(destination = CitadelDestination.HOTSPOT_2X2_1.id), now, tables(null))))
        citadel.keep.tier = 5
        assertEquals(CitadelCustomisations.LOCKED_DESTINATION, refusal(CitadelCustomisations.judgeReset(clan, "owner", reset.copy(destination = CitadelDestination.HOTSPOT_4X4_5.id), now, tables)))
        citadel.keep.tier = CitadelTables.MAX_TIER

        build(clan, CitadelDestination.HOTSPOT_4X4_1, CitadelCustomType.FOUNTAIN.id, CitadelCustomisations.GRAND, listOf(1, 0, 0))
        assertEquals(ClanDecision.Allowed, CitadelCustomisations.queueReset(clan, "owner", reset, now, tables, upkeep = false))

        val job = assertNotNull(CitadelQueue.customJob(tables, 2, CitadelJobKind.DOWNGRADE))
        assertTrue(job in citadel.buildQueue)
        assertTrue(citadel.customSlots[1].reset)
        assertEquals(CitadelCustomisations.RESET_QUEUED, CitadelCustomisations.selectedCode(tables, citadel.keep.tier, 0, 0, emptyList(), citadel.customSlots[1].reset))
        assertEquals(CitadelCustomisations.TARGETED, refusal(CitadelCustomisations.judgeQueue(clan, "owner", order(clan, options = listOf(2, 0, 0)), now, tables)))

        CitadelCustomisations.cancel(clan, "owner", ClanAction.CancelCustomisation(2, citadel.planRevision), now, tables, upkeep = false)

        assertFalse(job in citadel.buildQueue)
        assertTrue(citadel.customSlots.none(CitadelCustomisations::occupied))
        assertNotNull(CitadelCustomisations.built(citadel, CitadelDestination.HOTSPOT_4X4_1))
    }

    @Test
    fun `a same-grade reskin never costs more than a fresh build`() {
        val tables = ordering()
        val random = Random(36)
        val grades = listOf(
            CitadelCustomType.FOUNTAIN.id to CitadelCustomisations.BASIC,
            CitadelCustomType.FOUNTAIN.id to CitadelCustomisations.MEDIUM,
            CitadelCustomType.FOUNTAIN.id to CitadelCustomisations.GRAND,
            CitadelCustomType.TOPIARY.id to CitadelCustomisations.MEDIUM,
            CitadelDestination.KEEP_WALL_PATTERN.id to CitadelCustomisations.BASIC,
        )
        repeat(500) {
            val (type, grade) = grades.random(random)
            val chosen = List(CitadelCustomisation.OPTIONS) { random.nextInt(0, 6) }
            val builtGrade = random.nextInt(CitadelCustomisations.BASIC, CitadelCustomisations.GRAND + 1)
            val built = CitadelCustomisation().apply {
                this.type = type
                tier = builtGrade
                options = MutableList(CitadelCustomisation.OPTIONS) { random.nextInt(0, 6) }
            }
            val fresh = CitadelCosts.total(tables, type, grade, chosen)
            val reskin = CitadelCosts.price(tables, type, grade, chosen, built)

            assertTrue(fresh.indices.all { reskin[it] in 0..fresh[it] }, "$type grade $grade $chosen over $builtGrade ${built.options}")
            if (builtGrade != grade) assertEquals(fresh, reskin)
        }
    }
}
