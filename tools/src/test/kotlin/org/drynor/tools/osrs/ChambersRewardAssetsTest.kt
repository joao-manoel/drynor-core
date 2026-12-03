package org.drynor.tools.osrs

import kotlin.test.*

class ChambersRewardAssetsTest {
    @Test fun nativeDonorCursorOpcodesKeepTheirOptionIndexesIn727() {
        val item = ChambersRewardAssets.donorNative(560, byteArrayOf(144.toByte(), 0, 45, 151.toByte(), 0, 51, 0))
        assertEquals(2, item.primaryCursorOpcode)
        assertEquals(45, item.primaryCursor)
        assertEquals(1, item.primaryInterfaceCursorOpcode)
        assertEquals(51, item.primaryInterfaceCursor)
    }
    @Test fun unexpectedTrailingDataCannotBecomeARewardBinding() {
        assertFailsWith<IllegalArgumentException> { ChambersRewardAssets.donorNative(560, byteArrayOf(0, 1)) }
    }
    @Test fun tabletAndAncestralKitCannotBeConfused() {
        assertTrue(51046 in ChambersRewardAssets.additions)
        assertFalse(51049 in ChambersRewardAssets.additions)
    }
}
