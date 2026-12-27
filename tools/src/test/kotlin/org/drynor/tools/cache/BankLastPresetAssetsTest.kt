package org.drynor.tools.cache

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BankLastPresetAssetsTest {
    @Test fun `unnamed bank prototypes require valid named non combat transform children`() {
        fun row(text: String) = Json.parseToJsonElement(text).jsonObject
        val prototype = row("""{"name":"null","options":["Talk-to",null,"Bank","Collect",null,"Examine"],"combat":0,"varbit":3276,"transforms":[-1,5258,-1]}""")
        val banker = row("""{"name":"Banker","options":["Talk-to",null,"Bank","Collect",null,"Examine"],"combat":0}""")
        BankLastPresetAssets.validateTargetName(18, "null", prototype) { banker }
        assertFailsWith<IllegalArgumentException> { BankLastPresetAssets.validateTargetName(16, "null", prototype) { banker } }
        assertFailsWith<IllegalArgumentException> { BankLastPresetAssets.validateTargetName(18, "null", prototype) { null } }
        assertFailsWith<IllegalArgumentException> {
            BankLastPresetAssets.validateTargetName(18, "null", prototype) { row("""{"name":"Warrior","options":["Attack",null,"Bank"],"combat":10}""") }
        }
        assertFailsWith<IllegalArgumentException> {
            BankLastPresetAssets.validateTargetName(18, "null", row("""{"name":"null","options":["Talk-to",null,"Bank"]}""")) { banker }
        }
    }

    @Test fun `native NPC option preserves every original byte including duplicate and member records`() {
        val original = byteArrayOf(2, *"Banker".toByteArray(), 0, 30, *"Talk-to".toByteArray(), 0,
            32, *"Old bank".toByteArray(), 0, 32, *"Bank".toByteArray(), 0,
            151.toByte(), *"Members option".toByteArray(), 0, 95, 0, 0, 0)
        val changed = BankLastPresetAssets.appendOption(18, 494, original, 5)
        assertContentEquals(original.copyOfRange(0, original.lastIndex), changed.copyOfRange(0, original.lastIndex))
        assertContentEquals(changed, BankLastPresetAssets.appendOption(18, 494, changed, 5))
    }

    @Test fun `native object free slot does not replace bank or collect`() {
        val original = byteArrayOf(2, *"Counter".toByteArray(), 0, 31, *"Bank".toByteArray(), 0,
            32, *"Collect".toByteArray(), 0, 0)
        val changed = BankLastPresetAssets.appendOption(16, 2012, original, 4)
        assertContentEquals(original.copyOfRange(0, original.lastIndex), changed.copyOfRange(0, original.lastIndex))
        assertContentEquals(changed, BankLastPresetAssets.appendOption(16, 2012, changed, 4))
    }

    @Test fun `ordinary and members occupied slots and trailing bytes are rejected`() {
        val ordinary = byteArrayOf(2, *"Banker".toByteArray(), 0, 34, *"Collect".toByteArray(), 0, 0)
        val members = byteArrayOf(2, *"Banker".toByteArray(), 0, 154.toByte(), *"Trade".toByteArray(), 0, 0)
        assertFailsWith<IllegalArgumentException> { BankLastPresetAssets.appendOption(18, 494, ordinary, 5) }
        assertFailsWith<IllegalArgumentException> { BankLastPresetAssets.appendOption(18, 494, members, 5) }
        assertFailsWith<IllegalArgumentException> { BankLastPresetAssets.appendOption(16, 1, byteArrayOf(0, 1), 4) }
    }

    @Test fun `source merge preserves runtime-independent local edits and aligns opcode shadows`() {
        val source = Json.parseToJsonElement("""{"id":2012,"name":"Counter","brightness":99,"params":{"1":"local edit"},"options":[null,"Bank","Collect",null,null,"Examine"],"rawOptions":[null,"Bank","Collect",null,null,null,null,null,null,null],"opcodeOrder":[31,32],"shadowedPayloads":[null,null]}""").jsonObject
        val merged = BankLastPresetAssets.mergeSource(source, 4)
        assertEquals(source["brightness"], merged["brightness"])
        assertEquals(source["params"], merged["params"])
        assertEquals(3, merged.getValue("opcodeOrder").jsonArray.size)
        assertEquals(3, merged.getValue("shadowedPayloads").jsonArray.size)
        assertEquals(merged, BankLastPresetAssets.mergeSource(merged, 4))
    }

    @Test fun `conflicting source ordinary or member option is preserved by refusal`() {
        val ordinary = Json.parseToJsonElement("""{"options":[null,"Bank","Collect","Other",null,"Examine"]}""").jsonObject
        val members = Json.parseToJsonElement("""{"options":[null,"Bank",null,null,null,"Examine"],"rawOptions":[null,"Bank",null,null,null,null,null,null,"Other",null]}""").jsonObject
        assertFailsWith<IllegalArgumentException> { BankLastPresetAssets.mergeSource(ordinary, 4) }
        assertFailsWith<IllegalArgumentException> { BankLastPresetAssets.mergeSource(members, 4) }
    }
}
