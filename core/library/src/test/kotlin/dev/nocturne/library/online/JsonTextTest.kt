package dev.nocturne.library.online

import org.junit.Assert.assertEquals
import org.junit.Test

class JsonTextTest {
    @Test
    fun whatIsWrittenReadsBack() {
        val awkward = "a \"quote\", a \\ and\na new line\u0007"

        val read = Json.parse(jsonText(mapOf("text" to awkward, "list" to listOf(1, 2.5f, true), "none" to null)))

        assertEquals(awkward, read["text"].string)
        assertEquals(listOf(1.0, 2.5, null), read["list"].list.map { it.decimal })
        assertEquals(true, read["list"].list[2].flag)
        assertEquals(listOf("text", "list", "none"), read.names)
    }

    @Test
    fun emptyOnesStayShort() {
        assertEquals("{}", jsonText(emptyMap<String, Any>()))
        assertEquals("[]", jsonText(emptySet<String>()))
    }
}
