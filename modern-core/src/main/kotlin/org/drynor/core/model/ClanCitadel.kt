package org.drynor.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.drynor.core.clan.citadel.CitadelAvatarElement

@Serializable
class ClanCitadel {
    var founded = false
    var language = 0
    var trophyVexillum = false
    var layout = 0
    var daytime = true
    var nextLayout = 0
    var nextDaytime = true
    var keep = CitadelBuilding()
    var storehouse = CitadelBuilding()
    var battlefield = CitadelBuilding()
    var plots: MutableList<CitadelPlot> = MutableList(PLOTS) { CitadelPlot() }
    var buildQueue: MutableList<Int> = mutableListOf()
    var customSlots: MutableList<CitadelCustomSlot> = MutableList(CUSTOM_SLOTS) { CitadelCustomSlot() }
    var customisations: MutableList<CitadelCustomisation> = mutableListOf()
    var resources: MutableList<Long> = MutableList(RESOURCES) { 0L }
    var goals: MutableList<Int> = MutableList(RESOURCES) { 0 }
    var primaryTarget = 0
    var plotLocks: MutableList<Int> = MutableList(RESOURCES) { 0 }
    var schedule = CitadelSchedule()
    var cycle = CitadelCycle()
    var signpostViewing = 0
    var relationships: MutableList<ClanRelationship> = mutableListOf()
    var avatar: CitadelAvatar? = null
    @Transient
    var battlefieldLayouts: MutableList<BattlefieldLayout> = mutableListOf()
    var revision = 0L
    var planRevision = 0L
    @Transient
    var helperBackup: ClanCitadel? = null

    fun copy(): ClanCitadel = ClanCitadel().also {
        it.founded = founded
        it.language = language
        it.trophyVexillum = trophyVexillum
        it.layout = layout
        it.daytime = daytime
        it.nextLayout = nextLayout
        it.nextDaytime = nextDaytime
        it.keep = keep.copy()
        it.storehouse = storehouse.copy()
        it.battlefield = battlefield.copy()
        it.plots = plots.mapTo(ArrayList()) { plot -> plot.copy() }
        it.buildQueue = buildQueue.toMutableList()
        it.customSlots = customSlots.mapTo(ArrayList()) { slot -> slot.copy() }
        it.customisations = customisations.mapTo(ArrayList()) { built -> built.copy() }
        it.resources = resources.toMutableList()
        it.goals = goals.toMutableList()
        it.primaryTarget = primaryTarget
        it.plotLocks = plotLocks.toMutableList()
        it.schedule = schedule.copy()
        it.cycle = cycle.copy()
        it.signpostViewing = signpostViewing
        it.relationships = relationships.mapTo(ArrayList()) { relationship -> relationship.copy() }
        it.avatar = avatar?.copy()
        it.battlefieldLayouts = battlefieldLayouts.mapTo(ArrayList()) { layout -> layout.copy() }
        it.revision = revision
        it.planRevision = planRevision
        it.helperBackup = helperBackup?.copy()
    }

    companion object {
        const val PLOTS = 12
        const val CUSTOM_SLOTS = 3
        const val RESOURCES = 10
        const val PART_PAY_RESOURCES = 6
        const val MAX_BUILD_JOBS = 31
    }
}

@Serializable
class CitadelBuilding {
    var tier = 0
    var down = 0
    var dilapidated = false
    var debt = false
    var partPay: MutableList<Int> = MutableList(ClanCitadel.PART_PAY_RESOURCES) { 0 }

    fun copy(): CitadelBuilding = CitadelBuilding().also {
        it.tier = tier
        it.down = down
        it.dilapidated = dilapidated
        it.debt = debt
        it.partPay = partPay.toMutableList()
    }
}

@Serializable
class CitadelPlot {
    var type = 0
    var tier = 0
    var down = 0
    var dilapidated = false
    var debt = false
    var destination = 0
    var partPay: MutableList<Int> = MutableList(ClanCitadel.PART_PAY_RESOURCES) { 0 }

    fun copy(): CitadelPlot = CitadelPlot().also {
        it.type = type
        it.tier = tier
        it.down = down
        it.dilapidated = dilapidated
        it.debt = debt
        it.destination = destination
        it.partPay = partPay.toMutableList()
    }
}

@Serializable
class CitadelCustomSlot {
    var type = 0
    var tier = 0
    var hotspot = 0
    var multi = 0
    var reset = false
    var options: MutableList<Int> = MutableList(CitadelCustomisation.OPTIONS) { 0 }
    var destination = 0
    var partPay: MutableList<Int> = MutableList(ClanCitadel.PART_PAY_RESOURCES) { 0 }

    fun copy(): CitadelCustomSlot = CitadelCustomSlot().also {
        it.type = type
        it.tier = tier
        it.hotspot = hotspot
        it.multi = multi
        it.reset = reset
        it.options = options.toMutableList()
        it.destination = destination
        it.partPay = partPay.toMutableList()
    }
}

