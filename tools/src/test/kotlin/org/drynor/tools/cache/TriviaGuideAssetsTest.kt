package org.drynor.tools.cache

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TriviaGuideAssetsTest {
    @Test
    fun `clone retains metadata and appearance while changing only its name`() {
        // Name, model, Talk-to, BAS, walk mask, terminator in deliberately non-canonical order.
        val raw = byteArrayOf(2, *"Town crier".toByteArray(), 0, 1, 1, 0, 123, 30, *"Talk-to".toByteArray(), 0,
            127, 1, -122, 119, 3, 0)
        val before = raw.copyOf()
        val clone = TriviaGuideAssets.decode(TriviaGuideAssets.NPC_ID, TriviaGuideAssets.cloneBytes(raw))
        assertContentEquals(before, raw)
        assertEquals("Drynor Guide", clone.name)
        assertContentEquals(intArrayOf(123), clone.modelIds)
        assertEquals(390, clone.renderEmote)
        assertEquals(3, clone.walkMask)
        assertEquals("Talk-to", clone.options[0])
    }

    @Test
    fun `catalog changes only the new entry and preserves formatting`() {
        val original = "{\r\n  \"revision\": 727,\r\n  \"entries\": {\r\n    \"16002\": \"drynor_iron_guide\"\r\n  }\r\n}\r\n"
        val changed = TriviaGuideAssets.addCatalogEntry(original)
        assertEquals(original.replace("\"drynor_iron_guide\"", "\"drynor_iron_guide\",\r\n    \"16020\": \"drynor_trivia_guide\""), changed)
        assertEquals(2, Json.parseToJsonElement(changed).jsonObject.getValue("entries").jsonObject.size)
    }

    @Test
    fun `catalog rejects id and name collisions`() {
        assertFailsWith<IllegalArgumentException> {
            TriviaGuideAssets.addCatalogEntry("{\n  \"entries\": {\n    \"16020\": \"another_npc\"\n  }\n}\n")
        }
        assertFailsWith<IllegalArgumentException> {
            TriviaGuideAssets.addCatalogEntry("{\n  \"entries\": {\n    \"16100\": \"drynor_trivia_guide\"\n  }\n}\n")
        }
    }

    @Test
    fun `real catalog coverage gains one named manual entry`() {
        val original = """
            {
              "revision": 727,
              "coverage": {
                "cache_ids": 15665,
                "named": 12968,
                "placeholder": 2697,
                "by_channel": {
                  "manual": 2,
                  "struct": 12965
                },
                "channel_conflicts": 0
              },
              "entries": {
                "16002": "drynor_iron_guide"
              }
            }
        """.trimIndent() + "\n"
        val changed = TriviaGuideAssets.addCatalogEntry(original)
        val expected = original.replace("\"cache_ids\": 15665", "\"cache_ids\": 15666")
            .replace("\"named\": 12968", "\"named\": 12969")
            .replace("\"manual\": 2", "\"manual\": 3")
            .replace("\"drynor_iron_guide\"", "\"drynor_iron_guide\",\n    \"16020\": \"drynor_trivia_guide\"")
        assertEquals(expected, changed)
    }
}
