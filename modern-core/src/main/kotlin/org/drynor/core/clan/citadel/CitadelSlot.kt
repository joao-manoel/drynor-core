package org.drynor.core.clan.citadel

import org.drynor.core.model.CitadelBuilding
import org.drynor.core.model.CitadelCustomSlot
import org.drynor.core.model.CitadelPlot
import org.drynor.core.model.ClanCitadel

object CitadelSlot {
    const val KEEP = 1
    const val STOREHOUSE = 2
    const val BATTLEFIELD = 3
    const val FIRST_PLOT = 4
    const val LAST_PLOT = FIRST_PLOT + ClanCitadel.PLOTS - 1
    const val LAST_CUSTOM = 48

    val BUILDINGS: IntRange = KEEP..LAST_PLOT
    val CUSTOM: IntRange = LAST_PLOT + 1..LAST_CUSTOM

    private const val FLAG_DESTINATION = 37
    private const val KEEP_FLAG_SLOT = 40

    private val CUSTOM_DESTINATIONS: Set<Int> = ((21..28) + (31..35) + (41..45) + 51 + (100..113)).toSet()

    private val FIXED = listOf(CitadelBuildingType.KEEP, CitadelBuildingType.STOREHOUSE, CitadelBuildingType.BATTLEFIELD)

    fun of(jobClass: CitadelJobClass, index: Int?): Int? = when (jobClass) {
        CitadelJobClass.CITADEL -> KEEP
        CitadelJobClass.STOREHOUSE -> STOREHOUSE
        CitadelJobClass.BATTLEFIELD -> BATTLEFIELD
        CitadelJobClass.SKILL_PLOT -> index?.takeIf { it in 1..ClanCitadel.PLOTS }?.let { FIRST_PLOT + it - 1 }
        CitadelJobClass.CUSTOM_SLOT -> null
    }

    fun isPlot(slot: Int): Boolean = slot in FIRST_PLOT..LAST_PLOT

    fun plotNumber(slot: Int): Int = slot - FIRST_PLOT + 1

    fun reachable(citadel: ClanCitadel, slot: Int): Boolean =
        isPlot(slot) && plotNumber(slot) <= CitadelTables.plotSlots(citadel.keep.tier.coerceIn(CitadelTables.MIN_TIER, CitadelTables.MAX_TIER))

    fun destination(citadel: ClanCitadel, slot: Int): Int = plot(citadel, slot)?.destination?.takeIf { isPlot(it) } ?: slot

    fun moving(citadel: ClanCitadel, slot: Int): Boolean = destination(citadel, slot) != slot

    fun stay(citadel: ClanCitadel, slot: Int) {
        plot(citadel, slot)?.destination = slot
    }

    fun building(citadel: ClanCitadel, slot: Int): CitadelBuilding? = when (slot) {
        KEEP -> citadel.keep
        STOREHOUSE -> citadel.storehouse
        BATTLEFIELD -> citadel.battlefield
        else -> null
    }

    fun plot(citadel: ClanCitadel, slot: Int): CitadelPlot? = if (isPlot(slot)) citadel.plots.getOrNull(slot - FIRST_PLOT) else null

    fun type(citadel: ClanCitadel, slot: Int): CitadelBuildingType? =
        FIXED.getOrNull(slot - KEEP) ?: plot(citadel, slot)?.let { CitadelBuildingType.forId(it.type) }

    fun tier(citadel: ClanCitadel, slot: Int): Int = building(citadel, slot)?.tier ?: plot(citadel, slot)?.tier ?: 0

    fun setTier(citadel: ClanCitadel, slot: Int, tier: Int) {
        building(citadel, slot)?.tier = tier
        plot(citadel, slot)?.tier = tier
    }

    fun dilapidated(citadel: ClanCitadel, slot: Int): Boolean = building(citadel, slot)?.dilapidated ?: plot(citadel, slot)?.dilapidated ?: false

    fun debt(citadel: ClanCitadel, slot: Int): Boolean = building(citadel, slot)?.debt ?: plot(citadel, slot)?.debt ?: false

    fun setUpkeepState(citadel: ClanCitadel, slot: Int, dilapidated: Boolean, debt: Boolean) {
        building(citadel, slot)?.let {
            it.dilapidated = dilapidated
            it.debt = debt
        }
        plot(citadel, slot)?.let {
            it.dilapidated = dilapidated
            it.debt = debt
        }
    }

    fun down(citadel: ClanCitadel, slot: Int): Int = building(citadel, slot)?.down ?: plot(citadel, slot)?.down ?: 0

    fun setDown(citadel: ClanCitadel, slot: Int, down: Int) {
        building(citadel, slot)?.down = down
        plot(citadel, slot)?.down = down
    }

    fun customSlot(citadel: ClanCitadel, job: CitadelJob): CitadelCustomSlot? =
        job.index?.takeIf { job.customisation }?.let { citadel.customSlots.getOrNull(it - 1) }

    fun partPay(citadel: ClanCitadel, slot: Int): MutableList<Int>? = building(citadel, slot)?.partPay ?: plot(citadel, slot)?.partPay

    fun downs(citadel: ClanCitadel): List<Int> = BUILDINGS.map { down(citadel, it) }

    fun slotOf(citadel: ClanCitadel, type: CitadelBuildingType): Int? {
        val fixed = FIXED.indexOf(type)
        if (fixed >= 0) return KEEP + fixed
        val plot = citadel.plots.indexOfFirst { it.type == type.id }
        return if (plot < 0) null else FIRST_PLOT + plot
    }

    fun slotOf(citadel: ClanCitadel, destination: Int): Int? {
        CitadelBuildingType.forId(destination)?.let { return slotOf(citadel, it) }
        if (destination !in CUSTOM_DESTINATIONS) return null
        // cs2_4948 maps 37 to 40 even though cs2_4951 never classes 37 as a custom destination.
        if (destination == FLAG_DESTINATION) return KEEP_FLAG_SLOT
        return destination.takeIf { it in CUSTOM }
    }

    fun minimumTier(citadel: ClanCitadel, slot: Int): Int {
        val type = type(citadel, slot) ?: return 0
        return if (type in FIXED || type == CitadelBuildingType.WOODCUTTER) CitadelTables.MIN_TIER else 0
    }

    fun maximumDown(citadel: ClanCitadel, slot: Int): Int = (tier(citadel, slot) - minimumTier(citadel, slot)).coerceAtLeast(0)

    fun remainingTier(citadel: ClanCitadel, slot: Int): Int = tier(citadel, slot) - down(citadel, slot).coerceIn(0, maximumDown(citadel, slot))
}
