package org.drynor.core.clan.citadel

import org.drynor.core.EnvVars
import org.drynor.core.Utils
import org.drynor.core.clan.ClanAction
import org.drynor.core.clan.ClanDecision
import org.drynor.core.clan.ClanRules
import org.drynor.core.clan.ClanSettingLayout
import org.drynor.core.gameval.gen.Varbitclansetting
import org.drynor.core.model.CitadelBuilding
import org.drynor.core.model.CitadelMemberCycle
import org.drynor.core.model.CitadelPlot
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanCitadel
import org.drynor.core.model.ClanMemberData
import org.drynor.core.model.CitadelPermission
import org.drynor.core.model.ClanRank
import org.drynor.core.model.Rights

object CitadelRules {
    const val CAP_REACHED = "You have reached your resource cap for this build week."
    const val MINION_CAP_REACHED = "You have gathered as many minions as you may this build week."
    const val PROBATION = "You must be a full member of the clan to gather resources for the citadel."
    const val TOO_FEW_MEMBERS = "Your clan needs at least five members to enter its citadel."
    const val NO_PLOT = "Your citadel has no plot there that produces that resource."
    const val BAD_AMOUNT = "That contribution can't be counted."
    const val NO_INPUTS = "Your clan's resource store doesn't hold enough ore and charcoal to smelt that."
    const val BAD_RECIPE = "That can't be made in the citadel."
    const val PLOT_LOCKED = "Your clan has locked this skill plot."
    const val OUTSIDE_CITADEL_GOAL = "You may only set a resource goal when in your clan citadel."
    const val NO_GOAL_PERMISSION = "You do not have permission from your clan to set resource targets."
    const val NO_LOCK_PERMISSION = "You do not have permission from your clan to lock skill plots."
    const val BAD_GOAL = "That isn't a valid target amount."
    const val NO_GOAL = "Set a target for that resource before making it your primary target."
    const val BAD_LOCK = "That lock can't be set by hand."
    const val TARGETS_MET = "Every resource target has already been reached."
    const val NO_CHECK_PERMISSION = "You do not have the relevant permission to view how much citadel resource this clanmate has produced since the last build tick."
    const val NOT_A_CLANMATE = "That player is not a member of your clan."
    const val BOTS_WORLD = "Citadel resources can't be gathered on worlds that allow bots."

    const val MINION_SHARE = 10L
    const val MIN_MEMBERS = 5
    const val NO_PRIMARY_TARGET = 0

    const val ALREADY_FOUNDED = "Your clan already has a citadel."
    const val TOO_FEW_FOUNDERS = "Five clanmates must take part in the ritual."
    const val BAD_RITUAL = "The ritual can't be performed like that."
    const val FOUNDER_NOT_IN_CLAN = "Everyone taking part in the ritual must be a member of your clan."
    const val FOUNDERS_APART = "Everyone taking part in the ritual must be on the same world."
    const val FOUNDER_WITHOUT_MEMBERSHIP = "Everyone taking part in the ritual must have membership."

    const val BANNED = "You have been banned from this citadel."
    const val RANK_NOT_IN_CITADEL = "Your rank is not allowed to enter the citadel."
    const val RANK_NOT_IN_KEEP = "Your rank is not allowed to enter the keep."
    const val NO_GUESTS = "This clan does not allow guests into its citadel."
    const val GUESTS_NOT_IN_CITADEL = "Guests may not enter this citadel."
    const val GUESTS_NOT_IN_KEEP = "Guests may not enter this keep."
    const val ABANDONED = "Your clan's citadel has been abandoned. Five full members must try to enter to reclaim it."

    const val STALE_PLAN = "The build list has changed."
    const val NO_BUILD_PERMISSION = "You do not have permission from your clan to do that."
    const val OWNER_WINDOW = "The build orders will be executed in less than six hours, so only the owner can make this change."
    const val NOT_BOUGHT = "This building has not yet been bought."
    const val TOP_TIER = "This building has reached its top tier."
    const val CANNOT_UPGRADE = "This building cannot be upgraded."
    const val ALREADY_UPGRADING = "This building is already marked for upgrade."
    const val CANCEL_STOREHOUSE = "You must cancel the storehouse upgrade to be able to upgrade this."
    const val CANCEL_BATTLEFIELD = "You must cancel the battlefield upgrade to be able to upgrade this."
    const val CANCEL_PLOT = "You must cancel another skill plot upgrade to be able to upgrade this."
    const val UNMET_REQUIREMENTS = "This cannot be upgraded because: "
    const val NO_UPGRADE = "There is no upgrade to cancel."
    const val CANNOT_DOWNGRADE = "This building cannot be downgraded."
    const val NO_DOWNGRADE = "There is no downgrade to cancel."
    const val WALLS_REQUIREMENT = "Downgrading this building would violate the requirements for your citadel walls."
    const val QUEUE_FULL = "The build list is full."
    const val PLOT_UNAVAILABLE = "That plot isn't available at your citadel's tier."
    const val PLOT_TAKEN = "There is already a building on that plot."
    const val DUPLICATE_PLOT = "Your citadel already has a plot of that type."
    const val ABOVE_KEEP = "No building may be upgraded above the tier of your citadel."
    const val NOT_QUEUED = "That job is not in the build list."
    const val CANNOT_REORDER = "That job cannot be moved there."
    const val CANNOT_MOVE = "This building cannot be moved to another position."
    const val ALREADY_MOVING = "This building is already marked to be moved. You can view next week's map to see its new position."
    const val NO_MOVE = "There is no move order to cancel."
    const val MOVE_NOT_BOUGHT = "You have not yet bought this building."
    const val MOVE_TO_PLOT = "A building can only be moved to another skill plot."
    const val BAD_LAYOUT = "That isn't a citadel layout."

    const val OWNER_WINDOW_MINUTES = 360L
    private const val DORMANT_TICK_MINUTE = 0L
    const val PLOT_UPGRADES_PER_WEEK = 2

    private val REQUIREMENT_ORDER = listOf(
        CitadelBuildingType.KEEP, CitadelBuildingType.STOREHOUSE, CitadelBuildingType.BATTLEFIELD,
        CitadelBuildingType.WOODCUTTER, CitadelBuildingType.MINE, CitadelBuildingType.KILN, CitadelBuildingType.FURNACE,
        CitadelBuildingType.LOOM, CitadelBuildingType.BARBECUE, CitadelBuildingType.OBELISK,
    )

