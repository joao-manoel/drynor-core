package org.drynor.core.clan.citadel

import org.drynor.core.model.ClanCitadel

object CitadelNextWeek : CitadelTickApplier {
    fun moves(citadel: ClanCitadel): Map<Int, Int> =
        (CitadelSlot.FIRST_PLOT..CitadelSlot.LAST_PLOT).filter { CitadelSlot.moving(citadel, it) }.associateWith { CitadelSlot.destination(citadel, it) }

    override fun apply(citadel: ClanCitadel, tables: CitadelTables, report: CitadelTickReport) {
        citadel.layout = citadel.nextLayout
        citadel.daytime = citadel.nextDaytime
        val taken = HashSet<Int>()
        for ((from, to) in moves(citadel)) {
            if (from in taken || to in taken || !CitadelSlot.reachable(citadel, from) || !CitadelSlot.reachable(citadel, to)) continue
            taken += from
            taken += to
            swap(citadel, tables, from, to)
            report.moved += from
        }
        for (slot in CitadelSlot.FIRST_PLOT..CitadelSlot.LAST_PLOT) CitadelSlot.stay(citadel, slot)
    }

    private fun swap(citadel: ClanCitadel, tables: CitadelTables, from: Int, to: Int) {
        val plots = citadel.plots
        val source = from - CitadelSlot.FIRST_PLOT
        val target = to - CitadelSlot.FIRST_PLOT
        plots[source] = plots[target].also { plots[target] = plots[source] }
        val renamed = HashMap<Int, Int>()
        for (kind in CitadelJobKind.entries) {
            val moved = CitadelQueue.job(tables, from, kind) ?: continue
            val displaced = CitadelQueue.job(tables, to, kind) ?: continue
            renamed[moved] = displaced
            renamed[displaced] = moved
        }
        citadel.buildQueue = citadel.buildQueue.mapTo(ArrayList()) { renamed[it] ?: it }
    }
}
