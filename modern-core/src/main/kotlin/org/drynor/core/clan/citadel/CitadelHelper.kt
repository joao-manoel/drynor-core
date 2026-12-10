package org.drynor.core.clan.citadel

import kotlinx.serialization.Serializable
import org.drynor.core.clan.ClanAction
import org.drynor.core.clan.ClanDecision
import org.drynor.core.clan.ClanRules
import org.drynor.core.model.CitadelBuilding
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanCitadel
import org.drynor.core.model.Rights

@Serializable
enum class CitadelHelperField {
    BUILDING_TIER,
    BUILDING_WEEKS,
    PLOT_TYPE,
    PLOT_TIER,
    PLOT_WEEKS,
    LAYOUT,
    DAYTIME,
    RESOURCE,
    NEXT_TICK_MINUTE,
}

enum class CitadelFacility {
    KEEP,
    STOREHOUSE,
    BATTLEFIELD,
    ;

    fun of(citadel: ClanCitadel): CitadelBuilding = when (this) {
        KEEP -> citadel.keep
        STOREHOUSE -> citadel.storehouse
        BATTLEFIELD -> citadel.battlefield
    }

    val minTier: Int get() = if (this == KEEP) CitadelTables.MIN_TIER else 0

    companion object {
        fun forIndex(index: Int): CitadelFacility? = entries.getOrNull(index)
    }
}

object CitadelHelper {
    const val MAX_WEEKS = 2
    const val NOTHING_TO_REVERT = "The tier helper has made no changes to revert for that clan."
    const val DILAPIDATION_OFF = "Dilapidation is off, so weeks without upkeep stay at 0."
    const val BAD_INDEX = "The tier helper has no such row."
    const val BAD_VALUE = "That value is outside what the citadel can hold."
    const val BAD_TICK = "The next build tick must be in the future."

    fun weeks(dilapidated: Boolean, debt: Boolean): Int = if (debt) MAX_WEEKS else if (dilapidated) 1 else 0

    fun admit(actorRights: Rights, clan: Clan?): ClanDecision {
        if (actorRights.ordinal < CitadelGate.STAFF.ordinal) return ClanDecision.Denied(ClanRules.NO_PERMISSION)
        if (clan == null) return ClanDecision.Denied(ClanRules.CLAN_NOT_FOUND)
        if (!clan.citadel.founded) return ClanDecision.Denied(ClanRules.CLAN_HAS_NO_CITADEL)
        return ClanDecision.Allowed
    }

    fun judgeEdit(actorRights: Rights, clan: Clan?, action: ClanAction.StaffEditCitadel, nowMinute: Long, dilapidation: Boolean): ClanDecision {
        val admitted = admit(actorRights, clan)
        if (admitted !is ClanDecision.Allowed || clan == null) return admitted
        domain(action, nowMinute, dilapidation)?.let { return ClanDecision.Denied(it) }
        val existing = violations(clan.citadel).toSet()
        violations(edited(clan.citadel, action)).firstOrNull { it !in existing }?.let { return ClanDecision.Denied(it) }
        return ClanDecision.Allowed
    }

    fun judgeRevert(actorRights: Rights, clan: Clan?): ClanDecision {
        val admitted = admit(actorRights, clan)
        if (admitted !is ClanDecision.Allowed || clan == null) return admitted
        if (clan.citadel.helperBackup == null) return ClanDecision.Denied(NOTHING_TO_REVERT)
        return ClanDecision.Allowed
    }

    fun edited(citadel: ClanCitadel, action: ClanAction.StaffEditCitadel): ClanCitadel = citadel.copy().also {
        it.helperBackup = citadel.helperBackup?.copy() ?: citadel.copy()
        it.planRevision = citadel.planRevision + 1
        val value = action.value
        when (action.field) {
            CitadelHelperField.BUILDING_TIER -> CitadelFacility.forIndex(action.index)?.of(it)?.tier = value.toInt()
            CitadelHelperField.BUILDING_WEEKS -> CitadelFacility.forIndex(action.index)?.of(it)?.let { building ->
                building.dilapidated = value >= 1
                building.debt = value >= MAX_WEEKS
            }
            CitadelHelperField.PLOT_TYPE -> it.plots.getOrNull(action.index)?.type = value.toInt()
            CitadelHelperField.PLOT_TIER -> it.plots.getOrNull(action.index)?.tier = value.toInt()
            CitadelHelperField.PLOT_WEEKS -> it.plots.getOrNull(action.index)?.let { plot ->
                plot.dilapidated = value >= 1
                plot.debt = value >= MAX_WEEKS
            }
            CitadelHelperField.LAYOUT -> {
                it.layout = value.toInt()
                it.nextLayout = value.toInt()
            }
            CitadelHelperField.DAYTIME -> {
                it.daytime = value == 1L
                it.nextDaytime = value == 1L
            }
            CitadelHelperField.RESOURCE -> if (action.index in it.resources.indices) it.resources[action.index] = value
            CitadelHelperField.NEXT_TICK_MINUTE -> it.schedule.nextTickMinute = value
        }
        CitadelRules.settleLocks(it)
    }