    private val REQUIREMENT_NAMES = listOf(
        "citadel", "warehouse", "battlefield", "Woodcutting plot", "Mining plot", "Firemaking plot", "Smithing plot",
        "Crafting plot", "Cooking plot", "Summoning plot",
    )

    private const val SECONDS_PER_MINUTE = 60L

    val KICKOUT_SECONDS: Int = (CitadelTick.KICKOUT_MINUTES * SECONDS_PER_MINUTE).toInt()

    private val MEMBER_CAPS_HUNDREDTHS = listOf(100_000L, 120_000L, 140_000L, 170_000L, 200_000L, 235_000L, 270_000L)

    val weeklyCapHundredths: Long = Utils.satMul(EnvVars.citadelWeeklyCap, CitadelResource.HUNDREDTHS_PER_UNIT)

    fun storehouseCapHundredths(storehouseTier: Int): Long = MEMBER_CAPS_HUNDREDTHS.getOrElse(storehouseTier - CitadelTables.MIN_TIER) { 0L }

    fun memberCapHundredths(storehouseTier: Int): Long {
        val storehouseCap = storehouseCapHundredths(storehouseTier)
        return if (storehouseCap == 0L) 0L else maxOf(storehouseCap, weeklyCapHundredths)
    }

    fun minionCapHundredths(storehouseTier: Int): Long = memberCapHundredths(storehouseTier) / MINION_SHARE

    fun onProbation(member: ClanMemberData): Boolean = member.firstWeek == true

    fun joinsOnProbation(clan: Clan): Boolean = clan.citadel.schedule.cycleId > 0L

    fun endProbation(clan: Clan, username: String): Boolean {
        val member = clan.members[username] ?: return false
        if (!onProbation(member) || CitadelTick.minuteOf(member.joinDate) >= clan.citadel.schedule.lastTickMinute) return false
        member.firstWeek = false
        return true
    }

    fun recordVisit(clan: Clan, username: String): Boolean {
        val member = clan.members[username] ?: return false
        if (onProbation(member)) return false
        val cycle = clan.citadel.cycle
        if (!cycle.visitors.add(username)) return false
        cycle.visitorCount = Utils.satAdd(cycle.visitorCount, 1)
        return true
    }

    fun recordEntry(clan: Clan, username: String): Boolean {
        val member = clan.members[username] ?: return false
        val cycleId = clan.citadel.schedule.cycleId
        val record = cycleFor(member, cycleId)
        if (record.lastEntryCycle == cycleId) return false
        record.lastEntryCycle = cycleId
        member.citadel = record
        return true
    }

    fun attemptReopen(clan: Clan, username: String, tables: CitadelTables): CitadelReopenAttempt {
        val schedule = clan.citadel.schedule
        if (!schedule.locked) return CitadelReopenAttempt.OPEN
        val member = clan.members[username] ?: return CitadelReopenAttempt.REFUSED
        if (onProbation(member) || !schedule.reopenAttempts.add(username)) return CitadelReopenAttempt.REFUSED
        if (schedule.reopenAttempts.size < MIN_MEMBERS) return CitadelReopenAttempt.COUNTED
        CitadelTick.reopen(clan.citadel, tables)
        return CitadelReopenAttempt.REOPENED
    }

    fun sizeRefusal(clan: Clan, rights: Rights, debug: Boolean): String? {
        if (debug || rights.ordinal >= CitadelGate.STAFF.ordinal) return null
        return if (clan.members.size < MIN_MEMBERS) TOO_FEW_MEMBERS else null
    }

    fun ritualRefusal(clan: Clan, actor: String, participants: List<String>, onActorWorld: (String) -> Boolean, hasMembership: (String) -> Boolean): String? {
        if (clan.citadel.founded) return ALREADY_FOUNDED
        if (actor !in participants || participants.toSet().size != participants.size || participants.size > MIN_MEMBERS) return BAD_RITUAL
        if (participants.any { !ClanRules.isMember(clan, it) }) return FOUNDER_NOT_IN_CLAN
        if (participants.any { !onActorWorld(it) }) return FOUNDERS_APART
        if (participants.any { !hasMembership(it) }) return FOUNDER_WITHOUT_MEMBERSHIP
        return null
    }

    fun foundersRefusal(participants: List<String>, rights: Rights, debug: Boolean): String? {
        if (debug || rights.ordinal >= CitadelGate.STAFF.ordinal) return null
        return if (participants.size < MIN_MEMBERS) TOO_FEW_FOUNDERS else null
    }

    fun found(clan: Clan, participants: List<String>, language: Int) {
        val current = clan.citadel
        clan.citadel = ClanCitadel().apply {
            founded = true
            this.language = language.takeIf { it in 0..ClanSettingLayout.of(Varbitclansetting.clan_stronghold_language).mask } ?: 0
            keep = foundingBuilding()
            storehouse = foundingBuilding()
            battlefield = foundingBuilding()
            plots[0] = CitadelPlot().also {
                it.type = CitadelBuildingType.WOODCUTTER.id
                it.tier = CitadelTables.MIN_TIER
            }
            signpostViewing = current.signpostViewing
            relationships = current.relationships.mapTo(ArrayList()) { relationship -> relationship.copy() }
            battlefieldLayouts = current.battlefieldLayouts.mapTo(ArrayList()) { layout -> layout.copy() }
            revision = current.revision
            planRevision = current.planRevision + 1
        }
        for (username in participants) clan.members[username]?.firstWeek = false
    }

    private fun foundingBuilding() = CitadelBuilding().also { it.tier = CitadelTables.MIN_TIER }

    fun currentCycle(clan: Clan, username: String): CitadelMemberCycle? =
        clan.members[username]?.citadel?.takeIf { it.cycleId == clan.citadel.schedule.cycleId }

    fun capped(clan: Clan, username: String, cycles: Long = 1L): Boolean {
        val capped = clan.members[username]?.citadel?.cappedCycle ?: return false
        return capped >= 0L && clan.citadel.schedule.cycleId - capped in 0L until cycles
    }

