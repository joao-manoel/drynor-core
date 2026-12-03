package org.drynor.tools.osrs

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import world.gregs.voidps.cache.definition.data.MapObject

class ChambersOlmAssetsTest {
    @Test fun remappedObjectsAvoidClientOsrsOffsetNamespace() {
        val result = ChambersOlmAssets.objectIds(setOf(129880, 129881), setOf(129880, 129881, 99999))
        assertEquals(setOf(99998, 99997), result.values.toSet())
        assertTrue(result.values.all { it < 100000 })
    }
    @Test fun joinedModelsIncludeDonorsOlmSpecificTranslation() {
        assertEquals(-1, ChambersOlmAssets.modelYOffset(129880, 10, 0))
        assertEquals(-2, ChambersOlmAssets.modelYOffset(129881, 10, 1))
        assertEquals(-6, ChambersOlmAssets.modelYOffset(129884, 22, 0))
        assertEquals(-7, ChambersOlmAssets.modelYOffset(129887, 22, 1))
        assertFailsWith<IllegalArgumentException> { ChambersOlmAssets.modelYOffset(129889, 10, 0) }
    }
    @Test fun collisionReplacementStaysInsideNativePackedMapBoundary() {
        val mapping = ChambersOlmAssets.objectIds(setOf(129880, 129881, 129883), setOf(129880, 129881, 131071))
        assertEquals(129883, mapping.getValue(129883))
        assertEquals(3, mapping.values.toSet().size)
        for (id in mapping.values) {
            assertTrue(id in 0..131071)
            assertEquals(id, MapObject(id, 134, 42, 0, 10, 1).id)
        }
        assertFailsWith<IllegalArgumentException> { ChambersOlmAssets.objectIds(setOf(131072), emptySet()) }
    }
}
