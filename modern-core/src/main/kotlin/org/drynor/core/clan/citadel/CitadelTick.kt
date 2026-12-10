package org.drynor.core.clan.citadel

import org.drynor.core.Utils
import org.drynor.core.model.CitadelCustomSlot
import org.drynor.core.model.CitadelCycle
import org.drynor.core.model.CitadelPlot
import org.drynor.core.model.ClanCitadel

fun interface CitadelTickApplier {
    fun apply(citadel: ClanCitadel, tables: CitadelTables, report: CitadelTickReport)
}

fun interface CitadelCustomisationCost {
    fun cost(citadel: ClanCitadel, tables: CitadelTables, slot: CitadelCustomSlot): List<Int>?
}

enum class CitadelReopenAttempt {
    OPEN,
    COUNTED,
    REOPENED,
    REFUSED,
}

class CitadelTickEconomy(
    val gate: CitadelGate,
    val appliers: List<CitadelTickApplier> = CitadelTick.SCHEDULED_CHANGES,
    val customisationCost: CitadelCustomisationCost = CitadelCosts,
)

class CitadelTickReport {
    var cycleId = 0L
    var economy = false
    var locked = false
    val downgraded = ArrayList<Int>()
    val missedUpkeep = ArrayList<Int>()
    val built = ArrayList<Int>()
    val builtCustomisations = ArrayList<Int>()
    val partPaid = ArrayList<Int>()
    val gated = ArrayList<Int>()
    val dropped = ArrayList<Int>()
    val moved = ArrayList<Int>()
    val fundings = ArrayList<CitadelJobFunding>()

    val summary: String get() =
        if (!economy) "cycle $cycleId, reset only, moved $moved"
        else "cycle $cycleId, downgraded $downgraded, built $built, customised $builtCustomisations, dropped $dropped, part-paid $partPaid, gated $gated, moved $moved, missed upkeep $missedUpkeep${if (locked) ", locked" else ""}"
}

object CitadelTick {
    const val HOUR_MINUTES = 60
    const val DAY_MINUTES = 24 * HOUR_MINUTES
    const val WEEK_MINUTES = 7L * DAY_MINUTES
    const val KICKOUT_MINUTES = 3L
    const val STAFF_LEAD_MINUTES = 4L
    const val MILLIS_PER_MINUTE = 60_000L

    val SCHEDULED_CHANGES: List<CitadelTickApplier> = emptyList()

    private val UPKEEP_VISITORS = listOf(0, 5, 5, 10, 15, 20, 25, 35)
    private val KEEP_UPGRADE_VISITORS = listOf(10, 15, 20, 25, 35, 50)

    fun minuteOf(epochMillis: Long): Long = Math.floorDiv(epochMillis, MILLIS_PER_MINUTE)

    fun scheduleFirstEntry(citadel: ClanCitadel, entryMinute: Long): Boolean {
        if (!citadel.founded || citadel.schedule.nextTickMinute != null) return false
        citadel.schedule.nextTickMinute = entryMinute + WEEK_MINUTES
        return true
    }

    fun dueMinute(citadel: ClanCitadel, nowMinute: Long): Long? =
        citadel.schedule.nextTickMinute?.takeIf { citadel.founded && it <= nowMinute }

    fun upkeepVisitorsMet(gate: CitadelGate, visitors: Int, citadelTier: Int): Boolean =
        !gate.enabled(CitadelFeature.VISITORS) || UPKEEP_VISITORS.getOrNull(citadelTier)?.let { visitors >= it } ?: false

    fun keepUpgradeVisitorsMet(gate: CitadelGate, visitors: Int, citadelTier: Int): Boolean =
        !gate.enabled(CitadelFeature.VISITORS) || KEEP_UPGRADE_VISITORS.getOrNull(citadelTier - CitadelTables.MIN_TIER)?.let { visitors >= it } ?: false

    fun run(citadel: ClanCitadel, tickMinute: Long, tables: CitadelTables, economy: CitadelTickEconomy? = null): CitadelTickReport? {
        val schedule = citadel.schedule
        if (schedule.lastTickMinute >= tickMinute) return null
        val report = CitadelTickReport()
        if (economy != null) build(citadel, tables, economy, report)
        CitadelNextWeek.apply(citadel, tables, report)
        citadel.planRevision++
        if (citadel.keep.tier < CitadelTables.MAX_TIER) citadel.trophyVexillum = false
        schedule.cycleId++
        schedule.lastTickMinute = tickMinute
        schedule.nextTickMinute = null
        schedule.movedThisCycle = false
        citadel.cycle = CitadelCycle()
        citadel.helperBackup = null
        report.cycleId = schedule.cycleId
        return report
    }