    private fun recordCap(clan: Clan, username: String) {
        val cycle = currentCycle(clan, username) ?: return
        if (memberCapHundredths(clan.citadel.storehouse.tier) > 0L && remainingCapHundredths(clan, username) == 0L) cycle.cappedCycle = cycle.cycleId
    }

    fun remainingCapHundredths(clan: Clan, username: String): Long {
        val gathered = currentCycle(clan, username)?.gatheredHundredths ?: 0L
        return (memberCapHundredths(clan.citadel.storehouse.tier) - gathered).coerceAtLeast(0L)
    }

    fun roomHundredths(clan: Clan, username: String, resource: CitadelResource, pendingHundredths: Long = 0L, pendingMinions: Long = 0L): Long {
        val remaining = (remainingCapHundredths(clan, username) - pendingHundredths).coerceAtLeast(0L)
        if (resource != CitadelResource.MINIONS) return remaining
        val minions = Utils.satAdd(currentCycle(clan, username)?.minionsHundredths ?: 0L, pendingMinions)
        return minOf(remaining, (minionCapHundredths(clan.citadel.storehouse.tier) - minions).coerceAtLeast(0L))
    }

    fun capMessage(clan: Clan, username: String, resource: CitadelResource, pendingHundredths: Long = 0L): String =
        if (resource == CitadelResource.MINIONS && remainingCapHundredths(clan, username) > pendingHundredths) MINION_CAP_REACHED else CAP_REACHED

    fun judgeWorld(botsAllowed: Boolean): ClanDecision = if (botsAllowed) ClanDecision.Denied(BOTS_WORLD) else ClanDecision.Allowed

    fun judgeContribution(clan: Clan?, actor: String, action: ClanAction.ContributeResources): ClanDecision {
        val admitted = admitContribution(clan, actor, action)
        if (admitted !is ClanDecision.Allowed || clan == null) return admitted
        return limits(clan, actor, action.resource, action.plotSlot)
    }

    fun contribute(clan: Clan?, actor: String, action: ClanAction.ContributeResources, ledger: CitadelBatchLedger): ClanDecision {
        val admitted = admitContribution(clan, actor, action)
        if (admitted !is ClanDecision.Allowed || clan == null) return admitted
        if (!ledger.record(clan.name, actor, action.cycleId, action.batchSeq)) return ClanDecision.Contributed(remainingCapHundredths(clan, actor))
        val limited = limits(clan, actor, action.resource, action.plotSlot)
        if (limited !is ClanDecision.Allowed) return limited
        val member = clan.members[actor] ?: return ClanDecision.Denied(ClanRules.NOT_IN_CLAN)
        val accepted = minOf(action.hundredths, roomHundredths(clan, actor, action.resource))
        credit(member, action.cycleId, action.resource, accepted, action.collections)
        recordCap(clan, actor)
        addToPool(clan, action.resource, accepted)
        settleLocks(clan.citadel)
        return ClanDecision.Contributed(remainingCapHundredths(clan, actor))
    }

    fun judgeConsumeAndProduce(clan: Clan?, actor: String, action: ClanAction.ConsumeAndProduce): ClanDecision {
        val admitted = admitProduction(clan, actor, action)
        if (admitted !is ClanDecision.Allowed || clan == null) return admitted
        val limited = limits(clan, actor, action.output, action.plotSlot)
        if (limited !is ClanDecision.Allowed) return limited
        return if (unitsHeld(clan, action.inputs) > 0L) ClanDecision.Allowed else ClanDecision.Denied(NO_INPUTS)
    }

    fun consumeAndProduce(clan: Clan?, actor: String, action: ClanAction.ConsumeAndProduce, ledger: CitadelBatchLedger): ClanDecision {
        val admitted = admitProduction(clan, actor, action)
        if (admitted !is ClanDecision.Allowed || clan == null) return admitted
        if (!ledger.record(clan.name, actor, action.cycleId, action.batchSeq)) return ClanDecision.Contributed(remainingCapHundredths(clan, actor))
        val limited = limits(clan, actor, action.output, action.plotSlot)
        if (limited !is ClanDecision.Allowed) return limited
        val member = clan.members[actor] ?: return ClanDecision.Denied(ClanRules.NOT_IN_CLAN)
        val room = minOf(action.units.toLong(), roomHundredths(clan, actor, action.output) / CitadelResource.HUNDREDTHS_PER_UNIT)
        if (room <= 0L) return ClanDecision.Denied(capMessage(clan, actor, action.output))
        val units = minOf(room, unitsHeld(clan, action.inputs))
        if (units <= 0L) return ClanDecision.Denied(NO_INPUTS)
        val cost = unitHundredths(units)
        for (input in action.inputs) addToPool(clan, input, -cost)
        credit(member, action.cycleId, action.output, cost, Utils.satInt(units))
        recordCap(clan, actor)
        addToPool(clan, action.output, cost)
        settleLocks(clan.citadel)
        return ClanDecision.Contributed(remainingCapHundredths(clan, actor))
    }

    fun judgeGoal(clan: Clan?, actor: String, actorCitadel: String?, resource: CitadelResource, amount: Int): ClanDecision {
        if (amount < 0) return ClanDecision.Denied(BAD_GOAL)
        return mayTarget(clan, actor, actorCitadel, resource)
    }

    fun judgePrimaryTarget(clan: Clan?, actor: String, actorCitadel: String?, resource: CitadelResource): ClanDecision {
        val allowed = mayTarget(clan, actor, actorCitadel, resource)
        if (allowed !is ClanDecision.Allowed || clan == null) return allowed
        return if (goalOf(clan.citadel, resource) > 0) ClanDecision.Allowed else ClanDecision.Denied(NO_GOAL)
    }

    fun judgePlotLock(clan: Clan?, actor: String, lock: CitadelPlotLock): ClanDecision {
        if (clan == null || !ClanRules.isMember(clan, actor)) return ClanDecision.Denied(ClanRules.NOT_IN_CLAN)
        if (!clan.citadel.founded) return ClanDecision.Denied(ClanRules.NO_CITADEL)
        if (!CitadelPermission.LOCK_SKILL_PLOTS.granted(clan, ClanRules.rankOf(clan, actor))) return ClanDecision.Denied(NO_LOCK_PERMISSION)
        if (!lock.settable) return ClanDecision.Denied(BAD_LOCK)
        return if (lock == CitadelPlotLock.ARMED && allTargetsMet(clan.citadel)) ClanDecision.Denied(TARGETS_MET) else ClanDecision.Allowed
    }

