package org.drynor.tools.osrs

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import world.gregs.voidps.buffer.read.BufferReader
import world.gregs.voidps.cache.definition.data.SpotAnimDefinition
import world.gregs.voidps.cache.definition.decoder.SpotAnimDecoder

class ChambersMysticsAssetsTest {
    @Test fun donorUshortReferencesBecomeNativeBigSmartReferencesWithoutTruncation() {
        val source = OsrsSpotConverter.parse(6321, byteArrayOf(1, 0x12, 0x34, 2, 0x01, 0x02, 4, 0, 64, 0))
        val bytes = ChambersMysticsAssets.nativeSpot(65000, source, mapOf(204660 to 300000), mapOf(20258 to 32768))
        val native = SpotAnimDefinition(65000)
        SpotAnimDecoder().readLoop(native, BufferReader(bytes))
        assertEquals(300000, native.modelId)
        assertEquals(32768, native.animationId)
        assertEquals(64, native.sizeXY)
    }

    @Test fun projectileWithoutSequenceDoesNotInventAnAnimation() {
        val source = OsrsSpotConverter.parse(5130, byteArrayOf(1, 0, 32, 40, 1, 0, 7, 0, 8, 0))
        val bytes = ChambersMysticsAssets.nativeSpot(9000, source, mapOf(200032 to 32767), emptyMap())
        val native = SpotAnimDefinition(9000)
        SpotAnimDecoder().readLoop(native, BufferReader(bytes))
        assertEquals(-1, native.animationId)
        assertEquals(32767, native.modelId)
        assertEquals(listOf<Short>(7), native.originalColours!!.toList())
        assertEquals(listOf<Short>(8), native.modifiedColours!!.toList())
    }

    @Test fun missingDependenciesAndOutOfRangeEffectsAreRejectedBeforeEncoding() {
        val source = SpotAnimDefinition(6321, modelId = 200001, animationId = 20001)
        assertFailsWith<NoSuchElementException> { ChambersMysticsAssets.nativeSpot(6321, source, emptyMap(), emptyMap()) }
        assertFailsWith<IllegalArgumentException> { ChambersMysticsAssets.nativeSpot(65535, source, mapOf(200001 to 1), mapOf(20001 to 1)) }
    }
}
