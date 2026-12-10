package org.drynor.core.clan.citadel

import org.drynor.core.Utils
import org.drynor.core.model.ClanCitadel

object CitadelSpoilage {
    private const val PERCENT = 100L

    private val KEPT_PERCENT: List<Long> = listOf(5L, 10L, 15L, 20L, 25L, 30L, 50L)
    private val CAPACITY_UNITS: List<Long> = listOf(1_000L, 1_200L, 1_500L, 1_800L, 2_100L, 2_500L, 3_000L)
    private val BAR_CAPACITY_UNITS: List<Long> = listOf(333L, 400L, 500L, 600L, 700L, 833L, 1_000L)

    private val BARS = setOf(CitadelResource.BARS, CitadelResource.PRECIOUS_BARS)
    private val SPOILS_ENTIRELY = setOf(CitadelResource.CHARCOAL, CitadelResource.ORE, CitadelResource.PRECIOUS_ORE, CitadelResource.MINIONS)

    fun keptHundredths(resource: CitadelResource, surplusHundredths: Long, storehouseTier: Int): Long {
        val row = storehouseTier - CitadelTables.MIN_TIER
        if (resource in SPOILS_ENTIRELY || row !in KEPT_PERCENT.indices) return 0L
        val capacity = (if (resource in BARS) BAR_CAPACITY_UNITS else CAPACITY_UNITS)[row]
        val share = Utils.satMul(surplusHundredths.coerceAtLeast(0L), KEPT_PERCENT[row]) / PERCENT
        return minOf(share, Utils.satMul(capacity, CitadelResource.HUNDREDTHS_PER_UNIT))
    }

    fun spoil(citadel: ClanCitadel) {
        for (resource in CitadelResource.entries) {
            val held = citadel.resources.getOrNull(resource.index) ?: continue
            citadel.resources[resource.index] = minOf(held, keptHundredths(resource, held, citadel.storehouse.tier))
        }
    }
}
