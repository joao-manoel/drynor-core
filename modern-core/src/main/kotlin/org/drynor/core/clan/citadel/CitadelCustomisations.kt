package org.drynor.core.clan.citadel

import org.drynor.core.clan.ClanAction
import org.drynor.core.clan.ClanDecision
import org.drynor.core.clan.ClanRules
import org.drynor.core.model.CitadelCustomSlot
import org.drynor.core.model.CitadelCustomisation
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanCitadel
import org.drynor.core.model.CitadelPermission
import org.drynor.core.model.Rights

object CitadelCustomisations {
    const val CLEARED = 0
    const val BASIC = 1
    const val MEDIUM = 2
    const val GRAND = 3
    const val NO_OPTION = 0
    const val MAX_OPTION = 22
    const val MAP_HOTSPOT = 1
    const val BLANKET = 0

    const val INVALID = -1
    const val VALID = 1
    const val CITADEL_TOO_LOW = 2
    const val INCOMPLETE = 3
    const val ALREADY_BUILT = 4
    const val RESET_QUEUED = 5

    const val NO_DESTINATION = "That isn't a customisation destination."
    const val WRONG_TYPE = "That customisation can't be built there."
    const val BAD_GRADE = "That isn't a customisation grade."
    const val BAD_OPTIONS = "Those aren't valid customisation options."
    const val NO_HOTSPOT = "That hotspot doesn't exist at the citadel's tier."
    const val NO_GRADE = "That customisation isn't made at that grade."
    const val BAD_SLOT = "That isn't a customisation slot."
    const val SLOT_BUSY = "That customisation slot already holds a job."
    const val LOCKED_DESTINATION = "That spot isn't available at your citadel's tier."
    const val TARGETED = "Another customisation slot is already working on that spot."
    const val NO_SELECTION = "Select a customisation before adding it to the build queue."
    const val INCOMPLETE_SELECTION = "You must select valid options for each part of the customisation before you can add it to the build queue."
    const val CITADEL_TOO_LOW_FOR_OPTION = "Your citadel can not produce the resouces with which to purchase this customisation."
    const val ALREADY_BUILT_THERE = "The selection you have chosen is already built in the citadel."
    const val NO_DOWNGRADE = "A customisation can be replaced but not downgraded."
    const val NO_CUSTOMISATION = "There is no customisation to cancel."
    const val CANNOT_RESET = "Only a hotspot can be reset."

    fun built(citadel: ClanCitadel, destination: CitadelDestination): CitadelCustomisation? = built(citadel, destination.id)

    fun built(citadel: ClanCitadel, destination: Int): CitadelCustomisation? = citadel.customisations.firstOrNull { it.destination == destination }

    fun occupied(slot: CitadelCustomSlot): Boolean = slot.type > 0 || slot.reset

    fun hotspotFlag(destination: CitadelDestination): Int = if (destination.kind.hotspot) MAP_HOTSPOT else BLANKET

    fun available(citadel: ClanCitadel, destination: CitadelDestination, tables: CitadelTables): Boolean =
        citadel.keep.tier >= destination.minTier && (!destination.kind.hotspot || hotspotBuilt(citadel, destination, tables))

    fun targetedBy(citadel: ClanCitadel, destination: Int): Int? =
        citadel.customSlots.withIndex().firstOrNull { (_, slot) -> occupied(slot) && slot.destination == destination }?.let { it.index + 1 }

    fun selectedCode(tables: CitadelTables, citadelTier: Int, type: Int, grade: Int, options: List<Int>, reset: Boolean = false): Int {
        if (reset) return RESET_QUEUED
        if (type == 0 || grade !in BASIC..GRAND) return INVALID
        val sections = tables.customGrade(type, grade) ?: return INVALID
        if (sections.firstOrNull() == null) return INVALID
        for ((index, section) in sections.withIndex()) {
            if (section == null) continue
            val option = options.getOrElse(index) { NO_OPTION }
            if (option !in 1..section.size) return INCOMPLETE
            if (citadelTier < section[option - 1].minTier) return CITADEL_TOO_LOW
        }
        return VALID
    }

