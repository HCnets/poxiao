package com.poxiao.app.zhijing.platform

import com.poxiao.app.zhijing.platform.json.JsonValue
import com.poxiao.app.zhijing.platform.json.MiniJson
import com.poxiao.app.zhijing.platform.json.MiniJsonParseException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class MiniJsonTest {

    @Test
    fun `round trip keeps unicode escapes numbers and nulls`() {
        val text = """
            {
              "name": "南工破晓 · 知径",
              "quote": "他说：\"先复习。\"",
              "newline": "a\nb\tc",
              "maxLong": 9223372036854775807,
              "ratio": 0.625,
              "flag": true,
              "empty": null,
              "list": [1, 2, 3],
              "nested": {"a": [{"b": "中文"}]}
            }
        """.trimIndent()

        val parsed = MiniJson.parse(text)
        assertTrue(parsed is JsonValue.Obj)
        val root = parsed as JsonValue.Obj
        assertEquals("南工破晓 · 知径", (root["name"] as JsonValue.Str).value)
        assertEquals("他说：\"先复习。\"", (root["quote"] as JsonValue.Str).value)
        assertEquals("a\nb\tc", (root["newline"] as JsonValue.Str).value)
        assertEquals(Long.MAX_VALUE, (root["maxLong"] as JsonValue.Num).toLongOrNull())
        assertEquals(0.625, (root["ratio"] as JsonValue.Num).toDoubleOrNull()!!, 0.0)
        assertEquals(true, (root["flag"] as JsonValue.Bool).value)
        assertEquals(JsonValue.Null, root["empty"])

        val text2 = MiniJson.stringify(parsed, pretty = true)
        val reparsed = MiniJson.parse(text2) as JsonValue.Obj
        assertEquals("南工破晓 · 知径", (reparsed["name"] as JsonValue.Str).value)
        assertEquals("中文", (((((reparsed["nested"] as JsonValue.Obj)["a"] as JsonValue.Arr)
            .items[0] as JsonValue.Obj)["b"]) as JsonValue.Str).value)
    }

    @Test
    fun `compact output has no insignificant whitespace`() {
        val parsed = MiniJson.parse("""{"a":1,"b":[true,false]}""")
        assertEquals("""{"a":1,"b":[true,false]}""", MiniJson.stringify(parsed, pretty = false))
    }

    @Test
    fun `rejects duplicate object keys`() {
        val error = assertParseFails("""{"schema":1,"schema":2}""")
        assertTrue(error.message!!.contains("键重复"))
    }

    @Test
    fun `rejects trailing commas and trailing content`() {
        assertParseFails("""{"a":1,}""")
        assertParseFails("""[1,2,]""")
        assertParseFails("""{"a":1} {"b":2}""")
        assertParseFails("""{"a":1}x""")
    }

    @Test
    fun `rejects invalid numbers`() {
        assertParseFails("""{"a":01}""")
        assertParseFails("""{"a":+1}""")
        assertParseFails("""{"a":.5}""")
        assertParseFails("""{"a":1.}""")
        assertParseFails("""{"a":1e}""")
        assertParseFails("""{"a":NaN}""")
        assertParseFails("""{"a":Infinity}""")
    }

    @Test
    fun `rejects raw control characters in strings`() {
        assertParseFails("{\"a\":\"line\nbreak\"}")
    }

    @Test
    fun `rejects excessive nesting`() {
        val deep = buildString {
            repeat(100) { append('[') }
            append('0')
            repeat(100) { append(']') }
        }
        assertParseFails(deep)
    }

    @Test
    fun `parse failure reports offset and message`() {
        val error = assertParseFails("""{"a":}""")
        assertNotNull(error.offset)
        assertTrue(error.message!!.contains("位置"))
    }

    @Test
    fun `unicode escape decodes to chinese`() {
        val parsed = MiniJson.parse("""{"a":"\u5357\u5de5"}""") as JsonValue.Obj
        assertEquals("南工", (parsed["a"] as JsonValue.Str).value)
    }

    @Test
    fun `utf8 bom is tolerated`() {
        val parsed = MiniJson.parse("\uFEFF{\"a\":1}") as JsonValue.Obj
        assertEquals(1L, (parsed["a"] as JsonValue.Num).toLongOrNull())
    }

    private fun assertParseFails(text: String): MiniJsonParseException {
        try {
            MiniJson.parse(text)
            fail("应当解析失败：$text")
            error("unreachable")
        } catch (e: MiniJsonParseException) {
            return e
        }
    }
}
