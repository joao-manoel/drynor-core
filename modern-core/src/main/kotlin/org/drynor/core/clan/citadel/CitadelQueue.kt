package org.drynor.core.clan.citadel

import org.drynor.core.model.ClanCitadel

object CitadelQueue {

    enum class Group {
        DOWNGRADES,
        UPKEEP,
        STRUCTURES,
        CUSTOMISATIONS,
    }

    fun group(job: CitadelJob): Group? = when (job.kind) {
        CitadelJobKind.DOWNGRADE -> Group.DOWNGRADES
        CitadelJobKind.UPKEEP -> Group.UPKEEP
        CitadelJobKind.UPGRADE -> if (job.customisation) Group.CUSTOMISATIONS else Group.STRUCTURES
        null -> null
    }

    fun groupOf(tables: CitadelTables, job: Int): Group? = tables.job(job)?.let(::group)

    fun job(tables: CitadelTables, slot: Int, kind: CitadelJobKind): Int? =
        tables.jobs().firstOrNull { it.kind == kind && !it.customisation && it.slot == slot }?.job

    fun upgradeJob(tables: CitadelTables, slot: Int): Int? = job(tables, slot, CitadelJobKind.UPGRADE)

    fun customJob(tables: CitadelTables, customSlot: Int, kind: CitadelJobKind): Int? =
        tables.jobs().firstOrNull { it.kind == kind && it.customisation && it.index == customSlot }?.job

    fun downgradeJob(tables: CitadelTables, slot: Int): Int? = job(tables, slot, CitadelJobKind.DOWNGRADE)

    fun upkeepJob(tables: CitadelTables, slot: Int): Int? = job(tables, slot, CitadelJobKind.UPKEEP)

    fun grouped(queue: List<Int>, tables: CitadelTables): Boolean {
        if (queue.size > ClanCitadel.MAX_BUILD_JOBS || queue.toSet().size != queue.size) return false
        val groups = queue.map { groupOf(tables, it) ?: return false }
        return groups.zipWithNext().all { (before, after) -> before <= after }
    }

    fun count(citadel: ClanCitadel, tables: CitadelTables, accept: (CitadelJob) -> Boolean): Int =
        citadel.buildQueue.count { id -> tables.job(id)?.let(accept) == true }

    fun normalise(citadel: ClanCitadel, tables: CitadelTables) {
        val known = citadel.buildQueue.distinct().mapNotNull { id -> groupOf(tables, id)?.let { id to it } }
        citadel.buildQueue = known.sortedBy { it.second }.map { it.first }.take(ClanCitadel.MAX_BUILD_JOBS).toMutableList()
    }

    fun insert(citadel: ClanCitadel, job: Int, tables: CitadelTables): Boolean {
        val group = groupOf(tables, job) ?: return false
        normalise(citadel, tables)
        val queue = citadel.buildQueue
        if (job in queue) return true
        if (queue.size >= ClanCitadel.MAX_BUILD_JOBS) return false
        queue.add(queue.count { id -> groupOf(tables, id)?.let { it <= group } == true }, job)
        return true
    }

    fun remove(citadel: ClanCitadel, job: Int): Boolean = citadel.buildQueue.removeAll { it == job }

    fun moved(queue: List<Int>, job: Int, toIndex: Int, tables: CitadelTables): List<Int>? {
        val from = queue.indexOf(job)
        if (from < 0 || toIndex !in queue.indices) return null
        val moved = queue.toMutableList().apply {
            removeAt(from)
            add(toIndex, job)
        }
        return moved.takeIf { grouped(it, tables) }
    }

    fun move(citadel: ClanCitadel, job: Int, toIndex: Int, tables: CitadelTables): Boolean {
        citadel.buildQueue = moved(citadel.buildQueue, job, toIndex, tables)?.toMutableList() ?: return false
        return true
    }

    fun lastIndexOf(queue: List<Int>, group: Group, tables: CitadelTables): Int = queue.indexOfLast { groupOf(tables, it) == group }

    fun maintainUpkeep(citadel: ClanCitadel, tables: CitadelTables, upkeep: Boolean) {
        val upkeepJobs = tables.jobs().filter { it.kind == CitadelJobKind.UPKEEP && !it.customisation }
        val wanted = if (upkeep) upkeepJobs.filter { job -> job.slot?.let { CitadelSlot.tier(citadel, it) > 0 } == true }.mapTo(HashSet()) { it.job } else HashSet()
        if (upkeep) for (id in citadel.buildQueue) {
            val downgrade = tables.job(id)?.takeIf { it.kind == CitadelJobKind.DOWNGRADE } ?: continue
            val slot = downgrade.slot ?: continue
            if (CitadelSlot.remainingTier(citadel, slot) <= 0) tables.downgradeAffected(id)?.let(wanted::remove)
        }
        citadel.buildQueue.removeAll { id -> groupOf(tables, id) == Group.UPKEEP && id !in wanted }
        for (job in upkeepJobs) if (job.job in wanted) insert(citadel, job.job, tables)
    }
}
