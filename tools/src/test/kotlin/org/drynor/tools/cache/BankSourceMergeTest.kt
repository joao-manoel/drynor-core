package org.drynor.tools.cache

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BankSourceMergeTest {
    private fun value(text: String) = Json.parseToJsonElement(text)

    @Test fun `runtime customizations survive an unrelated upstream edit`() {
        assertEquals(value("""{"width":500,"hook":6687,"custom":true}"""), mergeBankSource(
            value("""{"width":400,"hook":1}"""), value("""{"width":400,"hook":6687}"""),
            value("""{"width":500,"hook":1,"custom":true}"""), "bank"))
    }

    @Test fun `different edits of the same field stop the import`() {
        assertFailsWith<IllegalStateException> {
            mergeBankSource(value("""{"width":400}"""), value("""{"width":450}"""),
                value("""{"width":500}"""), "bank")
        }
    }
}