    fun reopen(citadel: ClanCitadel, tables: CitadelTables) {
        val schedule = citadel.schedule
        schedule.locked = false
        schedule.reopenAttempts.clear()
        schedule.missedUpkeepStreak = 0
        for (building in listOf(citadel.keep, citadel.storehouse, citadel.battlefield)) {
            building.tier = CitadelTables.MIN_TIER
            building.down = 0
            building.dilapidated = true
            building.debt = false
        }
        val woodcutter = citadel.plots.indexOfFirst { it.type == CitadelBuildingType.WOODCUTTER.id }.coerceAtLeast(0)
        for (plot in CitadelSlot.FIRST_PLOT..CitadelSlot.LAST_PLOT) clearPlot(citadel, tables, plot)
        citadel.plots[woodcutter].type = CitadelBuildingType.WOODCUTTER.id
        citadel.plots[woodcutter].tier = CitadelTables.MIN_TIER
        citadel.buildQueue.removeAll { id -> tables.job(id)?.let { it.kind == CitadelJobKind.DOWNGRADE || it.customisation } == true }
        citadel.customSlots.forEach(CitadelCustomisations::free)
        citadel.customisations.clear()
        citadel.planRevision++
    }

    private fun build(citadel: ClanCitadel, tables: CitadelTables, economy: CitadelTickEconomy, report: CitadelTickReport) {
        val upkeep = economy.gate.enabled(CitadelFeature.UPKEEP)
        val dilapidation = upkeep && economy.gate.enabled(CitadelFeature.DILAPIDATION)
        val citadelTier = citadel.keep.tier
        report.economy = true
        CitadelQueue.normalise(citadel, tables)
        applyDowngrades(citadel, tables, report)
        CitadelQueue.maintainUpkeep(citadel, tables, upkeep)
        val start = CitadelStock.of(citadel)
        val stock = start.copy()
        val paid = HashSet<Int>()
        val missed = HashSet<Int>()
        if (upkeep) payUpkeep(citadel, tables, economy.gate, stock, paid, missed, report)
        val withheld = dilapidation && dilapidate(citadel, tables, economy.gate, paid, missed, report)
        if (!withheld) upgrade(citadel, tables, economy, stock, citadelTier, report)
        stock.spendFrom(citadel, start)
        if (economy.gate.enabled(CitadelFeature.SPOILAGE)) CitadelSpoilage.spoil(citadel)
        for (applier in economy.appliers) applier.apply(citadel, tables, report)
        CitadelQueue.maintainUpkeep(citadel, tables, upkeep)
    }

    private fun applyDowngrades(citadel: ClanCitadel, tables: CitadelTables, report: CitadelTickReport) {
        for (id in citadel.buildQueue.toList()) {
            val job = tables.job(id)?.takeIf { it.kind == CitadelJobKind.DOWNGRADE } ?: continue
            if (job.customisation) {
                CitadelSlot.customSlot(citadel, job)?.takeIf { it.reset }?.let { CitadelCustomisations.reset(citadel, it) }
                citadel.buildQueue.remove(id)
                report.downgraded += id
                continue
            }
            val slot = job.slot ?: continue
            val down = CitadelRules.clampedDown(citadel, slot, CitadelSlot.down(citadel, slot))
            citadel.buildQueue.remove(id)
            CitadelSlot.setDown(citadel, slot, 0)
            if (down <= 0) continue
            lower(citadel, tables, slot, down)
            if (CitadelSlot.tier(citadel, slot) <= 0) tables.downgradeAffected(id)?.let(citadel.buildQueue::remove)
            report.downgraded += id
        }
    }

    private fun payUpkeep(citadel: ClanCitadel, tables: CitadelTables, gate: CitadelGate, stock: CitadelStock, paid: MutableSet<Int>, missed: MutableSet<Int>, report: CitadelTickReport) {
        val visited = upkeepVisitorsMet(gate, citadel.cycle.visitorCount, citadel.keep.tier)
        for (id in citadel.buildQueue.toList()) {
            val job = tables.job(id)?.takeIf { it.kind == CitadelJobKind.UPKEEP && !it.customisation } ?: continue
            val slot = job.slot ?: continue
            val funding = CitadelFunding.fund(citadel, tables, job, stock) ?: continue
            report.fundings += funding
            if (funding.funded && visited) {
                paid += slot
            } else {
                missed += slot
                report.missedUpkeep += id
            }
        }
    }

