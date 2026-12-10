package org.drynor.core.clan.citadel

import kotlinx.serialization.Serializable
import org.drynor.core.model.CitadelBuilding
import org.drynor.core.model.CitadelPlot
import org.drynor.core.model.ClanCitadel

@Serializable
enum class CitadelPreset {
    MAX,
    MAX_PLOT3_MINE2,
    TIER3_NIGHT;

    fun seed(current: ClanCitadel): ClanCitadel = when (this) {
        MAX -> maxed()
        MAX_PLOT3_MINE2 -> maxed().also { it.plots[PLOT3_SLOT] = CitadelPlot().apply { type = CitadelBuildingType.MINE.id; tier = PLOT3_MINE_TIER } }
        TIER3_NIGHT -> tier3Night()
    }.also {
        it.language = current.language
        it.signpostViewing = current.signpostViewing
        it.relationships = current.relationships.mapTo(ArrayList()) { relationship -> relationship.copy() }
        it.battlefieldLayouts = current.battlefieldLayouts.mapTo(ArrayList()) { layout -> layout.copy() }
        it.revision = current.revision
        it.planRevision = current.planRevision + 1
    }

    private fun maxed(): ClanCitadel = ClanCitadel().apply {
        founded = true
        layout = MAX_LAYOUT
        daytime = true
        nextLayout = MAX_LAYOUT
        nextDaytime = true
        keep = built(CitadelTables.MAX_TIER)
        storehouse = built(CitadelTables.MAX_TIER)
        battlefield = built(CitadelTables.MAX_TIER)
        for ((slot, type) in PLOT_TYPES.withIndex()) {
            plots[slot] = CitadelPlot().also {
                it.type = type.id
                it.tier = CitadelTables.MAX_TIER
            }
        }
        trophyVexillum = true
    }

    private fun tier3Night(): ClanCitadel = ClanCitadel().apply {
        founded = true
        layout = TIER3_LAYOUT
        daytime = false
        nextLayout = TIER3_LAYOUT
        nextDaytime = false
        keep = built(TIER3)
        storehouse = built(TIER3)
        battlefield = built(TIER3)
        for ((slot, type) in TIER3_PLOT_TYPES.withIndex()) {
            plots[slot] = CitadelPlot().also {
                it.type = type.id
                it.tier = TIER3
            }
        }
    }

    private fun built(tier: Int) = CitadelBuilding().also { it.tier = tier }

    companion object {
        private const val MAX_LAYOUT = 0
        private const val TIER3_LAYOUT = 2
        private const val TIER3 = 3
        private const val PLOT3_SLOT = 2
        private const val PLOT3_MINE_TIER = 2

        val PLOT_TYPES: List<CitadelBuildingType> = CitadelBuildingType.PLOTS

        val TIER3_PLOT_TYPES: List<CitadelBuildingType> = listOf(
            CitadelBuildingType.WOODCUTTER,
            CitadelBuildingType.MINE,
            CitadelBuildingType.KILN,
            CitadelBuildingType.FURNACE,
        )

        fun forName(name: String): CitadelPreset? = entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}
