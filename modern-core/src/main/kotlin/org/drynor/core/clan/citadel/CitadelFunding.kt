package org.drynor.core.clan.citadel

import org.drynor.core.Utils
import org.drynor.core.model.ClanCitadel

data class CitadelJobFunding(
    val job: Int,
    val cost: List<Int>,
    val paid: List<Int>,
    val fromStock: List<Int>,
    val fromMinions: List<Int>,
    val percent: Int,
) {
    val funded: Boolean get() = percent == CitadelFunding.FULL

    val spent: List<Int> get() = fromStock.indices.map { fromStock[it] + fromMinions[it] }

    val short: List<Int> get() = cost.indices.map { (cost[it] - paid[it] - fromStock[it] - fromMinions[it]).coerceAtLeast(0) }
}

class CitadelStock(val units: LongArray, var minions: Long) {

    fun copy(): CitadelStock = CitadelStock(units.copyOf(), minions)

    fun spendFrom(citadel: ClanCitadel, start: CitadelStock) {
        for ((column, resource) in CitadelFunding.PAID.withIndex()) take(citadel, resource, start.units[column] - units[column])
        take(citadel, CitadelResource.MINIONS, start.minions - minions)
    }

    private fun take(citadel: ClanCitadel, resource: CitadelResource, units: Long) {
        if (units <= 0L) return
        val spent = Utils.satMul(units, CitadelResource.HUNDREDTHS_PER_UNIT)
        citadel.resources[resource.index] = (citadel.resources[resource.index] - spent).coerceAtLeast(0L)
    }

    companion object {
        fun of(citadel: ClanCitadel): CitadelStock = CitadelStock(
            LongArray(CitadelFunding.PAID.size) { units(citadel, CitadelFunding.PAID[it]) },
            units(citadel, CitadelResource.MINIONS),
        )

        private fun units(citadel: ClanCitadel, resource: CitadelResource): Long =
            citadel.resources.getOrElse(resource.index) { 0L }.coerceAtLeast(0L) / CitadelResource.HUNDREDTHS_PER_UNIT
    }
}

object CitadelFunding {
    const val FULL = 100
    private const val SHORT = 99
    private const val PER_MILLE = 1000L
    private const val PER_MILLE_PER_PERCENT = 10L
    private const val DOUBLE_UPKEEP = 2

    val PAID: List<CitadelResource> = listOf(
        CitadelResource.TIMBER, CitadelResource.STONE, CitadelResource.BARS,
        CitadelResource.RATIONS, CitadelResource.CLOTH, CitadelResource.PRECIOUS_BARS,
    )

    private val MINIONS_PER_UNIT: List<Long> = listOf(1L, 1L, 3L, 1L, 1L, 3L)

    private val NOTHING: List<Int> = List(PAID.size) { 0 }

    fun pricedTier(citadel: ClanCitadel, job: CitadelJob): Int? {
        val slot = job.slot ?: return null
        return when (job.kind) {
            CitadelJobKind.DOWNGRADE -> CitadelSlot.tier(citadel, slot)
            CitadelJobKind.UPKEEP -> CitadelSlot.remainingTier(citadel, slot)
            CitadelJobKind.UPGRADE -> CitadelSlot.tier(citadel, slot) + 1
            null -> null
        }
    }

    fun owesDouble(citadel: ClanCitadel, slot: Int): Boolean = CitadelSlot.dilapidated(citadel, slot) && CitadelSlot.debt(citadel, slot)

    fun cost(citadel: ClanCitadel, tables: CitadelTables, job: CitadelJob): List<Int>? {
        if (job.customisation) return null
        val slot = job.slot ?: return null
        val tier = pricedTier(citadel, job) ?: return null
        val type = CitadelSlot.type(citadel, slot)
        if (type == null || tier !in CitadelTables.MIN_TIER..CitadelTables.MAX_TIER) return NOTHING
        if (job.kind == CitadelJobKind.UPGRADE) return tables.upgradeCost(type, tier)
        val upkeep = tables.upkeepCost(type, tier)
        return if (job.kind == CitadelJobKind.UPKEEP && owesDouble(citadel, slot)) upkeep.map { it * DOUBLE_UPKEEP } else upkeep
    }

    fun paid(citadel: ClanCitadel, job: CitadelJob): List<Int> {
        if (job.kind != CitadelJobKind.UPGRADE) return NOTHING
        return paid(job.slot?.let { CitadelSlot.partPay(citadel, it) } ?: return NOTHING)
    }

    fun paid(partPay: List<Int>): List<Int> = PAID.indices.map { partPay.getOrElse(it) { 0 } }

    fun fund(citadel: ClanCitadel, tables: CitadelTables, job: CitadelJob, stock: CitadelStock): CitadelJobFunding? {
        val cost = cost(citadel, tables, job) ?: return null
        if (job.kind == CitadelJobKind.DOWNGRADE) return CitadelJobFunding(job.job, cost, NOTHING, NOTHING, NOTHING, 0)
        return fund(job.job, cost, paid(citadel, job), stock)
    }

    fun fund(job: Int, cost: List<Int>, paid: List<Int>, stock: CitadelStock): CitadelJobFunding {
        val need = IntArray(PAID.size) { (cost[it] - paid[it]).coerceAtLeast(0) }
        if (need.all { it == 0 }) return CitadelJobFunding(job, cost, paid, NOTHING, NOTHING, FULL)
        val fromStock = IntArray(PAID.size) { column -> minOf(need[column].toLong(), stock.units[column]).toInt() }
        for (column in PAID.indices) {
            need[column] -= fromStock[column]
            stock.units[column] -= fromStock[column]
        }
        if (need.all { it == 0 }) return CitadelJobFunding(job, cost, paid, fromStock.toList(), NOTHING, FULL)
        val fromMinions = IntArray(PAID.size)
        for (column in PAID.indices) {
            val ratio = MINIONS_PER_UNIT[column]
            val taken = minOf(need[column].toLong(), stock.minions / ratio).toInt()
            need[column] -= taken
            stock.minions -= taken * ratio
            fromMinions[column] = taken
        }
        return CitadelJobFunding(job, cost, paid, fromStock.toList(), fromMinions.toList(), percent(need.toList(), cost))
    }

    fun percent(short: List<Int>, cost: List<Int>): Int {
        var counted = 0L
        var shortPerMille = 0L
        for (column in cost.indices) {
            if (cost[column] <= 0) continue
            shortPerMille += short[column] * PER_MILLE / cost[column]
            counted++
        }
        val percent = FULL - (shortPerMille / (maxOf(counted, 1L) * PER_MILLE_PER_PERCENT)).toInt()
        val anyShort = cost.indices.any { short[it] != cost[it] && short[it] != 0 }
        return if (percent == FULL && anyShort) SHORT else percent
    }
}