    fun reverted(citadel: ClanCitadel, nowMinute: Long): ClanCitadel {
        val backup = citadel.helperBackup ?: return citadel
        return citadel.copy().also {
            it.keep = backup.keep.copy()
            it.storehouse = backup.storehouse.copy()
            it.battlefield = backup.battlefield.copy()
            it.plots = backup.plots.mapTo(ArrayList()) { plot -> plot.copy() }
            it.layout = backup.layout
            it.daytime = backup.daytime
            it.nextLayout = backup.nextLayout
            it.nextDaytime = backup.nextDaytime
            it.resources = backup.resources.toMutableList()
            it.schedule.nextTickMinute = backup.schedule.nextTickMinute?.takeIf { minute -> minute > nowMinute } ?: citadel.schedule.nextTickMinute
            it.helperBackup = null
            it.planRevision = citadel.planRevision + 1
            CitadelRules.settleLocks(it)
        }
    }

    private fun domain(action: ClanAction.StaffEditCitadel, nowMinute: Long, dilapidation: Boolean): String? {
        val value = action.value
        return when (action.field) {
            CitadelHelperField.BUILDING_TIER -> {
                val facility = CitadelFacility.forIndex(action.index) ?: return BAD_INDEX
                if (value !in facility.minTier..CitadelTables.MAX_TIER) BAD_VALUE else null
            }
            CitadelHelperField.BUILDING_WEEKS -> {
                if (CitadelFacility.forIndex(action.index) == null) return BAD_INDEX
                weeksDomain(value, dilapidation)
            }
            CitadelHelperField.PLOT_TYPE -> {
                if (action.index !in 0 until ClanCitadel.PLOTS) return BAD_INDEX
                if (value != 0L && CitadelBuildingType.PLOTS.none { it.id.toLong() == value }) BAD_VALUE else null
            }
            CitadelHelperField.PLOT_TIER -> {
                if (action.index !in 0 until ClanCitadel.PLOTS) return BAD_INDEX
                if (value !in 0..CitadelTables.MAX_TIER) BAD_VALUE else null
            }
            CitadelHelperField.PLOT_WEEKS -> {
                if (action.index !in 0 until ClanCitadel.PLOTS) return BAD_INDEX
                weeksDomain(value, dilapidation)
            }
            CitadelHelperField.LAYOUT -> if (value !in 0 until CitadelTables.LAYOUTS) BAD_VALUE else null
            CitadelHelperField.DAYTIME -> if (value != 0L && value != 1L) BAD_VALUE else null
            CitadelHelperField.RESOURCE -> {
                if (action.index !in 0 until ClanCitadel.RESOURCES) return BAD_INDEX
                if (value < 0L) BAD_VALUE else null
            }
            CitadelHelperField.NEXT_TICK_MINUTE -> if (value <= nowMinute) BAD_TICK else null
        }
    }

    private fun weeksDomain(value: Long, dilapidation: Boolean): String? = when {
        !dilapidation -> DILAPIDATION_OFF
        value !in 0..MAX_WEEKS -> BAD_VALUE
        else -> null
    }

    fun violations(citadel: ClanCitadel): List<String> = buildList {
        for (facility in CitadelFacility.entries) {
            val building = facility.of(citadel)
            if (building.down > building.tier) add("The ${facility.name.lowercase()} has a downgrade of ${building.down} ordered, so it can't go below tier ${building.down}.")
        }
        val slots = if (citadel.keep.tier < CitadelTables.MIN_TIER) 0 else CitadelTables.plotSlots(citadel.keep.tier)
        for ((index, plot) in citadel.plots.withIndex()) {
            val number = index + 1
            if (plot.down > plot.tier) add("Plot $number has a downgrade of ${plot.down} ordered, so it can't go below tier ${plot.down}.")
            if (plot.type == 0 && (plot.tier > 0 || plot.dilapidated || plot.debt)) add("Plot $number is empty, so it has no tier or upkeep.")
            if (index >= slots && plot.type != 0) add("A tier ${citadel.keep.tier} citadel has $slots plots, so plot $number must be empty.")
            val twin = citadel.plots.withIndex().firstOrNull { (other, earlier) -> other < index && plot.type != 0 && earlier.type == plot.type }
            if (twin != null) add("Plot $number can't hold the plot type plot ${twin.index + 1} already holds.")
        }
    }
}