    fun code(citadel: ClanCitadel, tables: CitadelTables, destination: Int, type: Int, grade: Int, options: List<Int>): Int {
        val selected = selectedCode(tables, citadel.keep.tier, type, grade, options)
        if (selected != VALID) return selected
        val built = built(citadel, destination) ?: return selected
        val same = built.type == type && built.tier == grade && (0 until CitadelCustomisation.OPTIONS).all { built.options.getOrElse(it) { NO_OPTION } == options.getOrElse(it) { NO_OPTION } }
        return if (same) ALREADY_BUILT else selected
    }

    fun judgeStaff(actorRights: Rights, clan: Clan?, action: ClanAction.StaffSetCustomisation, tables: CitadelTables): ClanDecision {
        if (actorRights.ordinal < CitadelGate.STAFF.ordinal) return ClanDecision.Denied(ClanRules.NO_PERMISSION)
        if (clan == null) return ClanDecision.Denied(ClanRules.CLAN_NOT_FOUND)
        val citadel = clan.citadel
        if (!citadel.founded) return ClanDecision.Denied(ClanRules.CLAN_HAS_NO_CITADEL)
        val destination = CitadelDestination.forId(action.destination) ?: return ClanDecision.Denied(NO_DESTINATION)
        if (action.tier == CLEARED) return ClanDecision.Allowed
        if (action.tier !in BASIC..GRAND) return ClanDecision.Denied(BAD_GRADE)
        if (!destination.accepts(action.type)) return ClanDecision.Denied(WRONG_TYPE)
        if (CitadelCustomType.forId(action.type)?.let { action.tier !in it.grades } == true) return ClanDecision.Denied(NO_GRADE)
        if (action.options.size != CitadelCustomisation.OPTIONS || action.options.any { it !in NO_OPTION..MAX_OPTION }) return ClanDecision.Denied(BAD_OPTIONS)
        if (destination.kind.hotspot && !hotspotBuilt(citadel, destination, tables)) return ClanDecision.Denied(NO_HOTSPOT)
        return ClanDecision.Allowed
    }

    fun set(citadel: ClanCitadel, action: ClanAction.StaffSetCustomisation) {
        val destination = CitadelDestination.forId(action.destination) ?: return
        citadel.customisations.removeAll { it.destination == destination.id }
        if (action.tier == CLEARED) return
        citadel.customisations += CitadelCustomisation().apply {
            this.destination = destination.id
            type = action.type
            tier = action.tier
            hotspot = hotspotFlag(destination)
            options = action.options.toMutableList()
        }
    }

    fun judgeQueue(clan: Clan?, actor: String, action: ClanAction.QueueCustomisation, nowMinute: Long, tables: CitadelTables): ClanDecision {
        val refusal = CitadelRules.orderRefusal(clan, actor, CitadelPermission.UPGRADE_CITADEL, action.expectedPlanRevision, nowMinute)
        if (refusal != null || clan == null) return ClanDecision.Denied(refusal ?: ClanRules.NOT_IN_CLAN)
        return decide(queueRefusal(clan.citadel, action, tables))
    }

    fun queueRefusal(citadel: ClanCitadel, action: ClanAction.QueueCustomisation, tables: CitadelTables): String? {
        freeSlotRefusal(citadel, action.slot)?.let { return it }
        val destination = CitadelDestination.forId(action.destination) ?: return NO_DESTINATION
        if (!destination.accepts(action.type)) return WRONG_TYPE
        if (action.hotspot != hotspotFlag(destination)) return NO_DESTINATION
        if (action.options.size != CitadelCustomisation.OPTIONS || action.options.any { it !in NO_OPTION..MAX_OPTION }) return BAD_OPTIONS
        destinationRefusal(citadel, destination, action.slot, tables)?.let { return it }
        when (code(citadel, tables, destination.id, action.type, action.tier, usedOptions(tables, action.type, action.tier, action.options))) {
            VALID -> Unit
            INCOMPLETE -> return INCOMPLETE_SELECTION
            CITADEL_TOO_LOW -> return CITADEL_TOO_LOW_FOR_OPTION
            ALREADY_BUILT -> return ALREADY_BUILT_THERE
            else -> return NO_SELECTION
        }
        if (downgrades(citadel, destination.id, action.type, action.tier)) return NO_DOWNGRADE
        return if (citadel.buildQueue.size >= ClanCitadel.MAX_BUILD_JOBS) CitadelRules.QUEUE_FULL else null
    }

