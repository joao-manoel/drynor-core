package org.drynor.core.clan.citadel

import org.drynor.core.model.BattlefieldLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class BattlefieldWorkingCopyTest {

    private fun copy() = BattlefieldWorkingCopy(TestBattlefieldTables)

    @Test
    fun `an element word packs x z and props the way cs2_5019 reads them`() {
        val word = BattlefieldElementWord.word(111, 37, 0x3FFFF)

        assertEquals(111, word and 0x7F)
        assertEquals(37, (word ushr 7) and 0x7F)
        assertEquals(0x3FFFF, word ushr 14)
        assertEquals(111, BattlefieldElementWord.x(word))
        assertEquals(37, BattlefieldElementWord.z(word))
        assertEquals(0x3FFFF, BattlefieldElementWord.props(word))
    }

    @Test
    fun `types pack four bytes to a word, lowest slot in the lowest byte`() {
        val copy = copy()
        copy.place(TestBattlefieldTables.PORTAL_RED, 0, 0, 1, 1, emptyList())
        copy.place(TestBattlefieldTables.FLAG_RED, 1, 0, 1, 1, emptyList())

        assertEquals(TestBattlefieldTables.PORTAL_RED or (TestBattlefieldTables.FLAG_RED shl 8), copy.typeWord(0))
        assertEquals(TestBattlefieldTables.FLAG_RED, BattlefieldElementWord.type(copy.toLayout().second, 1))
    }

    @Test
    fun `settings pack into the bit fields of the element's category`() {
        val copy = copy()
        copy.place(TestBattlefieldTables.BARRIER, 4, 4, 1, 1, listOf(3, 5, 11))
        copy.place(TestBattlefieldTables.SPIKES, 10, 10, 3, 2, listOf(15))

        val barrier = BattlefieldElementWord.props(copy.elements[0])
        assertEquals(3, barrier and 0xFF)
        assertEquals(5, (barrier ushr 8) and 0x3F)
        assertEquals(11, barrier ushr 14)
        val spikes = BattlefieldElementWord.props(copy.elements[1])
        assertEquals(3, spikes and 0x7F)
        assertEquals(2, (spikes ushr 7) and 0x7F)
        assertEquals(15, spikes ushr 14)
        assertIs<BattlefieldEdit.Refused>(copy.place(TestBattlefieldTables.BARRIER, 6, 6, 1, 1, listOf(5)))
    }

    @Test
    fun `placing over an element replaces it and a dragged area is one element`() {
        val copy = copy()
        copy.place(TestBattlefieldTables.PORTAL_RED, 5, 5, 1, 1, emptyList())
        copy.place(TestBattlefieldTables.PORTAL_RED, 20, 20, 1, 1, emptyList())

        val edit = assertIs<BattlefieldEdit.Changed>(copy.place(TestBattlefieldTables.WATER, 4, 4, 3, 3, emptyList()))

        assertEquals(setOf(0), edit.slots)
        assertEquals(2, copy.placed)
        assertEquals(TestBattlefieldTables.WATER, copy.types[0])
        assertEquals(BattlefieldRect(4, 4, 3, 3), copy.rect(0))
        assertEquals(BattlefieldRect(20, 20, 1, 1), copy.rect(1))
    }

    @Test
    fun `an area stops at the edge of the grid`() {
        val copy = copy()
        copy.place(TestBattlefieldTables.WATER, 110, 0, 10, 1, emptyList())

        assertEquals(BattlefieldRect(110, 0, 2, 1), copy.rect(0))
    }

    @Test
    fun `the delete tool wipes every element it touches without placing one`() {
        val copy = copy()
        copy.place(TestBattlefieldTables.PORTAL_RED, 5, 5, 1, 1, emptyList())
        copy.place(TestBattlefieldTables.WATER, 8, 8, 4, 4, emptyList())
        copy.place(TestBattlefieldTables.PORTAL_RED, 30, 30, 1, 1, emptyList())

        val edit = assertIs<BattlefieldEdit.Changed>(copy.place(TestBattlefieldTables.DELETE, 5, 5, 4, 4, emptyList()))

        assertEquals(setOf(0, 1), edit.slots)
        assertEquals(1, copy.placed)
        assertNull(copy.rect(0))
    }

    @Test
    fun `no more than 200 elements fit, but replacing one still does`() {
        val copy = copy()
        for (slot in 0 until BattlefieldLayout.ELEMENTS) copy.place(TestBattlefieldTables.PORTAL_RED, slot % BattlefieldElementWord.GRID, slot / BattlefieldElementWord.GRID, 1, 1, emptyList())

        assertEquals(BattlefieldEdit.Refused(BattlefieldRules.FULL), copy.place(TestBattlefieldTables.PORTAL_RED, 50, 50, 1, 1, emptyList()))
        assertIs<BattlefieldEdit.Changed>(copy.place(TestBattlefieldTables.FLAG_RED, 0, 0, 1, 1, emptyList()))
        assertEquals(BattlefieldLayout.ELEMENTS, copy.placed)
    }

    @Test
    fun `loading a layout keeps valid elements and reports every changed slot`() {
        val source = copy()
        source.place(TestBattlefieldTables.WATER, 1, 1, 2, 2, emptyList())
        source.place(TestBattlefieldTables.PORTAL_RED, 9, 9, 1, 1, emptyList())
        val (elements, types) = source.toLayout()
        val target = copy()
        target.place(TestBattlefieldTables.FLAG_RED, 50, 50, 1, 1, emptyList())
        target.place(TestBattlefieldTables.FLAG_RED, 51, 50, 1, 1, emptyList())
        target.place(TestBattlefieldTables.FLAG_RED, 52, 50, 1, 1, emptyList())

        assertEquals(setOf(0, 1, 2), target.load(elements, types))
        assertEquals(source.elements.toList(), target.elements.toList())
        assertEquals(source.types.toList(), target.types.toList())
        assertEquals(emptySet(), target.load(elements, types))
    }
}
