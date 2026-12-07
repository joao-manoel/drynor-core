package world.gregs.voidps.cache.definition.data

import kotlin.test.Test
import kotlin.test.assertEquals

class FontDefinitionTest {

    private val font = FontDefinition(
        id = 1,
        glyphWidths = ByteArray(256) { glyph -> if (glyph == 0x80) 9 else if (glyph == '?'.code) 7 else 5 },
        kerningAdjustments = Array(256) { first -> ByteArray(256) { second -> if (first == 'a'.code && second == 0x80) -2 else 0 } }
    )

    @Test
    fun `characters above 255 are measured as their cp1252 byte`() {
        assertEquals(5 + 9 - 2, font.textWidth("a€"))
        assertEquals(5 + 9 - 2, font.textWidth("a<euro>"))
        assertEquals(5 + 7, font.textWidth("a中"))
        assertEquals("a€中", font.truncateText("a€中", 100))
        assertEquals(listOf("a<euro>中"), font.splitLines("a<euro>中", 100))
    }
}