    fun setGoal(citadel: ClanCitadel, resource: CitadelResource, amount: Int) {
        while (citadel.goals.size < ClanCitadel.RESOURCES) citadel.goals += 0
        citadel.goals[resource.index] = amount
        if (amount == 0 && citadel.primaryTarget == resource.id) citadel.primaryTarget = NO_PRIMARY_TARGET
        settleLocks(citadel)
    }

    fun setPlotLock(citadel: ClanCitadel, resource: CitadelResource, lock: CitadelPlotLock) {
        CitadelPlotLock.set(citadel, resource, lock)
        settleLocks(citadel)
    }

    fun goalOf(citadel: ClanCitadel, resource: CitadelResource): Int = citadel.goals.getOrElse(resource.index) { 0 }

    fun goalMet(citadel: ClanCitadel, resource: CitadelResource): Boolean {
        val goal = goalOf(citadel, resource)
        return goal > 0 && citadel.resources.getOrElse(resource.index) { 0L } / CitadelResource.HUNDREDTHS_PER_UNIT >= goal
    }

    fun allTargetsMet(citadel: ClanCitadel): Boolean {
        val targets = CitadelResource.entries.filter { goalOf(citadel, it) > 0 }
        return targets.isNotEmpty() && targets.all { goalMet(citadel, it) }
    }

    fun settleLocks(citadel: ClanCitadel) {
        for (resource in CitadelResource.entries) {
            val lock = CitadelPlotLock.of(citadel, resource)
            when {
                lock == CitadelPlotLock.ARMED && goalMet(citadel, resource) -> CitadelPlotLock.set(citadel, resource, CitadelPlotLock.REACHED)
                lock == CitadelPlotLock.REACHED && goalOf(citadel, resource) <= 0 -> CitadelPlotLock.set(citadel, resource, CitadelPlotLock.NONE)
            }
        }
        if (!allTargetsMet(citadel)) return
        for (resource in CitadelResource.entries) {
            val lock = CitadelPlotLock.of(citadel, resource)
            if (lock == CitadelPlotLock.ARMED || lock == CitadelPlotLock.REACHED) CitadelPlotLock.set(citadel, resource, CitadelPlotLock.NONE)
        }
    }

    private fun mayTarget(clan: Clan?, actor: String, actorCitadel: String?, resource: CitadelResource): ClanDecision {
        if (clan == null || !ClanRules.isMember(clan, actor)) return ClanDecision.Denied(ClanRules.NOT_IN_CLAN)
        if (!clan.citadel.founded) return ClanDecision.Denied(ClanRules.NO_CITADEL)
        if (!CitadelPermission.SET_GATHERING_GOAL.granted(clan, ClanRules.rankOf(clan, actor))) return ClanDecision.Denied(NO_GOAL_PERMISSION)
        if (clan.citadel.keep.tier < resource.goalTier) return ClanDecision.Denied(goalTierMessage(resource))
        if (actorCitadel != clan.name) return ClanDecision.Denied(OUTSIDE_CITADEL_GOAL)
        return ClanDecision.Allowed
    }

    fun checkResourcesRefusal(clan: Clan, viewer: String, target: String): String? {
        if (!ClanRules.isMember(clan, viewer)) return ClanRules.NOT_IN_CLAN
        if (!ClanRules.isMember(clan, target)) return NOT_A_CLANMATE
        if (!clan.citadel.founded) return ClanRules.NO_CITADEL
        if (target != viewer && !CitadelPermission.CHECK_RESOURCES.granted(clan, ClanRules.rankOf(clan, viewer))) return NO_CHECK_PERMISSION
        return null
    }

    fun goalTierMessage(resource: CitadelResource): String = "This resource will become available at citadel tier ${resource.goalTier}."

    internal fun unitHundredths(units: Long): Long = Utils.satMul(units, CitadelResource.HUNDREDTHS_PER_UNIT)

    internal fun unitsHeld(clan: Clan, inputs: List<CitadelResource>): Long =
        inputs.minOfOrNull { clan.citadel.resources[it.index] / CitadelResource.HUNDREDTHS_PER_UNIT } ?: 0L

    private fun credit(member: ClanMemberData, cycleId: Long, resource: CitadelResource, accepted: Long, collections: Int) {
        val cycle = cycleFor(member, cycleId)
        val index = resource.index
        cycle.gatheredHundredths = Utils.satAdd(cycle.gatheredHundredths, accepted)
        if (resource == CitadelResource.MINIONS) cycle.minionsHundredths = Utils.satAdd(cycle.minionsHundredths, accepted)
        cycle.byResource[index] = Utils.satAdd(cycle.byResource[index], accepted)
        cycle.collections = Utils.satAdd(cycle.collections, collections)
        member.citadel = cycle
    }

    fun zoneRefusal(clan: Clan, username: String, rights: Rights, zone: CitadelZone): String? {
        if (rights.ordinal >= CitadelGate.STAFF.ordinal) return null
        if (username in clan.bannedUsers) return BANNED
        if (!ClanRules.isMember(clan, username)) {
            val allowed = CitadelZone.forGuestAccess(clan.guestCitadelAccess) ?: return NO_GUESTS
            return when {
                allowed.covers(zone) -> null
                zone == CitadelZone.KEEP -> GUESTS_NOT_IN_KEEP
                else -> GUESTS_NOT_IN_CITADEL
            }
        }
        val member = clan.members[username]
        val rank = ClanRules.rankOf(clan, username)
        if (member?.banFromIsland == true) return BANNED
        if (zone == CitadelZone.ISLAND) return null
        if (member?.banFromCitadel == true) return BANNED
        if (!CitadelPermission.ENTER_CITADEL.granted(clan, rank)) return RANK_NOT_IN_CITADEL
        if (zone == CitadelZone.CITADEL) return null
        if (member?.banFromKeep == true) return BANNED
        if (!CitadelPermission.ENTER_KEEP.granted(clan, rank)) return RANK_NOT_IN_KEEP
        return null
    }