    fun queue(clan: Clan?, actor: String, action: ClanAction.QueueCustomisation, nowMinute: Long, tables: CitadelTables, upkeep: Boolean): ClanDecision {
        val decision = judgeQueue(clan, actor, action, nowMinute, tables)
        if (!decision.allowed || clan == null) return decision
        val citadel = clan.citadel
        val job = CitadelQueue.customJob(tables, action.slot, CitadelJobKind.UPGRADE) ?: return ClanDecision.Denied(BAD_SLOT)
        val slot = citadel.customSlots.getOrNull(action.slot - 1) ?: return ClanDecision.Denied(BAD_SLOT)
        if (!CitadelQueue.insert(citadel, job, tables)) return ClanDecision.Denied(CitadelRules.QUEUE_FULL)
        free(slot)
        slot.type = action.type
        slot.tier = action.tier
        slot.hotspot = action.hotspot
        slot.destination = action.destination
        slot.options = usedOptions(tables, action.type, action.tier, action.options)
        CitadelRules.ordered(citadel, tables, upkeep)
        return decision
    }

    fun judgeCancel(clan: Clan?, actor: String, action: ClanAction.CancelCustomisation, nowMinute: Long): ClanDecision {
        val refusal = CitadelRules.orderRefusal(clan, actor, CitadelPermission.UPGRADE_CITADEL, action.expectedPlanRevision, nowMinute)
        if (refusal != null || clan == null) return ClanDecision.Denied(refusal ?: ClanRules.NOT_IN_CLAN)
        val slot = clan.citadel.customSlots.getOrNull(action.slot - 1) ?: return ClanDecision.Denied(BAD_SLOT)
        return decide(if (occupied(slot)) null else NO_CUSTOMISATION)
    }

    fun cancel(clan: Clan?, actor: String, action: ClanAction.CancelCustomisation, nowMinute: Long, tables: CitadelTables, upkeep: Boolean): ClanDecision {
        val decision = judgeCancel(clan, actor, action, nowMinute)
        if (!decision.allowed || clan == null) return decision
        val citadel = clan.citadel
        for (kind in listOf(CitadelJobKind.UPGRADE, CitadelJobKind.DOWNGRADE)) CitadelQueue.customJob(tables, action.slot, kind)?.let { CitadelQueue.remove(citadel, it) }
        citadel.customSlots.getOrNull(action.slot - 1)?.let(::free)
        CitadelRules.ordered(citadel, tables, upkeep)
        return decision
    }

    fun judgeReset(clan: Clan?, actor: String, action: ClanAction.QueueHotspotReset, nowMinute: Long, tables: CitadelTables): ClanDecision {
        val refusal = CitadelRules.orderRefusal(clan, actor, CitadelPermission.UPGRADE_CITADEL, action.expectedPlanRevision, nowMinute)
        if (refusal != null || clan == null) return ClanDecision.Denied(refusal ?: ClanRules.NOT_IN_CLAN)
        return decide(resetRefusal(clan.citadel, action, tables))
    }

    fun resetRefusal(citadel: ClanCitadel, action: ClanAction.QueueHotspotReset, tables: CitadelTables): String? {
        freeSlotRefusal(citadel, action.slot)?.let { return it }
        val destination = CitadelDestination.forId(action.destination) ?: return NO_DESTINATION
        if (!destination.kind.hotspot) return CANNOT_RESET
        destinationRefusal(citadel, destination, action.slot, tables)?.let { return it }
        return if (citadel.buildQueue.size >= ClanCitadel.MAX_BUILD_JOBS) CitadelRules.QUEUE_FULL else null
    }