@Serializable
class CitadelCustomisation {
    var destination = 0
    var type = 0
    var tier = 0
    var hotspot = 0
    var multi = 0
    var resourceId = 0
    var options: MutableList<Int> = MutableList(OPTIONS) { 0 }

    fun copy(): CitadelCustomisation = CitadelCustomisation().also {
        it.destination = destination
        it.type = type
        it.tier = tier
        it.hotspot = hotspot
        it.multi = multi
        it.resourceId = resourceId
        it.options = options.toMutableList()
    }

    companion object {
        const val OPTIONS = 3
    }
}

@Serializable
class CitadelSchedule {
    var nextTickMinute: Long? = null
    var lastTickMinute = 0L
    var cycleId = 0L
    var movedThisCycle = false
    var missedUpkeepStreak = 0
    var locked = false
    @Transient
    var reopenAttempts: MutableSet<String> = mutableSetOf()

    fun copy(): CitadelSchedule = CitadelSchedule().also {
        it.nextTickMinute = nextTickMinute
        it.lastTickMinute = lastTickMinute
        it.cycleId = cycleId
        it.movedThisCycle = movedThisCycle
        it.missedUpkeepStreak = missedUpkeepStreak
        it.locked = locked
        it.reopenAttempts = reopenAttempts.toMutableSet()
    }
}

@Serializable
class CitadelCycle {
    var visitorCount = 0
    @Transient
    var visitors: MutableSet<String> = mutableSetOf()
    var storehouseOrBattlefieldUpgraded = false
    var plotUpgrades = 0

    fun copy(): CitadelCycle = CitadelCycle().also {
        it.visitorCount = visitorCount
        it.visitors = visitors.toMutableSet()
        it.storehouseOrBattlefieldUpgraded = storehouseOrBattlefieldUpgraded
        it.plotUpgrades = plotUpgrades
    }
}

@Serializable
class CitadelMemberCycle {
    var cycleId = 0L
    var gatheredHundredths = 0L
    var minionsHundredths = 0L
    var collections = 0
    var byResource: MutableList<Long> = MutableList(ClanCitadel.RESOURCES) { 0L }
    var lastEntryCycle = -1L
    var ringClaimedCycle = -1L
    var lampClaimedCycle = -1L
    var ringPendingCycle = -1L
    var lampPendingCycle = -1L
    var lampPendingSkill = -1
    var cappedCycle = -1L

    fun copy(): CitadelMemberCycle = CitadelMemberCycle().also {
        it.cycleId = cycleId
        it.gatheredHundredths = gatheredHundredths
        it.minionsHundredths = minionsHundredths
        it.collections = collections
        it.byResource = byResource.toMutableList()
        it.lastEntryCycle = lastEntryCycle
        it.ringClaimedCycle = ringClaimedCycle
        it.lampClaimedCycle = lampClaimedCycle
        it.ringPendingCycle = ringPendingCycle
        it.lampPendingCycle = lampPendingCycle
        it.lampPendingSkill = lampPendingSkill
        it.cappedCycle = cappedCycle
    }
}

@Serializable
class CitadelFealty {
    var rank = 0
    var qualifiedCycle = -1L
    var judgedCycle = -1L
    var judgedClan: String? = null

    fun copy(): CitadelFealty = CitadelFealty().also {
        it.rank = rank
        it.qualifiedCycle = qualifiedCycle
        it.judgedCycle = judgedCycle
        it.judgedClan = judgedClan
    }
}

@Serializable
class CitadelAvatar {
    var habitat = 0
    var buffs: MutableList<Int> = MutableList(BUFF_SLOTS) { 0 }
    var appearance: MutableList<Int> = MutableList(PARTS) { CitadelAvatarElement.DEFAULT.id }
    var gatherResource = NOT_GATHERING
    var gatherCycle = -1L
    var gatheredHundredths = 0L

    fun copy(): CitadelAvatar = CitadelAvatar().also {
        it.habitat = habitat
        it.buffs = buffs.toMutableList()
        it.appearance = appearance.toMutableList()
        it.gatherResource = gatherResource
        it.gatherCycle = gatherCycle
        it.gatheredHundredths = gatheredHundredths
    }

    companion object {
        const val BUFF_SLOTS = 3
        const val PARTS = 9
        const val NOT_GATHERING = 0
    }
}

@Serializable
class ClanRelationship {
    var clanName = ""
    var relation = 0

    fun copy(): ClanRelationship = ClanRelationship().also {
        it.clanName = clanName
        it.relation = relation
    }
}

@Serializable
class BattlefieldLayout {
    var elements: MutableList<Int> = MutableList(ELEMENTS) { 0 }
    var types: MutableList<Int> = MutableList(TYPE_WORDS) { 0 }
    var revision = 0L

    fun copy(): BattlefieldLayout = BattlefieldLayout().also {
        it.elements = elements.toMutableList()
        it.types = types.toMutableList()
        it.revision = revision
    }

    companion object {
        const val ELEMENTS = 200
        const val TYPE_WORDS = 50
    }
}