    private fun dilapidate(citadel: ClanCitadel, tables: CitadelTables, gate: CitadelGate, paid: Set<Int>, missed: Set<Int>, report: CitadelTickReport): Boolean {
        var missedAny = false
        for (slot in CitadelSlot.BUILDINGS) {
            val tier = CitadelSlot.tier(citadel, slot)
            if (tier <= 0) continue
            if (neverDilapidates(citadel, slot)) {
                CitadelSlot.setUpkeepState(citadel, slot, dilapidated = false, debt = false)
                continue
            }
            when (slot) {
                in paid -> CitadelSlot.setUpkeepState(citadel, slot, dilapidated = false, debt = false)
                in missed -> {
                    missedAny = true
                    when {
                        !CitadelSlot.dilapidated(citadel, slot) -> CitadelSlot.setUpkeepState(citadel, slot, dilapidated = true, debt = false)
                        tier > CitadelTables.MIN_TIER -> lower(citadel, tables, slot, 1)
                        else -> CitadelSlot.setUpkeepState(citadel, slot, dilapidated = true, debt = true)
                    }
                }
            }
        }
        val schedule = citadel.schedule
        schedule.missedUpkeepStreak = if (missedAny) Utils.satAdd(schedule.missedUpkeepStreak, 1) else 0
        if (citadel.keep.tier <= CitadelTables.MIN_TIER && !upkeepVisitorsMet(gate, citadel.cycle.visitorCount, citadel.keep.tier)) {
            schedule.locked = true
            report.locked = true
        }
        return missedAny
    }

    private fun neverDilapidates(citadel: ClanCitadel, slot: Int): Boolean =
        CitadelSlot.type(citadel, slot) == CitadelBuildingType.WOODCUTTER && CitadelSlot.tier(citadel, slot) <= CitadelTables.MIN_TIER

    private fun upgrade(citadel: ClanCitadel, tables: CitadelTables, economy: CitadelTickEconomy, stock: CitadelStock, citadelTier: Int, report: CitadelTickReport) {
        val before = citadel.copy()
        val visitors = citadel.cycle.visitorCount
        for (id in citadel.buildQueue.toList()) {
            val job = tables.job(id)?.takeIf { it.kind == CitadelJobKind.UPGRADE } ?: continue
            if (job.customisation) {
                customise(citadel, tables, economy, job, stock, upkeepVisitorsMet(economy.gate, visitors, citadelTier), report)
                continue
            }
            val slot = job.slot ?: continue
            val withinLimit = when (job.jobClass) {
                CitadelJobClass.STOREHOUSE, CitadelJobClass.BATTLEFIELD -> !citadel.cycle.storehouseOrBattlefieldUpgraded
                CitadelJobClass.SKILL_PLOT -> citadel.cycle.plotUpgrades < CitadelRules.PLOT_UPGRADES_PER_WEEK
                else -> true
            }
            if (!withinLimit || !buildable(before, tables, economy.gate, slot, visitors, citadelTier)) {
                report.gated += id
                continue
            }
            val funding = CitadelFunding.fund(citadel, tables, job, stock) ?: continue
            report.fundings += funding
            val target = CitadelSlot.tier(citadel, slot) + 1
            val wallsHighEnough = slot == CitadelSlot.KEEP || target <= before.keep.tier
            if (funding.funded && wallsHighEnough) {
                complete(citadel, job, slot, target)
                report.built += id
            } else {
                addPartPay(CitadelSlot.partPay(citadel, slot), funding)
                report.partPaid += id
            }
        }
    }

