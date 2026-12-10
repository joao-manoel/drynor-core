package org.drynor.core.clan.citadel

import org.drynor.core.Utils
import org.drynor.core.model.CitadelCustomSlot
import org.drynor.core.model.CitadelCustomisation
import org.drynor.core.model.ClanCitadel

object CitadelCosts : CitadelCustomisationCost {
    private val NOTHING: List<Int> = List(CitadelFunding.PAID.size) { 0 }

    fun total(tables: CitadelTables, type: Int, grade: Int, options: List<Int>): List<Int> {
        val sections = tables.customGrade(type, grade) ?: return NOTHING
        val total = IntArray(CitadelFunding.PAID.size)
        for ((index, section) in sections.withIndex()) {
            val option = section?.getOrNull(options.getOrElse(index) { 0 } - 1) ?: continue
            for (column in total.indices) total[column] = Utils.satAdd(total[column], option.cost.getOrElse(column) { 0 })
        }
        return total.toList()
    }

    fun price(tables: CitadelTables, type: Int, grade: Int, options: List<Int>, built: CitadelCustomisation?): List<Int> {
        val cost = total(tables, type, grade, options)
        if (built == null || built.type != type || built.tier != grade) return cost
        val refund = total(tables, built.type, built.tier, built.options)
        return cost.indices.map { (cost[it] - refund[it]).coerceAtLeast(0) }
    }

    override fun cost(citadel: ClanCitadel, tables: CitadelTables, slot: CitadelCustomSlot): List<Int>? {
        if (slot.reset || slot.type == 0) return null
        val built = citadel.customisations.firstOrNull { it.destination == slot.destination }
        return price(tables, slot.type, slot.tier, slot.options, built)
    }
}