    fun accessibleZone(clan: Clan, username: String, rights: Rights = Rights.PLAYER): CitadelZone? =
        CitadelZone.entries.lastOrNull { zoneRefusal(clan, username, rights, it) == null }

    fun staffAdjustResources(actorRights: Rights, clan: Clan?): ClanDecision {
        if (actorRights.ordinal < CitadelGate.STAFF.ordinal) return ClanDecision.Denied(ClanRules.NO_PERMISSION)
        if (clan == null) return ClanDecision.Denied(ClanRules.CLAN_NOT_FOUND)
        if (!clan.citadel.founded) return ClanDecision.Denied(ClanRules.CLAN_HAS_NO_CITADEL)
        return ClanDecision.Allowed
    }

    fun addToPool(clan: Clan, resource: CitadelResource, hundredths: Long) {
        val resources = clan.citadel.resources
        resources[resource.index] = Utils.satAdd(resources[resource.index], hundredths).coerceAtLeast(0L)
    }

    private fun admit(clan: Clan?, actor: String, cycleId: Long, hundredths: Long, collections: Int): ClanDecision {
        if (clan == null || !ClanRules.isMember(clan, actor)) return ClanDecision.Denied(ClanRules.NOT_IN_CLAN)
        val member = clan.members[actor] ?: return ClanDecision.Denied(ClanRules.NOT_IN_CLAN)
        if (!clan.citadel.founded) return ClanDecision.Denied(ClanRules.NO_CITADEL)
        if (cycleId != clan.citadel.schedule.cycleId) return ClanDecision.Dropped
        if (onProbation(member)) return ClanDecision.Denied(PROBATION)
        if (hundredths <= 0L || collections < 0) return ClanDecision.Denied(BAD_AMOUNT)
        return ClanDecision.Allowed
    }

    private fun admitContribution(clan: Clan?, actor: String, action: ClanAction.ContributeResources): ClanDecision {
        val admitted = admit(clan, actor, action.cycleId, action.hundredths, action.collections)
        if (admitted !is ClanDecision.Allowed) return admitted
        return if (action.resource.recipe.isEmpty()) ClanDecision.Allowed else ClanDecision.Denied(BAD_RECIPE)
    }

    private fun admitProduction(clan: Clan?, actor: String, action: ClanAction.ConsumeAndProduce): ClanDecision {
        val admitted = admit(clan, actor, action.cycleId, action.units.toLong(), action.units)
        if (admitted !is ClanDecision.Allowed) return admitted
        val recipe = action.output.recipe
        return if (recipe.isNotEmpty() && action.inputs.sorted() == recipe.sorted()) ClanDecision.Allowed else ClanDecision.Denied(BAD_RECIPE)
    }

    private fun limits(clan: Clan, actor: String, resource: CitadelResource, plotSlot: Int): ClanDecision {
        val plot = clan.citadel.plots.getOrNull(plotSlot - 1)
        if (plot == null || plot.tier < resource.minPlotTier || plot.type != resource.producer.id) return ClanDecision.Denied(NO_PLOT)
        if (CitadelPlotLock.of(clan.citadel, resource).locked) return ClanDecision.Denied(PLOT_LOCKED)
        if (roomHundredths(clan, actor, resource) <= 0L) return ClanDecision.Denied(capMessage(clan, actor, resource))
        return ClanDecision.Allowed
    }

    fun inOwnerWindow(citadel: ClanCitadel, rank: ClanRank, nowMinute: Long): Boolean =
        rank.iconId < ClanRank.OWNER.iconId && (citadel.schedule.nextTickMinute ?: DORMANT_TICK_MINUTE) - nowMinute < OWNER_WINDOW_MINUTES

    fun orderRefusal(clan: Clan?, actor: String, permission: CitadelPermission, expectedPlanRevision: Long, nowMinute: Long): String? =
        orderRefusal(clan, actor, expectedPlanRevision, nowMinute) { owner, rank -> permission.granted(owner, rank) }

    private fun orderRefusal(clan: Clan?, actor: String, expectedPlanRevision: Long, nowMinute: Long, granted: (Clan, ClanRank) -> Boolean): String? {
        if (clan == null || !ClanRules.isMember(clan, actor)) return ClanRules.NOT_IN_CLAN
        if (!clan.citadel.founded) return ClanRules.NO_CITADEL
        val rank = ClanRules.rankOf(clan, actor)
        if (!granted(clan, rank)) return NO_BUILD_PERMISSION
        if (inOwnerWindow(clan.citadel, rank, nowMinute)) return OWNER_WINDOW
        return if (expectedPlanRevision != clan.citadel.planRevision) STALE_PLAN else null
    }

    fun judgeUpgrade(clan: Clan?, actor: String, action: ClanAction.QueueBuildingUpgrade, nowMinute: Long, tables: CitadelTables): ClanDecision {
        val refusal = orderRefusal(clan, actor, CitadelPermission.UPGRADE_CITADEL, action.expectedPlanRevision, nowMinute)
        if (refusal != null || clan == null) return ClanDecision.Denied(refusal ?: ClanRules.NOT_IN_CLAN)
        return decide(upgradeRefusal(clan.citadel, action.slot, action.type, tables))
    }

    fun queueUpgrade(clan: Clan?, actor: String, action: ClanAction.QueueBuildingUpgrade, nowMinute: Long, tables: CitadelTables, upkeep: Boolean): ClanDecision {
        val decision = judgeUpgrade(clan, actor, action, nowMinute, tables)
        if (!decision.allowed || clan == null) return decision
        val citadel = clan.citadel
        val job = CitadelQueue.upgradeJob(tables, action.slot) ?: return ClanDecision.Denied(CANNOT_UPGRADE)
        action.type?.let { type -> CitadelSlot.plot(citadel, action.slot)?.type = type.id }
        CitadelQueue.insert(citadel, job, tables)
        ordered(citadel, tables, upkeep)
        return decision
    }

    fun judgeBuy(clan: Clan?, actor: String, type: CitadelBuildingType, expectedPlanRevision: Long, nowMinute: Long, tables: CitadelTables): ClanDecision {
        val refusal = orderRefusal(clan, actor, CitadelPermission.UPGRADE_CITADEL, expectedPlanRevision, nowMinute)
        if (refusal != null || clan == null) return ClanDecision.Denied(refusal ?: ClanRules.NOT_IN_CLAN)
        return decide(buyRefusal(clan.citadel, type, tables))
    }

