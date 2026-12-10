package org.drynor.core.clan.citadel

import org.drynor.core.clan.ClanAction
import org.drynor.core.clan.ClanDecision
import org.drynor.core.clan.ClanRules
import org.drynor.core.model.Clan
import org.drynor.core.model.ClanCitadel
import org.drynor.core.model.CitadelPermission

object CitadelTickMove {
    const val MIN_DAYS = 1
    const val MAX_DAYS = 6
    const val MIN_MINUTES_LATER = MIN_DAYS * CitadelTick.DAY_MINUTES
    const val MAX_MINUTES_LATER = MAX_DAYS * CitadelTick.DAY_MINUTES

    const val NO_PERMISSION = "Your rank is not high enough to move your clan's build/upkeep day."
    const val TOO_NEW = "Your citadel is too new; I can't move the build tick until it has stood for a week."
    const val ALREADY_MOVED = "The build tick has already been moved this week. It can't be moved again until the new tick has passed."
    const val NO_UPKEEP = "Your clan doesn't have the resources to pay a week's upkeep up front."
    const val NOT_SCHEDULED = "Your citadel has no build tick to move until a clanmate next enters it."
    const val TICK_DUE = "The build tick is about to happen, so it can't be moved now."
    const val BAD_TIME = "The build tick can only be pushed back by one to six days."

    fun refusal(clan: Clan?, actor: String, minutesLater: Int, nowMinute: Long, tables: CitadelTables, upkeep: Boolean): String? {
        if (clan == null || !ClanRules.isMember(clan, actor)) return ClanRules.NOT_IN_CLAN
        val citadel = clan.citadel
        if (!citadel.founded) return ClanRules.NO_CITADEL
        if (!CitadelPermission.MOVE_BUILD_TICK.granted(clan, ClanRules.rankOf(clan, actor))) return NO_PERMISSION
        val schedule = citadel.schedule
        if (schedule.cycleId <= 0L) return TOO_NEW
        if (schedule.movedThisCycle) return ALREADY_MOVED
        val tick = schedule.nextTickMinute ?: return NOT_SCHEDULED
        if (nowMinute >= CitadelTick.kickoutStartMinute(tick)) return TICK_DUE
        if (minutesLater !in MIN_MINUTES_LATER..MAX_MINUTES_LATER) return BAD_TIME
        if (upkeep && upkeepFunding(citadel, tables).any { !it.funded }) return NO_UPKEEP
        return null
    }

    fun judge(clan: Clan?, actor: String, action: ClanAction.MoveBuildTick, nowMinute: Long, tables: CitadelTables, upkeep: Boolean): ClanDecision =
        refusal(clan, actor, action.minutesLater, nowMinute, tables, upkeep)?.let { ClanDecision.Denied(it) } ?: ClanDecision.Allowed

    fun move(clan: Clan?, actor: String, action: ClanAction.MoveBuildTick, nowMinute: Long, tables: CitadelTables, upkeep: Boolean): ClanDecision {
        val decision = judge(clan, actor, action, nowMinute, tables, upkeep)
        if (decision !is ClanDecision.Allowed || clan == null) return decision
        val citadel = clan.citadel
        if (upkeep) chargeUpkeep(citadel, tables)
        val schedule = citadel.schedule
        schedule.nextTickMinute = schedule.nextTickMinute?.plus(action.minutesLater)
        schedule.movedThisCycle = true
        return decision
    }

    fun weeklyUpkeep(citadel: ClanCitadel, tables: CitadelTables): List<Int> {
        val total = IntArray(CitadelFunding.PAID.size)
        for (job in upkeepJobs(citadel, tables)) {
            val cost = CitadelFunding.cost(citadel, tables, job) ?: continue
            for (column in total.indices) total[column] += cost.getOrElse(column) { 0 }
        }
        return total.toList()
    }

    private fun upkeepJobs(citadel: ClanCitadel, tables: CitadelTables): List<CitadelJob> = tables.jobs().filter { job ->
        job.kind == CitadelJobKind.UPKEEP && !job.customisation && job.slot?.let { CitadelSlot.tier(citadel, it) > 0 } == true
    }

    private fun upkeepFunding(citadel: ClanCitadel, tables: CitadelTables, stock: CitadelStock = CitadelStock.of(citadel)): List<CitadelJobFunding> =
        upkeepJobs(citadel, tables).mapNotNull { CitadelFunding.fund(citadel, tables, it, stock) }

    private fun chargeUpkeep(citadel: ClanCitadel, tables: CitadelTables) {
        val start = CitadelStock.of(citadel)
        val stock = start.copy()
        upkeepFunding(citadel, tables, stock)
        stock.spendFrom(citadel, start)
    }
}
