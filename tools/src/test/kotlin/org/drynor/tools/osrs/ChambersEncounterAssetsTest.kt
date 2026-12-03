package org.drynor.tools.osrs

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import world.gregs.voidps.cache.definition.data.MapObject

class ChambersEncounterAssetsTest {
    @Test fun oversizedDonorFlamesAndOccupiedSceneryGetPrivateNativeIds() {
        val result = ChambersEncounterAssets.objectIds(setOf(132297, 129766, 129767), setOf(129766, 99999))
        assertEquals(129767, result.getValue(129767))
        assertEquals(3, result.values.toSet().size)
        for (id in result.values) {
            assertTrue(id in 0..131071)
            assertEquals(id, MapObject(id, 1, 2, 0, 10, 0).id)
        }
        assertFailsWith<IllegalArgumentException> { ChambersEncounterAssets.objectIds(setOf(-1), emptySet()) }
    }

    @Test fun donorAcidOffsetIsAppliedToPrivateModelsWithoutAffectingOtherObjects() {
        assertEquals(-11, ChambersEncounterAssets.modelYOffset(130032, 10, 0))
        assertEquals(-17, ChambersEncounterAssets.modelYOffset(130032, 22, 1))
        assertEquals(1, ChambersEncounterAssets.modelYOffset(129766, 10, 0))
        assertFailsWith<IllegalArgumentException> { ChambersEncounterAssets.modelYOffset(123, 10, 0) }
    }

    @Test fun combatColumnsKeepGraphicsSeparateFromAnimationsAndAggroRatio() {
        val row = "27559 - 1600 20426 20424 20836 4 -1 600 RANGE 6385 6384 PASSIVE 10"
        val profile = ChambersEncounterAssets.combatProfiles(listOf(row), setOf(27559)).getValue(27559)
        assertEquals(listOf("20426", "20424", "20836"), profile.subList(1, 4))
        assertEquals(listOf("6385", "6384"), profile.subList(8, 10))
        assertEquals("10", profile.last())
        assertFailsWith<IllegalArgumentException> { ChambersEncounterAssets.combatProfiles(listOf(row, row), setOf(27559)) }
        assertFailsWith<IllegalArgumentException> { ChambersEncounterAssets.combatProfiles(listOf("27559 - 1 2 3"), setOf(27559)) }
    }
}
