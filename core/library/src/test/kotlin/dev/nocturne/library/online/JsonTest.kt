package dev.nocturne.library.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JsonTest {
    @Test
    fun readsNestedValuesAndEscapes() {
        val json = Json.parse("""{"a": [ {"b": "x\n\"y\" 夜"}, 12, true, null ], "c": {}}""")

        assertEquals("x\n\"y\" 夜", json["a"].list[0]["b"].string)
        assertEquals(12L, json["a"].list[1].number)
        assertEquals(4, json["a"].list.size)
    }

    @Test
    fun whatIsMissingOrBrokenReadsAsEmpty() {
        assertNull(Json.parse("""{"a": 1}""")["b"]["c"].string)
        assertEquals(emptyList<Json>(), Json.parse("<html>busy</html>")["a"].list)
        assertNull(Json.parse("""{"a": [1, 2""")["a"].string)
    }
}