    private fun customise(citadel: ClanCitadel, tables: CitadelTables, economy: CitadelTickEconomy, job: CitadelJob, stock: CitadelStock, visited: Boolean, report: CitadelTickReport) {
        val slot = CitadelSlot.customSlot(citadel, job) ?: return
        if (CitadelCustomisations.downgrades(citadel, slot.destination, slot.type, slot.tier)) {
            CitadelCustomisations.free(slot)
            citadel.buildQueue.remove(job.job)
            report.dropped += job.job
            return
        }
        val cost = economy.customisationCost.cost(citadel, tables, slot) ?: return
        if (!visited || !CitadelCustomisations.buildable(citadel, slot, tables)) {
            report.gated += job.job
            return
        }
        val funding = CitadelFunding.fund(job.job, cost, CitadelFunding.paid(slot.partPay), stock)
        report.fundings += funding
        if (funding.funded) {
            CitadelCustomisations.complete(citadel, slot)
            citadel.buildQueue.remove(job.job)
            report.builtCustomisations += job.job
        } else {
            addPartPay(slot.partPay, funding)
            report.partPaid += job.job
        }
    }

    private fun buildable(before: ClanCitadel, tables: CitadelTables, gate: CitadelGate, slot: Int, visitors: Int, citadelTier: Int): Boolean {
        val type = CitadelSlot.type(before, slot) ?: return false
        val tier = CitadelSlot.tier(before, slot)
        if (tier !in 0 until CitadelTables.MAX_TIER) return false
        if (CitadelSlot.isPlot(slot) && CitadelSlot.plotNumber(slot) > CitadelTables.plotSlots(before.keep.tier.coerceIn(CitadelTables.MIN_TIER, CitadelTables.MAX_TIER))) return false
        val visited = if (slot == CitadelSlot.KEEP) keepUpgradeVisitorsMet(gate, visitors, citadelTier) else upkeepVisitorsMet(gate, visitors, citadelTier)
        return visited && CitadelRules.requirementRefusal(before, type, tier + 1, tables) == null
    }

    private fun complete(citadel: ClanCitadel, job: CitadelJob, slot: Int, target: Int) {
        CitadelSlot.setTier(citadel, slot, target)
        CitadelSlot.partPay(citadel, slot)?.fill(0)
        citadel.buildQueue.remove(job.job)
        when (job.jobClass) {
            CitadelJobClass.STOREHOUSE, CitadelJobClass.BATTLEFIELD -> citadel.cycle.storehouseOrBattlefieldUpgraded = true
            CitadelJobClass.SKILL_PLOT -> citadel.cycle.plotUpgrades = Utils.satAdd(citadel.cycle.plotUpgrades, 1)
            else -> Unit
        }
    }

    private fun addPartPay(partPay: MutableList<Int>?, funding: CitadelJobFunding) {
        if (partPay == null) return
        while (partPay.size < ClanCitadel.PART_PAY_RESOURCES) partPay += 0
        for ((column, spent) in funding.spent.withIndex()) partPay[column] = Utils.satAdd(partPay[column], spent)
    }

    private fun lower(citadel: ClanCitadel, tables: CitadelTables, slot: Int, by: Int) {
        val tier = (CitadelSlot.tier(citadel, slot) - by).coerceAtLeast(0)
        if (tier == 0 && CitadelSlot.isPlot(slot)) clearPlot(citadel, tables, slot) else CitadelSlot.setTier(citadel, slot, tier)
        if (slot != CitadelSlot.KEEP) return
        val reachable = CitadelTables.plotSlots(tier.coerceIn(CitadelTables.MIN_TIER, CitadelTables.MAX_TIER))
        for (plot in CitadelSlot.FIRST_PLOT..CitadelSlot.LAST_PLOT) {
            val state = CitadelSlot.plot(citadel, plot) ?: continue
            if (CitadelSlot.plotNumber(plot) > reachable && (state.type != 0 || state.tier != 0)) clearPlot(citadel, tables, plot)
        }
    }

    private fun clearPlot(citadel: ClanCitadel, tables: CitadelTables, slot: Int) {
        citadel.plots[slot - CitadelSlot.FIRST_PLOT] = CitadelPlot()
        citadel.buildQueue.removeAll { tables.job(it)?.slot == slot }
    }

    fun kickoutStartMinute(tickMinute: Long): Long = tickMinute - KICKOUT_MINUTES

    fun inKickoutWindow(tickMinute: Long?, nowMillis: Long): Boolean {
        if (tickMinute == null) return false
        return nowMillis >= kickoutStartMinute(tickMinute) * MILLIS_PER_MINUTE && nowMillis < tickMinute * MILLIS_PER_MINUTE
    }

    fun remainingSeconds(tickMinute: Long, nowMillis: Long): Int {
        val millis = tickMinute * MILLIS_PER_MINUTE - nowMillis
        if (millis <= 0) return 0
        return ((millis + 999L) / 1000L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }
}
