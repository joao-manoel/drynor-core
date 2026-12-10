package org.drynor.core.clan.citadel

import org.drynor.core.clan.ClanVarLayout
import org.drynor.core.clan.ClanVarPacker
import org.drynor.core.gameval.gen.Varbitclan
import org.drynor.core.gameval.gen.Varclan
import org.drynor.core.model.CitadelBuilding
import org.drynor.core.model.CitadelCustomSlot
import org.drynor.core.model.CitadelCustomisation
import org.drynor.core.model.CitadelPlot
import org.drynor.core.model.ClanCitadel

object CitadelPacking {

    val TYPED_VARS: List<IntRange> = listOf(
        Varclan.clan_stronghold_main_varclan_1..Varclan.varclan_2744,
        Varclan.varclan_2811..Varclan.varclan_2811,
        Varclan.clan_core_skill_1_varclan..Varbitclan.clan_skillplot_summoning_lock_varclan,
    )

    fun typed(id: Int): Boolean = TYPED_VARS.any { id in it }

    fun pack(citadel: ClanCitadel, layout: ClanVarLayout = ClanVarLayout.cache): Map<Int, Int> {
        val vars = Writer(ClanVarPacker(layout))
        vars[Varbitclan.clan_stronghold_main_next_map_layout_varclan] = citadel.nextLayout
        vars[Varbitclan.clan_stronghold_main_next_map_daynight_varclan] = citadel.founded && citadel.nextDaytime
        vars[Varbitclan.clan_stronghold_layout] = citadel.layout
        vars[Varbitclan.clan_stronghold_day] = citadel.founded && citadel.daytime

        vars.building(CitadelVars.KEEP, citadel.keep)
        vars.building(CitadelVars.STOREHOUSE, citadel.storehouse)
        vars.building(CitadelVars.BATTLEFIELD, citadel.battlefield)
        vars.each(CitadelVars.PLOTS, citadel.plots, "plots") { ids, state -> plot(ids, state) }

        require(citadel.buildQueue.size <= CitadelVars.BUILD_QUEUE.size) { "a build queue holds at most ${CitadelVars.BUILD_QUEUE.size} jobs" }
        vars.each(CitadelVars.BUILD_QUEUE, citadel.buildQueue, "build jobs") { id, job -> set(id, job) }
        vars[Varclan.clan_core_next_update_minute] = clamp(citadel.schedule.nextTickMinute ?: 0L)
        vars[Varclan.varclan_2136] = citadel.cycle.visitorCount

        vars.each(CitadelVars.CUSTOM_SLOTS, citadel.customSlots, "custom slots") { ids, state -> customSlot(ids, state) }
        for (built in citadel.customisations) {
            val ids = CUSTOMISATIONS[built.destination] ?: throw IllegalArgumentException("no customisation destination ${built.destination}")
            vars.customisation(ids, built)
        }

        vars.each(CitadelVars.RESOURCES, citadel.resources, "resources") { id, hundredths -> set(id, clamp(hundredths)) }
        vars.each(CitadelVars.GOALS, citadel.goals, "goals") { id, goal -> set(id, goal) }
        vars[Varclan.varclan_2744] = citadel.primaryTarget
        vars.each(CitadelVars.PLOT_LOCKS, citadel.plotLocks, "plot locks") { id, lock -> set(id, lock) }
        vars[Varclan.varclan_2811] = citadel.signpostViewing
        return vars.packer.packed()
    }

    private val CUSTOMISATIONS: Map<Int, CustomisationVars> = CitadelVars.CUSTOMISATIONS.associateBy { it.destination.id }

    private fun clamp(value: Long): Int = value.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

    private class Writer(val packer: ClanVarPacker) {

        operator fun set(id: Int, value: Int) {
            if (value != 0) packer[id] = value
        }

        operator fun set(id: Int, value: Boolean) = set(id, if (value) 1 else 0)

        fun <I, V> each(ids: List<I>, values: List<V>, what: String, write: Writer.(I, V) -> Unit) {
            require(values.size <= ids.size) { "${values.size} $what do not fit ${ids.size} slots" }
            for ((index, value) in values.withIndex()) write(ids[index], value)
        }

        fun building(ids: BuildingVars, building: CitadelBuilding) {
            set(ids.tier, building.tier)
            set(ids.down, building.down)
            set(ids.dilapidated, building.dilapidated)
            set(ids.debt, building.debt)
            each(ids.partPay, building.partPay, "part payments") { id, paid -> set(id, paid) }
        }

        fun plot(ids: PlotVars, plot: CitadelPlot) {
            set(ids.type, plot.type)
            set(ids.tier, plot.tier)
            set(ids.down, plot.down)
            set(ids.dilapidated, plot.dilapidated)
            set(ids.debt, plot.debt)
            set(ids.destination, plot.destination)
            each(ids.partPay, plot.partPay, "part payments") { id, paid -> set(id, paid) }
        }

        fun customSlot(ids: CustomSlotVars, slot: CitadelCustomSlot) {
            set(ids.type, slot.type)
            set(ids.tier, slot.tier)
            set(ids.hotspot, slot.hotspot)
            set(ids.multi, slot.multi)
            set(ids.reset, slot.reset)
            each(ids.options, slot.options, "options") { id, option -> set(id, option) }
            set(ids.destination, slot.destination)
            each(ids.partPay, slot.partPay, "part payments") { id, paid -> set(id, paid) }
        }

        fun customisation(ids: CustomisationVars, built: CitadelCustomisation) {
            set(ids.type, built.type)
            set(ids.tier, built.tier)
            set(ids.hotspot, built.hotspot)
            set(ids.multi, built.multi)
            set(ids.resourceId, built.resourceId)
            each(ids.options, built.options, "options") { id, option -> set(id, option) }
        }
    }
}