    fun upgradeRefusal(citadel: ClanCitadel, slot: Int, type: CitadelBuildingType?, tables: CitadelTables): String? {
        val upgrade = CitadelQueue.upgradeJob(tables, slot) ?: return CANNOT_UPGRADE
        val tier = CitadelSlot.tier(citadel, slot)
        val placement = if (type != null) placementRefusal(citadel, slot, type, tables) else if (tier <= 0) (if (upgrade in citadel.buildQueue) ALREADY_UPGRADING else NOT_BOUGHT) else null
        if (placement != null) return placement
        val building = type ?: CitadelSlot.type(citadel, slot) ?: return NOT_BOUGHT
        if (tier >= CitadelTables.MAX_TIER) return TOP_TIER
        val queue = citadel.buildQueue
        if (upgrade in queue) return ALREADY_UPGRADING
        if (CitadelSlot.down(citadel, slot) > 0 || CitadelQueue.downgradeJob(tables, slot) in queue) return CANNOT_UPGRADE
        weeklyLimitRefusal(citadel, upgrade, tables)?.let { return it }
        requirementRefusal(citadel, building, tier + 1, tables)?.let { return it }
        if (building != CitadelBuildingType.KEEP && tier + 1 > citadel.keep.tier) return ABOVE_KEEP
        return if (queue.size >= ClanCitadel.MAX_BUILD_JOBS) QUEUE_FULL else null
    }

    private fun buyRefusal(citadel: ClanCitadel, type: CitadelBuildingType, tables: CitadelTables): String? {
        if (!type.plot) return CANNOT_UPGRADE
        if (citadel.keep.tier < type.shownFromTier) return typeLockedMessage(type)
        if (CitadelSlot.slotOf(citadel, type) != null) return DUPLICATE_PLOT
        if (plotUpgrades(citadel, tables) >= PLOT_UPGRADES_PER_WEEK) return CANCEL_PLOT
        return requirementRefusal(citadel, type, CitadelTables.MIN_TIER, tables)
    }

    private fun placementRefusal(citadel: ClanCitadel, slot: Int, type: CitadelBuildingType, tables: CitadelTables): String? {
        val plot = CitadelSlot.plot(citadel, slot) ?: return PLOT_UNAVAILABLE
        if (citadel.keep.tier !in CitadelTables.MIN_TIER..CitadelTables.MAX_TIER || CitadelSlot.plotNumber(slot) > CitadelTables.plotSlots(citadel.keep.tier)) return PLOT_UNAVAILABLE
        if (plot.type != 0 || plot.tier != 0) return PLOT_TAKEN
        return buyRefusal(citadel, type, tables)
    }

    fun typeLockedMessage(type: CitadelBuildingType): String = "This building becomes available at citadel tier ${type.shownFromTier}."

    private fun plotUpgrades(citadel: ClanCitadel, tables: CitadelTables): Int =
        CitadelQueue.count(citadel, tables) { it.kind == CitadelJobKind.UPGRADE && it.jobClass == CitadelJobClass.SKILL_PLOT }

    private fun weeklyLimitRefusal(citadel: ClanCitadel, upgrade: Int, tables: CitadelTables): String? {
        val job = tables.job(upgrade) ?: return CANNOT_UPGRADE
        return when (job.jobClass) {
            CitadelJobClass.STOREHOUSE -> if (queuedUpgrade(citadel, tables, CitadelSlot.BATTLEFIELD)) CANCEL_BATTLEFIELD else null
            CitadelJobClass.BATTLEFIELD -> if (queuedUpgrade(citadel, tables, CitadelSlot.STOREHOUSE)) CANCEL_STOREHOUSE else null
            CitadelJobClass.SKILL_PLOT -> if (plotUpgrades(citadel, tables) >= PLOT_UPGRADES_PER_WEEK) CANCEL_PLOT else null
            else -> null
        }
    }

    private fun queuedUpgrade(citadel: ClanCitadel, tables: CitadelTables, slot: Int): Boolean =
        CitadelQueue.upgradeJob(tables, slot)?.let { it in citadel.buildQueue } == true

    fun builtTiers(citadel: ClanCitadel): List<Int> = REQUIREMENT_ORDER.map { type ->
        if (type.plot) citadel.plots.filter { it.type == type.id }.maxOfOrNull { it.tier } ?: 0
        else CitadelSlot.slotOf(citadel, type)?.let { CitadelSlot.tier(citadel, it) } ?: 0
    }

    fun requirementRefusal(citadel: ClanCitadel, type: CitadelBuildingType, tier: Int, tables: CitadelTables): String? {
        val required = tables.requirements(type, tier)
        val built = builtTiers(citadel)
        val reasons = REQUIREMENT_NAMES.indices.mapNotNull { column ->
            val short = required.getOrElse(column) { 0 } - built[column]
            when {
                short == 1 -> "Your ${REQUIREMENT_NAMES[column]} is one tier too low."
                short > 1 -> "Your ${REQUIREMENT_NAMES[column]} is $short tiers too low."
                else -> null
            }
        }
        return if (reasons.isEmpty()) null else UNMET_REQUIREMENTS + reasons.joinToString(" ")
    }

    fun judgeCancelUpgrade(clan: Clan?, actor: String, action: ClanAction.CancelBuildingUpgrade, nowMinute: Long, tables: CitadelTables): ClanDecision {
        val refusal = orderRefusal(clan, actor, CitadelPermission.UPGRADE_CITADEL, action.expectedPlanRevision, nowMinute)
        if (refusal != null || clan == null) return ClanDecision.Denied(refusal ?: ClanRules.NOT_IN_CLAN)
        val job = tables.job(action.jobId)
        val structure = job != null && job.kind == CitadelJobKind.UPGRADE && !job.customisation && job.slot != null
        return decide(if (structure && action.jobId in clan.citadel.buildQueue) null else NO_UPGRADE)
    }