    fun queueReset(clan: Clan?, actor: String, action: ClanAction.QueueHotspotReset, nowMinute: Long, tables: CitadelTables, upkeep: Boolean): ClanDecision {
        val decision = judgeReset(clan, actor, action, nowMinute, tables)
        if (!decision.allowed || clan == null) return decision
        val citadel = clan.citadel
        val job = CitadelQueue.customJob(tables, action.slot, CitadelJobKind.DOWNGRADE) ?: return ClanDecision.Denied(BAD_SLOT)
        val slot = citadel.customSlots.getOrNull(action.slot - 1) ?: return ClanDecision.Denied(BAD_SLOT)
        if (!CitadelQueue.insert(citadel, job, tables)) return ClanDecision.Denied(CitadelRules.QUEUE_FULL)
        free(slot)
        slot.reset = true
        slot.hotspot = MAP_HOTSPOT
        slot.destination = action.destination
        CitadelRules.ordered(citadel, tables, upkeep)
        return decision
    }

    fun downgrades(citadel: ClanCitadel, destination: Int, type: Int, grade: Int): Boolean =
        built(citadel, destination)?.let { it.type == type && it.tier > grade } == true

    fun buildable(citadel: ClanCitadel, slot: CitadelCustomSlot, tables: CitadelTables): Boolean {
        val destination = CitadelDestination.forId(slot.destination) ?: return false
        return available(citadel, destination, tables) && selectedCode(tables, citadel.keep.tier, slot.type, slot.tier, slot.options) == VALID
    }

    fun complete(citadel: ClanCitadel, slot: CitadelCustomSlot) {
        if (slot.type > 0 && !slot.reset && !downgrades(citadel, slot.destination, slot.type, slot.tier)) {
            citadel.customisations.removeAll { it.destination == slot.destination }
            citadel.customisations += CitadelCustomisation().apply {
                destination = slot.destination
                type = slot.type
                tier = slot.tier
                hotspot = slot.hotspot
                multi = slot.multi
                options = slot.options.toMutableList()
            }
        }
        free(slot)
    }

    fun reset(citadel: ClanCitadel, slot: CitadelCustomSlot) {
        if (slot.reset) citadel.customisations.removeAll { it.destination == slot.destination }
        free(slot)
    }

    fun free(slot: CitadelCustomSlot) {
        slot.type = 0
        slot.tier = 0
        slot.hotspot = 0
        slot.multi = 0
        slot.reset = false
        slot.options = MutableList(CitadelCustomisation.OPTIONS) { NO_OPTION }
        slot.destination = 0
        slot.partPay.fill(0)
    }

    fun sameSlots(first: List<CitadelCustomSlot>, second: List<CitadelCustomSlot>): Boolean = first.map(::state) == second.map(::state)

    private fun state(slot: CitadelCustomSlot): List<Any> =
        listOf(slot.type, slot.tier, slot.hotspot, slot.multi, slot.reset, slot.options.toList(), slot.destination, slot.partPay.toList())

    private fun freeSlotRefusal(citadel: ClanCitadel, slot: Int): String? {
        val state = citadel.customSlots.getOrNull(slot - 1) ?: return BAD_SLOT
        return if (occupied(state)) SLOT_BUSY else null
    }

    private fun destinationRefusal(citadel: ClanCitadel, destination: CitadelDestination, slot: Int, tables: CitadelTables): String? {
        if (citadel.keep.tier < destination.minTier) return LOCKED_DESTINATION
        if (destination.kind.hotspot && !hotspotBuilt(citadel, destination, tables)) return NO_HOTSPOT
        return if (targetedBy(citadel, destination.id)?.let { it != slot } == true) TARGETED else null
    }

    private fun usedOptions(tables: CitadelTables, type: Int, grade: Int, options: List<Int>): MutableList<Int> {
        val sections = tables.customGrade(type, grade)
        return MutableList(CitadelCustomisation.OPTIONS) { index -> if (sections?.getOrNull(index) == null) NO_OPTION else options.getOrElse(index) { NO_OPTION } }
    }

    private fun decide(refusal: String?): ClanDecision = refusal?.let { ClanDecision.Denied(it) } ?: ClanDecision.Allowed

    private fun hotspotBuilt(citadel: ClanCitadel, destination: CitadelDestination, tables: CitadelTables): Boolean {
        val tier = citadel.keep.tier
        if (tier !in CitadelTables.MIN_TIER..CitadelTables.MAX_TIER || citadel.layout !in 0 until CitadelTables.LAYOUTS) return false
        return CitadelHotspots.coord(tables, citadel.layout, tier, destination) != null
    }
}
