package org.drynor.core.clan.citadel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CitadelGateTest {

    @Test
    fun `an empty setting leaves every degradation key off`() {
        val gate = CitadelGate.parse("")
        assertTrue(gate.features.isEmpty())
        assertTrue(gate.warnings.isEmpty())
        for (feature in CitadelFeature.entries) assertFalse(gate.enabled(feature))
    }

    @Test
    fun `a list names keys case-insensitively and warns about unknown ones`() {
        val gate = CitadelGate.parse(" Spoilage, orts ,,bogus")
        assertEquals(setOf(CitadelFeature.SPOILAGE, CitadelFeature.ORTS), gate.features)
        assertEquals("unknown key 'bogus' ignored", gate.warnings.first())
    }

    @Test
    fun `dilapidation alone reads as off with a warning`() {
        val gate = CitadelGate.parse("dilapidation")
        assertFalse(gate.enabled(CitadelFeature.DILAPIDATION))
        assertEquals(listOf("dilapidation requires upkeep and is off"), gate.warnings)
    }

    @Test
    fun `upkeep alone runs with the no-consequence warning`() {
        val gate = CitadelGate.parse("upkeep")
        assertTrue(gate.enabled(CitadelFeature.UPKEEP))
        assertEquals(
            listOf(
                "upkeep charges with no consequence; 1115 still warns of dilapidation",
                "degradation key 'upkeep' is on: citadel progress can be lost",
            ),
            gate.warnings,
        )
    }

    @Test
    fun `upkeep with dilapidation runs both and warns only that progress can be lost`() {
        val gate = CitadelGate.parse("upkeep,dilapidation")
        assertTrue(gate.enabled(CitadelFeature.UPKEEP))
        assertTrue(gate.enabled(CitadelFeature.DILAPIDATION))
        assertEquals(
            listOf(
                "degradation key 'upkeep' is on: citadel progress can be lost",
                "degradation key 'dilapidation' is on: citadel progress can be lost",
            ),
            gate.warnings,
        )
    }

    @Test
    fun `the summary lists the degradation keys that are on`() {
        assertEquals("Citadel degradation keys: none", CitadelGate.parse("").summary)
        assertEquals("Citadel degradation keys: spoilage,orts", CitadelGate.parse("orts,spoilage").summary)
    }
}