    fun cancelUpgrade(clan: Clan?, actor: String, action: ClanAction.CancelBuildingUpgrade, nowMinute: Long, tables: CitadelTables, upkeep: Boolean): ClanDecision {
        val decision = judgeCancelUpgrade(clan, actor, action, nowMinute, tables)
        if (!decision.allowed || clan == null) return decision
        val citadel = clan.citadel
        val slot = tables.job(action.jobId)?.slot ?: return ClanDecision.Denied(NO_UPGRADE)
        CitadelQueue.remove(citadel, action.jobId)
        CitadelSlot.plot(citadel, slot)?.takeIf { it.tier == 0 }?.type = 0
        if (action.forfeitPartPay) CitadelSlot.partPay(citadel, slot)?.fill(0)
        ordered(citadel, tables, upkeep)
        return decision
    }

    fun judgeDowngrade(clan: Clan?, actor: String, action: ClanAction.SetBuildingDowngrade, nowMinute: Long, tables: CitadelTables): ClanDecision {
        val refusal = orderRefusal(clan, actor, CitadelPermission.DOWNGRADE_CITADEL, action.expectedPlanRevision, nowMinute)
        if (refusal != null || clan == null) return ClanDecision.Denied(refusal ?: ClanRules.NOT_IN_CLAN)
        return decide(downgradeRefusal(clan.citadel, action.slot, action.down, tables))
    }

    fun downgradeRefusal(citadel: ClanCitadel, slot: Int, down: Int, tables: CitadelTables): String? {
        if (CitadelQueue.downgradeJob(tables, slot) == null || down < 0) return CANNOT_DOWNGRADE
        val current = CitadelSlot.down(citadel, slot)
        if (down == 0) return if (current > 0) null else NO_DOWNGRADE
        if (CitadelSlot.tier(citadel, slot) <= 0) return CANNOT_DOWNGRADE
        if (CitadelQueue.upgradeJob(tables, slot)?.let { it in citadel.buildQueue } == true) return CANNOT_DOWNGRADE
        val target = clampedDown(citadel, slot, down)
        if (target == current) return CANNOT_DOWNGRADE
        if (target < current) return null
        val type = CitadelSlot.type(citadel, slot) ?: return CANNOT_DOWNGRADE
        return wallsRefusal(citadel, type, CitadelSlot.tier(citadel, slot) - target, tables)
    }

    fun clampedDown(citadel: ClanCitadel, slot: Int, down: Int): Int = down.coerceIn(0, CitadelSlot.maximumDown(citadel, slot))

    private fun wallsRefusal(citadel: ClanCitadel, type: CitadelBuildingType, tier: Int, tables: CitadelTables): String? {
        if (!type.plot) return null
        val walls = tables.requirements(CitadelBuildingType.KEEP, citadel.keep.tier)
        return if (tier < walls.getOrElse(REQUIREMENT_ORDER.indexOf(type)) { 0 }) WALLS_REQUIREMENT else null
    }

    fun setDowngrade(clan: Clan?, actor: String, action: ClanAction.SetBuildingDowngrade, nowMinute: Long, tables: CitadelTables, upkeep: Boolean): ClanDecision {
        val decision = judgeDowngrade(clan, actor, action, nowMinute, tables)
        if (!decision.allowed || clan == null) return decision
        val citadel = clan.citadel
        val job = CitadelQueue.downgradeJob(tables, action.slot) ?: return ClanDecision.Denied(CANNOT_DOWNGRADE)
        val target = clampedDown(citadel, action.slot, action.down)
        CitadelSlot.setDown(citadel, action.slot, target)
        if (target > 0) CitadelQueue.insert(citadel, job, tables) else CitadelQueue.remove(citadel, job)
        ordered(citadel, tables, upkeep)
        return decision
    }

    fun judgeReorder(clan: Clan?, actor: String, action: ClanAction.ReorderBuildJob, nowMinute: Long, tables: CitadelTables, upkeep: Boolean): ClanDecision {
        val refusal = when (CitadelQueue.groupOf(tables, action.jobId)) {
            CitadelQueue.Group.DOWNGRADES -> orderRefusal(clan, actor, CitadelPermission.DOWNGRADE_CITADEL, action.expectedPlanRevision, nowMinute)
            CitadelQueue.Group.STRUCTURES, CitadelQueue.Group.CUSTOMISATIONS -> orderRefusal(clan, actor, CitadelPermission.UPGRADE_CITADEL, action.expectedPlanRevision, nowMinute)
            CitadelQueue.Group.UPKEEP -> if (upkeep) orderRefusal(clan, actor, action.expectedPlanRevision, nowMinute) { _, rank -> rank.iconId >= ClanRank.DEPUTY_OWNER.iconId } else CANNOT_REORDER
            null -> NOT_QUEUED
        }
        if (refusal != null || clan == null) return ClanDecision.Denied(refusal ?: ClanRules.NOT_IN_CLAN)
        val queue = clan.citadel.buildQueue
        if (action.jobId !in queue) return ClanDecision.Denied(NOT_QUEUED)
        if (queue.indexOf(action.jobId) == action.toIndex) return ClanDecision.Allowed
        return decide(if (CitadelQueue.moved(queue, action.jobId, action.toIndex, tables) != null) null else CANNOT_REORDER)
    }

    fun reorder(clan: Clan?, actor: String, action: ClanAction.ReorderBuildJob, nowMinute: Long, tables: CitadelTables, upkeep: Boolean): ClanDecision {
        val decision = judgeReorder(clan, actor, action, nowMinute, tables, upkeep)
        if (!decision.allowed || clan == null) return decision
        val citadel = clan.citadel
        if (citadel.buildQueue.indexOf(action.jobId) == action.toIndex) return decision
        if (!CitadelQueue.move(citadel, action.jobId, action.toIndex, tables)) return ClanDecision.Denied(CANNOT_REORDER)
        ordered(citadel, tables, upkeep)
        return decision
    }

    private fun moveOrderRefusal(clan: Clan?, actor: String, expectedPlanRevision: Long, nowMinute: Long): String? =
        orderRefusal(clan, actor, expectedPlanRevision, nowMinute) { owner, rank ->
            CitadelPermission.UPGRADE_CITADEL.granted(owner, rank) || CitadelPermission.DOWNGRADE_CITADEL.granted(owner, rank)
        }

