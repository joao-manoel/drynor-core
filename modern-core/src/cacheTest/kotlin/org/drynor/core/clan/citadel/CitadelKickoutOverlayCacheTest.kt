package org.drynor.core.clan.citadel

import org.drynor.core.gameval.gen.Component
import org.drynor.core.gameval.gen.Cs2
import org.drynor.core.gameval.gen.Interface
import org.drynor.core.gameval.gen.Varc
import world.gregs.voidps.cache.Cache
import world.gregs.voidps.cache.definition.decoder.InterfaceDecoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CitadelKickoutOverlayCacheTest {

    @Test
    fun `the kickout timer starts its countdown on a transmit of the varc the world sends`() {
        val cache = Cache.get()
        val decoder = InterfaceDecoder()
        val definitions = decoder.create(decoder.size(cache) + 1)
        decoder.load(definitions, cache, Interface.clan_kickout_overlay)

        val components = assertNotNull(definitions[Interface.clan_kickout_overlay].components)
        val timer = assertNotNull(components.firstOrNull { it.id == Component.clan_kickout_overlay.clan_kickout_timer })

        assertEquals(Cs2.cs2_5151, assertNotNull(timer.onVarcTransmit).script)
        assertTrue(Varc.varc_1563 in assertNotNull(timer.varcs))
    }
}
