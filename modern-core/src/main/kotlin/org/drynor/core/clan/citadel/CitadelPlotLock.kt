package org.drynor.core.clan.citadel

import kotlinx.serialization.Serializable
import org.drynor.core.model.ClanCitadel

@Serializable
enum class CitadelPlotLock(val value: Int, val locked: Boolean = false, val settable: Boolean = true) {
    NONE(0),
    ARMED(1),
    REACHED(2, locked = true, settable = false),
    MANUAL(3, locked = true),
    ;

    companion object {
        fun forValue(value: Int): CitadelPlotLock = entries.firstOrNull { it.value == value } ?: NONE

        fun of(citadel: ClanCitadel, resource: CitadelResource): CitadelPlotLock =
            forValue(citadel.plotLocks.getOrElse(resource.lockSlot) { NONE.value })

        fun set(citadel: ClanCitadel, resource: CitadelResource, lock: CitadelPlotLock) {
            while (citadel.plotLocks.size < ClanCitadel.RESOURCES) citadel.plotLocks += NONE.value
            citadel.plotLocks[resource.lockSlot] = lock.value
        }
    }
}