    fun judgeMoveSource(clan: Clan?, actor: String, slot: Int, expectedPlanRevision: Long, nowMinute: Long): ClanDecision {
        val refusal = moveOrderRefusal(clan, actor, expectedPlanRevision, nowMinute)
        if (refusal != null || clan == null) return ClanDecision.Denied(refusal ?: ClanRules.NOT_IN_CLAN)
        return decide(moveSourceRefusal(clan.citadel, slot))
    }

    fun judgeMove(clan: Clan?, actor: String, action: ClanAction.MoveBuilding, nowMinute: Long): ClanDecision {
        val source = judgeMoveSource(clan, actor, action.slot, action.expectedPlanRevision, nowMinute)
        if (!source.allowed || clan == null) return source
        return decide(destinationRefusal(clan.citadel, action.slot, action.destination))
    }

    fun moveSourceRefusal(citadel: ClanCitadel, slot: Int): String? {
        val plot = CitadelSlot.plot(citadel, slot) ?: return CANNOT_MOVE
        if (plot.type == 0) return MOVE_NOT_BOUGHT
        return if (CitadelSlot.moving(citadel, slot)) ALREADY_MOVING else null
    }

    private fun destinationRefusal(citadel: ClanCitadel, slot: Int, destination: Int): String? {
        if (!CitadelSlot.isPlot(destination) || destination == slot) return MOVE_TO_PLOT
        return if (CitadelSlot.reachable(citadel, destination)) null else PLOT_UNAVAILABLE
    }

    fun move(clan: Clan?, actor: String, action: ClanAction.MoveBuilding, nowMinute: Long): ClanDecision {
        val decision = judgeMove(clan, actor, action, nowMinute)
        if (!decision.allowed || clan == null) return decision
        val plot = CitadelSlot.plot(clan.citadel, action.slot) ?: return ClanDecision.Denied(CANNOT_MOVE)
        plot.destination = action.destination
        clan.citadel.planRevision++
        return decision
    }

    fun judgeCancelMove(clan: Clan?, actor: String, action: ClanAction.CancelBuildingMove, nowMinute: Long): ClanDecision {
        val refusal = moveOrderRefusal(clan, actor, action.expectedPlanRevision, nowMinute)
        if (refusal != null || clan == null) return ClanDecision.Denied(refusal ?: ClanRules.NOT_IN_CLAN)
        return decide(when {
            !CitadelSlot.isPlot(action.slot) -> CANNOT_MOVE
            !CitadelSlot.moving(clan.citadel, action.slot) -> NO_MOVE
            else -> null
        })
    }

    fun cancelMove(clan: Clan?, actor: String, action: ClanAction.CancelBuildingMove, nowMinute: Long): ClanDecision {
        val decision = judgeCancelMove(clan, actor, action, nowMinute)
        if (!decision.allowed || clan == null) return decision
        CitadelSlot.stay(clan.citadel, action.slot)
        clan.citadel.planRevision++
        return decision
    }

    fun judgeNextLayout(clan: Clan?, actor: String, action: ClanAction.SetNextLayout, nowMinute: Long): ClanDecision {
        val refusal = orderRefusal(clan, actor, CitadelPermission.UPGRADE_CITADEL, action.expectedPlanRevision, nowMinute)
        if (refusal != null || clan == null) return ClanDecision.Denied(refusal ?: ClanRules.NOT_IN_CLAN)
        return decide(if (action.layout in 0 until CitadelTables.LAYOUTS) null else BAD_LAYOUT)
    }

    fun setNextLayout(clan: Clan?, actor: String, action: ClanAction.SetNextLayout, nowMinute: Long): ClanDecision {
        val decision = judgeNextLayout(clan, actor, action, nowMinute)
        if (!decision.allowed || clan == null) return decision
        val citadel = clan.citadel
        if (citadel.nextLayout == action.layout && citadel.nextDaytime == action.daytime) return decision
        citadel.nextLayout = action.layout
        citadel.nextDaytime = action.daytime
        citadel.planRevision++
        return decision
    }

    fun downgradeLoses(citadel: ClanCitadel, slot: Int, down: Int): Boolean {
        val target = clampedDown(citadel, slot, down)
        if (target <= CitadelSlot.down(citadel, slot)) return false
        val tier = CitadelSlot.tier(citadel, slot) - target
        if (tier <= 0 || CitadelSlot.partPay(citadel, slot)?.any { it > 0 } == true) return true
        if (slot != CitadelSlot.KEEP) return false
        val kept = CitadelTables.plotSlots(tier.coerceIn(CitadelTables.MIN_TIER, CitadelTables.MAX_TIER))
        return citadel.customisations.isNotEmpty() || citadel.plots.drop(kept).any { it.type != 0 }
    }

    internal fun ordered(citadel: ClanCitadel, tables: CitadelTables, upkeep: Boolean) {
        CitadelQueue.maintainUpkeep(citadel, tables, upkeep)
        citadel.planRevision++
    }

    private fun decide(refusal: String?): ClanDecision = refusal?.let { ClanDecision.Denied(it) } ?: ClanDecision.Allowed

    internal fun cycleFor(member: ClanMemberData, cycleId: Long): CitadelMemberCycle {
        val existing = member.citadel
        if (existing != null && existing.cycleId == cycleId) return existing
        return CitadelMemberCycle().also {
            it.cycleId = cycleId
            if (existing == null) return@also
            it.lastEntryCycle = existing.lastEntryCycle
            it.ringClaimedCycle = existing.ringClaimedCycle
            it.lampClaimedCycle = existing.lampClaimedCycle
            it.ringPendingCycle = existing.ringPendingCycle
            it.lampPendingCycle = existing.lampPendingCycle
            it.lampPendingSkill = existing.lampPendingSkill
            it.cappedCycle = existing.cappedCycle
        }
    }
}

class CitadelBatchLedger {
    private class Batches(val cycleId: Long) {
        val seqs = HashSet<Long>()
    }

    private val seen = HashMap<Pair<String, String>, Batches>()

    fun record(clanName: String, username: String, cycleId: Long, batchSeq: Long): Boolean {
        val key = clanName to username
        val batches = seen[key]?.takeIf { it.cycleId == cycleId } ?: Batches(cycleId).also { seen[key] = it }
        return batches.seqs.add(batchSeq)
    }

    fun forget(clanName: String) {
        seen.keys.removeIf { it.first == clanName }
    }
}
