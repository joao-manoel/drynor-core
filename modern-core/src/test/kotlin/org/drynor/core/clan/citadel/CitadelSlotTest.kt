package org.drynor.core.clan.citadel

import org.drynor.core.model.CitadelPlot
import org.drynor.core.model.ClanCitadel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CitadelSlotTest {

    private val citadel = ClanCitadel().apply {
        plots[0] = CitadelPlot().also { it.type = CitadelBuildingType.WOODCUTTER.id }
        plots[11] = CitadelPlot().also { it.type = CitadelBuildingType.OBELISK.id }
    }

    @Test
    fun `buildings map to slots 1 to 15 through the plot that holds their type`() {
        assertEquals(CitadelSlot.KEEP, CitadelSlot.slotOf(citadel, CitadelBuildingType.KEEP.id))
        assertEquals(CitadelSlot.STOREHOUSE, CitadelSlot.slotOf(citadel, CitadelBuildingType.STOREHOUSE.id))
        assertEquals(CitadelSlot.BATTLEFIELD, CitadelSlot.slotOf(citadel, CitadelBuildingType.BATTLEFIELD.id))
        assertEquals(CitadelSlot.FIRST_PLOT, CitadelSlot.slotOf(citadel, CitadelBuildingType.WOODCUTTER.id))
        assertEquals(CitadelSlot.LAST_PLOT, CitadelSlot.slotOf(citadel, CitadelBuildingType.OBELISK.id))
        assertNull(CitadelSlot.slotOf(citadel, CitadelBuildingType.MINE.id))
        assertNull(CitadelSlot.slotOf(citadel, 0))
    }

    @Test
    fun `custom destinations map to themselves only inside the custom slots`() {
        for (destination in listOf(21, 28, 31, 35, 41, 45)) assertEquals(destination, CitadelSlot.slotOf(citadel, destination))
        for (destination in listOf(16, 20, 29, 30, 37, 40, 51, 100, 113, 114)) assertNull(CitadelSlot.slotOf(citadel, destination))
    }
}
